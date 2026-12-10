package com.holdesk;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.Map;
import java.util.TreeMap;
@RestControllerAdvice
public class GlobalExceptionHandler {
 public record ErrorResponse(int status,String code,String message,String path,Map<String,String> fieldErrors) {}
 @ExceptionHandler(ApiException.class)
 public ResponseEntity<ErrorResponse> api(ApiException e,HttpServletRequest request) { return response(e.status,e.code,e.getMessage(),request,Map.of()); }
 @ExceptionHandler(MethodArgumentNotValidException.class)
 public ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException e,HttpServletRequest request) {
  Map<String,String> fields=new TreeMap<>();
  e.getBindingResult().getFieldErrors().forEach(f -> fields.put(f.getField(),f.getDefaultMessage()));
  return response(HttpStatus.BAD_REQUEST,"VALIDATION_FAILED","Request validation failed",request,fields);
 }
 @ExceptionHandler({HttpMessageNotReadableException.class,MethodArgumentTypeMismatchException.class})
 public ResponseEntity<ErrorResponse> malformed(Exception e,HttpServletRequest request) { return response(HttpStatus.BAD_REQUEST,"MALFORMED_REQUEST","Invalid JSON or parameter value",request,Map.of()); }
 private ResponseEntity<ErrorResponse> response(HttpStatus status,String code,String message,HttpServletRequest request,Map<String,String> fields) { return ResponseEntity.status(status).body(new ErrorResponse(status.value(),code,message,request.getRequestURI(),fields)); }
}
