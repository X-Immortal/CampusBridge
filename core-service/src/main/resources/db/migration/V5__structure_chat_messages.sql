ALTER TABLE messages ADD COLUMN parts JSON NULL AFTER content;

UPDATE messages
SET parts = JSON_MERGE_PRESERVE(
    CASE context_type
        WHEN 'TASK' THEN JSON_ARRAY(JSON_OBJECT('type', 'task', 'taskId', context_id))
        WHEN 'POST' THEN JSON_ARRAY(JSON_OBJECT('type', 'post', 'postId', context_id))
        ELSE JSON_ARRAY()
    END,
    IF(type = 'IMAGE' AND content = '[图片]', JSON_ARRAY(),
       JSON_ARRAY(JSON_OBJECT('type', 'text', 'text', content)))
);

ALTER TABLE messages
    CHANGE COLUMN content preview TEXT NOT NULL COMMENT '会话预览，不含引用标题',
    CHANGE COLUMN parts content JSON NOT NULL COMMENT '按顺序存储文字与引用',
    DROP COLUMN context_type,
    DROP COLUMN context_id;
