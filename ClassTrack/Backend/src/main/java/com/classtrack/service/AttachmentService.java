package com.classtrack.service;

import static com.classtrack.service.AcademicAccess.*;

import com.classtrack.service.storage.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class AttachmentService {
  private final AcademicAccess access;
  private final ParticipationService participation;
  private final StudentCareService care;
  private final JdbcTemplate jdbc;
  private final FileStorageService storage;
  private final StorageJournal journal;
  private final UploadValidator validator;

  @Value("${app.storage.max-count:10}")
  private int maximumCount;

  private String table(boolean leave) {
    return leave ? "leave_attachments" : "participation_attachments";
  }

  private String ownerColumn(boolean leave) {
    return leave ? "leave_id" : "participation_id";
  }

  private void parent(Long id, boolean leave) {
    Long student =
        leave
            ? care.ownedLeave(id).getStudent().getId()
            : participation.owned(id).getStudent().getId();
    access.lockStudent(student); // Serialize attachment count checks with concurrent uploads.
  }

  public List<Map<String, Object>> list(Long id, boolean leave) {
    parent(id, leave);
    return jdbc.queryForList(
        "SELECT id,original_name originalName,mime_type mimeType,file_size fileSize,created_at"
            + " uploadedDate FROM "
            + table(leave)
            + " WHERE "
            + ownerColumn(leave)
            + "=? ORDER BY id FOR UPDATE",
        id);
  }

  public List<Map<String, Object>> upload(Long id, boolean leave, List<MultipartFile> files)
      throws IOException {
    parent(id, leave);
    require(files != null && !files.isEmpty(), "Select at least one attachment");
    int count =
        jdbc.queryForList(
                "SELECT id FROM " + table(leave) + " WHERE " + ownerColumn(leave) + "=? FOR UPDATE",
                Long.class,
                id)
            .size();
    require(count + files.size() <= maximumCount, "Maximum attachment count exceeded");
    // Validate the whole batch before writing, but hold at most one attachment in memory.
    for (var file : files) validator.validate(file);
    for (var upload : files) {
      var file = validator.validate(upload);
      String key = UUID.randomUUID().toString();
      journal.begin(key);
      storage.put(key, file.bytes(), file.mime());
      jdbc.update(
          "INSERT INTO "
              + table(leave)
              + " ("
              + ownerColumn(leave)
              + ",uploaded_by,original_name,storage_key,mime_type,file_size,created_at,updated_at)"
              + " VALUES (?,?,?,?,?,?,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",
          id,
          access.teacherId(),
          file.name(),
          key,
          file.mime(),
          file.bytes().length);
      jdbc.update("UPDATE storage_objects SET state='LIVE' WHERE object_key=?", key);
    }
    return list(id, leave);
  }

  private Map<String, Object> attachment(Long id, boolean leave) {
    var rows =
        jdbc.queryForList(
            "SELECT * FROM " + table(leave) + " WHERE id=? AND uploaded_by=?",
            id,
            access.teacherId());
    if (rows.isEmpty()) throw missing("Attachment");
    var row = rows.getFirst();
    parent(((Number) row.get(ownerColumn(leave))).longValue(), leave);
    return row;
  }

  public ResponseEntity<byte[]> download(Long id, boolean leave) throws IOException {
    var row = attachment(id, leave);
    return response(
        storage.get((String) row.get("storage_key")),
        (String) row.get("mime_type"),
        (String) row.get("original_name"));
  }

  public void delete(Long id, boolean leave) {
    var row = attachment(id, leave);
    jdbc.update("DELETE FROM " + table(leave) + " WHERE id=?", id);
    jdbc.update(
        "UPDATE storage_objects SET state='DELETE',created_at=UTC_TIMESTAMP(6) WHERE object_key=?",
        row.get("storage_key"));
  }

  public void photo(Long id, MultipartFile file) throws IOException {
    var s = access.lockStudent(id);
    var valid = validator.validate(file);
    require(valid.mime().startsWith("image/"), "Profile photograph must be an image");
    String key = UUID.randomUUID().toString();
    journal.begin(key);
    storage.put(key, valid.bytes(), valid.mime());
    if (s.getPhotoKey() != null)
      jdbc.update(
          "UPDATE storage_objects SET state='DELETE',created_at=UTC_TIMESTAMP(6) WHERE"
              + " object_key=?",
          s.getPhotoKey());
    s.setPhotoKey(key);
    jdbc.update("UPDATE storage_objects SET state='LIVE' WHERE object_key=?", key);
  }

  public ResponseEntity<byte[]> photo(Long id) throws IOException {
    var s = access.student(id);
    if (s.getPhotoKey() == null) throw missing("Photograph");
    return response(storage.get(s.getPhotoKey()), "application/octet-stream", "student-photo");
  }

  private ResponseEntity<byte[]> response(byte[] bytes, String mime, String name) {
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(mime))
        .cacheControl(CacheControl.noStore())
        .header("X-Content-Type-Options", "nosniff")
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename(name, StandardCharsets.UTF_8)
                .build()
                .toString())
        .body(bytes);
  }
}
