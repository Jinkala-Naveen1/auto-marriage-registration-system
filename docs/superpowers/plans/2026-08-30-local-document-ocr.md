# Local Document OCR Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add authenticated local PNG/JPEG/PDF upload, English OCR extraction, reviewable structured candidates, and idempotent confirmed draft updates.

**Architecture:** Spring Boot stores uploads behind an opaque local-storage port, renders PDFs with PDFBox, and invokes Tesseract through a bounded process adapter. Deterministic parsers persist immutable extraction results in PostgreSQL; a separate confirmation command validates reviewed fields and updates the owned draft with optimistic locking.

**Tech Stack:** Java 21, Spring Boot 3.5, Spring MVC multipart, PostgreSQL 17, Flyway, Apache PDFBox, Tesseract CLI, Testcontainers, JUnit 5, AssertJ, MockMvc

**Spec:** `docs/superpowers/specs/2026-08-30-local-document-ocr-design.md`

## Global Constraints

- English OCR only (`eng`).
- Accept decoded PNG, JPEG, and PDF content; never trust the filename extension.
- Store bytes below a configured local root using opaque generated references; never expose local paths.
- Enforce upload byte, PDF page, OCR timeout, and diagnostic-output limits.
- Never mutate a draft during extraction.
- Require explicit reviewed confirmation and quoted `If-Match` before a draft update.
- Keep exact raw OCR text out of application logs and API errors.
- Associate witness documents by stable witness UUID, never list index.
- Fast Maven tests use a fake OCR engine; live Tesseract assertions run in the integration profile/container.
- Preserve the user's unrelated `.idea` and `.claude` workspace changes.

## File Structure

- `backend/src/main/java/com/automarriage/ocr/OcrProperties.java`: validated OCR/storage limits.
- `backend/src/main/java/com/automarriage/ocr/LocalDocumentStore.java`: safe opaque local persistence.
- `backend/src/main/java/com/automarriage/ocr/OcrEngine.java`: engine-neutral OCR port.
- `backend/src/main/java/com/automarriage/ocr/TesseractOcrEngine.java`: bounded process invocation.
- `backend/src/main/java/com/automarriage/ocr/DocumentPageRenderer.java`: image decoding and PDFBox page rendering.
- `backend/src/main/java/com/automarriage/ocr/OcrDocumentKind.java`: closed supported document kinds.
- `backend/src/main/java/com/automarriage/ocr/ExtractedField.java`: value/source/confidence/status model.
- `backend/src/main/java/com/automarriage/ocr/OcrDocumentParser.java`: deterministic parser port.
- `backend/src/main/java/com/automarriage/ocr/IdentityDocumentParser.java`: identity-field extraction.
- `backend/src/main/java/com/automarriage/ocr/WeddingCardParser.java`: wedding-field extraction.
- `backend/src/main/java/com/automarriage/ocr/OcrExtraction.java`: persisted extraction aggregate.
- `backend/src/main/java/com/automarriage/ocr/OcrExtractionRepository.java`: persistence port.
- `backend/src/main/java/com/automarriage/persistence/JdbcOcrExtractionRepository.java`: PostgreSQL adapter.
- `backend/src/main/java/com/automarriage/ocr/OcrExtractionService.java`: ownership, extraction, comparison, confirmation orchestration.
- `backend/src/main/java/com/automarriage/ocr/OcrController.java`: multipart/read/confirmation HTTP contract.
- `backend/src/main/resources/db/migration/V7__add_local_document_ocr.sql`: extraction and confirmation schema.
- `backend/src/test/java/com/automarriage/ocr/*Test.java`: focused unit/HTTP/persistence tests.
- `backend/src/test/java/com/automarriage/OcrWorkflowApiTest.java`: full API workflow.
- `backend/src/test/resources/ocr/`: deterministic copies of the six synthetic fixtures.

---

### Task 1: Safe Local Document Storage

**Files:**
- Create: `backend/src/main/java/com/automarriage/ocr/OcrProperties.java`
- Create: `backend/src/main/java/com/automarriage/ocr/StoredDocument.java`
- Create: `backend/src/main/java/com/automarriage/ocr/LocalDocumentStore.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrException.java`
- Modify: `backend/src/main/resources/application.yml`
- Test: `backend/src/test/java/com/automarriage/ocr/LocalDocumentStoreTest.java`

