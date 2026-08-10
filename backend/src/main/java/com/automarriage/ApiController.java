package com.automarriage;

import com.automarriage.api.ApplicationResponse;
import com.automarriage.api.ApplicationSummary;
import com.automarriage.api.ApiError;
import com.automarriage.draft.ApplicationDraft;
import com.automarriage.submission.InvalidIdempotencyKeyException;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
@CrossOrigin
class ApiController {
  private final Store store;
  ApiController(Store store) { this.store=store; }

  @PostMapping("/auth/request-otp")
  Map<String,Object> requestOtp(@RequestBody Map<String,String> body) {
    return Map.of("sent",true,"developmentHint","Use OTP 123456");
  }
  @PostMapping("/auth/verify-otp")
  Map<String,Object> login(@RequestBody Map<String,String> body) {
    return store.login(body.get("mobileNumber"),body.get("otp"));
  }
  @GetMapping("/me")
  Store.User me(@RequestHeader(value="Authorization",required=false) String auth) { return store.user(auth); }

  @PostMapping("/applications")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Draft created"),
      @ApiResponse(responseCode = "400", description = "Invalid draft",
          content = @Content(schema = @Schema(implementation = ApiError.class))),
      @ApiResponse(responseCode = "409", description = "Unsupported draft schema",
          content = @Content(schema = @Schema(implementation = ApiError.class)))
  })
  ApplicationResponse create(@RequestHeader("Authorization") String auth,@RequestBody ApplicationDraft body) {
    return store.create(store.user(auth),body);
  }
  @GetMapping("/applications/mine")
  List<ApplicationSummary> mine(@RequestHeader("Authorization") String auth) { return store.mine(store.user(auth)); }
  @GetMapping("/applications/{id}")
  ApplicationResponse get(@RequestHeader("Authorization") String auth,@PathVariable String id) { return store.get(store.user(auth),id); }
  @PutMapping("/applications/{id}")
  ApplicationResponse update(
      @RequestHeader("Authorization") String auth,
      @RequestHeader(value=HttpHeaders.IF_MATCH,required=false) String ifMatch,
      @PathVariable String id,
      @RequestBody ApplicationDraft body) {
    return store.update(store.user(auth),id,expectedVersion(ifMatch),body);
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
      @RequestHeader("Authorization") String auth,
      @Parameter(required = true, description = "Quoted current application version")
      @RequestHeader(value=HttpHeaders.IF_MATCH,required=false) String ifMatch,
      @Parameter(required = true, description = "Opaque replay key containing 8-128 permitted ASCII characters")
      @RequestHeader(value="Idempotency-Key",required=false) String key,
      @PathVariable String id) {
    return store.submit(store.user(auth),id,expectedVersion(ifMatch),idempotencyKey(key));
  }

  @GetMapping("/registrar/applications")
  List<ApplicationResponse> queue(@RequestHeader("Authorization") String auth) { return store.queue(store.user(auth)); }
  @PostMapping("/registrar/applications/{id}/{action}")
  ApplicationResponse decide(@RequestHeader("Authorization") String auth,@PathVariable String id,@PathVariable String action,
      @RequestBody(required=false) Map<String,String> body) {
    return store.decide(store.user(auth),id,action,body==null?null:body.get("reason"));
  }
  @GetMapping("/applications/{id}/certificate")
  Map<String,Object> certificate(@RequestHeader("Authorization") String auth,@PathVariable String id) { return store.certificate(store.user(auth),id); }
  @GetMapping("/certificates/verify/{code}")
  Map<String,Object> verify(@PathVariable String code) { return store.verify(code); }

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
