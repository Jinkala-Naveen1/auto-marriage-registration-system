package com.automarriage;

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
  Map<String,Object> create(@RequestHeader("Authorization") String auth,@RequestBody Map<String,Object> body) {
    return store.create(store.user(auth),body);
  }
  @GetMapping("/applications/mine")
  List<Map<String,Object>> mine(@RequestHeader("Authorization") String auth) { return store.mine(store.user(auth)); }
  @GetMapping("/applications/{id}")
  Map<String,Object> get(@RequestHeader("Authorization") String auth,@PathVariable String id) { return store.get(store.user(auth),id); }
  @PutMapping("/applications/{id}")
  Map<String,Object> update(
      @RequestHeader("Authorization") String auth,
      @RequestHeader(value=HttpHeaders.IF_MATCH,required=false) String ifMatch,
      @PathVariable String id,
      @RequestBody Map<String,Object> body) {
    return store.update(store.user(auth),id,expectedVersion(ifMatch),body);
  }
  @PostMapping("/applications/{id}/submit")
  Map<String,Object> submit(@RequestHeader("Authorization") String auth,@PathVariable String id) { return store.submit(store.user(auth),id); }

  @GetMapping("/registrar/applications")
  List<Map<String,Object>> queue(@RequestHeader("Authorization") String auth) { return store.queue(store.user(auth)); }
  @PostMapping("/registrar/applications/{id}/{action}")
  Map<String,Object> decide(@RequestHeader("Authorization") String auth,@PathVariable String id,@PathVariable String action,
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
}
