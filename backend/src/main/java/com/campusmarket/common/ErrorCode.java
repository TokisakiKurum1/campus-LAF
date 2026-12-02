package com.campusmarket.common;

import org.springframework.http.HttpStatus;

/**
 * 错误码枚举，与 docs/02-架构.md 5.2 表一一对应。
 *
 * <p>新增错误码必须先登记到架构文档，再改这里；两处不一致视为缺陷。</p>
 */
public enum ErrorCode {

    SUCCESS(0, "成功", HttpStatus.OK),

    VALIDATION_FAILED(40001, "参数校验失败", HttpStatus.BAD_REQUEST),

    UNAUTHORIZED(40101, "未登录或令牌缺失", HttpStatus.UNAUTHORIZED),
    TOKEN_EXPIRED(40102, "令牌已过期", HttpStatus.UNAUTHORIZED),
    TOKEN_INVALID(40103, "令牌无效", HttpStatus.UNAUTHORIZED),
    LOGIN_FAILED(40104, "学号或密码错误", HttpStatus.UNAUTHORIZED),
    NOT_VERIFIED(40105, "账号未通过学校统一认证", HttpStatus.UNAUTHORIZED),

    FORBIDDEN(40301, "无权限", HttpStatus.FORBIDDEN),
    ACCOUNT_DISABLED(40302, "账号已被禁用", HttpStatus.FORBIDDEN),

    NOT_FOUND(40401, "资源不存在", HttpStatus.NOT_FOUND),

    STATE_CONFLICT(40901, "状态冲突", HttpStatus.CONFLICT),
    OPTIMISTIC_LOCK(40902, "并发冲突", HttpStatus.CONFLICT),
    DUPLICATE(40903, "数据已存在", HttpStatus.CONFLICT),

    PAYLOAD_TOO_LARGE(41301, "请求体过大", HttpStatus.PAYLOAD_TOO_LARGE),

    TOO_MANY_REQUESTS(42901, "请求过于频繁", HttpStatus.TOO_MANY_REQUESTS),

    SYSTEM_ERROR(50001, "服务器内部错误", HttpStatus.INTERNAL_SERVER_ERROR),
    DATABASE_ERROR(50002, "数据库异常", HttpStatus.INTERNAL_SERVER_ERROR),

    AUTH_PROVIDER_FAILED(10001, "学校统一认证失败", HttpStatus.BAD_REQUEST),
    PUBLISH_RATE_LIMITED(10002, "发布过于频繁", HttpStatus.TOO_MANY_REQUESTS),
    CLAIM_LIMIT_REACHED(10003, "认领次数已达上限", HttpStatus.BAD_REQUEST),
    CLAIM_COOLDOWN(10004, "冷却期内不可申请", HttpStatus.BAD_REQUEST),
    ITEM_EXPIRED(10005, "信息已过期或已关闭", HttpStatus.CONFLICT),
    CLAIM_STATE_INVALID(10006, "认领单状态不允许该操作", HttpStatus.CONFLICT),
    NOT_OWNER(10007, "非本人操作", HttpStatus.FORBIDDEN),
    IMAGE_LIMIT_EXCEEDED(10008, "图片超出限制", HttpStatus.BAD_REQUEST);

    private final int code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(int code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}
