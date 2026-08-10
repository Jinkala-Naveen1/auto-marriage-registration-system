package com.automarriage;

import com.automarriage.api.ApplicationResponse;
import com.automarriage.api.ApplicationSummary;
import com.automarriage.api.ApiError;
import com.automarriage.auth.AuthenticationResolver;
import com.automarriage.draft.ApplicationDraft;
import com.automarriage.submission.InvalidIdempotencyKeyException;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
@CrossOrigin
class ApiController {
  private final Store store;
  private final AuthenticationResolver authenticationResolver;
  ApiController(Store store, AuthenticationResolver authenticationResolver) {
    this.store = store;
    this.authenticationResolver = authenticationResolver;
  }

  @PostMapping("/applications")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Draft created"),
      @ApiResponse(responseCode = "400", description = "Invalid draft",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "409", description = "Unsupported draft schema",
          content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  ApplicationResponse create(HttpServletRequest request,@RequestBody ApplicationDraft body) {
    return store.create(user(request),body);
  }
  @GetMapping("/applications/mine")
  List<ApplicationSummary> mine(HttpServletRequest request) { return store.mine(user(request)); }
  @GetMapping("/applications/{id}")
  ApplicationResponse get(HttpServletRequest request,@PathVariable String id) { return store.get(user(request),id); }
  @PutMapping("/applications/{id}")
  ApplicationResponse update(
      HttpServletRequest request,
      @RequestHeader(value=HttpHeaders.IF_MATCH,required=false) String ifMatch,
      @PathVariable String id,
      @RequestBody ApplicationDraft body) {
    return store.update(user(request),id,expectedVersion(ifMatch),body);
  }
  @PostMapping("/applications/{id}/submit")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Application submitted"),
      @ApiResponse(responseCode = "400", description = "Application is not ready",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "409", description = "Submission conflict",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "428", description = "Submission precondition is required",
          content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  ApplicationResponse submit(
      HttpServletRequest request,
      @Parameter(required = true, description = "Quoted current application version")
      @RequestHeader(value=HttpHeaders.IF_MATCH,required=false) String ifMatch,
      @Parameter(required = true, description = "Opaque replay key containing 8-128 permitted ASCII characters")
      @RequestHeader(value="Idempotency-Key",required=false) String key,
      @PathVariable String id) {
    return store.submit(user(request),id,expectedVersion(ifMatch),idempotencyKey(key));
  }

  @GetMapping("/registrar/applications")
  List<ApplicationResponse> queue(HttpServletRequest request) { return store.queue(user(request)); }
  @PostMapping("/registrar/applications/{id}/{action}")
  ApplicationResponse decide(HttpServletRequest request,@PathVariable String id,@PathVariable String action,
      @RequestBody(required=false) Map<String,String> body) {
    return store.decide(user(request),id,action,body==null?null:body.get("reason"));
  }
  @GetMapping("/applications/{id}/certificate")
  Map<String,Object> certificate(HttpServletRequest request,@PathVariable String id) { return store.certificate(user(request),id); }
  @GetMapping("/certificates/verify/{code}")
  Map<String,Object> verify(@PathVariable String code) { return store.verify(code); }

  private Store.User user(HttpServletRequest request) {
    return store.user(authenticationResolver.resolve(request));
  }

  private static long expectedVersion(String ifMatch) {
    if (ifMatch == null)
      throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED,"If-Match is required");
    if (!ifMatch.matches("\"\\d+\""))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"If-Match must be a quoted version");
    try {
      return Long.parseLong(ifMatch.substring(1,ifMatch.length()-1));
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"If-Match must be a quoted version",e);
    }
  }

  private static String idempotencyKey(String value) {
    if (value == null)
      throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED,"Idempotency-Key is required");
    if (!value.matches("[A-Za-z0-9._:-]{8,128}")) throw new InvalidIdempotencyKeyException();
    return value;
  }
}
