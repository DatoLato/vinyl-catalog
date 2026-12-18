package github.datolato.vinylcrm.delivery.rest;

import github.datolato.vinylcrm.delivery.rest.dto.Dtos.ErrorResponse;
import github.datolato.vinylcrm.service.Exceptions;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Маппинг ошибок сервиса на HTTP-коды. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> invalid(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().isEmpty()
                ? "некорректный запрос"
                : e.getBindingResult().getFieldErrors().get(0).getDefaultMessage();
        return ResponseEntity.badRequest().body(new ErrorResponse(msg));
    }

    @ExceptionHandler(Exceptions.BadRequest.class)
    public ResponseEntity<ErrorResponse> badRequest(Exceptions.BadRequest e) {
        return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
    }

    @ExceptionHandler({Exceptions.NotFound.class, Exceptions.ReleaseNotFound.class})
    public ResponseEntity<ErrorResponse> notFound(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(e.getMessage()));
    }

    @ExceptionHandler(Exceptions.Unauthorized.class)
    public ResponseEntity<ErrorResponse> unauthorized(Exceptions.Unauthorized e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ErrorResponse(e.getMessage()));
    }

    @ExceptionHandler(Exceptions.LookupUnavailable.class)
    public ResponseEntity<ErrorResponse> lookupDown(Exceptions.LookupUnavailable e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(new ErrorResponse(e.getMessage()));
    }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<String> onDuplicate(DataIntegrityViolationException e) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
                         .body("копия с таким barcode уже существует");
  }
}
