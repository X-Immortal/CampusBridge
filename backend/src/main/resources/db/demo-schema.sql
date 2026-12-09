-- H2 MySQL 模式下的 1.0 演示库。
CREATE TABLE IF NOT EXISTS users (
  id BIGINT NOT NULL AUTO_INCREMENT,
  email VARCHAR(120) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(64) NOT NULL DEFAULT 'USER',
  enabled TINYINT NOT NULL DEFAULT 1,
  disabled_until DATETIME NULL,
  disabled_reason VARCHAR(200) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_users_email UNIQUE (email),
  KEY idx_users_role_enabled (role, enabled),
  KEY idx_users_enabled_disabled_until (enabled, disabled_until)
);

CREATE TABLE IF NOT EXISTS files (
  id BIGINT NOT NULL AUTO_INCREMENT,
  uploader_id BIGINT NOT NULL,
  purpose VARCHAR(64) NOT NULL,
  relative_path VARCHAR(500) NOT NULL,
  file_name VARCHAR(255) NOT NULL,
  content_type VARCHAR(100) NOT NULL,
  size BIGINT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_files_relative_path UNIQUE (relative_path),
  CONSTRAINT fk_files_uploader FOREIGN KEY (uploader_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS user_profiles (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  nickname VARCHAR(50) NOT NULL,
  bio VARCHAR(500) NULL,
  campus VARCHAR(100) NULL,
  college VARCHAR(100) NULL,
  avatar_file_id BIGINT NULL,
  interest_tags VARCHAR(16000) NULL,
  skill_tags VARCHAR(16000) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_user_profiles_user_id UNIQUE (user_id),
  CONSTRAINT fk_user_profiles_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_user_profiles_avatar FOREIGN KEY (avatar_file_id) REFERENCES files (id)
);

CREATE TABLE IF NOT EXISTS user_follows (
  follower_id BIGINT NOT NULL,
  followee_id BIGINT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (follower_id, followee_id),
  KEY idx_user_follows_followee_created (followee_id, created_at),
  KEY idx_user_follows_follower_created (follower_id, created_at),
  CONSTRAINT fk_user_follows_follower FOREIGN KEY (follower_id) REFERENCES users (id),
  CONSTRAINT fk_user_follows_followee FOREIGN KEY (followee_id) REFERENCES users (id),
  CONSTRAINT ck_user_follows_distinct CHECK (follower_id <> followee_id)
);

CREATE TABLE IF NOT EXISTS campus_verifications (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  real_name_cipher VARCHAR(255) NOT NULL,
  student_number_cipher VARCHAR(255) NOT NULL,
  student_number_hash CHAR(64) NOT NULL,
  school VARCHAR(100) NOT NULL,
  department VARCHAR(100) NULL,
  evidence_file_id BIGINT NOT NULL,
  status VARCHAR(64) NOT NULL DEFAULT 'PENDING',
  reviewer_id BIGINT NULL,
  reject_reason VARCHAR(200) NULL,
  verified_student_number_hash CHAR(64) GENERATED ALWAYS AS (
    CASE WHEN status = 'VERIFIED' THEN student_number_hash ELSE NULL END
  ),
  verified_user_id BIGINT GENERATED ALWAYS AS (
    CASE WHEN status = 'VERIFIED' THEN user_id ELSE NULL END
  ),
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  reviewed_at DATETIME NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_campus_verifications_verified_student UNIQUE (verified_student_number_hash),
  CONSTRAINT uk_campus_verifications_verified_user UNIQUE (verified_user_id),
  CONSTRAINT fk_campus_verifications_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_campus_verifications_file FOREIGN KEY (evidence_file_id) REFERENCES files (id),
  CONSTRAINT fk_campus_verifications_reviewer FOREIGN KEY (reviewer_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS point_accounts (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  balance INT NOT NULL DEFAULT 0,
  frozen_balance INT NOT NULL DEFAULT 0,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_point_accounts_user_id UNIQUE (user_id),
  CONSTRAINT fk_point_accounts_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT ck_point_accounts_balance_non_negative CHECK (balance >= 0),
  CONSTRAINT ck_point_accounts_frozen_non_negative CHECK (frozen_balance >= 0)
);

CREATE TABLE IF NOT EXISTS point_check_ins (
  user_id BIGINT NOT NULL,
  check_in_date DATE NOT NULL,
  reward_amount INT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, check_in_date),
  CONSTRAINT fk_point_check_ins_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT ck_point_check_ins_reward_positive CHECK (reward_amount > 0)
);

CREATE TABLE IF NOT EXISTS payment_orders (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_no VARCHAR(64) NOT NULL,
  biz_type ENUM('TASK_ESCROW') NOT NULL,
  biz_id BIGINT NOT NULL,
  payer_id BIGINT NOT NULL,
  payee_id BIGINT NULL,
  channel ENUM('POINT') NOT NULL DEFAULT 'POINT',
  amount INT NOT NULL,
  status ENUM('FROZEN','SETTLED','REFUNDED') NOT NULL DEFAULT 'FROZEN',
  settled_at DATETIME NULL,
  refunded_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_payment_orders_order_no UNIQUE (order_no),
  CONSTRAINT uk_payment_orders_biz UNIQUE (biz_type, biz_id),
  CONSTRAINT fk_payment_orders_payer FOREIGN KEY (payer_id) REFERENCES users (id),
  CONSTRAINT fk_payment_orders_payee FOREIGN KEY (payee_id) REFERENCES users (id),
  CONSTRAINT ck_payment_orders_amount_positive CHECK (amount > 0)
);
CREATE INDEX IF NOT EXISTS idx_payment_orders_payer ON payment_orders (payer_id, created_at);
CREATE INDEX IF NOT EXISTS idx_payment_orders_payee ON payment_orders (payee_id, created_at);

CREATE TABLE IF NOT EXISTS point_transactions (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  payment_order_id BIGINT NULL,
  type VARCHAR(64) NOT NULL,
  balance_delta INT NOT NULL,
  frozen_delta INT NOT NULL DEFAULT 0,
  balance_after INT NOT NULL,
  frozen_after INT NOT NULL,
  biz_type VARCHAR(50) NULL,
  biz_id BIGINT NULL,
  remark VARCHAR(255) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_point_transactions_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_point_transactions_order FOREIGN KEY (payment_order_id) REFERENCES payment_orders (id),
  CONSTRAINT ck_point_transactions_after_non_negative CHECK (balance_after >= 0 AND frozen_after >= 0)
);

CREATE TABLE IF NOT EXISTS user_credits (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  score INT NOT NULL DEFAULT 70,
  level VARCHAR(64) NOT NULL DEFAULT 'GOOD',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_user_credits_user_id UNIQUE (user_id),
  CONSTRAINT fk_user_credits_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT ck_user_credits_score_range CHECK (score BETWEEN 0 AND 100)
);

CREATE TABLE IF NOT EXISTS credit_records (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  counterparty_id BIGINT NULL,
  event_type VARCHAR(64) NOT NULL,
  change_value INT NOT NULL,
  score_after INT NOT NULL,
  reason VARCHAR(255) NOT NULL,
  source_type VARCHAR(50) NOT NULL,
  source_id BIGINT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_credit_records_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_credit_records_counterparty FOREIGN KEY (counterparty_id) REFERENCES users (id),
  CONSTRAINT ck_credit_records_score_range CHECK (score_after BETWEEN 0 AND 100)
);

CREATE TABLE IF NOT EXISTS posts (
  id BIGINT NOT NULL AUTO_INCREMENT,
  author_id BIGINT NOT NULL,
  title VARCHAR(100) NOT NULL,
  content TEXT NOT NULL,
  status VARCHAR(64) NOT NULL DEFAULT 'PUBLISHED',
  reply_count INT NOT NULL DEFAULT 0,
  like_count INT NOT NULL DEFAULT 0,
  mark_count INT NOT NULL DEFAULT 0,
  pinned_reply_id BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_posts_pinned_reply (pinned_reply_id),
  CONSTRAINT fk_posts_author FOREIGN KEY (author_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS post_tags (
  post_id BIGINT NOT NULL,
  tag VARCHAR(20) NOT NULL,
  slot TINYINT NOT NULL,
  PRIMARY KEY (post_id, tag),
  CONSTRAINT uk_post_tags_slot UNIQUE (post_id, slot),
  CONSTRAINT fk_post_tags_post FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE,
  CONSTRAINT ck_post_tags_slot CHECK (slot BETWEEN 0 AND 4),
  CONSTRAINT ck_post_tags_text CHECK (CHAR_LENGTH(tag) BETWEEN 1 AND 20 AND tag = TRIM(tag))
);
CREATE INDEX IF NOT EXISTS idx_post_tags_tag_post ON post_tags (tag, post_id);

CREATE TABLE IF NOT EXISTS post_files (
  post_id BIGINT NOT NULL,
  file_id BIGINT NOT NULL,
  sort_order INT NOT NULL,
  PRIMARY KEY (post_id, file_id),
  CONSTRAINT uk_post_files_order UNIQUE (post_id, sort_order),
  CONSTRAINT fk_post_files_post FOREIGN KEY (post_id) REFERENCES posts (id),
  CONSTRAINT fk_post_files_file FOREIGN KEY (file_id) REFERENCES files (id)
);

CREATE TABLE IF NOT EXISTS replies (
  id BIGINT NOT NULL AUTO_INCREMENT,
  post_id BIGINT NOT NULL,
  author_id BIGINT NOT NULL,
  parent_reply_id BIGINT NULL,
  root_reply_id BIGINT NULL,
  content TEXT NOT NULL,
  status VARCHAR(64) NOT NULL DEFAULT 'PUBLISHED',
  like_count INT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_replies_post_root_status_created (post_id, root_reply_id, status, created_at, id),
  CONSTRAINT fk_replies_post FOREIGN KEY (post_id) REFERENCES posts (id),
  CONSTRAINT fk_replies_author FOREIGN KEY (author_id) REFERENCES users (id),
  CONSTRAINT fk_replies_parent FOREIGN KEY (parent_reply_id) REFERENCES replies (id),
  CONSTRAINT fk_replies_root FOREIGN KEY (root_reply_id) REFERENCES replies (id)
);

CREATE TABLE IF NOT EXISTS post_interactions (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  target_type ENUM('POST','REPLY') NOT NULL,
  target_id BIGINT NOT NULL,
  type VARCHAR(64) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_post_interactions_user_target_type UNIQUE (user_id, target_type, target_id, type),
  CONSTRAINT fk_post_interactions_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS task_drafts (
  id BIGINT NOT NULL AUTO_INCREMENT,
  requester_id BIGINT NOT NULL,
  category ENUM('ERRAND','AGENCY','TUTORING') NULL,
  matching_mode ENUM('DIRECT_ACCEPT','APPLICATION') NULL,
  title VARCHAR(100) NULL,
  description TEXT NULL,
  campus VARCHAR(50) NULL,
  location VARCHAR(120) NULL,
  delivery_location VARCHAR(120) NULL,
  deadline DATETIME NULL,
  reward_type ENUM('FREE','ONLINE','OFFLINE') NULL,
  reward_amount INT NULL,
  reward_description VARCHAR(200) NULL,
  completion_standard VARCHAR(500) NULL,
  requires_proof TINYINT NOT NULL DEFAULT 0,
  route_hint VARCHAR(300) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT ck_task_drafts_reward_amount CHECK (reward_amount IS NULL OR reward_amount > 0),
  CONSTRAINT fk_task_drafts_requester FOREIGN KEY (requester_id) REFERENCES users (id)
);
CREATE INDEX IF NOT EXISTS idx_task_drafts_requester_updated ON task_drafts (requester_id, updated_at, id);

CREATE TABLE IF NOT EXISTS tasks (
  id BIGINT NOT NULL AUTO_INCREMENT,
  requester_id BIGINT NOT NULL,
  category ENUM('ERRAND','AGENCY','TUTORING') NOT NULL,
  matching_mode ENUM('DIRECT_ACCEPT','APPLICATION') NOT NULL,
  title VARCHAR(100) NOT NULL,
  description TEXT NOT NULL,
  campus VARCHAR(50) NOT NULL,
  location VARCHAR(120) NOT NULL,
  delivery_location VARCHAR(120) NULL,
  deadline DATETIME NOT NULL,
  reward_type ENUM('FREE','ONLINE','OFFLINE') NOT NULL,
  reward_amount INT NULL,
  reward_description VARCHAR(200) NULL,
  completion_standard VARCHAR(500) NOT NULL,
  requires_proof TINYINT NOT NULL DEFAULT 0,
  route_hint VARCHAR(300) NULL,
  status ENUM('PENDING_REVIEW','OPEN','IN_PROGRESS','COMPLETED','CANCELLED','TERMINATED','REJECTED')
    NOT NULL DEFAULT 'OPEN',
  current_fulfillment_id BIGINT NULL,
  open_timeout_reminded_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT ck_tasks_reward_amount CHECK ((reward_type = 'ONLINE' AND reward_amount IS NOT NULL AND reward_amount > 0)
    OR (reward_type <> 'ONLINE' AND reward_amount IS NULL)),
  CONSTRAINT fk_tasks_requester FOREIGN KEY (requester_id) REFERENCES users (id)
);
CREATE INDEX IF NOT EXISTS idx_tasks_requester ON tasks (requester_id, created_at);
CREATE INDEX IF NOT EXISTS idx_tasks_category_status_created ON tasks (category, status, created_at);
CREATE INDEX IF NOT EXISTS idx_tasks_status_deadline ON tasks (status, deadline);
CREATE INDEX IF NOT EXISTS idx_tasks_campus_status_created ON tasks (campus, status, created_at);

CREATE TABLE IF NOT EXISTS task_applications (
  id BIGINT NOT NULL AUTO_INCREMENT,
  task_id BIGINT NOT NULL,
  applicant_id BIGINT NOT NULL,
  message VARCHAR(300) NOT NULL,
  status VARCHAR(64) NOT NULL DEFAULT 'PENDING',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  handled_at DATETIME NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_task_applications_task_applicant UNIQUE (task_id, applicant_id),
  CONSTRAINT fk_task_applications_task FOREIGN KEY (task_id) REFERENCES tasks (id),
  CONSTRAINT fk_task_applications_applicant FOREIGN KEY (applicant_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS task_fulfillments (
  id BIGINT NOT NULL AUTO_INCREMENT,
  task_id BIGINT NOT NULL,
  requester_id BIGINT NOT NULL,
  provider_id BIGINT NOT NULL,
  status ENUM('IN_PROGRESS','PENDING_CONFIRMATION','DISPUTED','COMPLETED','DISPUTE_COMPLETED','WITHDRAWN',
              'TERMINATED_PROVIDER_BREACH','TERMINATED_REQUESTER_BREACH') NOT NULL DEFAULT 'IN_PROGRESS',
  active_task_id BIGINT GENERATED ALWAYS AS (
    CASE
      WHEN status IN ('IN_PROGRESS','PENDING_CONFIRMATION','DISPUTED') THEN task_id
      ELSE NULL
    END
  ),
  withdraw_reason VARCHAR(300) NULL,
  accepted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  submitted_at DATETIME NULL,
  confirmation_timeout_reminded_at DATETIME NULL,
  completed_at DATETIME NULL,
  closed_at DATETIME NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_task_fulfillments_active_task UNIQUE (active_task_id),
  CONSTRAINT fk_task_fulfillments_task FOREIGN KEY (task_id) REFERENCES tasks (id),
  CONSTRAINT fk_task_fulfillments_requester FOREIGN KEY (requester_id) REFERENCES users (id),
  CONSTRAINT fk_task_fulfillments_provider FOREIGN KEY (provider_id) REFERENCES users (id)
);
CREATE INDEX IF NOT EXISTS idx_task_fulfillments_task_id ON task_fulfillments (task_id, id);
CREATE INDEX IF NOT EXISTS idx_task_fulfillments_requester_status ON task_fulfillments (requester_id, status, accepted_at);
CREATE INDEX IF NOT EXISTS idx_task_fulfillments_provider_status ON task_fulfillments (provider_id, status, accepted_at);
CREATE INDEX IF NOT EXISTS idx_task_fulfillments_status_submitted ON task_fulfillments (status, submitted_at);

CREATE TABLE IF NOT EXISTS completion_proofs (
  id BIGINT NOT NULL AUTO_INCREMENT,
  fulfillment_id BIGINT NOT NULL,
  submitter_id BIGINT NOT NULL,
  description VARCHAR(1000) NOT NULL,
  reject_reason VARCHAR(300) NULL,
  submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  rejected_at DATETIME NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_completion_proofs_fulfillment FOREIGN KEY (fulfillment_id) REFERENCES task_fulfillments (id),
  CONSTRAINT fk_completion_proofs_submitter FOREIGN KEY (submitter_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS completion_proof_files (
  proof_id BIGINT NOT NULL,
  file_id BIGINT NOT NULL,
  sort_order INT NOT NULL,
  PRIMARY KEY (proof_id, file_id),
  CONSTRAINT uk_completion_proof_files_order UNIQUE (proof_id, sort_order),
  CONSTRAINT fk_completion_proof_files_proof FOREIGN KEY (proof_id) REFERENCES completion_proofs (id),
  CONSTRAINT fk_completion_proof_files_file FOREIGN KEY (file_id) REFERENCES files (id)
);

CREATE TABLE IF NOT EXISTS task_disputes (
  id BIGINT NOT NULL AUTO_INCREMENT,
  fulfillment_id BIGINT NOT NULL,
  task_id BIGINT NOT NULL,
  initiator_id BIGINT NOT NULL,
  initiator_role VARCHAR(64) NOT NULL,
  reason VARCHAR(500) NOT NULL,
  status VARCHAR(64) NOT NULL DEFAULT 'OPEN',
  ruling VARCHAR(64) NULL,
  ruling_note VARCHAR(500) NULL,
  handler_id BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  handled_at DATETIME NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_task_disputes_fulfillment UNIQUE (fulfillment_id),
  CONSTRAINT fk_task_disputes_fulfillment FOREIGN KEY (fulfillment_id) REFERENCES task_fulfillments (id),
  CONSTRAINT fk_task_disputes_task FOREIGN KEY (task_id) REFERENCES tasks (id),
  CONSTRAINT fk_task_disputes_initiator FOREIGN KEY (initiator_id) REFERENCES users (id),
  CONSTRAINT fk_task_disputes_handler FOREIGN KEY (handler_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS task_dispute_files (
  dispute_id BIGINT NOT NULL,
  uploader_id BIGINT NOT NULL,
  file_id BIGINT NOT NULL,
  note VARCHAR(300) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (dispute_id, file_id),
  CONSTRAINT fk_task_dispute_files_dispute FOREIGN KEY (dispute_id) REFERENCES task_disputes (id),
  CONSTRAINT fk_task_dispute_files_uploader FOREIGN KEY (uploader_id) REFERENCES users (id),
  CONSTRAINT fk_task_dispute_files_file FOREIGN KEY (file_id) REFERENCES files (id)
);

CREATE TABLE IF NOT EXISTS fulfillment_histories (
  id BIGINT NOT NULL AUTO_INCREMENT,
  fulfillment_id BIGINT NOT NULL,
  operator_id BIGINT NULL,
  event_type ENUM('DIRECT_ACCEPTED','APPLICATION_ACCEPTED','PROOF_SUBMITTED','COMPLETION_REJECTED','COMPLETION_CONFIRMED',
                  'CONFIRMATION_TIMEOUT_COMPLETED','PROVIDER_WITHDRAWN','DISPUTE_OPENED','DISPUTE_EVIDENCE_ADDED',
                  'DISPUTE_RESOLVED') NOT NULL,
  from_status ENUM('IN_PROGRESS','PENDING_CONFIRMATION','DISPUTED','COMPLETED','DISPUTE_COMPLETED','WITHDRAWN',
              'TERMINATED_PROVIDER_BREACH','TERMINATED_REQUESTER_BREACH') NULL,
  to_status ENUM('IN_PROGRESS','PENDING_CONFIRMATION','DISPUTED','COMPLETED','DISPUTE_COMPLETED','WITHDRAWN',
              'TERMINATED_PROVIDER_BREACH','TERMINATED_REQUESTER_BREACH') NOT NULL,
  note VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_fulfillment_histories_fulfillment FOREIGN KEY (fulfillment_id) REFERENCES task_fulfillments (id),
  CONSTRAINT fk_fulfillment_histories_operator FOREIGN KEY (operator_id) REFERENCES users (id)
);
CREATE INDEX IF NOT EXISTS idx_fulfillment_histories_fulfillment_created ON fulfillment_histories (fulfillment_id, created_at, id);

CREATE TABLE IF NOT EXISTS reviews (
  id BIGINT NOT NULL AUTO_INCREMENT,
  fulfillment_id BIGINT NOT NULL,
  task_id BIGINT NOT NULL,
  reviewer_id BIGINT NOT NULL,
  reviewee_id BIGINT NOT NULL,
  reviewee_role VARCHAR(64) NOT NULL,
  rating TINYINT NOT NULL,
  comment VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_reviews_fulfillment_reviewer UNIQUE (fulfillment_id, reviewer_id),
  CONSTRAINT fk_reviews_fulfillment FOREIGN KEY (fulfillment_id) REFERENCES task_fulfillments (id),
  CONSTRAINT fk_reviews_task FOREIGN KEY (task_id) REFERENCES tasks (id),
  CONSTRAINT fk_reviews_reviewer FOREIGN KEY (reviewer_id) REFERENCES users (id),
  CONSTRAINT fk_reviews_reviewee FOREIGN KEY (reviewee_id) REFERENCES users (id),
  CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5)
);

CREATE TABLE IF NOT EXISTS content_review_tickets (
  id BIGINT NOT NULL AUTO_INCREMENT,
  target_type VARCHAR(64) NOT NULL,
  target_id BIGINT NOT NULL,
  author_id BIGINT NOT NULL,
  text_snapshot VARCHAR(16000) NOT NULL,
  file_ids VARCHAR(16000) NULL,
  hit_reason VARCHAR(500) NOT NULL,
  status VARCHAR(64) NOT NULL DEFAULT 'PENDING',
  pending_target_key VARCHAR(80) GENERATED ALWAYS AS (
    CASE WHEN status = 'PENDING' THEN CONCAT(target_type, ':', target_id) ELSE NULL END
  ),
  handler_id BIGINT NULL,
  decision_note VARCHAR(300) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  handled_at DATETIME NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_content_review_tickets_pending UNIQUE (pending_target_key),
  CONSTRAINT fk_content_review_tickets_author FOREIGN KEY (author_id) REFERENCES users (id),
  CONSTRAINT fk_content_review_tickets_handler FOREIGN KEY (handler_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS moderation_decisions (
  id BIGINT NOT NULL AUTO_INCREMENT,
  target_type VARCHAR(64) NOT NULL,
  target_id BIGINT NOT NULL,
  handler_id BIGINT NOT NULL,
  action VARCHAR(64) NOT NULL,
  severity VARCHAR(64) NULL,
  credit_deducted INT NOT NULL DEFAULT 0,
  target_user_id BIGINT NULL,
  account_disabled TINYINT NOT NULL DEFAULT 0,
  decision_note VARCHAR(500) NOT NULL,
  handled_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_moderation_decisions_handler FOREIGN KEY (handler_id) REFERENCES users (id),
  CONSTRAINT fk_moderation_decisions_target_user FOREIGN KEY (target_user_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS reports (
  id BIGINT NOT NULL AUTO_INCREMENT,
  reporter_id BIGINT NOT NULL,
  target_type VARCHAR(64) NOT NULL,
  target_id BIGINT NOT NULL,
  target_owner_id BIGINT NULL,
  reason VARCHAR(100) NOT NULL,
  description VARCHAR(1000) NULL,
  evidence_snapshot VARCHAR(16000) NOT NULL,
  evidence_file_ids VARCHAR(16000) NULL,
  status VARCHAR(64) NOT NULL DEFAULT 'PENDING',
  moderation_decision_id BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  handled_at DATETIME NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_id) REFERENCES users (id),
  CONSTRAINT fk_reports_target_owner FOREIGN KEY (target_owner_id) REFERENCES users (id),
  CONSTRAINT fk_reports_decision FOREIGN KEY (moderation_decision_id) REFERENCES moderation_decisions (id)
);

CREATE TABLE IF NOT EXISTS conversations (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_a_id BIGINT NOT NULL,
  user_b_id BIGINT NOT NULL,
  last_message_id BIGINT NULL,
  last_message_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_conversations_pair UNIQUE (user_a_id, user_b_id),
  CONSTRAINT fk_conversations_user_a FOREIGN KEY (user_a_id) REFERENCES users (id),
  CONSTRAINT fk_conversations_user_b FOREIGN KEY (user_b_id) REFERENCES users (id),
  CONSTRAINT ck_conversations_user_order CHECK (user_a_id < user_b_id)
);

CREATE TABLE IF NOT EXISTS messages (
  id BIGINT NOT NULL AUTO_INCREMENT,
  conversation_id BIGINT NOT NULL,
  sender_id BIGINT NOT NULL,
  type VARCHAR(64) NOT NULL DEFAULT 'TEXT',
  content TEXT NOT NULL,
  file_id BIGINT NULL,
  context_type VARCHAR(64) NULL,
  context_id BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id),
  CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) REFERENCES users (id),
  CONSTRAINT fk_messages_file FOREIGN KEY (file_id) REFERENCES files (id)
);

CREATE TABLE IF NOT EXISTS conversation_participants (
  conversation_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  last_read_message_id BIGINT NOT NULL DEFAULT 0,
  last_read_at DATETIME NULL,
  PRIMARY KEY (conversation_id, user_id),
  CONSTRAINT fk_conversation_participants_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id),
  CONSTRAINT fk_conversation_participants_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS user_blocks (
  id BIGINT NOT NULL AUTO_INCREMENT,
  blocker_id BIGINT NOT NULL,
  blocked_id BIGINT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_user_blocks_pair UNIQUE (blocker_id, blocked_id),
  CONSTRAINT fk_user_blocks_blocker FOREIGN KEY (blocker_id) REFERENCES users (id),
  CONSTRAINT fk_user_blocks_blocked FOREIGN KEY (blocked_id) REFERENCES users (id),
  CONSTRAINT ck_user_blocks_not_self CHECK (blocker_id <> blocked_id)
);

CREATE TABLE IF NOT EXISTS notifications (
  id BIGINT NOT NULL AUTO_INCREMENT,
  receiver_id BIGINT NOT NULL,
  type VARCHAR(64) NOT NULL,
  title VARCHAR(100) NOT NULL,
  content TEXT NOT NULL,
  related_type VARCHAR(64) NOT NULL,
  related_id BIGINT NULL,
  read_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_notifications_receiver FOREIGN KEY (receiver_id) REFERENCES users (id)
);
