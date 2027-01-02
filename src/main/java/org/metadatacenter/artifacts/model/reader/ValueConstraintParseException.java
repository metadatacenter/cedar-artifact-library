package org.metadatacenter.artifacts.model.reader;

import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintDiagnostic;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFailure;

import java.util.Objects;

/**
 * A reader's refusal of a standalone value constraint or of a binding, with a stable reason beside the usual
 * message, key and path. The message leaves the reason's code out, which {@link #failure()} gives.
 */
public class ValueConstraintParseException extends ArtifactParseException implements ValueConstraintDiagnostic
{
  private final ValueConstraintFailure failure;

  public ValueConstraintParseException(ValueConstraintFailure failure, String parseErrorMessage, String fieldKey,
    String path)
  {
    super(parseErrorMessage, fieldKey, path);
    this.failure = Objects.requireNonNull(failure, "failure");
  }

  @Override public ValueConstraintFailure failure()
  {
    return failure;
  }

  /** The pointer to the offending key: the container's path followed by the key. */
  @Override public String path()
  {
    String container = getPath();
    String key = getFieldKey();
    if (key == null || key.isEmpty())
      return container;
    return (container.endsWith("/") ? container : container + "/") + key.replace("~", "~0").replace("/", "~1");
  }
}
