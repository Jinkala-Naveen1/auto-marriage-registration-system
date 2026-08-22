package com.automarriage.storage;

import com.automarriage.auth.AuthenticationResolver;
import com.automarriage.evidence.EvidenceType;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/applications/{applicationId}/documents")
public class DocumentController {
  private final DocumentService documents;
  private final AuthenticationResolver authentication;

  public DocumentController(DocumentService documents, AuthenticationResolver authentication) {
    this.documents = documents;
    this.authentication = authentication;
  }

  @PutMapping(path = "/{type}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  DocumentResponse upload(HttpServletRequest request, @PathVariable UUID applicationId,
      @PathVariable EvidenceType type, @RequestPart("file") MultipartFile file,
      @RequestParam long expectedVersion) {
    return documents.upload(authentication.resolve(request), applicationId, type, file, expectedVersion);
  }

  @GetMapping("/{type}")
  ResponseEntity<InputStreamResource> download(HttpServletRequest request,
      @PathVariable UUID applicationId, @PathVariable EvidenceType type) {
    DocumentDownload download = documents.download(authentication.resolve(request), applicationId, type);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(download.mediaType()))
        .contentLength(download.sizeBytes())
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .header(HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.inline().filename(download.filename()).build().toString())
        .header("X-Content-Type-Options", "nosniff")
        .body(new InputStreamResource(download.content()));
  }

  @DeleteMapping("/{type}")
  ResponseEntity<Void> delete(HttpServletRequest request, @PathVariable UUID applicationId,
      @PathVariable EvidenceType type, @RequestParam long expectedVersion) {
    documents.delete(authentication.resolve(request), applicationId, type, expectedVersion);
    return ResponseEntity.noContent().build();
  }
}
