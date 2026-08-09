package com.automarriage;

import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.ApplicationPayloadCodec;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.automarriage.persistence.ApplicationRecord;
import com.automarriage.persistence.ApplicationRepository;
import com.automarriage.persistence.CertificateRecord;
import com.automarriage.persistence.CertificateRepository;
import com.automarriage.persistence.StaleApplicationVersionException;
import com.automarriage.persistence.UserRecord;
import com.automarriage.persistence.UserRepository;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class Store {
  record User(String id, String mobileNumber, String role) {}
  final UserRepository users;
  final ApplicationRepository applicationRepository;
  final CertificateRepository certificateRepository;
  final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
  final ApplicationPayloadCodec payloadCodec = new ApplicationPayloadCodec(objectMapper);
  final ConcurrentHashMap<String,UUID> tokens = new ConcurrentHashMap<>();

  Store(
      UserRepository users,
      ApplicationRepository applicationRepository,
      CertificateRepository certificateRepository) {
    this.users = users;
    this.applicationRepository = applicationRepository;
    this.certificateRepository = certificateRepository;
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
    return application(applicationRepository.create(user(owner), payload(request), Instant.now()));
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

  Map<String,Object> update(User user, String id, long expectedVersion, Map<String,Object> body) {
    var current = owned(user, id);
    if (!Set.of("DRAFT","CORRECTION_REQUESTED").contains(current.status()))
      conflict("Application cannot be edited");
    if (expectedVersion != current.version())
      throw stale(new StaleApplicationVersionException());
    var payload = legacyPayload(current.payload());
    body.forEach((key, value) -> {
      if (!serverField(key)) payload.put(key, value);
    });
    try {
      return application(applicationRepository.updatePayload(
          current.id(), current.version(), payload(payload), Instant.now()));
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

  @Transactional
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
        certificateRepository.createDraft(app.id());
      }
      default -> bad("Unknown decision");
    }
    return application(app);
  }

  Map<String,Object> certificate(User user, String id) {
    get(user,id);
    try {
      return certificate(certificateRepository.findByApplicationId(UUID.fromString(id))
          .orElseThrow(() -> new ResponseStatusException(
              HttpStatus.NOT_FOUND,"Certificate not found")));
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Certificate not found");
    }
  }

  Map<String,Object> verify(String code) {
    return certificate(certificateRepository.findByVerificationCode(code)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Certificate not found")));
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
    var application = legacyPayload(record.payload());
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
  private ApplicationPayload payload(Map<String,Object> source) {
    try {
      return payloadCodec.decode(objectMapper.writeValueAsString(source));
    } catch (JsonProcessingException e) {
      throw new IllegalArgumentException("Application payload cannot be serialized", e);
    }
  }
  private static LinkedHashMap<String,Object> legacyPayload(ApplicationPayload payload) {
    var values = new LinkedHashMap<String,Object>();
    payload.retainedLegacy().forEach((key, value) -> values.put(key, jsonValue(value)));
    var draft = payload.draft();
    if (draft.bride() != null) {
      put(values, "brideName", draft.bride().legalName());
      put(values, "brideDateOfBirth", draft.bride().dateOfBirth());
    }
    if (draft.groom() != null) {
      put(values, "groomName", draft.groom().legalName());
      put(values, "groomDateOfBirth", draft.groom().dateOfBirth());
    }
    if (draft.marriage() != null) {
      put(values, "marriageDate", draft.marriage().marriageDate());
      put(values, "venue", draft.marriage().venue());
      put(values, "address", draft.marriage().place());
    }
    if (!draft.witnesses().isEmpty()) values.put("witnesses", draft.witnesses());
    return values;
  }
  private static Object jsonValue(com.fasterxml.jackson.databind.JsonNode value) {
    if (value.isTextual()) return value.textValue();
    if (value.isIntegralNumber()) return value.longValue();
    if (value.isFloatingPointNumber()) return value.doubleValue();
    if (value.isBoolean()) return value.booleanValue();
    if (value.isArray()) {
      var list = new ArrayList<>();
      value.forEach(item -> list.add(jsonValue(item)));
      return list;
    }
    if (value.isObject()) {
      var map = new LinkedHashMap<String,Object>();
      value.fields().forEachRemaining(entry -> map.put(entry.getKey(), jsonValue(entry.getValue())));
      return map;
    }
    return null;
  }
  private static void put(Map<String,Object> values, String key, Object value) {
    if (value != null) values.put(key, value.toString());
  }
  private static Map<String,Object> certificate(CertificateRecord record) {
    var certificate = new LinkedHashMap<String,Object>();
    certificate.put("applicationId",record.applicationId().toString());
    certificate.put("certificateNumber",record.certificateNumber());
    certificate.put("verificationCode",record.verificationCode());
    certificate.put("generatedAt",record.generatedAt().toString());
    certificate.put("draft",record.draft());
    return certificate;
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
