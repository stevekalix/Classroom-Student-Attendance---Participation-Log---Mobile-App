package com.classtrack.service.storage;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StorageCleanup {
  private final JdbcTemplate jdbc;
  private final FileStorageService storage;

  @Scheduled(fixedDelayString = "${app.storage.cleanup-delay:3600000}")
  public void clean() {
    var keys =
        jdbc.queryForList(
            "SELECT object_key FROM storage_objects WHERE state<>'LIVE' AND"
                + " created_at<UTC_TIMESTAMP()-INTERVAL 1 HOUR LIMIT 100",
            String.class);
    for (String key : keys) {
      try {
        Long count =
            jdbc.queryForObject(
                "SELECT (SELECT COUNT(*) FROM participation_attachments WHERE"
                    + " storage_key=?)+(SELECT COUNT(*) FROM leave_attachments WHERE"
                    + " storage_key=?)+(SELECT COUNT(*) FROM students WHERE photo_key=?)",
                Long.class,
                key,
                key,
                key);
        if (count != null && count > 0)
          jdbc.update("UPDATE storage_objects SET state='LIVE' WHERE object_key=?", key);
        else {
          storage.delete(key);
          jdbc.update("DELETE FROM storage_objects WHERE object_key=?", key);
        }
      } catch (Exception failure) {
        org.slf4j.LoggerFactory.getLogger(getClass())
            .warn("Storage cleanup will retry an object deletion");
      }
    }
  }
}
