package com.enterprise.observability.exception;

/** Raised when a requested order transition is not allowed from the order's current state. */
public class InvalidOrderStateException extends RuntimeException {
  public InvalidOrderStateException(String message) {
    super(message);
  }
}
