package com.automarriage;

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
  final ConcurrentHashMap<String,UUID> tokens = new ConcurrentHashMap<>();
  final Map<String,Map<String,Object>> applications = new ConcurrentHashMap<>();
  final Map<String,Map<String,Object>> certificates = new ConcurrentHashMap<>();
  final AtomicLong sequence = new AtomicLong(1000);

  Store(UserRepository users) {
    this.users = users;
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
    var id = UUID.randomUUID().toString();
    var app = new LinkedHashMap<String,Object>();
    app.putAll(request);
    app.put("id",id);
    app.put("applicationNumber","MAR-"+sequence.incrementAndGet());
    app.put("ownerId",owner.id());
    app.put("status","DRAFT");
    app.put("history",new ArrayList<>(List.of(history(null,"DRAFT","Draft created",owner))));
    app.put("createdAt",Instant.now().toString());
    applications.put(id,app);
    return app;
  }

  Map<String,Object> get(User user, String id) {
    var app = find(id);
    if ("CITIZEN".equals(user.role()) && !user.id().equals(app.get("ownerId")))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Not your application");
    return app;
  }

  List<Map<String,Object>> mine(User user) {
    requireRole(user,"CITIZEN");
    return applications.values().stream().filter(a -> user.id().equals(a.get("ownerId"))).toList();
  }

  List<Map<String,Object>> queue(User user) {
    requireRole(user,"REGISTRAR");
    return applications.values().stream().filter(a -> !"DRAFT".equals(a.get("status"))).toList();
  }

  Map<String,Object> submit(User user, String id) {
    var app = get(user,id);
    var status = String.valueOf(app.get("status"));
    if (!Set.of("DRAFT","CORRECTION_REQUESTED").contains(status)) conflict("Application cannot be submitted");
    validateComplete(app);
    transition(app,status,"SUBMITTED","Submitted by citizen",user);
    return app;
  }

  Map<String,Object> decide(User registrar, String id, String action, String reason) {
    requireRole(registrar,"REGISTRAR");
    var app = find(id);
    if (!"SUBMITTED".equals(app.get("status"))) conflict("Only submitted applications can be reviewed");
    switch (action) {
      case "request-correction" -> {
        if (reason == null || reason.isBlank()) bad("Correction reason is required");
        transition(app,"SUBMITTED","CORRECTION_REQUESTED",reason,registrar);
      }
      case "reject" -> {
        if (reason == null || reason.isBlank()) bad("Rejection reason is required");
        transition(app,"SUBMITTED","REJECTED",reason,registrar);
      }
      case "approve" -> {
        transition(app,"SUBMITTED","APPROVED","Approved for draft certificate",registrar);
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
    return app;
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

  private Map<String,Object> find(String id) {
    var app=applications.get(id);
    if (app==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Application not found");
    return app;
  }
  private static User user(UserRecord user) {
    return new User(user.id().toString(), user.mobileNumber(), user.role());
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
  @SuppressWarnings("unchecked")
  private void transition(Map<String,Object> app,String from,String to,String comment,User actor) {
    app.put("status",to);
    app.put("updatedAt",Instant.now().toString());
    ((List<Map<String,Object>>)app.get("history")).add(history(from,to,comment,actor));
  }
  private Map<String,Object> history(String from,String to,String comment,User actor) {
    var h=new LinkedHashMap<String,Object>();
    h.put("from",from); h.put("to",to); h.put("comment",comment); h.put("actorRole",actor.role()); h.put("at",Instant.now().toString());
    return h;
  }
  private static void bad(String message) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST,message); }
  private static void conflict(String message) { throw new ResponseStatusException(HttpStatus.CONFLICT,message); }
}
