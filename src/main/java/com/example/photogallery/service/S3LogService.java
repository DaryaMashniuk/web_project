package com.example.photogallery.service;


import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

@Service
public class S3LogService {

    private final S3Client s3Client;

    @Value("${aws.s3.logs-bucket:app-logs-bucket}")
    private String bucketName;

    public S3LogService(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    @PostConstruct
    public void initBucket() {
        try {
            s3Client.createBucket(CreateBucketRequest.builder().bucket(bucketName).build());
        } catch (Exception ignored) {}
    }

    public void uploadLog(String action, String details) {
        try {
            String fileName = "log-" + Instant.now().toEpochMilli() + ".txt";
            String content = "Action: " + action + "\nDetails: " + details + "\nTimestamp: " + Instant.now();

            s3Client.putObject(
                    PutObjectRequest.builder().bucket(bucketName).key(fileName).build(),
                    RequestBody.fromBytes(content.getBytes(StandardCharsets.UTF_8))
            );
        } catch (Exception e) {
            System.err.println("Не удалось записать лог в S3: " + e.getMessage());
        }
    }
}