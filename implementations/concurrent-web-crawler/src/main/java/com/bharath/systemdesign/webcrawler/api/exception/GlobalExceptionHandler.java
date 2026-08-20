package com.bharath.systemdesign.webcrawler.api.exception;
import com.bharath.systemdesign.webcrawler.api.dto.ApiError;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.List;
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log=LoggerFactory.getLogger(GlobalExceptionHandler.class);
    @ExceptionHandler(JobNotFoundException.class) ResponseEntity<ApiError> notFound(JobNotFoundException e){return response(HttpStatus.NOT_FOUND,e.getMessage(),List.of());}
    @ExceptionHandler({InvalidCrawlRequestException.class,HttpMessageNotReadableException.class,ConstraintViolationException.class}) ResponseEntity<ApiError> badRequest(Exception e){return response(HttpStatus.BAD_REQUEST,"Invalid request",List.of(safe(e.getMessage())));}
    @ExceptionHandler(MethodArgumentNotValidException.class) ResponseEntity<ApiError> validation(MethodArgumentNotValidException e){List<String> details=e.getBindingResult().getFieldErrors().stream().map(f->f.getField()+": "+f.getDefaultMessage()).toList();return response(HttpStatus.BAD_REQUEST,"Validation failed",details);}
    @ExceptionHandler(Exception.class) ResponseEntity<ApiError> internal(Exception e){log.error("Unhandled API error",e);return response(HttpStatus.INTERNAL_SERVER_ERROR,"Internal server error",List.of());}
    private ResponseEntity<ApiError> response(HttpStatus status,String message,List<String> details){return ResponseEntity.status(status).body(new ApiError(Instant.now(),status.value(),status.getReasonPhrase(),message,details));}
    private String safe(String value){return value==null?"Invalid request":value;}
}
