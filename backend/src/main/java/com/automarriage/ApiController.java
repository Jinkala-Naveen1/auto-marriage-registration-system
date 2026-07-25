package com.automarriage;

import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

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
  Map<String,Object> update(@RequestHeader("Authorization") String auth,@PathVariable String id,@RequestBody Map<String,Object> body) {
    var app=store.get(store.user(auth),id);
    if (!Set.of("DRAFT","CORRECTION_REQUESTED").contains(app.get("status")))
      throw new org.springframework.web.server.ResponseStatusException(HttpStatus.CONFLICT,"Application cannot be edited");
    body.forEach((k,v)->{ if (!Set.of("id","ownerId","status","history","applicationNumber").contains(k)) app.put(k,v); });
    return app;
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
}
