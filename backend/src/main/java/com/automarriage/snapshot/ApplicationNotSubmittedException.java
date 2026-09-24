package com.automarriage.snapshot;

public class ApplicationNotSubmittedException extends RuntimeException {
  public ApplicationNotSubmittedException() {
    super("Application has not been submitted");
  }
}
