FROM swaggerapi/swagger-ui:v5.17.14

# Critical: Tell Swagger UI it's served from /docs path
ENV BASE_URL=/docs
ENV OAUTH2_REDIRECT_URL=http://localhost/docs/oauth2-redirect.html
ENV OAUTH_CLIENT_ID=swagger-client
ENV OAUTH_USE_PKCE=true

# Also set these for proper OAuth flow
ENV OAUTH2_AUTH_URL=http://keycloak:8080/realms/ethiopia-one/protocol/openid-connect/auth
ENV OAUTH2_TOKEN_URL=http://keycloak:8080/realms/ethiopia-one/protocol/openid-connect/token

EXPOSE 8080