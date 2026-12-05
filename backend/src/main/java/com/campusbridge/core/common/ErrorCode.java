package com.campusbridge.core.common;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "请求参数错误"),
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "请检查填写内容"),
    AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "请登录后再操作"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "邮箱或密码错误"),
    LOGIN_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "登录尝试过于频繁，请稍后重试"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "无权执行此操作"),
    CSRF_VALIDATION_FAILED(HttpStatus.FORBIDDEN, "请求校验失败，请刷新页面后重试"),
    AUTH_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "认证服务暂时不可用，请稍后重试"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "请求的资源不存在"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "该请求方式不受支持"),
    NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE, "无法提供所请求的响应格式"),
    REQUEST_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "请求内容过大"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "请求内容类型不受支持"),
    RESOURCE_CONFLICT(HttpStatus.CONFLICT, "资源状态冲突"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误"),
    ALREADY_APPLIED(HttpStatus.CONFLICT, "已申请过该任务"),
    ALREADY_CHECKED_IN_TODAY(HttpStatus.CONFLICT, "今日已签到"),
    APPLICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "接单申请不存在"),
    COMPLETION_PROOF_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, "需要提交完成凭证"),
    CONTENT_BLOCKED(HttpStatus.UNPROCESSABLE_ENTITY, "内容命中平台规则，已拦截"),
    CONVERSATION_BLOCKED(HttpStatus.FORBIDDEN, "双方存在拉黑关系，无法继续沟通"),
    CONVERSATION_NOT_FOUND(HttpStatus.NOT_FOUND, "会话不存在"),
    CONVERSATION_NOT_REPLYABLE(HttpStatus.FORBIDDEN, "该会话不可回复"),
    DISPUTE_ALREADY_EXISTS(HttpStatus.CONFLICT, "该次履约已有争议"),
    DUPLICATE_REVIEW(HttpStatus.CONFLICT, "不能重复评价"),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "邮箱已注册"),
    EMAIL_CODE_DAILY_LIMIT_REACHED(HttpStatus.TOO_MANY_REQUESTS, "今日验证码发送次数已达上限"),
    EMAIL_CODE_EXPIRED(HttpStatus.BAD_REQUEST, "验证码已过期"),
    EMAIL_CODE_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "验证码发送过于频繁，请稍后重试"),
    EMAIL_SEND_FAILED(HttpStatus.BAD_GATEWAY, "验证码邮件发送失败"),
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "文件不存在"),
    FILE_SAVE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "文件保存失败"),
    INSUFFICIENT_POINTS(HttpStatus.CONFLICT, "可用或冻结积分不足"),
    INVALID_ATTACHMENT(HttpStatus.BAD_REQUEST, "附件无效或无权使用"),
    INVALID_EMAIL_CODE(HttpStatus.BAD_REQUEST, "验证码无效或已过期"),
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "通知不存在"),
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "帖子不存在"),
    REPLY_NOT_FOUND(HttpStatus.NOT_FOUND, "回复不存在"),
    REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "举报不存在"),
    STUDENT_NUMBER_ALREADY_VERIFIED(HttpStatus.CONFLICT, "学号或账号已有通过的认证"),
    TASK_ALREADY_ACCEPTED(HttpStatus.CONFLICT, "任务已选择帮助者"),
    TASK_DEADLINE_EXPIRED(HttpStatus.CONFLICT, "任务已超过接单截止时间"),
    TASK_NOT_FOUND(HttpStatus.NOT_FOUND, "任务不存在"),
    TASK_STATE_CONFLICT(HttpStatus.CONFLICT, "任务状态流转不合法"),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "用户不存在"),
    VERIFICATION_CANCELLATION_NOT_ALLOWED(HttpStatus.CONFLICT, "仅可撤回待审的认证申请"),
    VERIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "认证记录不存在"),
    VERIFICATION_NOT_PENDING(HttpStatus.CONFLICT, "当前没有待验证的邮箱认证"),
    VERIFICATION_REQUIRED(HttpStatus.FORBIDDEN, "用户未完成校内认证"),
    VERIFICATION_SAVE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "认证申请保存失败"),
    VERIFICATION_SUBMISSION_NOT_ALLOWED(HttpStatus.CONFLICT, "已有待审或通过的认证");

    private final HttpStatus httpStatus;
    private final String defaultMessage;

    public String getCode() {
        return name();
    }

    public static ErrorCode fromHttpStatus(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> INVALID_REQUEST;
            case 401 -> AUTHENTICATION_REQUIRED;
            case 403 -> ACCESS_DENIED;
            case 404 -> RESOURCE_NOT_FOUND;
            case 405 -> METHOD_NOT_ALLOWED;
            case 406 -> NOT_ACCEPTABLE;
            case 409 -> RESOURCE_CONFLICT;
            case 413 -> REQUEST_TOO_LARGE;
            case 415 -> UNSUPPORTED_MEDIA_TYPE;
            case 429 -> LOGIN_RATE_LIMITED;
            case 503 -> AUTH_SERVICE_UNAVAILABLE;
            default -> status.is5xxServerError() ? INTERNAL_ERROR : INVALID_REQUEST;
        };
    }
}
