ALTER TABLE user_profiles
    ADD CONSTRAINT ck_user_profiles_campus CHECK (campus IN ('仙林', '鼓楼', '浦口', '苏州'));

ALTER TABLE task_drafts
    ADD CONSTRAINT ck_task_drafts_campus CHECK (campus IN ('仙林', '鼓楼', '浦口', '苏州'));

ALTER TABLE tasks
    ADD CONSTRAINT ck_tasks_campus CHECK (campus IN ('仙林', '鼓楼', '浦口', '苏州'));
