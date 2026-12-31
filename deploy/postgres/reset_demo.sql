-- 仅重建助手账号在专用库中创建的表，保留管理员安装的扩展。
SELECT 'DROP TABLE ' || string_agg(format('%I.%I', schemaname, tablename), ', ')
FROM pg_tables
WHERE current_database() = 'campusbridge_agent'
  AND schemaname = 'public'
  AND tableowner = current_user
\gexec
