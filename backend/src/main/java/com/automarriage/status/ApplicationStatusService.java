package com.automarriage.status;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import com.automarriage.auth.AuthenticatedPrincipal;
import com.automarriage.persistence.ApplicationRecord;
import com.automarriage.persistence.ApplicationRepository;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ApplicationStatusService {
  private final ApplicationRepository applications;

  public ApplicationStatusService(ApplicationRepository applications) {
    this.applications = applications;
  }

  public CitizenStatusResponse getStatus(AuthenticatedPrincipal principal, String applicationId) {
    if (!"CITIZEN".equals(principal.role())) {
      throw new ResponseStatusException(FORBIDDEN, "Citizen access required");
    }
    ApplicationRecord application = applications.findById(parseId(applicationId))
        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Application not found"));
    if (!application.ownerId().equals(principal.userId())) {
      throw new ResponseStatusException(FORBIDDEN, "Not your application");
    }

    var timeline = application.history().stream().map(ApplicationStatusService::timelineItem).toList();
    return new CitizenStatusResponse(
        application.applicationNumber(), application.status(), nextAction(application.status()), timeline);
  }

  private static UUID parseId(String value) {
    try {
      return UUID.fromString(value);
    } catch (IllegalArgumentException exception) {
      throw new ResponseStatusException(BAD_REQUEST, "Invalid application id");
    }
  }

  private static CitizenTimelineItem timelineItem(Map<String, Object> history) {
    String from = (String) history.get("from");
    String to = (String) history.get("to");
    String actorRole = (String) history.get("actorRole");
    String eventType = from == null && "DRAFT".equals(to)
        ? "APPLICATION_CREATED"
        : switch (to) {
          case "SUBMITTED" -> "APPLICATION_SUBMITTED";
          case "CORRECTION_REQUESTED" -> "CORRECTION_REQUESTED";
          case "APPROVED" -> "APPLICATION_APPROVED";
          case "REJECTED" -> "APPLICATION_REJECTED";
          default -> "STATUS_UPDATED";
        };
    String actorCategory = "CITIZEN".equals(actorRole) ? "CITIZEN" : "REGISTRAR";
    return new CitizenTimelineItem(eventType, Instant.parse((String) history.get("at")), actorCategory);
  }

  private static String nextAction(String status) {
    return switch (status) {
      case "DRAFT", "CORRECTION_REQUESTED" -> "CONTINUE_EDITING";
      case "SUBMITTED" -> "AWAIT_REVIEW";
      case "APPROVED" -> "VIEW_CERTIFICATE";
      default -> "NONE";
    };
  }
}