**Interfaces:**
- Produces: `StoredDocument store(UUID applicationId, String originalFilename, InputStream input, long declaredSize)` and `Path resolveForProcessing(String reference)`.
- Produces: `OcrProperties(Path storageRoot, long maximumUploadBytes, int maximumPdfPages, Duration processTimeout, String executable)`.

- [ ] **Step 1: Write failing storage tests**

```java
@Test void storesBelowConfiguredRootWithOpaqueReference() throws Exception {
  StoredDocument stored = store.store(APP_ID, "../bride.png",
      new ByteArrayInputStream(PNG_BYTES), PNG_BYTES.length);
  assertThat(stored.originalFilename()).isEqualTo("bride.png");
  assertThat(stored.reference()).matches("[A-Za-z0-9_-]{20,128}");
  assertThat(store.resolveForProcessing(stored.reference()).normalize())
      .startsWith(tempDir.resolve(APP_ID.toString()).normalize());
}

@Test void rejectsOversizedInputBeforeWriting() {
  assertThatThrownBy(() -> store.store(APP_ID, "large.png",
      new ByteArrayInputStream(PNG_BYTES), 10_000_001))
      .isInstanceOfSatisfying(OcrException.class,
          error -> assertThat(error.code()).isEqualTo("OCR_UPLOAD_TOO_LARGE"));
}
```

- [ ] **Step 2: Run the storage test and verify RED**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=LocalDocumentStoreTest test`
Expected: compilation fails because the OCR storage types do not exist.

- [ ] **Step 3: Implement properties, sanitization, bounded copy, and contained resolution**

```java
public StoredDocument store(UUID applicationId, String suppliedName, InputStream input, long size) {
  if (size <= 0 || size > properties.maximumUploadBytes())
    throw new OcrException("OCR_UPLOAD_TOO_LARGE", "Document exceeds the upload limit");
  String displayName = Path.of(suppliedName == null ? "document" : suppliedName)
      .getFileName().toString().replaceAll("[^A-Za-z0-9._() -]", "_");
  String reference = Base64.getUrlEncoder().withoutPadding()
      .encodeToString(SecureRandom.getSeed(24));
  Path directory = properties.storageRoot().resolve(applicationId.toString()).normalize();
  Path destination = directory.resolve(reference).normalize();
  if (!destination.startsWith(directory))
    throw new OcrException("OCR_STORAGE_UNSAFE", "Document storage target is invalid");
  Files.createDirectories(directory);
  try (var limited = new BoundedInputStream(input, properties.maximumUploadBytes() + 1)) {
    Files.copy(limited, destination, StandardCopyOption.CREATE_NEW);
  } catch (IOException failure) {
    throw new OcrException("OCR_STORAGE_FAILED", "Document could not be stored", failure);
  }
  return new StoredDocument(reference, displayName, destination, size);
}
```

- [ ] **Step 4: Run focused tests**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=LocalDocumentStoreTest test`
Expected: all storage tests pass.

- [ ] **Step 5: Commit storage boundary**

```powershell
git add backend/src/main/java/com/automarriage/ocr backend/src/main/resources/application.yml backend/src/test/java/com/automarriage/ocr/LocalDocumentStoreTest.java
git commit -m "feat: add safe local OCR document storage"
```

### Task 2: Image/PDF Rendering and Tesseract Port

**Files:**
- Modify: `backend/pom.xml`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrEngine.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrPageResult.java`
- Create: `backend/src/main/java/com/automarriage/ocr/DocumentPageRenderer.java`
- Create: `backend/src/main/java/com/automarriage/ocr/TesseractOcrEngine.java`
- Test: `backend/src/test/java/com/automarriage/ocr/DocumentPageRendererTest.java`
- Test: `backend/src/test/java/com/automarriage/ocr/TesseractOcrEngineTest.java`

**Interfaces:**
- Consumes: `OcrProperties` and safe processing paths from Task 1.
- Produces: `List<Path> render(Path source, Path workDirectory)` and `OcrPageResult recognize(Path image)`.

- [ ] **Step 1: Add PDFBox and write failing renderer tests**

```java
@Test void rendersEveryAcceptedPdfPageAsPng() throws Exception {
  List<Path> pages = renderer.render(resource("/ocr/two-pages.pdf"), tempDir);
  assertThat(pages).hasSize(2).allMatch(path -> path.getFileName().toString().endsWith(".png"));
}

