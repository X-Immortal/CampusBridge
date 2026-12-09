-- CampusBridge 1.0 数据库结构定义
-- MySQL 9.7 LTS / InnoDB / utf8mb4
CREATE SCHEMA IF NOT EXISTS campusbridge;
USE campusbridge;

-- 1. 账户、认证与文件基础表

CREATE TABLE `users` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `email` VARCHAR(120) NOT NULL COMMENT '全局唯一登录邮箱（小写归一化）',
  `password_hash` VARCHAR(255) NOT NULL COMMENT 'BCrypt 密码哈希',
  `role` ENUM('USER','ADMIN') NOT NULL DEFAULT 'USER' COMMENT '角色',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '账号启用状态',
  `disabled_until` DATETIME NULL COMMENT '限时封禁到期时间，封禁时空值表示永久',
  `disabled_reason` VARCHAR(200) NULL COMMENT '封禁原因',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_email` (`email`),
  KEY `idx_users_role_enabled` (`role`, `enabled`),
  KEY `idx_users_enabled_disabled_until` (`enabled`, `disabled_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户账号主表';

CREATE TABLE `files` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '文件ID',
  `uploader_id` BIGINT UNSIGNED NOT NULL COMMENT '上传者用户ID',
  `purpose` ENUM('AVATAR','VERIFICATION','POST','COMPLETION_PROOF','DISPUTE_EVIDENCE','MESSAGE') NOT NULL COMMENT '文件业务用途',
  `relative_path` VARCHAR(500) NOT NULL COMMENT '持久化相对路径',
  `file_name` VARCHAR(255) NOT NULL COMMENT '原始文件名',
  `content_type` VARCHAR(100) NOT NULL COMMENT '媒体类型',
  `size` BIGINT UNSIGNED NOT NULL COMMENT '文件字节大小',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_files_relative_path` (`relative_path`),
  KEY `idx_files_uploader` (`uploader_id`, `created_at`),
  CONSTRAINT `fk_files_uploader` FOREIGN KEY (`uploader_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='本地文件元数据';

CREATE TABLE `user_profiles` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT UNSIGNED NOT NULL,
  `nickname` VARCHAR(50) NOT NULL COMMENT '对外展示昵称',
  `bio` VARCHAR(500) NULL COMMENT '个人简介',
  `campus` VARCHAR(100) NULL COMMENT '日常活动校区',
  `college` VARCHAR(100) NULL COMMENT '院系',
  `avatar_file_id` BIGINT UNSIGNED NULL COMMENT '头像文件ID',
  `interest_tags` JSON NULL COMMENT '兴趣标签',
  `skill_tags` JSON NULL COMMENT '技能标签',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_profiles_user_id` (`user_id`),
  KEY `idx_user_profiles_campus` (`campus`),
  CONSTRAINT `fk_user_profiles_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_user_profiles_avatar` FOREIGN KEY (`avatar_file_id`) REFERENCES `files` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户公开资料';

CREATE TABLE `user_follows` (
  `follower_id` BIGINT UNSIGNED NOT NULL,
  `followee_id` BIGINT UNSIGNED NOT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`follower_id`, `followee_id`),
  KEY `idx_user_follows_followee_created` (`followee_id`, `created_at`),
  KEY `idx_user_follows_follower_created` (`follower_id`, `created_at`),
  CONSTRAINT `fk_user_follows_follower` FOREIGN KEY (`follower_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_user_follows_followee` FOREIGN KEY (`followee_id`) REFERENCES `users` (`id`),
  CONSTRAINT `ck_user_follows_distinct` CHECK (`follower_id` <> `followee_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户单向关注关系';

CREATE TABLE `campus_verifications` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT UNSIGNED NOT NULL,
  `real_name_cipher` VARCHAR(255) NOT NULL COMMENT '真实姓名密文',
  `student_number_cipher` VARCHAR(255) NOT NULL COMMENT '学号密文',
  `student_number_hash` CHAR(64) NOT NULL COMMENT '学号查重哈希',
  `school` VARCHAR(100) NOT NULL COMMENT '学校名称',
  `department` VARCHAR(100) NULL COMMENT '院系',
  `evidence_file_id` BIGINT UNSIGNED NOT NULL COMMENT '实名证明图片ID',
  `status` ENUM('PENDING','VERIFIED','REJECTED') NOT NULL DEFAULT 'PENDING' COMMENT '审核状态',
  `reviewer_id` BIGINT UNSIGNED NULL COMMENT '审核管理员ID',
  `reject_reason` VARCHAR(200) NULL COMMENT '驳回原因',
  `verified_student_number_hash` CHAR(64) GENERATED ALWAYS AS (
    CASE WHEN `status` = 'VERIFIED' THEN `student_number_hash` ELSE NULL END
  ) STORED COMMENT '已通过认证的学号唯一占位列',
  `verified_user_id` BIGINT UNSIGNED GENERATED ALWAYS AS (
    CASE WHEN `status` = 'VERIFIED' THEN `user_id` ELSE NULL END
  ) STORED COMMENT '已通过认证的用户唯一占位列',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `reviewed_at` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_campus_verifications_verified_student` (`verified_student_number_hash`),
  UNIQUE KEY `uk_campus_verifications_verified_user` (`verified_user_id`),
  KEY `idx_campus_verifications_user_status` (`user_id`, `status`),
  KEY `idx_campus_verifications_status` (`status`, `created_at`),
  KEY `idx_campus_verifications_reviewer` (`reviewer_id`),
  CONSTRAINT `fk_campus_verifications_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_campus_verifications_file` FOREIGN KEY (`evidence_file_id`) REFERENCES `files` (`id`),
  CONSTRAINT `fk_campus_verifications_reviewer` FOREIGN KEY (`reviewer_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='校园实名认证记录';

