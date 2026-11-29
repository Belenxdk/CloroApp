package com.cloroapp;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class Errors {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String,String>> status(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(Map.of("error", error.getReason()));
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    ResponseEntity<Map<String,String>> conflict() {
        return ResponseEntity.status(409).body(Map.of("error", "El identificador está en uso o existe una relación incompatible"));
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String,String>> tooLarge() {
        return ResponseEntity.status(413).body(Map.of("error", "La evidencia excede el tamaño permitido"));
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentNotValidException.class,
                       HttpMessageNotReadableException.class})
    ResponseEntity<Map<String,String>> invalid(Exception error) {
        var message = error instanceof IllegalArgumentException ? error.getMessage() : "Solicitud inválida";
        return ResponseEntity.badRequest().body(Map.of("error", message == null ? "Solicitud inválida" : message));
    }
}
