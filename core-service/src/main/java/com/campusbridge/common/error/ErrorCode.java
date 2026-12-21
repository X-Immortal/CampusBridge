package com.campusbridge.common.error;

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
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "请求过于频繁，请稍后重试"),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "服务暂时不可用，请稍后重试"),
    LOGIN_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "登录尝试过多，请稍后重试"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "无权执行此操作"),
    CSRF_VALIDATION_FAILED(HttpStatus.FORBIDDEN, "请求校验失败，请刷新页面后重试"),
    AUTH_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "认证服务暂时不可用，请稍后重试"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "请求的资源不存在"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "该请求方式不受支持"),
    NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE, "无法提供所请求的响应格式"),
    REQUEST_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "请求内容过大"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "请求内容类型不受支持"),
    RESOURCE_CONFLICT(HttpStatus.CONFLICT, "信息已更新，请刷新后重试"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误"),
    ALREADY_CHECKED_IN_TODAY(HttpStatus.CONFLICT, "今日已签到"),
    APPLICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "接单申请不存在"),
    CONTENT_BLOCKED(HttpStatus.UNPROCESSABLE_ENTITY, "内容不符合平台规定，请修改后再提交"),
    CONVERSATION_BLOCKED(HttpStatus.FORBIDDEN, "暂时无法给这位同学发私信"),
    CONVERSATION_NOT_FOUND(HttpStatus.NOT_FOUND, "会话不存在"),
    DISPUTE_ALREADY_EXISTS(HttpStatus.CONFLICT, "这项任务已申请过平台介入"),
    DUPLICATE_REVIEW(HttpStatus.CONFLICT, "不能重复评价"),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "邮箱已注册"),
    EMAIL_CODE_DAILY_LIMIT_REACHED(HttpStatus.TOO_MANY_REQUESTS, "今日验证码发送次数已达上限"),
    EMAIL_CODE_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "验证码发送过于频繁，请稍后重试"),
    EMAIL_SEND_FAILED(HttpStatus.BAD_GATEWAY, "验证码邮件发送失败"),
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "文件不存在"),
    FILE_SAVE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "文件保存失败"),
    INSUFFICIENT_POINTS(HttpStatus.CONFLICT, "可用积分不足"),
    INVALID_EMAIL_CODE(HttpStatus.BAD_REQUEST, "验证码无效或已过期"),
    INVALID_REGISTRATION_TOKEN(HttpStatus.BAD_REQUEST, "验证已失效，请重新验证邮箱"),
    INVALID_PASSWORD_RESET_TOKEN(HttpStatus.BAD_REQUEST, "验证已失效，请重新验证邮箱"),
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "通知不存在"),
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "帖子不存在"),
    REPLY_NOT_FOUND(HttpStatus.NOT_FOUND, "回复不存在"),
    REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "举报不存在"),
    STUDENT_NUMBER_ALREADY_VERIFIED(HttpStatus.CONFLICT, "该学号或账号已经通过校园实名"),
    TASK_DEADLINE_EXPIRED(HttpStatus.CONFLICT, "任务已超过接单截止时间"),
    TASK_NOT_FOUND(HttpStatus.NOT_FOUND, "任务不存在"),
    TASK_STATE_CONFLICT(HttpStatus.CONFLICT, "任务状态已变更，请查看最新进度"),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "用户不存在"),
    VERIFICATION_CANCELLATION_NOT_ALLOWED(HttpStatus.CONFLICT, "无法撤回该申请，请刷新后核对实名状态"),
    VERIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "认证记录不存在"),
    VERIFICATION_REQUIRED(HttpStatus.FORBIDDEN, "请先完成校园实名"),
    VERIFICATION_SAVE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "认证申请保存失败"),
    VERIFICATION_SUBMISSION_NOT_ALLOWED(HttpStatus.CONFLICT, "你已提交过申请，请查看审核状态");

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
            case 429 -> RATE_LIMITED;
            case 503 -> SERVICE_UNAVAILABLE;
            default -> status.is5xxServerError() ? INTERNAL_ERROR : INVALID_REQUEST;
        };
    }
}