@Test void rejectsEncryptedPdf() {
  assertThatThrownBy(() -> renderer.render(resource("/ocr/encrypted.pdf"), tempDir))
      .isInstanceOfSatisfying(OcrException.class,
          error -> assertThat(error.code()).isEqualTo("OCR_PDF_ENCRYPTED"));
}
```

Add `org.apache.pdfbox:pdfbox:3.0.5` to `backend/pom.xml`.

- [ ] **Step 2: Run renderer tests and verify RED**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=DocumentPageRendererTest test`
Expected: compilation fails because `DocumentPageRenderer` does not exist.

- [ ] **Step 3: Implement decoded-content detection and bounded PDF rendering**

```java
try (PDDocument pdf = Loader.loadPDF(source.toFile())) {
  if (pdf.isEncrypted()) throw new OcrException("OCR_PDF_ENCRYPTED", "Encrypted PDFs are not supported");
  if (pdf.getNumberOfPages() > properties.maximumPdfPages())
    throw new OcrException("OCR_PDF_PAGE_LIMIT", "PDF contains too many pages");
  PDFRenderer renderer = new PDFRenderer(pdf);
  for (int index = 0; index < pdf.getNumberOfPages(); index++) {
    BufferedImage page = renderer.renderImageWithDPI(index, 300, ImageType.RGB);
    Path output = workDirectory.resolve("page-" + (index + 1) + ".png");
    ImageIO.write(page, "png", output.toFile());
    pages.add(output);
  }
}
```

- [ ] **Step 4: Write failing process-adapter tests with a fake executable script**

```java
@Test void returnsBoundedTextFromSuccessfulProcess() {
  OcrPageResult result = engine.recognize(image);
  assertThat(result.text()).isEqualTo("Name: ABC\nDate of Birth: 10 January 1998");
}

@Test void timesOutWithoutLeakingDiagnostics() {
  assertThatThrownBy(() -> timeoutEngine.recognize(image))
      .isInstanceOfSatisfying(OcrException.class,
          error -> assertThat(error.code()).isEqualTo("OCR_TIMEOUT"));
}
```

- [ ] **Step 5: Implement shell-free bounded Tesseract execution**

```java
Process process = new ProcessBuilder(properties.executable(), image.toString(), "stdout", "-l", "eng", "tsv")
    .redirectErrorStream(true).start();
boolean finished = process.waitFor(properties.processTimeout().toMillis(), TimeUnit.MILLISECONDS);
if (!finished) {
  process.destroyForcibly();
  throw new OcrException("OCR_TIMEOUT", "OCR processing timed out");
}
if (process.exitValue() != 0)
  throw new OcrException("OCR_ENGINE_FAILED", "OCR processing failed");
return TsvResultParser.parse(readAtMost(process.getInputStream(), 1_000_000));
```

- [ ] **Step 6: Run rendering and engine tests**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=DocumentPageRendererTest,TesseractOcrEngineTest test`
Expected: all tests pass without requiring host Tesseract.

- [ ] **Step 7: Commit OCR engine boundary**

```powershell
git add backend/pom.xml backend/src/main/java/com/automarriage/ocr backend/src/test/java/com/automarriage/ocr backend/src/test/resources/ocr
git commit -m "feat: render documents and invoke local OCR engine"
```

### Task 3: Deterministic Field Parsers and Conflict Checks

**Files:**
- Create: `backend/src/main/java/com/automarriage/ocr/OcrDocumentKind.java`
- Create: `backend/src/main/java/com/automarriage/ocr/ExtractedFieldStatus.java`
- Create: `backend/src/main/java/com/automarriage/ocr/ExtractedField.java`
- Create: `backend/src/main/java/com/automarriage/ocr/ParsedDocument.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrDocumentParser.java`
- Create: `backend/src/main/java/com/automarriage/ocr/IdentityDocumentParser.java`
- Create: `backend/src/main/java/com/automarriage/ocr/WeddingCardParser.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrConflictChecker.java`
- Test: `backend/src/test/java/com/automarriage/ocr/IdentityDocumentParserTest.java`
- Test: `backend/src/test/java/com/automarriage/ocr/WeddingCardParserTest.java`
- Test: `backend/src/test/java/com/automarriage/ocr/OcrConflictCheckerTest.java`

**Interfaces:**
- Consumes: combined `OcrPageResult` text and confidence from Task 2.
- Produces: `ParsedDocument parse(String rawText, double engineConfidence)` and `ParsedDocument compare(ParsedDocument candidate, ApplicationDraft draft)`.

- [ ] **Step 1: Write exact identity and wedding parsing tests**

```java
@Test void extractsIdentityFixtureFields() {
  ParsedDocument parsed = parser.parse(FixtureText.BRIDE, 96.0);
  assertThat(parsed.value("name")).isEqualTo("ABC");
  assertThat(parsed.value("dateOfBirth")).isEqualTo("1998-01-10");
  assertThat(parsed.value("gender")).isEqualTo("FEMALE");
  assertThat(parsed.value("documentIdentifier")).isEqualTo("BRIDE-ABC-001");
}

