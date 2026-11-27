package com.haksapick.common;

import com.haksapick.auth.*;
import com.haksapick.notice.*;
import com.haksapick.notification.*;


import jakarta.validation.ConstraintViolationException;
import org.springframework.core.MethodParameter;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.server.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.ErrorResponse;

@RestControllerAdvice
public class ApiResponses implements ResponseBodyAdvice<Object> {
    private final ApiResponseAdapter adapter;
    public ApiResponses(ApiResponseAdapter adapter) { this.adapter = adapter; }
    public boolean supports(MethodParameter method, Class<? extends HttpMessageConverter<?>> converter) {
        return !method.getContainingClass().equals(ApiResponses.class)
            && !SseEmitter.class.equals(method.getParameterType());
    }
    public Object beforeBodyWrite(Object body, MethodParameter method, MediaType media,
            Class<? extends HttpMessageConverter<?>> converter, ServerHttpRequest request, ServerHttpResponse response) {
        if (MediaType.TEXT_EVENT_STREAM.includes(media) || body instanceof SseEmitter) return body;
        return adapter.success(body);
    }
    // A disconnected SSE client cannot receive an additional JSON error body.
    @ExceptionHandler(org.springframework.web.context.request.async.AsyncRequestNotUsableException.class)
    public void disconnected(org.springframework.web.context.request.async.AsyncRequestNotUsableException failure,
                             jakarta.servlet.http.HttpServletResponse response) {
        // Spring marks a void handler with a servlet response parameter as handled.
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> error(Exception failure,jakarta.servlet.http.HttpServletRequest request,
                                        jakarta.servlet.http.HttpServletResponse response) {
        if (response.isCommitted()) return null;
        String path=request.getServletPath();
        if(path==null || path.isEmpty())path=request.getRequestURI();
        boolean preferenceWrite="POST".equals(request.getMethod()) &&
            (path.endsWith("/api/tools/haksapick/preferences/profile")
                || path.matches(".*/api/tools/haksapick/proposals/[^/]+/approve"));
        HttpStatusCode status = failure instanceof ErrorResponse error ? error.getStatusCode()
            : preferenceWrite && (failure instanceof org.springframework.orm.ObjectOptimisticLockingFailureException
                || failure instanceof org.springframework.dao.DataIntegrityViolationException) ? HttpStatus.CONFLICT
            : failure instanceof ConstraintViolationException
                || failure instanceof org.springframework.beans.TypeMismatchException
                || failure instanceof HttpMessageNotReadableException ? HttpStatus.BAD_REQUEST : HttpStatus.INTERNAL_SERVER_ERROR;
        String code = switch (status.value()) {
            case 400 -> "INVALID_REQUEST"; case 401 -> "UNAUTHORIZED"; case 403 -> "FORBIDDEN";
            case 404 -> "NOT_FOUND"; case 405 -> "METHOD_NOT_ALLOWED"; case 409 -> "CONFLICT";
            case 413 -> "PAYLOAD_TOO_LARGE"; case 429 -> "RATE_LIMITED"; case 502,503 -> "SERVICE_UNAVAILABLE"; default -> "INTERNAL_ERROR";
        };
        String message = switch (status.value()) {
            case 400 -> "The request is invalid."; case 401 -> "A valid Bearer token is required.";
            case 403 -> "Access is denied."; case 404 -> "The requested resource was not found.";
            case 405 -> "The method is not allowed."; case 409 -> "The current state has changed or the operation is unavailable.";
            case 413 -> "The request is too large."; case 429 -> "Too many requests."; case 502,503 -> "The service is temporarily unavailable."; default -> "An internal error occurred.";
        };
        var responseBuilder=ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON);
        if(status.value()==429 && failure instanceof ResponseStatusException rejected) {
            String reason=rejected.getReason();
            if(reason!=null && java.util.Set.of("daily_call_limit","daily_cost_limit","local_session_budget").contains(reason))
                responseBuilder.header("X-HaksaPick-Limit-Reason",reason);
        }
        return responseBuilder.body(adapter.error(code, message));
    }
}
