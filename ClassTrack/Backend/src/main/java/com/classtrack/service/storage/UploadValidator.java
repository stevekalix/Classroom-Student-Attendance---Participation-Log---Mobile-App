package com.classtrack.service.storage;

import static com.classtrack.service.AcademicAccess.require;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

@Component
public class UploadValidator {
  private final long limit;
  private final Set<String> allowed;
  private static final Map<String, String> TYPES =
      Map.ofEntries(
          Map.entry("pdf", "application/pdf"),
          Map.entry("jpg", "image/jpeg"),
          Map.entry("jpeg", "image/jpeg"),
          Map.entry("png", "image/png"),
          Map.entry("heic", "image/heic"),
          Map.entry("webp", "image/webp"),
          Map.entry("gif", "image/gif"),
          Map.entry("tiff", "image/tiff"),
          Map.entry("doc", "application/msword"),
          Map.entry(
              "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
          Map.entry("ppt", "application/vnd.ms-powerpoint"),
          Map.entry(
              "pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
          Map.entry("xls", "application/vnd.ms-excel"),
          Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
          Map.entry("csv", "text/csv"),
          Map.entry("txt", "text/plain"),
          Map.entry("zip", "application/zip"));

  public UploadValidator(
      @Value("${app.storage.max-size:20MB}") String size,
      @Value(
              "${app.storage.allowlist:pdf,jpg,jpeg,png,heic,webp,gif,tiff,doc,docx,ppt,pptx,xls,xlsx,csv,txt,zip}")
          String allowlist) {
    limit = DataSize.parse(size).toBytes();
    allowed = Set.copyOf(Arrays.asList(allowlist.split(",")));
  }

  public record ValidFile(String name, String mime, byte[] bytes) {}

  public ValidFile validate(MultipartFile file) throws IOException {
    require(
        !file.isEmpty() && file.getSize() <= limit,
        "Attachment must be nonempty and within the configured size limit");
    String name = Objects.requireNonNullElse(file.getOriginalFilename(), "");
    require(
        !name.isBlank()
            && name.length() <= 255
            && !name.contains("/")
            && !name.contains("\\")
            && name.chars().noneMatch(c -> c < 32 || c == 127),
        "Invalid attachment filename");
    int dot = name.lastIndexOf('.');
    String ext = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    require(allowed.contains(ext) && TYPES.containsKey(ext), "Unsupported file extension");
    String mime = TYPES.get(ext),
        claimed =
            Objects.requireNonNullElse(file.getContentType(), "application/octet-stream")
                .split(";")[0];
    require(
        claimed.equals(mime)
            || claimed.equals("application/octet-stream")
            || (ext.equals("csv") && claimed.equals("text/plain"))
            || (ext.equals("heic") && claimed.equals("image/heif")),
        "File MIME type does not match extension");
    byte[] data;
    try (var input = file.getInputStream()) {
      data = input.readNBytes((int) Math.min(limit + 1, Integer.MAX_VALUE));
    }
    require(data.length <= limit, "File exceeds size limit");
    boolean signature =
        switch (ext) {
          case "pdf" -> starts(data, "%PDF-".getBytes(StandardCharsets.US_ASCII));
          case "jpg", "jpeg" -> starts(data, new byte[] {(byte) 255, (byte) 216, (byte) 255});
          case "png" -> starts(data, new byte[] {(byte) 137, 80, 78, 71, 13, 10, 26, 10});
          case "gif" -> ascii(data, 0, 6).matches("GIF8[79]a");
          case "tiff" ->
              starts(data, new byte[] {73, 73, 42, 0}) || starts(data, new byte[] {77, 77, 0, 42});
          case "webp" -> ascii(data, 0, 4).equals("RIFF") && ascii(data, 8, 4).equals("WEBP");
          case "heic" ->
              ascii(data, 4, 4).equals("ftyp")
                  && Set.of("heic", "heix", "hevc", "hevx", "mif1").contains(ascii(data, 8, 4));
          case "doc", "ppt", "xls" ->
              starts(
                  data,
                  new byte[] {
                    (byte) 208, (byte) 207, 17, (byte) 224, (byte) 161, (byte) 177, 26, (byte) 225
                  });
          case "zip", "docx", "pptx", "xlsx" -> validateZip(data, ext);
          case "txt", "csv" -> text(data);
          default -> false;
        };
    require(signature, "File content does not match the allowed format");
    return new ValidFile(name, mime, data);
  }

  private static String ascii(byte[] b, int offset, int count) {
    return b.length >= offset + count
        ? new String(b, offset, count, StandardCharsets.US_ASCII)
        : "";
  }

  private static boolean starts(byte[] b, byte[] p) {
    return b.length >= p.length && Arrays.equals(Arrays.copyOf(b, p.length), p);
  }

  private static boolean text(byte[] b) {
    try {
      String value =
          StandardCharsets.UTF_8
              .newDecoder()
              .onMalformedInput(CodingErrorAction.REPORT)
              .decode(ByteBuffer.wrap(b))
              .toString();
      return value.chars().noneMatch(c -> c == 0 || (c < 32 && c != 9 && c != 10 && c != 13));
    } catch (CharacterCodingException e) {
      return false;
    }
  }

  private static boolean validateZip(byte[] b, String ext) throws IOException {
    if (!starts(b, new byte[] {80, 75})) return false;
    boolean office = ext.equals("zip"), contentTypes = false;
    int entries = 0;
    long expanded = 0;
    try (var zip = new ZipInputStream(new ByteArrayInputStream(b))) {
      ZipEntry entry;
      byte[] buffer = new byte[8192];
      while ((entry = zip.getNextEntry()) != null) {
        if (++entries > 2000) return false;
        String name = entry.getName().toLowerCase(Locale.ROOT);
        if (name.startsWith("/")
            || name.contains("..")
            || name.contains("\\")
            || name.matches(".*\\.(exe|dll|com|bat|cmd|ps1|js|vbs|scr|msi|jar|sh)$")
            || name.endsWith("vbaproject.bin")) return false;
        if (name.equals("[content_types].xml")) contentTypes = true;
        if ((ext.equals("docx") && name.equals("word/document.xml"))
            || (ext.equals("pptx") && name.equals("ppt/presentation.xml"))
            || (ext.equals("xlsx") && name.equals("xl/workbook.xml"))) office = true;
        int n;
        while ((n = zip.read(buffer)) != -1) {
          expanded += n;
          if (expanded > 100L * 1024 * 1024) return false;
        }
      }
    } catch (ZipException e) {
      return false;
    }
    return entries > 0 && office && (ext.equals("zip") || contentTypes);
  }
}
