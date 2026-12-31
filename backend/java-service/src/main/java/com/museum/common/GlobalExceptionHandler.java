package com.museum.common;

import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.io.IOException;

/** 错误统一返回 {code, message} */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    public record ErrorBody(String code, String message) {
    }

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Object> business(BizException e) {
        return error(e.getStatus(), e.getCode(), e.getMessage());
    }

    // 流式回答时游客中途关掉对话：响应已经发出一部分，不算服务器错误
    @ExceptionHandler(IOException.class)
    public ResponseEntity<Object> io(IOException e, HttpServletResponse response) {
        return response.isCommitted() ? null : unexpected(e);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> unexpected(Exception e) {
        log.error("请求处理失败", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "SERVER_ERROR", "服务器出错了，请稍后再试");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        var field = e.getBindingResult().getFieldError();
        return error(HttpStatus.BAD_REQUEST, "BAD_PARAM", field == null ? "请求参数错误" : field.getDefaultMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e, HttpHeaders headers,
                                                                          HttpStatusCode status, WebRequest request) {
        return error(HttpStatus.BAD_REQUEST, "FILE_TOO_LARGE", "图片不能超过 5MB");
    }

    // 客户端已断开，没有响应可写
    @Override
    protected ResponseEntity<Object> handleAsyncRequestNotUsableException(AsyncRequestNotUsableException e, WebRequest request) {
        return null;
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
                                                             HttpStatusCode status, WebRequest request) {
        if (status.value() == 404) return error(status, "NOT_FOUND", "接口或资源不存在");
        if (status.is4xxClientError()) return error(status, "BAD_PARAM", "请求参数错误");
        log.error("请求处理失败", e);
        return error(status, "SERVER_ERROR", "服务器出错了，请稍后再试");
    }

    private ResponseEntity<Object> error(HttpStatusCode status, String code, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(new ErrorBody(code, message));
    }
}