@Test void extractsWeddingFixtureFields() {
  ParsedDocument parsed = parser.parse(FixtureText.WEDDING_CARD, 95.0);
  assertThat(parsed.value("brideName")).isEqualTo("ABC");
  assertThat(parsed.value("groomName")).isEqualTo("XYZ");
  assertThat(parsed.value("weddingDate")).isEqualTo("2026-12-15");
}
```

- [ ] **Step 2: Run parser tests and verify RED**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=IdentityDocumentParserTest,WeddingCardParserTest,OcrConflictCheckerTest test`
Expected: compilation fails because parser models do not exist.

- [ ] **Step 3: Implement label-based parsing without invented defaults**

```java
private ExtractedField field(Map<String, String> labels, String label, Function<String, String> normalize,
    double confidence) {
  String source = labels.get(label);
  if (source == null || source.isBlank()) return ExtractedField.missing();
  try {
    return ExtractedField.recognized(normalize.apply(source), source, confidence);
  } catch (RuntimeException invalid) {
    return ExtractedField.uncertain(source, confidence, "VALUE_FORMAT_UNRECOGNIZED");
  }
}
```

- [ ] **Step 4: Implement strict normalized-name conflict checks**

```java
static boolean sameName(String left, String right) {
  return normalizeWhitespace(left).equalsIgnoreCase(normalizeWhitespace(right));
}
```

Mark differing related names `CONFLICTING`; do not use fuzzy similarity.

- [ ] **Step 5: Run parser tests**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=IdentityDocumentParserTest,WeddingCardParserTest,OcrConflictCheckerTest test`
Expected: all tests pass.

- [ ] **Step 6: Commit parsers**

```powershell
git add backend/src/main/java/com/automarriage/ocr backend/src/test/java/com/automarriage/ocr
git commit -m "feat: parse OCR identity and wedding fields"
```

### Task 4: PostgreSQL Extraction Persistence

**Files:**
- Create: `backend/src/main/resources/db/migration/V7__add_local_document_ocr.sql`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrExtraction.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrExtractionRepository.java`
- Create: `backend/src/main/java/com/automarriage/persistence/JdbcOcrExtractionRepository.java`
- Test: `backend/src/test/java/com/automarriage/ocr/JdbcOcrExtractionRepositoryTest.java`

**Interfaces:**
- Consumes: parsed candidate JSON and opaque document references.
- Produces: `save`, `findOwned`, `markConfirmed`, and idempotent confirmed-result lookup methods.

- [ ] **Step 1: Write failing repository contract tests**

```java
@Test void persistsAndReloadsExtractionWithoutFilesystemPath() {
  repository.save(extraction);
  OcrExtraction loaded = repository.findOwned(APP_ID, OWNER_ID, extraction.id()).orElseThrow();
  assertThat(loaded.documentReference()).isEqualTo("opaque-reference");
  assertThat(loaded.rawText()).contains("Name: ABC");
  assertThat(loaded.candidates()).containsKey("name");
}

@Test void confirmationCanBeRecordedOnlyOnce() {
  assertThat(repository.markConfirmed(EXTRACTION_ID, APP_ID, 3, 4, CONFIRMED_JSON, NOW)).isTrue();
  assertThat(repository.markConfirmed(EXTRACTION_ID, APP_ID, 3, 4, CONFIRMED_JSON, NOW)).isFalse();
}
```

