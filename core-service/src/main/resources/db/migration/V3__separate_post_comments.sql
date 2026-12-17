ALTER TABLE posts
    ADD COLUMN comments_closed BOOLEAN NOT NULL DEFAULT FALSE AFTER status;

UPDATE posts
SET status = 'PUBLISHED', comments_closed = TRUE, updated_at = updated_at
WHERE status = 'CLOSED';

ALTER TABLE posts
    MODIFY COLUMN status ENUM('PUBLISHED','PENDING_REVIEW','HIDDEN','DELETED','REJECTED')
        NOT NULL DEFAULT 'PUBLISHED';
