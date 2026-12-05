package com.classtrack.service.storage;

import java.io.IOException;

public interface FileStorageService {
  void put(String key, byte[] content, String mime) throws IOException;

  byte[] get(String key) throws IOException;

  void delete(String key) throws IOException;
}