- [ ] **Step 2: Run repository test and verify RED**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=JdbcOcrExtractionRepositoryTest test`
Expected: Flyway/repository tests fail because V7 and the repository do not exist.

- [ ] **Step 3: Add constrained extraction and confirmation tables**

```sql
create table ocr_extractions (
  id uuid primary key,
  application_id uuid not null references marriage_applications(id) on delete cascade,
  owner_id uuid not null references users(id),
  document_kind varchar(32) not null,
  witness_id uuid,
  original_filename varchar(120) not null,
  document_reference varchar(128) not null unique,
  raw_text text not null,
  candidates_json jsonb not null,
  status varchar(16) not null check (status in ('COMPLETED','FAILED','CONFIRMED')),
  engine_version varchar(80) not null,
  parser_version varchar(40) not null,
  created_at timestamptz not null,
  confirmed_at timestamptz,
  confirmed_values_json jsonb,
  source_application_version bigint,
  resulting_application_version bigint
);
```

- [ ] **Step 4: Implement JSONB repository mapping with compare-and-set confirmation**

Use `update ... where id = ? and application_id = ? and status = 'COMPLETED'` and require exactly one changed row for first confirmation.

- [ ] **Step 5: Run persistence tests**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=JdbcOcrExtractionRepositoryTest test`
Expected: all tests pass against PostgreSQL.

- [ ] **Step 6: Commit persistence**

```powershell
git add backend/src/main/resources/db/migration/V7__add_local_document_ocr.sql backend/src/main/java/com/automarriage/ocr backend/src/main/java/com/automarriage/persistence backend/src/test/java/com/automarriage/ocr/JdbcOcrExtractionRepositoryTest.java
git commit -m "feat: persist OCR extraction results"
```

### Task 5: Authenticated Extraction API

**Files:**
- Create: `backend/src/main/java/com/automarriage/ocr/OcrExtractionResponse.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrExtractionService.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrController.java`
- Modify: `backend/src/main/java/com/automarriage/api/ApiExceptionHandler.java`
- Test: `backend/src/test/java/com/automarriage/ocr/OcrExtractionServiceTest.java`
- Test: `backend/src/test/java/com/automarriage/ocr/OcrApiTest.java`

**Interfaces:**
- Consumes: Tasks 1–4 and existing `AuthenticationResolver`/application ownership rules.
- Produces: multipart `POST` and owned `GET` extraction endpoints.

- [ ] **Step 1: Write failing service and MockMvc tests**

```java
mockMvc.perform(multipart("/api/applications/{id}/ocr-extractions", applicationId)
    .file(new MockMultipartFile("file", "bride.png", "image/png", PNG_BYTES))
    .param("documentKind", "BRIDE_IDENTITY")
    .header("Authorization", bearer(CITIZEN)))
    .andExpect(status().isCreated())
    .andExpect(jsonPath("$.fields.name.value").value("ABC"))
    .andExpect(jsonPath("$.documentReference").exists())
    .andExpect(jsonPath("$.localPath").doesNotExist());
```

- [ ] **Step 2: Run API tests and verify RED**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=OcrExtractionServiceTest,OcrApiTest test`
Expected: compilation fails because service/controller types do not exist.

- [ ] **Step 3: Implement owned synchronous extraction orchestration**

```java
public OcrExtractionResponse extract(AuthenticatedPrincipal principal, UUID applicationId,
    OcrDocumentKind kind, UUID witnessId, MultipartFile file) {
  ApplicationRecord application = applications.requireOwnedDraft(applicationId, principal.userId());
  validateAssociation(kind, witnessId, application.payload().draft());
  StoredDocument stored = documents.store(applicationId, file.getOriginalFilename(),
      file.getInputStream(), file.getSize());
  ParsedDocument parsed = pipeline.extract(kind, stored);
  OcrExtraction saved = repository.save(OcrExtraction.completed(application, stored, kind, witnessId, parsed));
  return OcrExtractionResponse.from(saved);
}
```

- [ ] **Step 4: Add stable OCR error mapping**

Map media/validation errors to `400` or `413`, missing owned resources to `404`, conflicts to `409`, and engine unavailable/timeout to `503`; return only stable code and safe message.

- [ ] **Step 5: Run API tests**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=OcrExtractionServiceTest,OcrApiTest test`
Expected: all tests pass, including CSRF and ownership isolation.

- [ ] **Step 6: Commit extraction API**

```powershell
git add backend/src/main/java/com/automarriage/ocr backend/src/main/java/com/automarriage/api/ApiExceptionHandler.java backend/src/test/java/com/automarriage/ocr
git commit -m "feat: expose owned OCR extraction API"
```

### Task 6: Reviewed Confirmation and Draft Mapping

