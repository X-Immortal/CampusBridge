CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, password_hash VARCHAR(255) NOT NULL,
    email VARCHAR(120) NOT NULL, role VARCHAR(20), enabled INT,
    disabled_until TIMESTAMP, disabled_reason VARCHAR(200),
    created_at TIMESTAMP, updated_at TIMESTAMP
);

CREATE TABLE user_profiles (
    user_id BIGINT PRIMARY KEY, nickname VARCHAR(50), avatar_file_id BIGINT
);

CREATE TABLE posts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, author_id BIGINT,
    title VARCHAR(100), content TEXT, status VARCHAR(30), comments_closed BOOLEAN DEFAULT FALSE,
    reply_count INT, like_count INT, mark_count INT,
    created_at TIMESTAMP, updated_at TIMESTAMP
);

CREATE TABLE post_tags (post_id BIGINT, tag VARCHAR(20), slot INT);
CREATE TABLE post_files (post_id BIGINT, file_id BIGINT, sort_order INT);

CREATE TABLE files (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, uploader_id BIGINT, purpose VARCHAR(30),
    relative_path VARCHAR(500), file_name VARCHAR(255), content_type VARCHAR(100), size BIGINT
);

CREATE TABLE post_interactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT,
    target_type VARCHAR(20), target_id BIGINT, type VARCHAR(20)
);

CREATE TABLE user_follows (follower_id BIGINT, followee_id BIGINT);

CREATE TABLE tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, requester_id BIGINT, category VARCHAR(30),
    matching_mode VARCHAR(20), title VARCHAR(100), description TEXT, status VARCHAR(30),
    campus VARCHAR(50), location VARCHAR(120), delivery_location VARCHAR(120),
    completion_standard VARCHAR(500),
    reward_type VARCHAR(30), reward_description VARCHAR(200), reward_amount INT,
    deadline TIMESTAMP, delivery_deadline TIMESTAMP, provider_id BIGINT,
    accepted_at TIMESTAMP, cancelled_at TIMESTAMP, cancellation_reason VARCHAR(40),
    created_at TIMESTAMP, updated_at TIMESTAMP
);
