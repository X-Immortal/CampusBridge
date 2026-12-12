ALTER TABLE notifications
    ADD COLUMN actor_id BIGINT UNSIGNED NULL COMMENT '触发通知的公开用户',
    ADD COLUMN reply_id BIGINT UNSIGNED NULL COMMENT '收到或被置顶的回复';

UPDATE notifications SET actor_id = related_id
WHERE type = 'USER_FOLLOWED' AND related_type = 'USER';

-- 旧通知仅在帖子、接收人、生成时间和完整正文都唯一匹配时恢复回复位置。
UPDATE notifications n
JOIN (
    SELECT old.id, MIN(r.id) AS reply_id, MIN(r.author_id) AS actor_id
    FROM notifications old
    JOIN posts p ON p.id=old.related_id
    JOIN replies r ON r.post_id=p.id AND r.created_at=old.created_at
    LEFT JOIN replies parent ON parent.id=r.parent_reply_id
    WHERE old.type='POST_REPLY' AND old.related_type='POST'
      AND old.receiver_id=COALESCE(parent.author_id,p.author_id)
      AND CAST(old.content AS BINARY) IN (CONCAT('帖子“',p.title,'”：',r.content), CONCAT('帖文《',p.title,'》：',r.content))
    GROUP BY old.id HAVING COUNT(*)=1
) matched ON matched.id=n.id
SET n.reply_id=matched.reply_id, n.actor_id=matched.actor_id;

UPDATE notifications n
JOIN task_fulfillments f ON n.related_type='FULFILLMENT' AND f.id=n.related_id
SET n.actor_id=IF(n.receiver_id=f.requester_id,f.provider_id,f.requester_id)
WHERE n.type IN ('DIRECT_ACCEPTED','APPLICATION_ACCEPTED','PROOF_SUBMITTED','COMPLETION_CONFIRMED',
                 'COMPLETION_REJECTED','PROVIDER_WITHDRAWN','REVIEW_RECEIVED')
  AND n.receiver_id IN (f.requester_id,f.provider_id);
