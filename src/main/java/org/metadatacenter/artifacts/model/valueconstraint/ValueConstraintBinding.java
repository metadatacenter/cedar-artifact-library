package org.metadatacenter.artifacts.model.valueconstraint;

import java.net.URI;
import java.util.Objects;

/**
 * A field's binding to a standalone value constraint, together with whether the field holds the effective rules.
 *
 * <p>A field read from YAML states only the reference. Its rules are not known until the exact dependency is
 * supplied, so its binding is {@link State#UNRESOLVED} and its value constraints hold only what the field itself
 * says: requiredness, recommendation and default. A field read from JSON, or produced by a projection, holds the
 * effective rules beside the reference, so its binding is {@link State#SNAPSHOT}. A snapshot is the stored copy of
 * the source's rules. A projection checks it against the source. Reading it does not.
 *
 * <p>An unresolved binding never stands for an unconstrained field, and the JSON renderer refuses to write one.
 */
public record ValueConstraintBinding(ValueConstraintReference reference, State state)
{
  public enum State
  {
    /** The field holds no rules of the source, which has not been supplied. */
    UNRESOLVED,
    /** The field holds the source's effective rules beside its own settings. */
    SNAPSHOT
  }

  public ValueConstraintBinding
  {
    Objects.requireNonNull(reference, "reference");
    Objects.requireNonNull(state, "state");
  }

  public static ValueConstraintBinding unresolved(ValueConstraintReference reference)
  {
    return new ValueConstraintBinding(reference, State.UNRESOLVED);
  }

  public static ValueConstraintBinding snapshot(ValueConstraintReference reference)
  {
    return new ValueConstraintBinding(reference, State.SNAPSHOT);
  }

  public URI id()
  {
    return reference.id();
  }

  public boolean isResolved()
  {
    return state == State.SNAPSHOT;
  }

  public ValueConstraintBinding asUnresolved()
  {
    return unresolved(reference);
  }
}
