package com.projectmanagement.exception;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
@RestControllerAdvice
public class Errors {
 @ExceptionHandler(AccessDeniedException.class) @ResponseStatus(HttpStatus.FORBIDDEN)
 Map<String,String> denied(){return Map.of("message","Недостатньо прав доступу");}
 @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
 Map<String,String> invalid(IllegalArgumentException e){return Map.of("message",e.getMessage());}
 @ExceptionHandler(MethodArgumentNotValidException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
 Map<String,String> validation(){return Map.of("message","Перевірте обов’язкові поля та допустимі значення");}
 @ExceptionHandler(DataIntegrityViolationException.class) @ResponseStatus(HttpStatus.CONFLICT)
 Map<String,String> conflict(){return Map.of("message","Запис дублюється або порушує зв’язки даних");}
}
