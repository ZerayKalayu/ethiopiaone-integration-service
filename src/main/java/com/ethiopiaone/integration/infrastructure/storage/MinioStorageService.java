// infrastructure/storage/MinioStorageService.java
package com.ethiopiaone.integration.infrastructure.storage;

import io.minio.*;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class MinioStorageService {

    private final MinioClient minioClient;
    private final MinioClient minioPublicClient;
    private final MinioProperties properties;

    // ── Upload from InputStream ────────────────────────────────────────────────

    public String uploadFile(
            String objectName,
            InputStream inputStream,
            long size,
            String contentType
    ) {
        String bucket = properties.getCitizenDocsBucket();

        try {
            ensureBucketExists(bucket);

            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectName)
                            .stream(inputStream, size, -1)
                            .contentType(contentType)
                            .build()
            );

            log.info("File uploaded to MinIO: bucket={} object={}",
                    bucket, objectName);

            return objectName;

        } catch (Exception ex) {
            log.error("MinIO upload failed: object={} error={}",
                    objectName, ex.getMessage());
            throw new RuntimeException("Failed to upload file: " + objectName, ex);
        }
    }

    // ── Upload MultipartFile (generates namespaced objectName) ─────────────────
    // Object layout: {bucket}/applications/{applicationId}/{UUID}-filename
    // Local/demo path only; in production the citizen portal owns the file and
    // EthiopiaOne stores just a reference (see downloadFromSource).

    public String uploadMultipartFile(
            String applicationId,
            MultipartFile file
    ) {
        String objectName =
                "applications/"
                        + applicationId
                        + "/"
                        + UUID.randomUUID()
                        + "-"
                        + file.getOriginalFilename();

        try {
            return uploadFile(
                    objectName,
                    file.getInputStream(),
                    file.getSize(),
                    file.getContentType()
            );
        } catch (Exception ex) {
            throw new RuntimeException(
                    "Failed to upload: " + file.getOriginalFilename(),
                    ex
            );
        }
    }

    // ── Download a file (streaming) ────────────────────────────────────────────

    public InputStream downloadFile(String objectName) {
        String bucket = properties.getCitizenDocsBucket();

        try {
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectName)
                            .build()
            );
        } catch (Exception ex) {
            log.error("MinIO download failed: object={} error={}",
                    objectName, ex.getMessage());
            throw new RuntimeException(
                    "Failed to download file: " + objectName, ex);
        }
    }

    // ── Download from an explicit source endpoint/bucket (remote MiniIO) ───────
    // Real-world path: a citizen uploads to the remote citizen portal's own object
    // store; EthiopiaOne stores only a reference and fetches the object on demand.
    // Builds a short-lived client bound to the supplied endpoint rather than
    // EthiopiaOne's own store.

    public InputStream downloadFromSource(
            String endpoint,
            String bucket,
            String objectName
    ) {
        try {
            MinioClient sourceClient = MinioClient.builder()
                    .endpoint(endpoint)
                    .credentials(properties.getAccessKey(), properties.getSecretKey())
                    .build();

            return sourceClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectName)
                            .build()
            );
        } catch (Exception ex) {
            log.error("Remote download failed: endpoint={} bucket={} object={} error={}",
                    endpoint, bucket, objectName, ex.getMessage());
            throw new RuntimeException(
                    "Failed to download remote file: " + objectName, ex);
        }
    }

    // ── Delete a file ──────────────────────────────────────────────────────────

    public void deleteFile(String objectName) {
        String bucket = properties.getCitizenDocsBucket();

        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectName)
                            .build()
            );
            log.info("File deleted from MinIO: {}", objectName);
        } catch (Exception ex) {
            log.error("MinIO delete failed: object={} error={}",
                    objectName, ex.getMessage());
        }
    }

    // ── Check if file exists ───────────────────────────────────────────────────

    public boolean fileExists(String objectName) {
        String bucket = properties.getCitizenDocsBucket();
        try {
            minioClient.statObject(
                    StatObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectName)
                            .build()
            );
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    // ── Create bucket if it doesn't exist ─────────────────────────────────────

    private void ensureBucketExists(String bucket) {
        try {
            boolean exists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(bucket).build()
            );
            if (!exists) {
                minioClient.makeBucket(
                        MakeBucketArgs.builder().bucket(bucket).build()
                );
                log.info("Created MinIO bucket: {}", bucket);
            }
        } catch (Exception ex) {
            throw new RuntimeException(
                    "Failed to ensure bucket exists: " + bucket, ex);
        }
    }

    // ── Presigned URL for direct browser upload ────────────────────────────────

    /**
     * Generates a presigned PUT URL for direct browser-to-MinIO upload.
     * The citizen portal calls this, then uploads the file directly to MinIO,
     * and receives the objectName to store as a reference in form data.
     *
     * @param applicationId the citizen application ID (used for namespacing)
     * @param originalFilename the original filename from the browser
     * @param contentType the MIME type from the browser
     * @param expiresMinutes URL expiry (default 15 minutes)
     * @return object with uploadUrl, objectName, and bucket
     */
    public PresignedUploadUrl generatePresignedUploadUrl(
            String applicationId,
            String originalFilename,
            String contentType,
            int expiresMinutes
    ) {
        String bucket = properties.getCitizenDocsBucket();
        String objectName =
                "applications/" + applicationId + "/" + UUID.randomUUID() + "-" + originalFilename;

        try {
            ensureBucketExists(bucket);

            String uploadUrl = minioPublicClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.PUT)
                            .bucket(bucket)
                            .object(objectName)
                            .expiry(expiresMinutes, TimeUnit.MINUTES)
                            .build()
            );

            log.info("Generated presigned upload URL: bucket={} object={} expires={}min",
                    bucket, objectName, expiresMinutes);

            return new PresignedUploadUrl(uploadUrl, objectName, bucket, properties.getPublicEndpoint());

        } catch (Exception ex) {
            log.error("Failed to generate presigned URL: object={} error={}",
                    objectName, ex.getMessage());
            throw new RuntimeException("Failed to generate presigned upload URL", ex);
        }
    }

    public record PresignedUploadUrl(
            String uploadUrl,
            String objectName,
            String bucket,
            String endpoint
    ) {
        /**
         * Full download URL (for reference storage)
         */
        public String downloadUrl() {
            return endpoint + "/" + bucket + "/" + objectName;
        }
    }
}
