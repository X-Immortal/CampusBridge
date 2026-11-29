-- 演示用户：已通过校园认证，可以直接发布任务。
-- 真实环境下由注册 + 认证流程产生，这里只是让 M1 的现场演示不依赖外部服务。

INSERT INTO users (username, password_hash, email, role, enabled)
VALUES ('demo_student', '$2a$10$9np3w/XWv3K9KeiE9Spm4.OfH4S92EGN8A3jhOIetisF8QD5YOSeC', 'demo@example.edu.cn', 'USER', 1);

INSERT INTO user_profiles (user_id, nickname, campus, college)
VALUES (1, '演示同学', '主校区', '软件工程学院');

INSERT INTO campus_verifications (
  user_id, method, real_name_cipher, student_number_cipher, student_number_hash,
  school, department, status, created_at, reviewed_at
) VALUES (
  1, 'CAMPUS_EMAIL', 'encrypted-name', 'encrypted-number', 'demo-student-number-hash',
  '示例大学', '软件工程学院', 'VERIFIED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

-- 未通过校园认证的演示用户：用于评测与回归验证未认证用户的权限拒绝边界。
INSERT INTO users (id, username, password_hash, email, role, enabled)
VALUES (999, 'demo_unverified', '$2a$10$9np3w/XWv3K9KeiE9Spm4.OfH4S92EGN8A3jhOIetisF8QD5YOSeC', 'unverified@example.edu.cn', 'USER', 1);

INSERT INTO user_profiles (user_id, nickname, campus, college)
VALUES (999, '未认证演示同学', '主校区', '软件工程学院');
