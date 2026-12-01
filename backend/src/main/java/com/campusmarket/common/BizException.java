package com.campusmarket.common;

/**
 * 业务异常：只有"可预期的业务失败"才抛它，由 {@link GlobalExceptionHandler} 统一转换。
 *
 * <p>Controller 不 try-catch 业务异常；技术异常不要包成 BizException，交给兜底处理。</p>
 */
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;

    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
