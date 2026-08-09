package com.automarriage.persistence;

public class StaleApplicationVersionException extends RuntimeException {
  public StaleApplicationVersionException() {
    super("Application was modified by another request");
  }
}
