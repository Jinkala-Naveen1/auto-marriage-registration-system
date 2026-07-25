package com.automarriage;

import java.time.Instant;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
class ApiErrors {
  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<Map<String,Object>> status(ResponseStatusException e) {
    return ResponseEntity.status(e.getStatusCode()).body(Map.of(
        "code",e.getStatusCode().toString(),
        "message",e.getReason()==null?"Request failed":e.getReason(),
        "timestamp",Instant.now().toString()));
  }
}
