UPDATE messages
SET content = JSON_ARRAY_APPEND(content, '$', JSON_OBJECT('type', 'image', 'fileId', file_id)),
    preview = IF(preview = '[图片]', preview, CONCAT(preview, '[图片]'))
WHERE file_id IS NOT NULL;

ALTER TABLE messages
    DROP FOREIGN KEY fk_messages_file,
    DROP COLUMN file_id,
    DROP COLUMN type,
    MODIFY COLUMN content JSON NOT NULL COMMENT '有序的文字、引用与图片';
