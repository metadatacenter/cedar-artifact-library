package org.metadatacenter.artifacts.model.valueconstraint;

/**
 * A refusal that concerns a value constraint or a binding. Readers, renderers and the resolution operations each
 * throw their own exception type, and each carries the same two facts.
 */
public interface ValueConstraintDiagnostic
{
  /** The reason for the refusal. */
  ValueConstraintFailure failure();

  /** A JSON Pointer-like path to the offending node, such as {@code /children/specimen/constraint/version}. */
  String path();
}
