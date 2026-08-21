// infrastructure/storage/MinioStorageService.java
package com.ethiopiaone.integration.infrastructure.storage;

import io.minio.*;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class MinioStorageService {

    private final MinioClient minioClient;
    private final MinioProperties properties;

    // ── Upload a file ──────────────────────────────────────────────────────────

    public String uploadFile(
            String objectName,
            InputStream inputStream,
            long size,
            String contentType
    ) {
        String bucket = properties.getCitizenDocsBucket();

        try {
            // Ensure bucket exists
            ensureBucketExists(bucket);

            // Upload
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

    // ── Upload MultipartFile (from HTTP request) ───────────────────────────────

    public String uploadMultipartFile(
            String applicationId,
            MultipartFile file
    ) {

        // Object path: applications/{applicationNumber}/{filename}
        String objectName =
                "applications/"
                        + applicationId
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
                    "Failed to upload: "
                            + file.getOriginalFilename(),
                    ex
            );
        }
    }

    // ── Generate pre-signed download URL (expires in 1 hour) ─────────────────

    public String generateDownloadUrl(String objectName) {
        String bucket = properties.getCitizenDocsBucket();

        try {
            String url = minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(bucket)
                            .object(objectName)
                            .expiry(1, TimeUnit.HOURS)
                            .build()
            );

            log.debug("Pre-signed URL generated for: {}", objectName);
            return url;

        } catch (Exception ex) {
            log.error("Failed to generate download URL for: {} error={}",
                    objectName, ex.getMessage());
            throw new RuntimeException(
                    "Failed to generate download URL: " + objectName, ex);
        }
    }

    // ── Download a file ────────────────────────────────────────────────────────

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
}