**Files:**
- Create: `backend/src/main/java/com/automarriage/ocr/ConfirmOcrExtractionRequest.java`
- Create: `backend/src/main/java/com/automarriage/ocr/OcrDraftMapper.java`
- Modify: `backend/src/main/java/com/automarriage/ocr/OcrExtractionService.java`
- Modify: `backend/src/main/java/com/automarriage/ocr/OcrController.java`
- Test: `backend/src/test/java/com/automarriage/ocr/OcrDraftMapperTest.java`
- Test: `backend/src/test/java/com/automarriage/ocr/OcrConfirmationApiTest.java`

**Interfaces:**
- Consumes: immutable extraction and existing optimistic `Store.update` behavior.
- Produces: `POST .../{extractionId}/confirm` returning `ApplicationResponse`.

- [ ] **Step 1: Write mapping and confirmation tests**

```java
@Test void mapsReviewedBrideFieldsWithoutOverwritingUnownedFields() {
  ApplicationDraft updated = mapper.apply(original, BRIDE_IDENTITY, null,
      Map.of("name", "ABC", "dateOfBirth", "1998-01-10", "gender", "FEMALE",
          "address", "12 Demo Street, Hyderabad, Telangana 500001"));
  assertThat(updated.bride().legalName()).isEqualTo("ABC");
  assertThat(updated.groom()).isEqualTo(original.groom());
  assertThat(updated.marriage()).isEqualTo(original.marriage());
}

@Test void duplicateConfirmationReturnsOriginalApplicationVersion() throws Exception {
  confirm(EXTRACTION_ID, 3, REVIEWED_FIELDS).andExpect(jsonPath("$.version").value(4));
  confirm(EXTRACTION_ID, 3, REVIEWED_FIELDS).andExpect(jsonPath("$.version").value(4));
}
```

- [ ] **Step 2: Run confirmation tests and verify RED**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=OcrDraftMapperTest,OcrConfirmationApiTest test`
Expected: compilation fails because confirmation types do not exist.

- [ ] **Step 3: Implement closed field validation and stable-witness mapping**

```java
Set<String> allowed = switch (kind) {
  case BRIDE_IDENTITY, GROOM_IDENTITY, WITNESS_IDENTITY ->
      Set.of("name", "dateOfBirth", "gender", "address", "documentIdentifier");
  case WEDDING_CARD -> Set.of("brideName", "groomName", "weddingDate", "weddingTime", "venue", "place");
};
if (!allowed.containsAll(reviewed.keySet()))
  throw new OcrException("OCR_CONFIRMATION_FIELDS_INVALID", "Reviewed fields contain unsupported values");
```

Split normalized addresses deterministically into the existing `AddressDraft` fields; retain extracted gender/document identifier only in extraction confirmation JSON because the current draft schema has no approved destination for them.

- [ ] **Step 4: Implement transactional idempotent confirmation**

Lock the extraction row, return the recorded resulting application on `CONFIRMED`, otherwise call the existing optimistic update once and atomically record source/result versions plus reviewed JSON.

- [ ] **Step 5: Run confirmation tests**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=OcrDraftMapperTest,OcrConfirmationApiTest test`
Expected: all tests pass, including stale version, unrelated witness, unknown field, and duplicate confirmation cases.

- [ ] **Step 6: Commit confirmation flow**

```powershell
git add backend/src/main/java/com/automarriage/ocr backend/src/test/java/com/automarriage/ocr
git commit -m "feat: confirm reviewed OCR data into drafts"
```

### Task 7: Real Fixtures, PDF Coverage, and Docker Runtime

**Files:**
- Copy: `docs/test/fixtures/ocr/*.png` to `backend/src/test/resources/ocr/fixtures/`
- Create: `backend/src/test/java/com/automarriage/OcrWorkflowApiTest.java`
- Modify: `backend/Dockerfile`
- Modify: `docker-compose.yml`
- Modify: `backend/src/test/resources/application.yml`

**Interfaces:**
- Consumes: complete backend OCR contract from Tasks 1–6.
- Produces: executable PNG/JPEG/PDF accuracy and runtime evidence.

- [ ] **Step 1: Add exact expected fixture assertions with a deterministic test engine**

