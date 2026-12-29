package com.panda.common.handler;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import com.panda.common.exception.BusinessException;
import com.panda.common.result.CommonResult;
import com.panda.common.result.CommonResultCode;
import com.panda.framework.web.RequestExceptionEvent;
import org.springframework.beans.factory.annotation.Autowired;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * 全局异常捕获
 */
@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    private ApplicationEventPublisher applicationEventPublisher;

    @Autowired(required = false)
    public void setApplicationEventPublisher(ApplicationEventPublisher applicationEventPublisher) {
        this.applicationEventPublisher = applicationEventPublisher;
    }

    /**
     * 对应:<a href="https://sa-token.cc/doc.html#/fun/not-login-scene">https://sa-token.cc/doc.html#/fun/not-login-scene</a>
     */
    private static final Map<Integer, CommonResultCode> NOT_LOGIN_RESULT_CODE_MAP = Map.of(
            11011, CommonResultCode.UNAUTHORIZED,
            11012, CommonResultCode.UNAUTHORIZED,
            11013, CommonResultCode.UNAUTHORIZED,
            11014, CommonResultCode.REPLACED_ANOTHER_LOGIN,
            11015, CommonResultCode.REPLACED_ANOTHER_LOGIN,
            11016, CommonResultCode.UNAUTHORIZED,
            11017, CommonResultCode.UNAUTHORIZED
    );

    private static final String VALID_MESSAGE = "[校验异常]{}";

    /**
     * 业务异常
     *
     * @param bizException 异常对象
     * @return {@link CommonResult} 统一返回结果
     */
    @ResponseBody
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<CommonResult<Object>> handleBizException(@NonNull BusinessException bizException) {
        log.warn("[业务异常]{}", bizException.getMessage());
        if (Integer.valueOf(HttpStatus.UNAUTHORIZED.value()).equals(bizException.getCode())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(CommonResult.failure(CommonResultCode.UNAUTHORIZED.getCode(), bizException.getMessage()));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.failure(CommonResultCode.BAD_REQUEST.getCode(), bizException.getMessage()));
    }

    /**
     * 处理未匹配的接口或静态资源请求，避免被通用异常处理器错误映射为 500。
     */
    @ResponseBody
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<CommonResult<Object>> handleNoHandlerFoundException(
            @NonNull NoHandlerFoundException exception) {
        return notFoundResponse(exception);
    }

    @ResponseBody
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<CommonResult<Object>> handleNoResourceFoundException(
            @NonNull NoResourceFoundException exception) {
        return notFoundResponse(exception);
    }

    private ResponseEntity<CommonResult<Object>> notFoundResponse(Exception exception) {
        log.debug("[资源不存在]{}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(CommonResult.failure(CommonResultCode.NOT_FOUND));
    }

    /**
     * 全局异常
     *
     * @param exception 异常信息
     * @return {@link CommonResult} 统一返回结果
     */
    @ResponseBody
    @ExceptionHandler(value = Exception.class)
    public ResponseEntity<CommonResult<Object>> handleException(@NonNull Exception exception) {
        // Some Spring MVC resolution paths select this broad handler for framework 404 exceptions.
        // Preserve the external HTTP contract even when the specific @ExceptionHandler is bypassed.
        if (exception instanceof NoHandlerFoundException || exception instanceof NoResourceFoundException) {
            return notFoundResponse(exception);
        }
        if (applicationEventPublisher != null) {
            try {
                applicationEventPublisher.publishEvent(new RequestExceptionEvent(exception));
            } catch (RuntimeException captureFailure) {
                log.warn("异常审计采集失败: {}", captureFailure.getClass().getSimpleName());
            }
        }
        log.error("[系统异常]{}", exception.getMessage(), exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(CommonResult.failure(CommonResultCode.INTERNAL_SERVER_ERROR));
    }

    /**
     * 用户未登录异常
     *
     * @param notLoginException 异常对象
     * @return {@link CommonResult} 统一返回结果
     */
    @ResponseBody
    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<CommonResult<Object>> handleNotLoginException(@NonNull NotLoginException notLoginException) {
        // token 过期/未登录属于日常流量，WARN 且不打堆栈，避免冲刷 error.log
        log.warn("[未登录异常] type: {}", notLoginException.getType());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(CommonResult.failure(
                NOT_LOGIN_RESULT_CODE_MAP.getOrDefault(notLoginException.getCode(), CommonResultCode.UNAUTHORIZED)));
    }

    /**
     * 处理请求体不可读异常（客户端发送了非法 JSON 等）。
     * 属于客户端错误，WARN 且不打堆栈，不进系统异常统计。
     */
    @ResponseBody
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<CommonResult<Object>> handleHttpMessageNotReadableException(@NonNull HttpMessageNotReadableException exception) {
        log.warn("[请求体解析失败]{}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.failure(CommonResultCode.BAD_REQUEST.getCode(), "请求体格式错误"));
    }

    /**
     * 无权限异常
     * 注意: 详细的日志记录和异常处理已由 ApiLogAspect 统一处理
     *
     * @param notPermissionException 异常对象
     * @return {@link CommonResult} 统一返回结果
     */
    @ResponseBody
    @ExceptionHandler(NotPermissionException.class)
    public ResponseEntity<CommonResult<Object>> handleNotPermissionException(@NonNull NotPermissionException notPermissionException) {
        // 简化异常处理，详细日志记录由切面处理
        log.warn("[权限异常] 权限码: {}", notPermissionException.getPermission());
        
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(CommonResult.failure(CommonResultCode.FORBIDDEN.getCode(), 
                        "权限不足：" + notPermissionException.getPermission()));
    }

    /**
     * 处理文件上传超限异常（spring.servlet.multipart.max-file-size / max-request-size）。
     * 文案按实际配置的上限动态生成，避免与配置文件脱节。
     */
    @ResponseBody
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<CommonResult<Object>> maxUploadSizeExceededExceptionHandler(@NonNull MaxUploadSizeExceededException exception) {
        log.warn("[文件上传超限]{}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.failure(CommonResultCode.BAD_REQUEST.getCode(), uploadLimitMessage(exception)));
    }

    /**
     * 处理其余 multipart 解析失败（客户端中断、格式损坏等），避免落到兜底 500。
     */
    @ResponseBody
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<CommonResult<Object>> multipartExceptionHandler(@NonNull MultipartException exception) {
        log.warn("[multipart 解析失败]{}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.failure(CommonResultCode.BAD_REQUEST.getCode(), "上传请求解析失败，请重试"));
    }

    private String uploadLimitMessage(MaxUploadSizeExceededException exception) {
        long maxUploadSize = exception.getMaxUploadSize();
        if (maxUploadSize > 0) {
            long limitMb = Math.max(1L, Math.round(maxUploadSize / (1024.0 * 1024.0)));
            return "上传文件大小超过限制（最大 " + limitMb + "MB）";
        }
        return "上传文件大小超过限制";
    }

    /**
     * 处理 BindException
     * 说明：当使用 @Valid 注解验证 @ModelAttribute 参数或表单数据（非 @RequestBody）失败时抛出此异常
     *
     * @param bindException 异常信息
     * @return {@link CommonResult }<{@link Object }> 统一返回结果
     */
    @ResponseBody
    @ExceptionHandler(value = BindException.class)
    public ResponseEntity<CommonResult<Object>> bindExceptionHandler(@NonNull BindException bindException) {
        String message = bindException.getAllErrors().stream().map(DefaultMessageSourceResolvable::getDefaultMessage)
                .collect(Collectors.joining(","));
        log.warn(VALID_MESSAGE, message);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.failure(CommonResultCode.BAD_REQUEST.getCode(), message));
    }

    /**
     * 处理 MethodArgumentNotValidException
     * 说明：当使用 @Valid 注解验证 @RequestBody 参数失败时抛出此异常
     *
     * @param methodArgumentNotValidException 异常信息
     * @return {@link CommonResult }<{@link Object }> 统一返回结果
     */
    @ResponseBody
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<CommonResult<Object>> methodArgumentNotValidExceptionHandler(@NonNull MethodArgumentNotValidException methodArgumentNotValidException) {
        String message = methodArgumentNotValidException.getBindingResult().getAllErrors().stream()
                .map(DefaultMessageSourceResolvable::getDefaultMessage).collect(Collectors.joining(","));
        log.warn(VALID_MESSAGE, message);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.failure(CommonResultCode.BAD_REQUEST.getCode(), message));
    }

    /**
     * 处理 ConstraintViolationException
     * 说明：当使用 @Validated 注解验证方法参数（如 @RequestParam、@PathVariable）失败时抛出此异常
     *
     * @param constraintViolationException 异常信息
     * @return {@link CommonResult }<{@link Object }> 统一返回结果
     */
    @ResponseBody
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<CommonResult<Object>> constraintViolationExceptionHandler(@NonNull ConstraintViolationException constraintViolationException) {
        String message = constraintViolationException.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage).collect(Collectors.joining(","));
        log.warn(VALID_MESSAGE, message);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.failure(CommonResultCode.BAD_REQUEST.getCode(), message));
    }
}
