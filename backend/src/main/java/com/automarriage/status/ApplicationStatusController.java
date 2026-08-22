package com.automarriage.status;

import com.automarriage.auth.AuthenticationResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/applications")
public class ApplicationStatusController {
  private final AuthenticationResolver authentication;
  private final ApplicationStatusService statuses;

  public ApplicationStatusController(
      AuthenticationResolver authentication, ApplicationStatusService statuses) {
    this.authentication = authentication;
    this.statuses = statuses;
  }

  @GetMapping("/{id}/status")
  public CitizenStatusResponse getStatus(HttpServletRequest request, @PathVariable String id) {
    return statuses.getStatus(authentication.resolve(request), id);
  }
}
