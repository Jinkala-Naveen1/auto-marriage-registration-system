package com.automarriage.lifecycle;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ApplicationLifecycleTest {
  private final ApplicationLifecycle lifecycle = new ApplicationLifecycle();

  @ParameterizedTest
  @CsvSource({
      "DRAFT,SUBMITTED,CITIZEN",
      "CORRECTION_REQUESTED,SUBMITTED,CITIZEN",
      "SUBMITTED,CORRECTION_REQUESTED,REGISTRAR",
      "SUBMITTED,REJECTED,REGISTRAR",
      "SUBMITTED,APPROVED,REGISTRAR"
  })
  void permitsOnlySupportedActorTransitions(String from, String to, String role) {
    assertThatCode(() -> lifecycle.requireAllowed(from, to, role)).doesNotThrowAnyException();
  }

  @ParameterizedTest
  @CsvSource({
      "DRAFT,APPROVED,REGISTRAR",
      "SUBMITTED,APPROVED,CITIZEN",
      "APPROVED,SUBMITTED,CITIZEN",
      "REJECTED,CORRECTION_REQUESTED,REGISTRAR"
  })
  void rejectsUnsupportedTransitions(String from, String to, String role) {
    assertThatThrownBy(() -> lifecycle.requireAllowed(from, to, role))
        .isInstanceOf(InvalidLifecycleTransitionException.class)
        .hasMessage("Transition " + from + " -> " + to + " is not allowed for " + role);
  }
}
