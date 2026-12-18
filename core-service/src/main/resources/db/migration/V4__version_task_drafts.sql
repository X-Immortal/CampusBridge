ALTER TABLE task_drafts
    ADD COLUMN draft_version INT NOT NULL DEFAULT 1 AFTER requester_id,
    ADD CONSTRAINT ck_task_drafts_version CHECK (draft_version > 0);
