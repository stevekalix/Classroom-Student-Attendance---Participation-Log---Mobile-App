package com.classtrack.service.storage;

import java.io.IOException;
import java.nio.file.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalFileStorageService implements FileStorageService {
  private final Path root;

  public LocalFileStorageService(
      @Value("${app.storage.local-root:./storage}") String root, Environment env)
      throws IOException {
    if (env.matchesProfiles("prod"))
      throw new IllegalStateException(
          "Production requires persistent object storage; set STORAGE_PROVIDER=s3");
    this.root = Path.of(root).toAbsolutePath().normalize();
    Files.createDirectories(this.root);
  }

  private Path path(String key) {
    if (!key.matches("[a-f0-9-]{36}")) throw new IllegalArgumentException("Invalid object key");
    Path p = root.resolve(key).normalize();
    if (!p.startsWith(root)) throw new IllegalArgumentException("Invalid object key");
    return p;
  }

  public void put(String key, byte[] content, String mime) throws IOException {
    Files.write(path(key), content, StandardOpenOption.CREATE_NEW);
  }

  public byte[] get(String key) throws IOException {
    return Files.readAllBytes(path(key));
  }

  public void delete(String key) throws IOException {
    Files.deleteIfExists(path(key));
  }
}
