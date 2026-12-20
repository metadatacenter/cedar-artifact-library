package org.metadatacenter.artifacts.model.valueconstraint;

import java.util.Objects;

/**
 * Thrown by the model when a value constraint, a binding, a resolution or a projection is refused.
 */
public class ValueConstraintException extends RuntimeException implements ValueConstraintDiagnostic
{
  private final ValueConstraintFailure failure;
  private final String path;
  private final String detail;

  public ValueConstraintException(ValueConstraintFailure failure, String message, String path)
  {
    super(failure.code() + ": " + message + " at " + path);
    this.failure = Objects.requireNonNull(failure, "failure");
    this.path = Objects.requireNonNull(path, "path");
    this.detail = Objects.requireNonNull(message, "message");
  }

  /** The message without the reason code or the path. */
  public String detail()
  {
    return detail;
  }

  @Override public ValueConstraintFailure failure()
  {
    return failure;
  }

  @Override public String path()
  {
    return path;
  }
}