-- 2. 托管支付与站内积分账户

CREATE TABLE `point_accounts` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT UNSIGNED NOT NULL,
  `balance` INT NOT NULL DEFAULT 0 COMMENT '可用积分余额',
  `frozen_balance` INT NOT NULL DEFAULT 0 COMMENT '托管冻结积分余额',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_point_accounts_user_id` (`user_id`),
  CONSTRAINT `fk_point_accounts_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `ck_point_accounts_balance_non_negative` CHECK (`balance` >= 0),
  CONSTRAINT `ck_point_accounts_frozen_non_negative` CHECK (`frozen_balance` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内积分账户';

CREATE TABLE `point_check_ins` (
  `user_id` BIGINT UNSIGNED NOT NULL,
  `check_in_date` DATE NOT NULL COMMENT '服务端北京时间自然日',
  `reward_amount` INT NOT NULL COMMENT '签到获得积分',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`, `check_in_date`),
  CONSTRAINT `fk_point_check_ins_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `ck_point_check_ins_reward_positive` CHECK (`reward_amount` > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='每日积分签到记录';

CREATE TABLE `payment_orders` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `order_no` VARCHAR(64) NOT NULL COMMENT '业务支付单号',
  `biz_type` ENUM('TASK_ESCROW') NOT NULL COMMENT '业务场景类型',
  `biz_id` BIGINT UNSIGNED NOT NULL COMMENT '关联业务单ID（如任务ID）',
  `payer_id` BIGINT UNSIGNED NOT NULL COMMENT '出资方（发布者）用户ID',
  `payee_id` BIGINT UNSIGNED NULL COMMENT '收款方（接单者）用户ID，结算时确定',
  `channel` ENUM('POINT') NOT NULL DEFAULT 'POINT' COMMENT '支付渠道策略标识',
  `amount` INT NOT NULL COMMENT '托管金额（元）',
  `status` ENUM('FROZEN','SETTLED','REFUNDED') NOT NULL DEFAULT 'FROZEN' COMMENT '托管状态',
  `settled_at` DATETIME NULL,
  `refunded_at` DATETIME NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_payment_orders_order_no` (`order_no`),
  UNIQUE KEY `uk_payment_orders_biz` (`biz_type`, `biz_id`),
  KEY `idx_payment_orders_payer` (`payer_id`, `created_at`),
  KEY `idx_payment_orders_payee` (`payee_id`, `created_at`),
  CONSTRAINT `fk_payment_orders_payer` FOREIGN KEY (`payer_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_payment_orders_payee` FOREIGN KEY (`payee_id`) REFERENCES `users` (`id`),
  CONSTRAINT `ck_payment_orders_amount_positive` CHECK (`amount` > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='统一托管支付单';

CREATE TABLE `point_transactions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT UNSIGNED NOT NULL,
  `payment_order_id` BIGINT UNSIGNED NULL COMMENT '关联托管支付单ID',
  `type` ENUM('INITIAL_VERIFICATION','DAILY_CHECK_IN','ESCROW_FREEZE','ESCROW_SETTLE','ESCROW_REFUND') NOT NULL COMMENT '账务流水类型',
  `balance_delta` INT NOT NULL COMMENT '可用余额变动值',
  `frozen_delta` INT NOT NULL DEFAULT 0 COMMENT '冻结余额变动值',
  `balance_after` INT NOT NULL COMMENT '变动后可用余额',
  `frozen_after` INT NOT NULL COMMENT '变动后冻结余额',
  `biz_type` VARCHAR(50) NULL COMMENT '来源业务类型',
  `biz_id` BIGINT UNSIGNED NULL COMMENT '来源业务ID',
  `remark` VARCHAR(255) NOT NULL COMMENT '流水摘要说明',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_point_transactions_user_created` (`user_id`, `created_at`, `id`),
  KEY `idx_point_transactions_order` (`payment_order_id`),
  KEY `idx_point_transactions_biz` (`biz_type`, `biz_id`),
  CONSTRAINT `fk_point_transactions_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_point_transactions_order` FOREIGN KEY (`payment_order_id`) REFERENCES `payment_orders` (`id`),
  CONSTRAINT `ck_point_transactions_after_non_negative` CHECK (`balance_after` >= 0 AND `frozen_after` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内积分账务流水';

-- 3. 平台信用档案与流水

CREATE TABLE `user_credits` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT UNSIGNED NOT NULL,
  `score` INT NOT NULL DEFAULT 70 COMMENT '当前信用分（0-100）',
  `level` ENUM('EXCELLENT','GREAT','GOOD','FAIR','POOR') NOT NULL DEFAULT 'GOOD' COMMENT '信用档位',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_credits_user_id` (`user_id`),
  KEY `idx_user_credits_level` (`level`),
  CONSTRAINT `fk_user_credits_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `ck_user_credits_score_range` CHECK (`score` BETWEEN 0 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户平台信用档案';

CREATE TABLE `credit_records` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT UNSIGNED NOT NULL,
  `counterparty_id` BIGINT UNSIGNED NULL COMMENT '关联对手方用户ID（用于同对用户每日加分频控）',
  `event_type` ENUM('FIRST_VERIFIED','FULFILLMENT_COMPLETED_PROVIDER','FULFILLMENT_COMPLETED_REQUESTER','REVIEW_POSITIVE_5','REVIEW_POSITIVE_4','REVIEW_NEGATIVE_2','REVIEW_NEGATIVE_1','PROVIDER_LATE_WITHDRAW','DISPUTE_BREACH','REPORT_MINOR','REPORT_MODERATE','REPORT_SEVERE') NOT NULL COMMENT '信用变更事件类型',
  `change_value` INT NOT NULL COMMENT '信用分实际变动值',
  `score_after` INT NOT NULL COMMENT '变动后信用分',
  `reason` VARCHAR(255) NOT NULL COMMENT '变更说明',
  `source_type` VARCHAR(50) NOT NULL COMMENT '来源对象类型',
  `source_id` BIGINT UNSIGNED NOT NULL COMMENT '来源对象ID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_credit_records_user_created` (`user_id`, `created_at`, `id`),
  KEY `idx_credit_records_pair_daily` (`user_id`, `counterparty_id`, `event_type`, `created_at`),
  KEY `idx_credit_records_source` (`source_type`, `source_id`),
  CONSTRAINT `fk_credit_records_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_credit_records_counterparty` FOREIGN KEY (`counterparty_id`) REFERENCES `users` (`id`),
  CONSTRAINT `ck_credit_records_score_range` CHECK (`score_after` BETWEEN 0 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台信用变更流水';

-- 4. 校园社区帖子与互动

CREATE TABLE `posts` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `author_id` BIGINT UNSIGNED NOT NULL,
  `title` VARCHAR(100) NOT NULL,
  `content` TEXT NOT NULL,
  `status` ENUM('PUBLISHED','PENDING_REVIEW','HIDDEN','CLOSED','DELETED','REJECTED') NOT NULL DEFAULT 'PUBLISHED',
  `reply_count` INT NOT NULL DEFAULT 0,
  `like_count` INT NOT NULL DEFAULT 0,
  `mark_count` INT NOT NULL DEFAULT 0,
  `pinned_reply_id` BIGINT UNSIGNED NULL COMMENT '作者置顶回复ID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_posts_author` (`author_id`, `created_at`),
  KEY `idx_posts_status_created` (`status`, `created_at`),
  KEY `idx_posts_pinned_reply` (`pinned_reply_id`),
  CONSTRAINT `fk_posts_author` FOREIGN KEY (`author_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='社区求助问答与信息交流帖子';

CREATE TABLE `post_tags` (
  `post_id` BIGINT UNSIGNED NOT NULL,
  `tag` VARCHAR(20) COLLATE utf8mb4_0900_bin NOT NULL,
  `slot` TINYINT NOT NULL,
  PRIMARY KEY (`post_id`, `tag`),
  CONSTRAINT `uk_post_tags_slot` UNIQUE (`post_id`, `slot`),
  KEY `idx_post_tags_tag_post` (`tag`, `post_id`),
  CONSTRAINT `fk_post_tags_post` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE,
  CONSTRAINT `ck_post_tags_slot` CHECK (`slot` BETWEEN 0 AND 4),
  CONSTRAINT `ck_post_tags_text` CHECK (CHAR_LENGTH(`tag`) BETWEEN 1 AND 20 AND `tag` = TRIM(`tag`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='帖子话题标签';

CREATE TABLE `post_files` (
  `post_id` BIGINT UNSIGNED NOT NULL,
  `file_id` BIGINT UNSIGNED NOT NULL,
  `sort_order` INT NOT NULL,
  PRIMARY KEY (`post_id`, `file_id`),
  UNIQUE KEY `uk_post_files_order` (`post_id`, `sort_order`),
  CONSTRAINT `fk_post_files_post` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`),
  CONSTRAINT `fk_post_files_file` FOREIGN KEY (`file_id`) REFERENCES `files` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='帖子关联图片';

CREATE TABLE `replies` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `post_id` BIGINT UNSIGNED NOT NULL,
  `author_id` BIGINT UNSIGNED NOT NULL,
  `parent_reply_id` BIGINT UNSIGNED NULL,
  `root_reply_id` BIGINT UNSIGNED NULL COMMENT '所属一级回复ID，一级回复自身为空',
  `content` TEXT NOT NULL,
  `status` ENUM('PUBLISHED','HIDDEN','DELETED') NOT NULL DEFAULT 'PUBLISHED',
  `like_count` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_replies_post_created` (`post_id`, `created_at`, `id`),
  KEY `idx_replies_post_root_status_created` (`post_id`, `root_reply_id`, `status`, `created_at`, `id`),
  KEY `idx_replies_author` (`author_id`),
  KEY `idx_replies_parent` (`parent_reply_id`),
  CONSTRAINT `fk_replies_post` FOREIGN KEY (`post_id`) REFERENCES `posts` (`id`),
  CONSTRAINT `fk_replies_author` FOREIGN KEY (`author_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_replies_parent` FOREIGN KEY (`parent_reply_id`) REFERENCES `replies` (`id`),
  CONSTRAINT `fk_replies_root` FOREIGN KEY (`root_reply_id`) REFERENCES `replies` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='帖子回复';

CREATE TABLE `post_interactions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT UNSIGNED NOT NULL,
  `target_type` ENUM('POST','REPLY') NOT NULL,
  `target_id` BIGINT UNSIGNED NOT NULL,
  `type` ENUM('LIKE','MARK') NOT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_post_interactions_user_target_type` (`user_id`, `target_type`, `target_id`, `type`),
  KEY `idx_post_interactions_target` (`target_type`, `target_id`, `type`),
  CONSTRAINT `fk_post_interactions_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='帖子点赞收藏与回复点赞';

-- 5. 1 对 1 协作任务、个人草稿箱、单次履约、内嵌争议与互评

CREATE TABLE `task_drafts` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `requester_id` BIGINT UNSIGNED NOT NULL COMMENT '草稿作者用户ID',
  `category` ENUM('ERRAND','AGENCY','TUTORING') NULL COMMENT '任务品类（跑腿/代办/辅导）',
  `matching_mode` ENUM('DIRECT_ACCEPT','APPLICATION') NULL COMMENT '接单模式（先到先得/申请挑人）',
  `title` VARCHAR(100) NULL,
  `description` TEXT NULL,
  `campus` VARCHAR(50) NULL,
  `location` VARCHAR(120) NULL,
  `delivery_location` VARCHAR(120) NULL COMMENT '送达地点（跑腿常用）',
  `deadline` DATETIME NULL COMMENT '招募截止时间',
  `reward_type` ENUM('FREE','ONLINE','OFFLINE') NULL COMMENT '报酬类型',
  `reward_amount` INT NULL COMMENT '线上支付报酬金额（元）',
  `reward_description` VARCHAR(200) NULL COMMENT '报酬说明（OFFLINE 时必填）',
  `completion_standard` VARCHAR(500) NULL COMMENT '完成标准',
  `requires_proof` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否提示提交凭证图片',
  `route_hint` VARCHAR(300) NULL COMMENT '路线与交付提示',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_task_drafts_requester_updated` (`requester_id`, `updated_at`, `id`),
  CONSTRAINT `ck_task_drafts_reward_amount` CHECK (`reward_amount` IS NULL OR `reward_amount` > 0),
  CONSTRAINT `fk_task_drafts_requester` FOREIGN KEY (`requester_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务个人草稿箱';

CREATE TABLE `tasks` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `requester_id` BIGINT UNSIGNED NOT NULL COMMENT '发布者用户ID',
  `category` ENUM('ERRAND','AGENCY','TUTORING') NOT NULL COMMENT '任务品类（跑腿/代办/辅导）',
  `matching_mode` ENUM('DIRECT_ACCEPT','APPLICATION') NOT NULL COMMENT '接单模式（先到先得/申请挑人）',
  `title` VARCHAR(100) NOT NULL,
  `description` TEXT NOT NULL,
  `campus` VARCHAR(50) NOT NULL,
  `location` VARCHAR(120) NOT NULL,
  `delivery_location` VARCHAR(120) NULL COMMENT '送达地点（跑腿常用）',
  `deadline` DATETIME NOT NULL COMMENT '招募截止时间',
  `reward_type` ENUM('FREE','ONLINE','OFFLINE') NOT NULL COMMENT '报酬类型',
  `reward_amount` INT NULL COMMENT '线上支付报酬金额（元）',
  `reward_description` VARCHAR(200) NULL COMMENT '报酬说明（OFFLINE 时必填）',
  `completion_standard` VARCHAR(500) NOT NULL COMMENT '完成标准',
  `requires_proof` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否提示提交凭证图片',
  `route_hint` VARCHAR(300) NULL COMMENT '路线与交付提示（仅履约参与者可见）',
  `status` ENUM('PENDING_REVIEW','OPEN','IN_PROGRESS','COMPLETED','CANCELLED','TERMINATED','REJECTED') NOT NULL DEFAULT 'OPEN' COMMENT '任务宏观招募与终态',
  `current_fulfillment_id` BIGINT UNSIGNED NULL COMMENT '当前活跃或最终关联的履约记录ID',
  `open_timeout_reminded_at` DATETIME NULL COMMENT '招募到期提醒发送时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_tasks_requester` (`requester_id`, `created_at`),
  KEY `idx_tasks_category_status_created` (`category`, `status`, `created_at`),
  KEY `idx_tasks_status_deadline` (`status`, `deadline`),
  KEY `idx_tasks_campus_status_created` (`campus`, `status`, `created_at`),
  CONSTRAINT `ck_tasks_reward_amount` CHECK ((`reward_type` = 'ONLINE' AND `reward_amount` IS NOT NULL AND `reward_amount` > 0)
    OR (`reward_type` <> 'ONLINE' AND `reward_amount` IS NULL)),
  CONSTRAINT `fk_tasks_requester` FOREIGN KEY (`requester_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='1 对 1 协作任务需求主表（发布后内容不可变）';

CREATE TABLE `task_applications` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `task_id` BIGINT UNSIGNED NOT NULL,
  `applicant_id` BIGINT UNSIGNED NOT NULL,
  `message` VARCHAR(300) NOT NULL,
  `status` ENUM('PENDING','ACCEPTED','REJECTED','WITHDRAWN','CANCELLED') NOT NULL DEFAULT 'PENDING',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `handled_at` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_applications_task_applicant` (`task_id`, `applicant_id`),
  KEY `idx_task_applications_task_status` (`task_id`, `status`),
  KEY `idx_task_applications_applicant` (`applicant_id`, `created_at`),
  CONSTRAINT `fk_task_applications_task` FOREIGN KEY (`task_id`) REFERENCES `tasks` (`id`),
  CONSTRAINT `fk_task_applications_applicant` FOREIGN KEY (`applicant_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务接单申请（申请挑人模式）';

CREATE TABLE `task_fulfillments` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `task_id` BIGINT UNSIGNED NOT NULL,
  `requester_id` BIGINT UNSIGNED NOT NULL COMMENT '发布者ID（冗余固化）',
  `provider_id` BIGINT UNSIGNED NOT NULL COMMENT '本次履约接单者ID',
  `status` ENUM('IN_PROGRESS','PENDING_CONFIRMATION','DISPUTED','COMPLETED','DISPUTE_COMPLETED','WITHDRAWN','TERMINATED_PROVIDER_BREACH','TERMINATED_REQUESTER_BREACH') NOT NULL DEFAULT 'IN_PROGRESS' COMMENT '单次履约状态',
  `active_task_id` BIGINT UNSIGNED GENERATED ALWAYS AS (
    CASE
      WHEN `status` IN ('IN_PROGRESS','PENDING_CONFIRMATION','DISPUTED') THEN `task_id`
      ELSE NULL
    END
  ) STORED COMMENT '同一任务仅允许一条活跃履约的唯一约束列',
  `withdraw_reason` VARCHAR(300) NULL COMMENT '接单者退出原因',
  `accepted_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '接单时间（用于5分钟冷静期计算）',
  `submitted_at` DATETIME NULL COMMENT '最近一次提交完成凭证时间',
  `confirmation_timeout_reminded_at` DATETIME NULL COMMENT '待确认超时提醒发送时间（驳回重交或进入争议后清空）',
  `completed_at` DATETIME NULL COMMENT '履约完成或裁决完成时间',
  `closed_at` DATETIME NULL COMMENT '履约退出或违约终止时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_fulfillments_active_task` (`active_task_id`),
  KEY `idx_task_fulfillments_task_id` (`task_id`, `id`),
  KEY `idx_task_fulfillments_requester_status` (`requester_id`, `status`, `accepted_at`),
  KEY `idx_task_fulfillments_provider_status` (`provider_id`, `status`, `accepted_at`),
  KEY `idx_task_fulfillments_status_submitted` (`status`, `submitted_at`),
  CONSTRAINT `fk_task_fulfillments_task` FOREIGN KEY (`task_id`) REFERENCES `tasks` (`id`),
  CONSTRAINT `fk_task_fulfillments_requester` FOREIGN KEY (`requester_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_task_fulfillments_provider` FOREIGN KEY (`provider_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='单次接单履约记录';

CREATE TABLE `completion_proofs` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `fulfillment_id` BIGINT UNSIGNED NOT NULL COMMENT '所属单次履约ID',
  `submitter_id` BIGINT UNSIGNED NOT NULL COMMENT '提交接单者ID',
  `description` VARCHAR(1000) NOT NULL COMMENT '完成说明',
  `reject_reason` VARCHAR(300) NULL COMMENT '发布者驳回该凭证时的原因',
  `submitted_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `rejected_at` DATETIME NULL,
  PRIMARY KEY (`id`),
  KEY `idx_completion_proofs_fulfillment_time` (`fulfillment_id`, `submitted_at`, `id`),
  KEY `idx_completion_proofs_submitter` (`submitter_id`),
  CONSTRAINT `fk_completion_proofs_fulfillment` FOREIGN KEY (`fulfillment_id`) REFERENCES `task_fulfillments` (`id`),
  CONSTRAINT `fk_completion_proofs_submitter` FOREIGN KEY (`submitter_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='单次履约完成凭证';

CREATE TABLE `completion_proof_files` (
  `proof_id` BIGINT UNSIGNED NOT NULL,
  `file_id` BIGINT UNSIGNED NOT NULL,
  `sort_order` INT NOT NULL,
  PRIMARY KEY (`proof_id`, `file_id`),
  UNIQUE KEY `uk_completion_proof_files_order` (`proof_id`, `sort_order`),
  CONSTRAINT `fk_completion_proof_files_proof` FOREIGN KEY (`proof_id`) REFERENCES `completion_proofs` (`id`),
  CONSTRAINT `fk_completion_proof_files_file` FOREIGN KEY (`file_id`) REFERENCES `files` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='履约完成凭证图片';

CREATE TABLE `task_disputes` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `fulfillment_id` BIGINT UNSIGNED NOT NULL COMMENT '关联单次履约ID（每条履约至多一条）',
  `task_id` BIGINT UNSIGNED NOT NULL COMMENT '关联任务ID',
  `initiator_id` BIGINT UNSIGNED NOT NULL COMMENT '发起争议方用户ID',
  `initiator_role` ENUM('REQUESTER','PROVIDER') NOT NULL COMMENT '发起方角色',
  `reason` VARCHAR(500) NOT NULL COMMENT '争议原因描述',
  `status` ENUM('OPEN','RESOLVED') NOT NULL DEFAULT 'OPEN' COMMENT '争议单状态',
  `ruling` ENUM('FAVOR_PROVIDER','PROVIDER_BREACH','REQUESTER_BREACH_SETTLED','REQUESTER_BREACH_REFUNDED') NULL COMMENT '管理员终局裁决结论',
  `ruling_note` VARCHAR(500) NULL COMMENT '裁决说明',
  `handler_id` BIGINT UNSIGNED NULL COMMENT '裁决管理员ID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `handled_at` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_disputes_fulfillment` (`fulfillment_id`),
  KEY `idx_task_disputes_task` (`task_id`),
  KEY `idx_task_disputes_status_created` (`status`, `created_at`),
  CONSTRAINT `fk_task_disputes_fulfillment` FOREIGN KEY (`fulfillment_id`) REFERENCES `task_fulfillments` (`id`),
  CONSTRAINT `fk_task_disputes_task` FOREIGN KEY (`task_id`) REFERENCES `tasks` (`id`),
  CONSTRAINT `fk_task_disputes_initiator` FOREIGN KEY (`initiator_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_task_disputes_handler` FOREIGN KEY (`handler_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务内嵌履约争议单';

CREATE TABLE `task_dispute_files` (
  `dispute_id` BIGINT UNSIGNED NOT NULL,
  `uploader_id` BIGINT UNSIGNED NOT NULL,
  `file_id` BIGINT UNSIGNED NOT NULL,
  `note` VARCHAR(300) NULL COMMENT '举证图片补充说明',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`dispute_id`, `file_id`),
  KEY `idx_task_dispute_files_uploader` (`uploader_id`),
  CONSTRAINT `fk_task_dispute_files_dispute` FOREIGN KEY (`dispute_id`) REFERENCES `task_disputes` (`id`),
  CONSTRAINT `fk_task_dispute_files_uploader` FOREIGN KEY (`uploader_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_task_dispute_files_file` FOREIGN KEY (`file_id`) REFERENCES `files` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='争议双方补充举证截图';

CREATE TABLE `fulfillment_histories` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `fulfillment_id` BIGINT UNSIGNED NOT NULL COMMENT '所属单次履约ID',
  `operator_id` BIGINT UNSIGNED NULL,
  `event_type` ENUM('DIRECT_ACCEPTED','APPLICATION_ACCEPTED','PROOF_SUBMITTED','COMPLETION_REJECTED','COMPLETION_CONFIRMED','CONFIRMATION_TIMEOUT_COMPLETED','PROVIDER_WITHDRAWN','DISPUTE_OPENED','DISPUTE_EVIDENCE_ADDED','DISPUTE_RESOLVED') NOT NULL COMMENT '单次履约流转事件类型',
  `from_status` ENUM('IN_PROGRESS','PENDING_CONFIRMATION','DISPUTED','COMPLETED','DISPUTE_COMPLETED','WITHDRAWN','TERMINATED_PROVIDER_BREACH','TERMINATED_REQUESTER_BREACH') NULL COMMENT '变更前履约状态',
  `to_status` ENUM('IN_PROGRESS','PENDING_CONFIRMATION','DISPUTED','COMPLETED','DISPUTE_COMPLETED','WITHDRAWN','TERMINATED_PROVIDER_BREACH','TERMINATED_REQUESTER_BREACH') NOT NULL COMMENT '变更后履约状态',
  `note` VARCHAR(500) NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_fulfillment_histories_fulfillment_created` (`fulfillment_id`, `created_at`, `id`),
  CONSTRAINT `fk_fulfillment_histories_fulfillment` FOREIGN KEY (`fulfillment_id`) REFERENCES `task_fulfillments` (`id`),
  CONSTRAINT `fk_fulfillment_histories_operator` FOREIGN KEY (`operator_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='单次履约流转历史';

CREATE TABLE `reviews` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `fulfillment_id` BIGINT UNSIGNED NOT NULL COMMENT '被评价的单次履约ID',
  `task_id` BIGINT UNSIGNED NOT NULL COMMENT '关联任务ID（冗余便于查询）',
  `reviewer_id` BIGINT UNSIGNED NOT NULL COMMENT '评价者用户ID',
  `reviewee_id` BIGINT UNSIGNED NOT NULL COMMENT '被评价者用户ID',
  `reviewee_role` ENUM('REQUESTER','PROVIDER') NOT NULL COMMENT '被评价者在该次履约中承担的角色',
  `rating` TINYINT NOT NULL COMMENT '评分1-5星',
  `comment` VARCHAR(500) NULL COMMENT '评语（1-2星差评时必填）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_reviews_fulfillment_reviewer` (`fulfillment_id`, `reviewer_id`),
  KEY `idx_reviews_task` (`task_id`),
  KEY `idx_reviews_reviewee_role` (`reviewee_id`, `reviewee_role`, `created_at`),
  CONSTRAINT `fk_reviews_fulfillment` FOREIGN KEY (`fulfillment_id`) REFERENCES `task_fulfillments` (`id`),
  CONSTRAINT `fk_reviews_task` FOREIGN KEY (`task_id`) REFERENCES `tasks` (`id`),
  CONSTRAINT `fk_reviews_reviewer` FOREIGN KEY (`reviewer_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_reviews_reviewee` FOREIGN KEY (`reviewee_id`) REFERENCES `users` (`id`),
  CONSTRAINT `ck_reviews_rating` CHECK (`rating` BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='单次履约双向评价';

-- 6. 横切内容治理（事前审核工单 + 事后全站举报）

CREATE TABLE `content_review_tickets` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `target_type` ENUM('POST','TASK') NOT NULL COMMENT '待审对象类型',
  `target_id` BIGINT UNSIGNED NOT NULL COMMENT '待审对象ID',
  `author_id` BIGINT UNSIGNED NOT NULL COMMENT '内容作者ID',
  `text_snapshot` JSON NOT NULL COMMENT '提交送审时的不可变文字快照',
  `file_ids` JSON NULL COMMENT '提交送审时关联图片文件ID列表',
  `hit_reason` VARCHAR(500) NOT NULL COMMENT '命中的疑似敏感词及原因',
  `status` ENUM('PENDING','APPROVED','REJECTED','CANCELLED') NOT NULL DEFAULT 'PENDING' COMMENT '工单状态',
  `pending_target_key` VARCHAR(80) GENERATED ALWAYS AS (
    CASE WHEN `status` = 'PENDING' THEN CONCAT(`target_type`, ':', `target_id`) ELSE NULL END
  ) STORED COMMENT '同一对象至多一条待审工单约束列',
  `handler_id` BIGINT UNSIGNED NULL COMMENT '审核管理员ID',
  `decision_note` VARCHAR(300) NULL COMMENT '审核结论或拒绝原因',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `handled_at` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_content_review_tickets_pending` (`pending_target_key`),
  KEY `idx_content_review_tickets_status_created` (`status`, `created_at`),
  KEY `idx_content_review_tickets_target` (`target_type`, `target_id`),
  CONSTRAINT `fk_content_review_tickets_author` FOREIGN KEY (`author_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_content_review_tickets_handler` FOREIGN KEY (`handler_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='事前敏感内容人工审核工单';

CREATE TABLE `moderation_decisions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `target_type` ENUM('POST','REPLY','TASK','USER','MESSAGE') NOT NULL,
  `target_id` BIGINT UNSIGNED NOT NULL,
  `handler_id` BIGINT UNSIGNED NOT NULL,
  `action` ENUM('DISMISSED','PUNISHED') NOT NULL COMMENT '裁决动作',
  `severity` ENUM('MINOR','MODERATE','SEVERE') NULL COMMENT '处罚力度档位',
  `credit_deducted` INT NOT NULL DEFAULT 0 COMMENT '本次统一扣除的信用分绝对值',
  `target_user_id` BIGINT UNSIGNED NULL COMMENT '被处罚责任用户ID',
  `account_disabled` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否同步禁用账号',
  `decision_note` VARCHAR(500) NOT NULL COMMENT '处理结论说明',
  `handled_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_moderation_decisions_target` (`target_type`, `target_id`, `handled_at`),
  KEY `idx_moderation_decisions_handler` (`handler_id`),
  CONSTRAINT `fk_moderation_decisions_handler` FOREIGN KEY (`handler_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_moderation_decisions_target_user` FOREIGN KEY (`target_user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='事后举报治理裁决记录';

CREATE TABLE `reports` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `reporter_id` BIGINT UNSIGNED NOT NULL,
  `target_type` ENUM('POST','REPLY','TASK','USER','MESSAGE') NOT NULL,
  `target_id` BIGINT UNSIGNED NOT NULL,
  `target_owner_id` BIGINT UNSIGNED NULL COMMENT '建单时记录的目标内容作者/责任用户ID',
  `reason` VARCHAR(100) NOT NULL,
  `description` VARCHAR(1000) NULL,
  `evidence_snapshot` JSON NOT NULL COMMENT '建单时固化的不可变文字或私聊上下文快照',
  `evidence_file_ids` JSON NULL COMMENT '建单时固化的关联图片file_id列表',
  `status` ENUM('PENDING','DISMISSED','PUNISHED') NOT NULL DEFAULT 'PENDING',
  `moderation_decision_id` BIGINT UNSIGNED NULL COMMENT '合并结案关联的裁决记录ID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `handled_at` DATETIME NULL,
  PRIMARY KEY (`id`),
  KEY `idx_reports_reporter_created` (`reporter_id`, `created_at`),
  KEY `idx_reports_target_status` (`target_type`, `target_id`, `status`),
  KEY `idx_reports_status_created` (`status`, `created_at`),
  KEY `idx_reports_decision` (`moderation_decision_id`),
  CONSTRAINT `fk_reports_reporter` FOREIGN KEY (`reporter_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_reports_target_owner` FOREIGN KEY (`target_owner_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_reports_decision` FOREIGN KEY (`moderation_decision_id`) REFERENCES `moderation_decisions` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='全站用户举报记录';

-- 7. 全平台私聊、拉黑与站内通知

CREATE TABLE `conversations` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_a_id` BIGINT UNSIGNED NOT NULL COMMENT '较小用户ID',
  `user_b_id` BIGINT UNSIGNED NOT NULL COMMENT '较大用户ID',
  `last_message_id` BIGINT UNSIGNED NULL COMMENT '最新消息ID（仅用于列表预览）',
  `last_message_at` DATETIME NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_conversations_pair` (`user_a_id`, `user_b_id`),
  KEY `idx_conversations_user_a_last` (`user_a_id`, `last_message_at`),
  KEY `idx_conversations_user_b_last` (`user_b_id`, `last_message_at`),
  CONSTRAINT `fk_conversations_user_a` FOREIGN KEY (`user_a_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_conversations_user_b` FOREIGN KEY (`user_b_id`) REFERENCES `users` (`id`),
  CONSTRAINT `ck_conversations_user_order` CHECK (`user_a_id` < `user_b_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='全平台用户共享私聊会话';

CREATE TABLE `messages` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `conversation_id` BIGINT UNSIGNED NOT NULL,
  `sender_id` BIGINT UNSIGNED NOT NULL,
  `type` ENUM('TEXT','IMAGE') NOT NULL DEFAULT 'TEXT',
  `content` TEXT NOT NULL,
  `file_id` BIGINT UNSIGNED NULL,
  `context_type` ENUM('POST','TASK') NULL COMMENT '可选来源上下文类型',
  `context_id` BIGINT UNSIGNED NULL COMMENT '可选来源上下文ID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_messages_conversation_id` (`conversation_id`, `id`),
  KEY `idx_messages_sender` (`sender_id`),
  CONSTRAINT `fk_messages_conversation` FOREIGN KEY (`conversation_id`) REFERENCES `conversations` (`id`),
  CONSTRAINT `fk_messages_sender` FOREIGN KEY (`sender_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_messages_file` FOREIGN KEY (`file_id`) REFERENCES `files` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='私聊唯一消息记录';

CREATE TABLE `conversation_participants` (
  `conversation_id` BIGINT UNSIGNED NOT NULL,
  `user_id` BIGINT UNSIGNED NOT NULL,
  `last_read_message_id` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '当前用户已读水位线消息ID',
  `last_read_at` DATETIME NULL,
  PRIMARY KEY (`conversation_id`, `user_id`),
  KEY `idx_conversation_participants_user` (`user_id`, `conversation_id`),
  CONSTRAINT `fk_conversation_participants_conversation` FOREIGN KEY (`conversation_id`) REFERENCES `conversations` (`id`),
  CONSTRAINT `fk_conversation_participants_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='私聊参与者已读水位线';

CREATE TABLE `user_blocks` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `blocker_id` BIGINT UNSIGNED NOT NULL COMMENT '拉黑发起方用户ID',
  `blocked_id` BIGINT UNSIGNED NOT NULL COMMENT '被拉黑方用户ID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_blocks_pair` (`blocker_id`, `blocked_id`),
  KEY `idx_user_blocks_blocked` (`blocked_id`),
  CONSTRAINT `fk_user_blocks_blocker` FOREIGN KEY (`blocker_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_user_blocks_blocked` FOREIGN KEY (`blocked_id`) REFERENCES `users` (`id`),
  CONSTRAINT `ck_user_blocks_not_self` CHECK (`blocker_id` <> `blocked_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户拉黑关系';

CREATE TABLE `notifications` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `receiver_id` BIGINT UNSIGNED NOT NULL,
  `type` VARCHAR(64) NOT NULL COMMENT '通知类型枚举值',
  `title` VARCHAR(100) NOT NULL,
  `content` TEXT NOT NULL,
  `related_type` ENUM('USER','VERIFICATION','POST','TASK','FULFILLMENT','DISPUTE','REVIEW','REPORT','CONTENT_REVIEW') NOT NULL COMMENT '关联业务对象类型',
  `related_id` BIGINT UNSIGNED NULL COMMENT '关联业务对象ID',
  `read_at` DATETIME NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_notifications_receiver_created` (`receiver_id`, `created_at`, `id`),
  KEY `idx_notifications_receiver_read` (`receiver_id`, `read_at`),
  CONSTRAINT `fk_notifications_receiver` FOREIGN KEY (`receiver_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内通知记录';
