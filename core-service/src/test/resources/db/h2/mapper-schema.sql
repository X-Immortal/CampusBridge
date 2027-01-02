CREATE TABLE users (
    id BINARY(16) PRIMARY KEY, password_hash VARCHAR(255) NOT NULL,
    email VARCHAR(120) NOT NULL, role VARCHAR(20), enabled INT,
    disabled_until TIMESTAMP, disabled_reason VARCHAR(200),
    created_at TIMESTAMP, updated_at TIMESTAMP
);

CREATE TABLE user_profiles (
    id BINARY(16) PRIMARY KEY, user_id BINARY(16) NOT NULL UNIQUE, nickname VARCHAR(50), avatar_file_id BINARY(16)
);

CREATE TABLE posts (
    id BINARY(16) PRIMARY KEY, author_id BINARY(16),
    title VARCHAR(100), content TEXT, status VARCHAR(30), comments_closed BOOLEAN DEFAULT FALSE,
    reply_count INT, like_count INT, mark_count INT,
    created_at TIMESTAMP, updated_at TIMESTAMP
);

CREATE TABLE post_tags (post_id BINARY(16), tag VARCHAR(20), slot INT);
CREATE TABLE post_files (post_id BINARY(16), file_id BINARY(16), sort_order INT);

CREATE TABLE files (
    id BINARY(16) PRIMARY KEY, uploader_id BINARY(16), purpose VARCHAR(30),
    relative_path VARCHAR(500), file_name VARCHAR(255), content_type VARCHAR(100), size BIGINT
);

CREATE TABLE post_interactions (
    id BINARY(16) PRIMARY KEY, user_id BINARY(16),
    target_type VARCHAR(20), target_id BINARY(16), type VARCHAR(20)
);

CREATE TABLE user_follows (follower_id BINARY(16), followee_id BINARY(16));

CREATE TABLE tasks (
    id BINARY(16) PRIMARY KEY, requester_id BINARY(16), category VARCHAR(30),
    matching_mode VARCHAR(20), title VARCHAR(100), description TEXT, status VARCHAR(30),
    campus VARCHAR(50), location VARCHAR(120), delivery_location VARCHAR(120),
    completion_standard VARCHAR(500),
    reward_type VARCHAR(30), reward_description VARCHAR(200), reward_amount INT,
    deadline TIMESTAMP, delivery_deadline TIMESTAMP, provider_id BINARY(16),
    accepted_at TIMESTAMP, cancelled_at TIMESTAMP, cancellation_reason VARCHAR(40),
    created_at TIMESTAMP, updated_at TIMESTAMP
);
