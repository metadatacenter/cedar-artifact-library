package org.metadatacenter.artifacts.model.renderer;

import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintDiagnostic;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFailure;

import java.util.Objects;

/** A renderer's refusal to write a value constraint or a binding, with a stable reason beside the message. */
public class ValueConstraintRenderException extends ArtifactRenderException implements ValueConstraintDiagnostic
{
  private final ValueConstraintFailure failure;
  private final String path;

  public ValueConstraintRenderException(ValueConstraintFailure failure, String message)
  {
    this(failure, message, "/");
  }

  public ValueConstraintRenderException(ValueConstraintFailure failure, String message, String path)
  {
    super(failure.code() + ": " + message);
    this.failure = Objects.requireNonNull(failure, "failure");
    this.path = Objects.requireNonNull(path, "path");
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
