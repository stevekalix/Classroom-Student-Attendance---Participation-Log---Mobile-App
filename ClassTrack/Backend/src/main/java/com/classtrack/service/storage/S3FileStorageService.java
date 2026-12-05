package com.classtrack.service.storage;

import jakarta.annotation.PreDestroy;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "s3")
public class S3FileStorageService implements FileStorageService {
  private final S3Client client;
  private final String bucket;

  public S3FileStorageService(
      @Value("${app.storage.bucket}") String bucket,
      @Value("${app.storage.endpoint:}") String endpoint,
      @Value("${app.storage.region:us-east-1}") String region) {
    if (bucket.isBlank()) throw new IllegalArgumentException("STORAGE_BUCKET is required");
    this.bucket = bucket;
    var builder = S3Client.builder().region(Region.of(region));
    if (!endpoint.isBlank()) {
      var uri = URI.create(endpoint);
      if (!uri.getScheme().equals("https"))
        throw new IllegalArgumentException("Object storage endpoint must use HTTPS");
      builder.endpointOverride(uri).forcePathStyle(true);
    }
    client = builder.build();
  }

  public void put(String key, byte[] content, String mime) {
    client.putObject(
        r -> r.bucket(bucket).key(key).contentType(mime), RequestBody.fromBytes(content));
  }

  public byte[] get(String key) {
    return client.getObjectAsBytes(r -> r.bucket(bucket).key(key)).asByteArray();
  }

  public void delete(String key) {
    client.deleteObject(r -> r.bucket(bucket).key(key));
  }

  @PreDestroy
  public void close() {
    client.close();
  }
}
