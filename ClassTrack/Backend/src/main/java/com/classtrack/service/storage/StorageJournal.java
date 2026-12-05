package com.classtrack.service.storage;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
public class StorageJournal {
  private final JdbcTemplate jdbc;

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void begin(String key) {
    jdbc.update(
        "INSERT INTO storage_objects(object_key,state,created_at) VALUES"
            + " (?,'WRITING',UTC_TIMESTAMP(6))",
        key);
  }
}
