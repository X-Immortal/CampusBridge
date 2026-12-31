\getenv app_password AGENT_POSTGRES_PASSWORD
CREATE ROLE campusbridge_agent LOGIN PASSWORD :'app_password';
CREATE EXTENSION IF NOT EXISTS vector;
GRANT CONNECT ON DATABASE campusbridge_agent TO campusbridge_agent;
GRANT USAGE, CREATE ON SCHEMA public TO campusbridge_agent;
