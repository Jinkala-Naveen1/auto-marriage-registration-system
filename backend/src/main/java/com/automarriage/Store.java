package com.automarriage;

import com.automarriage.api.ApplicationHistoryItem;
import com.automarriage.api.ApplicationResponse;
import com.automarriage.api.ApplicationSummary;
import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.DraftValidationException;
import com.automarriage.draft.DraftValidationService;
import com.automarriage.lifecycle.ApplicationLifecycle;
import com.automarriage.persistence.ApplicationRecord;
import com.automarriage.persistence.ApplicationRepository;
import com.automarriage.persistence.CertificateRecord;
import com.automarriage.persistence.CertificateRepository;
import com.automarriage.persistence.StaleApplicationVersionException;
import com.automarriage.persistence.UserRecord;
import com.automarriage.persistence.UserRepository;
import com.automarriage.submission.SubmissionService;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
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
  final DraftValidationService draftValidation;
  final SubmissionService submissionService;
  final ApplicationLifecycle lifecycle;
  final ConcurrentHashMap<String, UUID> tokens = new ConcurrentHashMap<>();

  @Autowired
  Store(
      UserRepository users,
      ApplicationRepository applicationRepository,
      CertificateRepository certificateRepository,
      DraftValidationService draftValidation,
      SubmissionService submissionService,
      ApplicationLifecycle lifecycle) {
    this.users = users;
    this.applicationRepository = applicationRepository;
    this.certificateRepository = certificateRepository;
    this.draftValidation = draftValidation;
    this.submissionService = submissionService;
    this.lifecycle = lifecycle;
    users.seedRegistrar("9000000000");
  }

  Store(
      UserRepository users,
      ApplicationRepository applicationRepository,
      CertificateRepository certificateRepository) {
    this(users, applicationRepository, certificateRepository,
        new DraftValidationService(Clock.systemUTC()), null, new ApplicationLifecycle());
  }

  Map<String, Object> login(String mobile, String otp) {
    if (mobile == null || !mobile.matches("\\d{10}")) bad("Mobile number must contain 10 digits");
    if (!"123456".equals(otp)) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid OTP");
    }
    var user = users.findOrCreateCitizen(mobile);
    var token = UUID.randomUUID().toString();
    tokens.put(token, user.id());
    return new LinkedHashMap<>(Map.of(
        "token", token,
        "userId", user.id().toString(),
        "mobileNumber", user.mobileNumber(),
        "role", user.role()));
  }

  User user(String authorization) {
    if (authorization == null || !authorization.startsWith("Bearer ")) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
    var userId = tokens.get(authorization.substring(7));
    if (userId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid token");
    return users.findById(userId).map(Store::user)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid token"));
  }

  void requireRole(User user, String role) {
    if (!role.equals(user.role())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Role not permitted");
    }
  }

  ApplicationResponse create(User owner, ApplicationDraft draft) {
    requireRole(owner, "CITIZEN");
    validate(draft);
    return response(applicationRepository.create(
        user(owner), new ApplicationPayload(draft, Map.of()), Instant.now()));
  }

  ApplicationResponse get(User user, String id) {
    var app = find(id);
    requireOwnerIfCitizen(user, app);
    return response(app);
  }

  List<ApplicationSummary> mine(User user) {
    requireRole(user, "CITIZEN");
    return applicationRepository.findByOwner(UUID.fromString(user.id())).stream()
        .map(Store::summary).toList();
  }

  List<ApplicationResponse> queue(User user) {
    requireRole(user, "REGISTRAR");
    return applicationRepository.findRegistrarQueue().stream().map(Store::response).toList();
  }

  ApplicationResponse update(User user, String id, long expectedVersion, ApplicationDraft draft) {
    var current = owned(user, id);
    if (!Set.of("DRAFT", "CORRECTION_REQUESTED").contains(current.status())) {
      conflict("Application cannot be edited");
    }
    if (expectedVersion != current.version()) throw stale(new StaleApplicationVersionException());
    validate(draft);
    var payload = new ApplicationPayload(draft, current.payload().retainedLegacy());
    try {
      return response(applicationRepository.updatePayload(
          current.id(), current.version(), payload, Instant.now()));
    } catch (StaleApplicationVersionException exception) {
      throw stale(exception);
    }
  }

  ApplicationResponse submit(User user, String id, long expectedVersion, String idempotencyKey) {
    UUID applicationId;
    try {
      applicationId = UUID.fromString(id);
    } catch (IllegalArgumentException exception) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found");
    }
    return submissionService.submit(user(user), applicationId, expectedVersion, idempotencyKey);
  }

  @Transactional
  ApplicationResponse decide(User registrar, String id, String action, String reason) {
    requireRole(registrar, "REGISTRAR");
    var app = find(id);
    switch (action) {
      case "request-correction" -> {
        if (reason == null || reason.isBlank()) bad("Correction reason is required");
        lifecycle.requireAllowed(app.status(), "CORRECTION_REQUESTED", registrar.role());
        app = transitionRecord(app, app.status(), "CORRECTION_REQUESTED", reason, registrar);
      }
      case "reject" -> {
        if (reason == null || reason.isBlank()) bad("Rejection reason is required");
        lifecycle.requireAllowed(app.status(), "REJECTED", registrar.role());
        app = transitionRecord(app, app.status(), "REJECTED", reason, registrar);
      }
      case "approve" -> {
        lifecycle.requireAllowed(app.status(), "APPROVED", registrar.role());
        app = transitionRecord(
            app, app.status(), "APPROVED", "Approved for draft certificate", registrar);
        certificateRepository.createDraft(app.id());
      }
      default -> bad("Unknown decision");
    }
    return response(app);
  }

  Map<String, Object> certificate(User user, String id) {
    get(user, id);
    try {
      return certificate(certificateRepository.findByApplicationId(UUID.fromString(id))
          .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Certificate not found")));
    } catch (IllegalArgumentException exception) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Certificate not found");
    }
  }

  Map<String, Object> verify(String code) {
    return certificate(certificateRepository.findByVerificationCode(code)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Certificate not found")));
  }

  private void validate(ApplicationDraft draft) {
    var violations = draftValidation.validate(draft);
    if (!violations.isEmpty()) throw new DraftValidationException(violations);
  }

  private ApplicationRecord owned(User user, String id) {
    var app = find(id);
    requireOwnerIfCitizen(user, app);
    return app;
  }

  private void requireOwnerIfCitizen(User user, ApplicationRecord app) {
    if ("CITIZEN".equals(user.role()) && !user.id().equals(app.ownerId().toString())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your application");
    }
  }

  private ApplicationRecord find(String id) {
    try {
      return applicationRepository.findById(UUID.fromString(id))
          .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
    } catch (IllegalArgumentException exception) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found");
    }
  }

  private ApplicationRecord transitionRecord(
      ApplicationRecord app, String from, String to, String comment, User actor) {
    try {
      return applicationRepository.transition(
          app.id(), app.version(), from, to, comment, user(actor), Instant.now());
    } catch (StaleApplicationVersionException exception) {
      throw stale(exception);
    }
  }

  private static ApplicationResponse response(ApplicationRecord record) {
    return new ApplicationResponse(
        record.id(), record.applicationNumber(), record.ownerId(), record.status(),
        record.payload().draft(), record.version(), record.createdAt(), record.updatedAt(),
        record.history().stream().map(Store::history).toList());
  }

  private static ApplicationSummary summary(ApplicationRecord record) {
    var draft = record.payload().draft();
    String bride = draft.bride() == null ? null : draft.bride().legalName();
    String groom = draft.groom() == null ? null : draft.groom().legalName();
    return new ApplicationSummary(
        record.id(), record.applicationNumber(), record.status(), bride, groom, record.updatedAt(),
        nextAction(record.status()), record.version());
  }

  private static String nextAction(String status) {
    return switch (status) {
      case "DRAFT", "CORRECTION_REQUESTED" -> "CONTINUE_EDITING";
      case "SUBMITTED" -> "AWAIT_REVIEW";
      case "APPROVED" -> "VIEW_CERTIFICATE";
      default -> "NONE";
    };
  }

  private static ApplicationHistoryItem history(Map<String, Object> item) {
    Object at = item.get("at");
    return new ApplicationHistoryItem(
        string(item.get("from")), string(item.get("to")), string(item.get("comment")),
        string(item.get("actorRole")), at == null ? null : Instant.parse(at.toString()));
  }

  private static String string(Object value) {
    return value == null ? null : value.toString();
  }

  private static User user(UserRecord user) {
    return new User(user.id().toString(), user.mobileNumber(), user.role());
  }

  private static UserRecord user(User user) {
    return new UserRecord(UUID.fromString(user.id()), user.mobileNumber(), user.role());
  }

  private static Map<String, Object> certificate(CertificateRecord record) {
    var certificate = new LinkedHashMap<String, Object>();
    certificate.put("applicationId", record.applicationId().toString());
    certificate.put("certificateNumber", record.certificateNumber());
    certificate.put("verificationCode", record.verificationCode());
    certificate.put("generatedAt", record.generatedAt().toString());
    certificate.put("draft", record.draft());
    return certificate;
  }

  private static void bad(String message) {
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }

  private static void conflict(String message) {
    throw new ResponseStatusException(HttpStatus.CONFLICT, message);
  }

  private static ResponseStatusException stale(StaleApplicationVersionException cause) {
    return new ResponseStatusException(
        HttpStatus.CONFLICT, "Application was modified by another request", cause);
  }
}
