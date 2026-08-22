package com.automarriage.storage;

import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StorageConfiguration {
  @Bean
  MinioClient minioClient(
      @Value("${app.storage.endpoint:http://localhost:9000}") String endpoint,
      @Value("${app.storage.access-key:local-demo-access}") String accessKey,
      @Value("${app.storage.secret-key:local-demo-secret}") String secretKey) {
    return MinioClient.builder().endpoint(endpoint).credentials(accessKey, secretKey).build();
  }

  @Bean
  DocumentStorage documentStorage(
      MinioClient client, @Value("${app.storage.bucket:auto-marriage-documents}") String bucket) {
    return new MinioDocumentStorage(client, bucket);
  }

  @Bean
  UploadPolicy uploadPolicy(@Value("${app.storage.maximum-bytes:10485760}") long maximumBytes) {
    return new UploadPolicy(maximumBytes);
  }
}
