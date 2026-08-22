alter table application_documents
  add column storage_reference varchar(512),
  add column sha256 char(64),
  add column detected_media_type varchar(32),
  add column size_bytes bigint,
  add column processing_status varchar(32) not null default 'METADATA_ONLY',
  add column ocr_result_id uuid;

alter table application_documents
  add constraint application_documents_storage_reference_unique unique (storage_reference),
  add constraint application_documents_size_positive check (size_bytes is null or size_bytes > 0),
  add constraint application_documents_processing_status_check check (
    processing_status in ('METADATA_ONLY', 'STORED', 'OCR_PENDING', 'OCR_PROCESSING', 'OCR_COMPLETE', 'OCR_FAILED'));
