package HookRelay.Exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public record ApiErrorResponse(
            String errorId,
            String timestamp,
            int status,
            String error,
            String message
    ) {
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse handleIllegalArgument(IllegalArgumentException ex) {
        String errorId = "err_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        log.warn("[{}] Bad request: {}", errorId, ex.getMessage());

        return new ApiErrorResponse(
                errorId,
                Instant.now().toString(),
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                ex.getMessage()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse handleValidation(MethodArgumentNotValidException ex) {
        String errorId = "err_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .orElse("Validation failed");

        log.warn("[{}] Validation failed: {}", errorId, message);

        return new ApiErrorResponse(
                errorId,
                Instant.now().toString(),
                HttpStatus.BAD_REQUEST.value(),
                "Validation Failed",
                message
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiErrorResponse handleDataIntegrity(DataIntegrityViolationException ex) {
        String errorId = "err_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        log.warn("[{}] Data integrity violation: {}", errorId, ex.getMostSpecificCause().getMessage());

        return new ApiErrorResponse(
                errorId,
                Instant.now().toString(),
                HttpStatus.CONFLICT.value(),
                "Conflict",
                "Duplicate or conflicting resource"
        );
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiErrorResponse handleUnexpected(Exception ex) {
        String errorId = "err_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        log.error("[{}] Unexpected error", errorId, ex);

        return new ApiErrorResponse(
                errorId,
                Instant.now().toString(),
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Internal Server Error",
                "An unexpected error occurred"
        );
    }
}