#!/usr/bin/env bash
# 使用一次性 MySQL 和 Redis 运行完整验收或指定的后端测试。
set -euo pipefail

if (( $# > 1 )) || [[ $# == 1 && $1 != -Dtest=?* ]]; then
    echo "Usage: bash core-service/test-mysql.sh [-Dtest=TestClass,...]" >&2
    exit 2
fi

project_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
test_container_id=
redis_container_id=
cleanup() {
    if [[ -n "$redis_container_id" ]]; then
        docker rm -f "$redis_container_id" >/dev/null
    fi
    if [[ -n "$test_container_id" ]]; then
        docker rm -f "$test_container_id" >/dev/null
    fi
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

test_password="$(openssl rand -hex 24)"
test_container_id="$(docker run --rm -d --label campusbridge.test=mysql \
    --tmpfs /var/lib/mysql:rw,size=1g -p 127.0.0.1::3306 \
    -e TZ=Asia/Shanghai -e MYSQL_ROOT_PASSWORD="$test_password" -e MYSQL_ROOT_HOST=% \
    -e MYSQL_DATABASE=campusbridge_demo_test -e MYSQL_USER=campusbridge -e MYSQL_PASSWORD="$test_password" \
    -v "$project_root/deploy/mysql/my.cnf:/etc/mysql/conf.d/campusbridge.cnf:ro" \
    mysql:9.7.4)"

redis_container_id="$(docker run --rm -d --label campusbridge.test=redis --tmpfs /data \
    -p 127.0.0.1::6379 redis:8.2-alpine)"
redis_binding="$(docker port "$redis_container_id" 6379/tcp)"
export SPRING_DATA_REDIS_HOST=127.0.0.1
export SPRING_DATA_REDIS_PORT="${redis_binding##*:}"
export CAMPUSBRIDGE_TEST_REDIS_PORT="$SPRING_DATA_REDIS_PORT"

mysql_test() {
    docker exec -i "$test_container_id" sh -c \
        'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --protocol=TCP --host=127.0.0.1 --user=root --default-character-set=utf8mb4 "$@"' sh "$@"
}

for attempt in $(seq 1 90); do
    if mysql_test --execute='SELECT 1' >/dev/null 2>&1 &&
        [[ $(docker exec "$redis_container_id" redis-cli ping) == PONG ]]; then
        break
    fi
    if [[ "$attempt" == 90 ]]; then
        printf 'Temporary MySQL or Redis did not become ready within 90 attempts\n' >&2
        docker logs "$test_container_id" >&2
        exit 1
    fi
    sleep 1
done

mysql_test --execute='CREATE DATABASE campusbridge_task_test; CREATE DATABASE campusbridge_content_test;'


test_binding="$(docker port "$test_container_id" 3306/tcp)"
test_url="jdbc:mysql://127.0.0.1:${test_binding##*:}"
test_options='connectionTimeZone=Asia/Shanghai&sslMode=DISABLED&allowPublicKeyRetrieval=true'
export CAMPUSBRIDGE_TEST_MYSQL_URL="$test_url/campusbridge_task_test?$test_options"
export CAMPUSBRIDGE_TEST_MYSQL_USER=root
export CAMPUSBRIDGE_TEST_MYSQL_PASSWORD="$test_password"
export CAMPUSBRIDGE_MYSQL_TEST_URL="$test_url/campusbridge_content_test?$test_options"
export CAMPUSBRIDGE_MYSQL_TEST_USER=root
export CAMPUSBRIDGE_MYSQL_TEST_PASSWORD="$test_password"
export CAMPUSBRIDGE_DEMO_TEST_MYSQL_URL="$test_url/campusbridge_demo_test?$test_options"
export CAMPUSBRIDGE_DEMO_TEST_MYSQL_USER=campusbridge
export CAMPUSBRIDGE_DEMO_TEST_MYSQL_PASSWORD="$test_password"
export TZ=Asia/Shanghai

cd "$project_root/core-service"
FLYWAY_URL="$CAMPUSBRIDGE_TEST_MYSQL_URL" FLYWAY_USER="$CAMPUSBRIDGE_TEST_MYSQL_USER" \
    FLYWAY_PASSWORD="$CAMPUSBRIDGE_TEST_MYSQL_PASSWORD" FLYWAY_CREATE_SCHEMAS=false \
    mvn -B -ntp flyway:migrate
if (( $# == 1 )); then
    mvn -B -ntp "$1" test
    exit 0
fi
jacoco=org.jacoco:jacoco-maven-plugin:0.8.12
mvn -B -ntp -DexportOpenApi=true clean "$jacoco:prepare-agent" verify "$jacoco:report"

# 启动测试已通过专用账号将生产迁移应用到独立演示库。使用同一账号连续导入和对账。
mysql_demo() {
    docker exec -i "$test_container_id" sh -c \
        'MYSQL_PWD="$MYSQL_PASSWORD" mysql --protocol=TCP --host=127.0.0.1 --user="$MYSQL_USER" --default-character-set=utf8mb4 --database="$MYSQL_DATABASE" "$@"' sh "$@"
}

for pass in 1 2; do
    mysql_demo < "$project_root/deploy/mysql/reseed_demo_data.sql"
    valid="$(mysql_demo --batch --skip-column-names <<'SQL'
SELECT (SELECT COUNT(*) FROM information_schema.tables
        WHERE table_schema=DATABASE() AND table_name <> 'flyway_schema_history' AND table_type='BASE TABLE') = 32
  AND EXISTS (SELECT 1 FROM flyway_schema_history WHERE version='1' AND success=1)
  AND (SELECT COUNT(*) FROM users) > 0
  AND (SELECT COUNT(DISTINCT status) FROM tasks)=8
  AND (SELECT COUNT(DISTINCT campus, category) FROM tasks WHERE status='OPEN' AND deadline>NOW())=12
  AND (SELECT COUNT(DISTINCT status) FROM task_applications)=5
  AND NOT EXISTS (
    SELECT 1 FROM (
      SELECT requester_id actor, created_at acted_at FROM tasks
      UNION ALL SELECT provider_id,accepted_at FROM tasks WHERE provider_id IS NOT NULL
      UNION ALL SELECT requester_id,created_at FROM task_drafts
      UNION ALL SELECT applicant_id,created_at FROM task_applications
    ) a LEFT JOIN campus_verifications v ON v.verified_user_id=a.actor
    WHERE v.reviewed_at IS NULL OR v.reviewed_at>a.acted_at)
  AND NOT EXISTS (
    SELECT 1 FROM tasks t WHERE t.terms_version<>1+(
      SELECT COUNT(*) FROM task_histories h WHERE h.task_id=t.id
        AND (h.event_type='EDITED' OR h.original_deadline<>h.new_deadline)))
  AND NOT EXISTS (
    SELECT 1 FROM tasks t LEFT JOIN content_review_tickets c ON c.target_type='TASK' AND c.target_id=t.id
    WHERE t.status IN ('PENDING_REVIEW','REJECTED') AND (
      c.id IS NULL OR c.author_id<>t.requester_id OR c.status<>IF(t.status='REJECTED','REJECTED','PENDING')
      OR NOT (c.decision_note <=> t.rejection_reason) OR NOT (c.file_ids <=> JSON_ARRAY())
      OR NOT (c.text_snapshot->>'$.title' <=> t.title)
      OR NOT (c.text_snapshot->>'$.description' <=> t.description)
      OR NOT (c.text_snapshot->>'$.campus' <=> t.campus)
      OR NOT (c.text_snapshot->>'$.location' <=> t.location)
      OR NOT (c.text_snapshot->>'$.deliveryLocation' <=> t.delivery_location)
      OR NOT (c.text_snapshot->>'$.rewardDescription' <=> t.reward_description)
      OR NOT (c.text_snapshot->>'$.completionStandard' <=> t.completion_standard)
      OR NOT (c.text_snapshot->>'$.routeHint' <=> t.route_hint)
      OR NOT (JSON_TYPE(c.text_snapshot->'$.termsVersion') <=> 'STRING')
      OR NOT (c.text_snapshot->>'$.termsVersion' <=> CAST(t.terms_version AS CHAR))))
  AND NOT EXISTS (
    SELECT 1 FROM posts p LEFT JOIN content_review_tickets c ON c.target_type='POST' AND c.target_id=p.id
    WHERE (p.status IN ('PENDING_REVIEW','REJECTED') AND c.id IS NULL)
       OR (c.id IS NOT NULL AND (
          c.author_id<>p.author_id OR NOT (c.text_snapshot->>'$.title' <=> p.title)
          OR NOT (c.text_snapshot->>'$.content' <=> p.content)
          OR NOT (JSON_LENGTH(c.text_snapshot,'$.tags') <=> (SELECT COUNT(*) FROM post_tags WHERE post_id=p.id))
          OR EXISTS (SELECT 1 FROM post_tags pt WHERE pt.post_id=p.id
                     AND NOT (pt.tag <=> JSON_UNQUOTE(JSON_EXTRACT(c.text_snapshot,CONCAT('$.tags[',pt.slot,']')))))
          OR NOT (JSON_LENGTH(c.file_ids) <=> (SELECT COUNT(*) FROM post_files WHERE post_id=p.id)))))
  AND (SELECT COUNT(DISTINCT target_type) FROM reports)=5
  AND NOT EXISTS (SELECT 1 FROM reports WHERE handled_at<created_at)
  AND NOT EXISTS (SELECT 1 FROM campus_verifications WHERE reviewed_at<created_at)
  AND NOT EXISTS (SELECT 1 FROM notifications WHERE read_at<created_at OR read_at>NOW())
  AND NOT EXISTS (
    SELECT 1 FROM task_applications a JOIN tasks t ON t.id=a.task_id
    WHERE 1<>(SELECT COUNT(*) FROM notifications n WHERE n.type='APPLICATION_CREATED'
      AND n.application_id=a.id AND n.related_id=t.id AND n.receiver_id=t.requester_id
      AND n.actor_id=a.applicant_id AND n.created_at=a.created_at))
  AND NOT EXISTS (
    SELECT 1 FROM completion_proofs p JOIN tasks t ON t.id=p.task_id
    WHERE 1<>(SELECT COUNT(*) FROM notifications n WHERE n.type='PROOF_SUBMITTED'
      AND n.proof_id=p.id AND n.related_id=t.id AND n.receiver_id=t.requester_id
      AND n.actor_id=p.submitter_id AND n.created_at=p.submitted_at))
  AND NOT EXISTS (
    SELECT 1 FROM files f JOIN (
      SELECT avatar_file_id file_id, updated_at used_at FROM user_profiles
      UNION ALL SELECT evidence_file_id, created_at FROM campus_verifications
      UNION ALL SELECT pf.file_id, p.created_at FROM post_files pf JOIN posts p ON p.id=pf.post_id
      UNION ALL SELECT pf.file_id, p.submitted_at FROM completion_proof_files pf JOIN completion_proofs p ON p.id=pf.proof_id
      UNION ALL SELECT file_id, created_at FROM task_dispute_files
      UNION ALL SELECT UUID_TO_BIN(part.file_id), m.created_at FROM messages m
        JOIN JSON_TABLE(m.content, '$[*]' COLUMNS (file_id CHAR(36) PATH '$.fileId')) part ON TRUE
    ) attachments ON attachments.file_id=f.id WHERE f.created_at>attachments.used_at)
  AND NOT EXISTS (
    SELECT 1 FROM tasks t
    WHERE NOT (t.status <=> (SELECT h.to_status FROM task_histories h WHERE h.task_id=t.id
                             ORDER BY h.created_at DESC,h.id DESC LIMIT 1)))
  AND NOT EXISTS (
    SELECT 1 FROM tasks t JOIN task_applications a ON a.task_id=t.id
    WHERE a.applicant_id=t.requester_id OR (a.status='PENDING' AND t.status<>'OPEN')
       OR (a.status='ACCEPTED' AND NOT (a.applicant_id <=> t.provider_id)))
  AND NOT EXISTS (
    SELECT 1 FROM completion_proofs p JOIN tasks t ON t.id=p.task_id
    WHERE NOT (p.submitter_id <=> t.provider_id))
  AND NOT EXISTS (
    SELECT 1 FROM task_histories h JOIN tasks t ON t.id=h.task_id
    WHERE h.created_at<t.created_at OR h.created_at>t.updated_at)
  AND EXISTS (SELECT 1 FROM task_negotiations WHERE status='PENDING')
  AND EXISTS (SELECT 1 FROM tasks WHERE cancellation_reason='MUTUAL_RELEASE')
  AND EXISTS (SELECT 1 FROM completion_proofs GROUP BY task_id HAVING COUNT(*)>1)
  AND NOT EXISTS (
    SELECT 1 FROM task_negotiations n JOIN tasks t ON t.id=n.task_id
    WHERE (n.status='PENDING' AND t.status<>'IN_PROGRESS')
       OR (n.status='ACCEPTED' AND (t.status<>'CANCELLED' OR NOT (t.cancellation_reason <=> 'MUTUAL_RELEASE'))))
  AND NOT EXISTS (
    SELECT 1 FROM reviews r JOIN tasks t ON t.id=r.task_id
    WHERE t.status<>'COMPLETED' OR r.created_at<t.completed_at
       OR r.reviewer_id<>IF(r.reviewee_role='PROVIDER',t.requester_id,t.provider_id)
       OR r.reviewee_id<>IF(r.reviewee_role='PROVIDER',t.provider_id,t.requester_id))
  AND EXISTS (SELECT 1 FROM post_files GROUP BY post_id HAVING COUNT(*)>1)
  AND NOT EXISTS (
    SELECT 1 FROM post_files pf JOIN posts p ON p.id=pf.post_id JOIN files f ON f.id=pf.file_id
    WHERE f.uploader_id<>p.author_id OR f.purpose<>'POST')
  AND NOT EXISTS (
    SELECT 1 FROM user_profiles p JOIN files f ON f.id=p.avatar_file_id
    WHERE f.uploader_id<>p.user_id OR f.purpose<>'AVATAR')
  AND EXISTS (SELECT 1 FROM post_tags)
  AND EXISTS (SELECT 1 FROM posts p WHERE NOT EXISTS (SELECT 1 FROM post_tags t WHERE t.post_id=p.id))
  AND EXISTS (SELECT 1 FROM posts WHERE pinned_reply_id IS NOT NULL)
  AND EXISTS (SELECT 1 FROM replies WHERE parent_reply_id<>root_reply_id)
  AND EXISTS (SELECT 1 FROM post_interactions WHERE target_type='REPLY' AND type='LIKE')
  AND EXISTS (
    SELECT 1 FROM user_follows f
    JOIN user_follows reverse_follow ON reverse_follow.follower_id=f.followee_id
      AND reverse_follow.followee_id=f.follower_id)
  AND EXISTS (
    SELECT 1 FROM user_follows f
    WHERE NOT EXISTS (SELECT 1 FROM user_follows reverse_follow
                      WHERE reverse_follow.follower_id=f.followee_id AND reverse_follow.followee_id=f.follower_id))
  AND NOT EXISTS (
    SELECT 1 FROM posts p LEFT JOIN replies pinned ON pinned.id=p.pinned_reply_id
    WHERE (p.pinned_reply_id IS NOT NULL
           AND (pinned.id IS NULL OR pinned.post_id<>p.id OR pinned.root_reply_id IS NOT NULL
                OR pinned.status<>'PUBLISHED'))
       OR p.reply_count<>(SELECT COUNT(*) FROM replies r LEFT JOIN replies root ON root.id=r.root_reply_id
                         WHERE r.post_id=p.id AND r.status='PUBLISHED'
                           AND (r.root_reply_id IS NULL OR root.status='PUBLISHED'))
       OR p.like_count<>(SELECT COUNT(*) FROM post_interactions i
                         WHERE i.target_type='POST' AND i.target_id=p.id AND i.type='LIKE')
       OR p.mark_count<>(SELECT COUNT(*) FROM post_interactions i
                         WHERE i.target_type='POST' AND i.target_id=p.id AND i.type='MARK'))
  AND NOT EXISTS (
    SELECT 1 FROM replies r
    LEFT JOIN replies parent ON parent.id=r.parent_reply_id
    LEFT JOIN replies root ON root.id=r.root_reply_id
    WHERE ((r.parent_reply_id IS NULL) <> (r.root_reply_id IS NULL))
       OR (parent.id IS NOT NULL AND
           (parent.post_id<>r.post_id OR parent.created_at>r.created_at
            OR NOT (r.root_reply_id <=> COALESCE(parent.root_reply_id,parent.id))))
       OR (root.id IS NOT NULL AND (root.post_id<>r.post_id OR root.root_reply_id IS NOT NULL))
       OR r.like_count<>(SELECT COUNT(*) FROM post_interactions i
                         WHERE i.target_type='REPLY' AND i.target_id=r.id AND i.type='LIKE'))
  AND NOT EXISTS (
    SELECT 1 FROM conversations c LEFT JOIN messages m ON m.conversation_id=c.id AND m.message_sequence=c.last_sequence
    WHERE m.id IS NULL OR m.created_at<>c.last_message_at
       OR m.message_sequence<>(SELECT COUNT(*) FROM messages t WHERE t.conversation_id=c.id))
  AND NOT EXISTS (
    SELECT 1 FROM messages m JOIN conversations c ON c.id=m.conversation_id
    LEFT JOIN JSON_TABLE(m.content, '$[*]' COLUMNS (
      kind VARCHAR(16) PATH '$.type', post_id CHAR(36) PATH '$.postId', task_id CHAR(36) PATH '$.taskId'
    )) part ON TRUE
    LEFT JOIN posts p ON p.id=UUID_TO_BIN(part.post_id)
    LEFT JOIN tasks t ON t.id=UUID_TO_BIN(part.task_id)
    WHERE m.sender_id NOT IN (c.user_a_id,c.user_b_id) OR m.created_at<c.created_at
       OR (part.kind IN ('post','task') AND (COALESCE(p.id,t.id) IS NULL OR m.created_at<COALESCE(p.created_at,t.created_at))))
  AND NOT EXISTS (
    SELECT 1 FROM conversations c WHERE 2<>(
      SELECT COUNT(*) FROM conversation_participants cp JOIN messages m ON cp.last_read_sequence=m.message_sequence
      WHERE cp.conversation_id=c.id AND cp.user_id IN (c.user_a_id,c.user_b_id)
        AND m.conversation_id=c.id AND cp.last_read_at>=m.created_at))
  AND NOT EXISTS (
    SELECT 1 FROM tasks t LEFT JOIN payment_orders o ON o.biz_type='TASK_ESCROW' AND o.biz_id=t.id
    WHERE (t.reward_type='ONLINE' AND (o.id IS NULL OR o.amount<>t.reward_amount OR o.channel<>'POINT'))
       OR (t.reward_type<>'ONLINE' AND o.id IS NOT NULL)
       OR o.status<>CASE WHEN t.status='COMPLETED' THEN 'SETTLED'
                         WHEN t.status IN ('CANCELLED','REJECTED') THEN 'REFUNDED' ELSE 'FROZEN' END)
  AND NOT EXISTS (
    SELECT 1 FROM users u
    LEFT JOIN user_profiles p ON p.user_id=u.id
    LEFT JOIN point_accounts a ON a.user_id=u.id
    WHERE p.user_id IS NULL OR a.user_id IS NULL)
  AND NOT EXISTS (SELECT 1 FROM point_transactions WHERE balance_after<0 OR frozen_after<0)
  AND NOT EXISTS (
    SELECT 1 FROM payment_orders o JOIN tasks t ON o.biz_id=t.id
    WHERE o.status='SETTLED' AND (NOT (o.payee_id <=> t.provider_id) OR NOT (o.settled_at <=> t.completed_at)))
  AND NOT EXISTS (
    SELECT 1 FROM point_accounts a LEFT JOIN (
      SELECT user_id, SUM(balance_delta) balance, SUM(frozen_delta) frozen FROM point_transactions GROUP BY user_id
    ) t ON t.user_id=a.user_id LEFT JOIN (
      SELECT payer_id, SUM(amount) frozen FROM payment_orders WHERE status='FROZEN' GROUP BY payer_id
    ) o ON o.payer_id=a.user_id
    WHERE a.balance <> COALESCE(t.balance,0) OR a.frozen_balance <> COALESCE(t.frozen,0)
       OR a.frozen_balance <> COALESCE(o.frozen,0));
SQL
)"
    if [[ "$valid" != 1 ]]; then
        echo "Demo data failed consistency checks on import $pass" >&2
        exit 1
    fi
    printf 'Demo data import %s passed consistency checks\n' "$pass"
done
