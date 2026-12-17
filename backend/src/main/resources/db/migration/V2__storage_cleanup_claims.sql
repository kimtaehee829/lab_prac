ALTER TABLE storage_task ADD COLUMN cleanup_started_at TIMESTAMP(6) NULL;
ALTER TABLE storage_task ADD COLUMN claim_token VARCHAR(36) NULL;
ALTER TABLE storage_task ADD COLUMN claim_until TIMESTAMP(6) NULL;
