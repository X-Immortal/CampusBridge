package com.campusbridge.common.error;

public class RecruitmentExpiredException extends BusinessException {
    public RecruitmentExpiredException() {
        super(ErrorCode.TASK_DEADLINE_EXPIRED);
    }
}