```java
@Test void extractsAndConfirmsAllSyntheticDocuments() throws Exception {
  assertExtraction("wedding-card-abc-xyz.png", WEDDING_CARD,
      Map.of("brideName", "ABC", "groomName", "XYZ", "weddingDate", "2026-12-15"));
  assertExtraction("identity-bride-abc-demo.png", BRIDE_IDENTITY,
      Map.of("name", "ABC", "dateOfBirth", "1998-01-10"));
  assertExtraction("identity-groom-xyz-demo.png", GROOM_IDENTITY,
      Map.of("name", "XYZ", "dateOfBirth", "1996-02-20"));
}
```

Loop over the three witness fixtures with their stable witness UUIDs and assert names and dates exactly.

- [ ] **Step 2: Generate PDFs in test memory and assert equivalent parsing**

```java
byte[] pdf = TestPdfFactory.singlePageFromPng(fixture("identity-bride-abc-demo.png"));
assertMultipartExtraction("bride.pdf", "application/pdf", pdf, BRIDE_IDENTITY,
    Map.of("name", "ABC", "dateOfBirth", "1998-01-10"));
```

- [ ] **Step 3: Run workflow tests**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=OcrWorkflowApiTest test`
Expected: all PNG and generated-PDF workflow assertions pass.

- [ ] **Step 4: Install Tesseract and add persistent local document volume**

```dockerfile
RUN apt-get update \
    && apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-eng \
    && rm -rf /var/lib/apt/lists/*
```

Mount a named `ocr-documents` volume at `/var/lib/automarriage/documents` and set the OCR storage/executable configuration in the backend service.

- [ ] **Step 5: Validate Compose and live OCR availability**

Run: `docker compose config --quiet`
Expected: exit code `0`.

Run: `docker compose build backend`
Expected: backend image builds and `tesseract --version` succeeds inside it.

- [ ] **Step 6: Commit fixtures and runtime**

```powershell
git add docs/test/fixtures/ocr backend/src/test/resources/ocr backend/src/test/java/com/automarriage/OcrWorkflowApiTest.java backend/Dockerfile docker-compose.yml
git commit -m "test: verify OCR against synthetic documents"
```

### Task 8: OpenAPI, Documentation, and Full Verification

**Files:**
- Modify: `backend/src/test/java/com/automarriage/ApplicationOpenApiTest.java`
- Modify: `README.md`
- Modify: `docs/implementation/gaps.md`
- Modify: `docs/test/qa/coverage.md`
- Generated: `frontend/src/api/generated/schema.d.ts`

**Interfaces:**
- Consumes: completed OCR endpoints.
- Produces: synchronized API contract, operator instructions, and verification evidence.

- [ ] **Step 1: Add OpenAPI contract assertions**

```java
mockMvc.perform(get("/v3/api-docs"))
    .andExpect(status().isOk())
    .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/ocr-extractions'].post").exists())
    .andExpect(jsonPath("$.components.schemas.OcrExtractionResponse").exists())
    .andExpect(jsonPath("$.components.schemas.ConfirmOcrExtractionRequest").exists());
```

- [ ] **Step 2: Run OpenAPI test and export generated frontend types**

Run: `backend\mvnw.cmd -f backend\pom.xml -Dtest=ApplicationOpenApiTest test`
Expected: contract assertions pass.

Run: `powershell -File scripts/export-openapi.ps1; npm --prefix frontend run api:generate`
Expected: generated schema contains OCR multipart, response, and confirmation types.

- [ ] **Step 3: Document the local demo workflow**

Add exact Compose commands, supported formats/limits, English-only scope, review requirement, local volume behavior, and the statement that OCR is not identity verification. Mark GAP-006 resolved for the approved demo scope while retaining production OCR/identity assurance as explicitly out of scope.

- [ ] **Step 4: Run complete backend and repository verification**

Run: `backend\mvnw.cmd -f backend\pom.xml test`
Expected: zero failures, errors, or skipped required tests.

Run: `docker compose config --quiet`
Expected: exit code `0`.

Run: `git diff --check`
Expected: exit code `0`.

Run: `rg -n -i "HACK|XXX|MISSING" backend/src/main/java/com/automarriage/ocr`
Expected: no unresolved implementation markers.

- [ ] **Step 5: Commit synchronized contract and documentation**

```powershell
git add backend/src/test/java/com/automarriage/ApplicationOpenApiTest.java frontend/src/api/generated/schema.d.ts README.md docs/implementation/gaps.md docs/test/qa/coverage.md
git commit -m "docs: deliver local OCR workflow"
```
