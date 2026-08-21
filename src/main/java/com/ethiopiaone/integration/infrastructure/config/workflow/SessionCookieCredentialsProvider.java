package com.ethiopiaone.integration.infrastructure.config.workflow;


import io.camunda.zeebe.client.CredentialsProvider;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * Authenticates against the Camunda 8.6 self-managed REST API using the same
 * form-login flow as the Operate UI: {@code POST /api/login} returns an
 * {@code OPERATE-SESSION} cookie which must be sent on every subsequent
 * {@code /v2/*} request.
 * <p>
 * Camunda 8.6's user-task query (used by {@code zeebeClient.newUserTaskQuery()})
 * has no gRPC implementation and is routed over REST; that REST API rejects raw
 * Basic auth ({@code 401}) and only accepts the session cookie. gRPC commands
 * (deploy/start/assign/complete) still work with the gateway's auth mode
 * {@code none} and simply carry the harmless {@code Cookie} metadata.
 */
@Slf4j
public class SessionCookieCredentialsProvider implements CredentialsProvider {

    private final String restBaseUrl;
    private final String username;
    private final String password;
    private final HttpClient httpClient;

    private final Object loginLock = new Object();
    private volatile String sessionCookie;

    public SessionCookieCredentialsProvider(String restBaseUrl, String username, String password) {
        this.restBaseUrl = stripTrailingSlash(restBaseUrl);
        this.username = username;
        this.password = password;
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public void applyCredentials(CredentialsApplier applier) throws IOException {
        String cookie = getSessionCookie();
        if (cookie != null) {
            applier.put("Cookie", cookie);
        }
    }

    @Override
    public boolean shouldRetryRequest(StatusCode statusCode) {
        if (statusCode.isUnauthorized()) {
            log.debug("Received unauthorized response from Camunda REST API, invalidating session cookie");
            sessionCookie = null;
            return true;
        }
        return false;
    }

    private String getSessionCookie() throws IOException {
        if (sessionCookie != null) {
            return sessionCookie;
        }
        synchronized (loginLock) {
            if (sessionCookie == null) {
                sessionCookie = login();
            }
            return sessionCookie;
        }
    }

    private String login() throws IOException {
        String body = "username=" + formEncode(username) + "&password=" + formEncode(password);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(restBaseUrl + "/api/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .timeout(Duration.ofSeconds(15))
                .build();

        HttpResponse<Void> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while logging in to Camunda REST API", e);
        }

        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new IOException("Camunda REST login failed with HTTP " + response.statusCode()
                    + " (expected 204) at " + restBaseUrl + "/api/login");
        }

        String cookie = extractSessionCookie(response.headers().allValues("Set-Cookie"));
        if (cookie == null) {
            throw new IOException("Camunda REST login did not return an OPERATE-SESSION cookie");
        }
        log.debug("Acquired OPERATE-SESSION cookie from Camunda REST API");
        return cookie;
    }

    private static String extractSessionCookie(List<String> setCookies) {
        for (String setCookie : setCookies) {
            if (setCookie == null) {
                continue;
            }
            String cookiePart = setCookie.split(";", 2)[0].trim();
            if (cookiePart.startsWith("OPERATE-SESSION=")) {
                return cookiePart;
            }
        }
        return null;
    }

    private static String formEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String stripTrailingSlash(String url) {
        return url != null && url.endsWith("/")
                ? url.substring(0, url.length() - 1)
                : url;
    }
}
