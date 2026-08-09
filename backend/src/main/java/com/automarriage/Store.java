package com.automarriage;

import com.automarriage.persistence.ApplicationRecord;
import com.automarriage.persistence.ApplicationRepository;
import com.automarriage.persistence.StaleApplicationVersionException;
import com.automarriage.persistence.UserRecord;
import com.automarriage.persistence.UserRepository;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class Store {
  record User(String id, String mobileNumber, String role) {}
  final UserRepository users;
  final ApplicationRepository applicationRepository;
  final ConcurrentHashMap<String,UUID> tokens = new ConcurrentHashMap<>();
  final Map<String,Map<String,Object>> certificates = new ConcurrentHashMap<>();
  final AtomicLong sequence = new AtomicLong(1000);

  Store(UserRepository users, ApplicationRepository applicationRepository) {
    this.users = users;
    this.applicationRepository = applicationRepository;
    users.seedRegistrar("9000000000");
  }

  Map<String,Object> login(String mobile, String otp) {
    if (mobile == null || !mobile.matches("\\d{10}")) bad("Mobile number must contain 10 digits");
    if (!"123456".equals(otp)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid OTP");
    var user = users.findOrCreateCitizen(mobile);
    var token = UUID.randomUUID().toString();
    tokens.put(token, user.id());
    return new LinkedHashMap<>(Map.of("token",token,"userId",user.id().toString(),"mobileNumber",user.mobileNumber(),"role",user.role()));
  }

  User user(String authorization) {
    if (authorization == null || !authorization.startsWith("Bearer "))
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Authentication required");
    var userId = tokens.get(authorization.substring(7));
    if (userId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid token");
    return users.findById(userId).map(Store::user)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid token"));
  }

  void requireRole(User user, String role) {
    if (!role.equals(user.role())) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Role not permitted");
  }

  Map<String,Object> create(User owner, Map<String,Object> request) {
    requireRole(owner,"CITIZEN");
    return application(applicationRepository.create(user(owner), request, Instant.now()));
  }

  Map<String,Object> get(User user, String id) {
    var app = find(id);
    if ("CITIZEN".equals(user.role()) && !user.id().equals(app.ownerId().toString()))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Not your application");
    return application(app);
  }

  List<Map<String,Object>> mine(User user) {
    requireRole(user,"CITIZEN");
    return applicationRepository.findByOwner(UUID.fromString(user.id())).stream()
        .map(Store::application).toList();
  }

  List<Map<String,Object>> queue(User user) {
    requireRole(user,"REGISTRAR");
    return applicationRepository.findRegistrarQueue().stream().map(Store::application).toList();
  }

  Map<String,Object> update(User user, String id, Map<String,Object> body) {
    var current = owned(user, id);
    if (!Set.of("DRAFT","CORRECTION_REQUESTED").contains(current.status()))
      conflict("Application cannot be edited");
    var payload = new LinkedHashMap<>(current.payload());
    body.forEach((key, value) -> {
      if (!serverField(key)) payload.put(key, value);
    });
    try {
      return application(applicationRepository.updatePayload(
          current.id(), current.version(), payload, Instant.now()));
    } catch (StaleApplicationVersionException e) {
      throw stale(e);
    }
  }

  Map<String,Object> submit(User user, String id) {
    var current = owned(user,id);
    var status = current.status();
    if (!Set.of("DRAFT","CORRECTION_REQUESTED").contains(status)) conflict("Application cannot be submitted");
    validateComplete(application(current));
    return transition(current,status,"SUBMITTED","Submitted by citizen",user);
  }

  Map<String,Object> decide(User registrar, String id, String action, String reason) {
    requireRole(registrar,"REGISTRAR");
    var app = find(id);
    if (!"SUBMITTED".equals(app.status())) conflict("Only submitted applications can be reviewed");
    switch (action) {
      case "request-correction" -> {
        if (reason == null || reason.isBlank()) bad("Correction reason is required");
        app = transitionRecord(app,"SUBMITTED","CORRECTION_REQUESTED",reason,registrar);
      }
      case "reject" -> {
        if (reason == null || reason.isBlank()) bad("Rejection reason is required");
        app = transitionRecord(app,"SUBMITTED","REJECTED",reason,registrar);
      }
      case "approve" -> {
        app = transitionRecord(
            app,"SUBMITTED","APPROVED","Approved for draft certificate",registrar);
        var certificate = new LinkedHashMap<String,Object>();
        certificate.put("applicationId",id);
        certificate.put("certificateNumber","DRAFT-CERT-"+sequence.incrementAndGet());
        certificate.put("verificationCode",UUID.randomUUID().toString().replace("-","").substring(0,12).toUpperCase());
        certificate.put("generatedAt",Instant.now().toString());
        certificate.put("draft",true);
        certificates.put(id,certificate);
      }
      default -> bad("Unknown decision");
    }
    return application(app);
  }

  Map<String,Object> certificate(User user, String id) {
    get(user,id);
    var certificate = certificates.get(id);
    if (certificate == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Certificate not found");
    return certificate;
  }

  Map<String,Object> verify(String code) {
    return certificates.values().stream().filter(c -> code.equals(c.get("verificationCode"))).findFirst()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Certificate not found"));
  }

  private ApplicationRecord owned(User user, String id) {
    var app = find(id);
    if ("CITIZEN".equals(user.role()) && !user.id().equals(app.ownerId().toString()))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Not your application");
    return app;
  }
  private ApplicationRecord find(String id) {
    try {
      return applicationRepository.findById(UUID.fromString(id))
          .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Application not found"));
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Application not found");
    }
  }
  private static User user(UserRecord user) {
    return new User(user.id().toString(), user.mobileNumber(), user.role());
  }
  private static UserRecord user(User user) {
    return new UserRecord(UUID.fromString(user.id()), user.mobileNumber(), user.role());
  }
  private static Map<String,Object> application(ApplicationRecord record) {
    var application = new LinkedHashMap<String,Object>(record.payload());
    application.put("id",record.id().toString());
    application.put("applicationNumber",record.applicationNumber());
    application.put("ownerId",record.ownerId().toString());
    application.put("status",record.status());
    application.put("history",record.history());
    application.put("createdAt",record.createdAt().toString());
    application.put("updatedAt",record.updatedAt().toString());
    application.put("version",record.version());
    return application;
  }
  private static boolean serverField(String field) {
    return Set.of("id","applicationNumber","ownerId","status","history","createdAt","updatedAt","version")
        .contains(field);
  }
  private void validateComplete(Map<String,Object> a) {
    for (var field: List.of("brideName","groomName","brideDateOfBirth","groomDateOfBirth","marriageDate","venue","address"))
      if (a.get(field)==null || String.valueOf(a.get(field)).isBlank()) bad(field+" is required");
    var marriage=LocalDate.parse(String.valueOf(a.get("marriageDate")));
    for (var field: List.of("brideDateOfBirth","groomDateOfBirth"))
      if (Period.between(LocalDate.parse(String.valueOf(a.get(field))),marriage).getYears()<18) bad("Both applicants must be at least 18");
    if (!(a.get("witnesses") instanceof List<?> w) || w.size()<2) bad("At least two witnesses are required");
    if (!(a.get("documentTypes") instanceof List<?> d) || !d.containsAll(List.of("BRIDE_ID","GROOM_ID","WITNESS_ID","MARRIAGE_PHOTO")))
      bad("Required documents are missing");
  }
  private Map<String,Object> transition(
      ApplicationRecord app,String from,String to,String comment,User actor) {
    return application(transitionRecord(app,from,to,comment,actor));
  }
  private ApplicationRecord transitionRecord(
      ApplicationRecord app,String from,String to,String comment,User actor) {
    try {
      return applicationRepository.transition(
          app.id(),app.version(),from,to,comment,user(actor),Instant.now());
    } catch (StaleApplicationVersionException e) {
      throw stale(e);
    }
  }
  private static void bad(String message) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST,message); }
  private static void conflict(String message) { throw new ResponseStatusException(HttpStatus.CONFLICT,message); }
  private static ResponseStatusException stale(StaleApplicationVersionException cause) {
    return new ResponseStatusException(
        HttpStatus.CONFLICT,"Application was modified by another request",cause);
  }
}
