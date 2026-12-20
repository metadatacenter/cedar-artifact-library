package org.metadatacenter.artifacts.model.valueconstraint;

/**
 * The reasons a value-constraint document, binding or projection is refused. Each reason has a stable code for
 * machine consumers. The code is part of the public contract. The accompanying message is not.
 */
public enum ValueConstraintFailure
{
  /** A binding without exactly an IRI and a scalar version, or whose version is not an exact version. */
  MALFORMED_REFERENCE("malformed-reference"),
  /** A binding whose IRI does not identify a value-constraint revision. */
  WRONG_REFERENCE_KIND("wrong-reference-kind"),
  /** A bound field that also states inline rules, even rules identical to the definition's. */
  MIXED_INLINE_AND_BOUND("mixed-inline-and-bound"),
  /** A binding on a field type that has no mapping to a value constraint. */
  UNSUPPORTED_FIELD_TYPE("unsupported-field-type"),
  /** A document whose declared model version differs from the one its content requires. */
  MODEL_VERSION_CONFLICT("model-version-conflict"),
  /** A standalone value constraint that states no datatype. */
  MISSING_DATATYPE("missing-datatype"),
  /** A standalone value constraint whose datatype is not one this model supports. */
  UNSUPPORTED_DATATYPE("unsupported-datatype"),
  /** A standalone value constraint that states something only a field or its use may state. */
  FORBIDDEN_DEFINITION_KEY("forbidden-definition-key"),
  /** A key that is not part of the form being read. */
  UNKNOWN_KEY("unknown-key"),
  /** An inconsistent or invalid rule, such as an inverted range, a negative depth or an empty set of values. */
  INVALID_RULE("invalid-rule"),
  /** An unknown entry type, or an intersection nested in another, which this model does not evaluate. */
  UNSUPPORTED_OPERATOR("unsupported-operator"),
  /** An experimental spelling that the agreed grammar replaces. */
  REJECTED_ALIAS("rejected-alias"),
  /** A bound field whose effective rules are not present, rendered or projected without its dependency. */
  UNRESOLVED_REFERENCE("unresolved-reference"),
  /** A dependency that the supplied resolver does not hold. Missing and hidden dependencies look the same. */
  DEPENDENCY_UNAVAILABLE("dependency-unavailable"),
  /** A resolved revision whose version differs from the binding's. */
  VERSION_MISMATCH("version-mismatch"),
  /** A resolved revision that is not published. */
  NOT_PUBLISHED("not-published"),
  /** A resolved revision whose datatype does not suit the bound field's type. */
  INCOMPATIBLE_DATATYPE("incompatible-datatype"),
  /** A bound field whose stored rules differ from the projection of its source. */
  SNAPSHOT_MISMATCH("snapshot-mismatch"),
  /** A bound field whose stored rules are missing or malformed. */
  MALFORMED_SNAPSHOT("malformed-snapshot"),
  /** An update that removes or silently replaces a binding the prior document held. */
  DETACHED_BINDING("detached-binding"),
  /** Several previous occurrences could own the binding of a renamed field. */
  AMBIGUOUS_BINDING("ambiguous-binding"),
  /** A resolution that would exceed the configured dependency limit. */
  DEPENDENCY_LIMIT("dependency-limit"),
  /** A value constraint that refers, directly or through others, to itself. */
  DEPENDENCY_CYCLE("dependency-cycle");

  private final String code;

  ValueConstraintFailure(String code)
  {
    this.code = code;
  }

  /** The stable machine-readable code. */
  public String code()
  {
    return code;
  }

  @Override public String toString()
  {
    return code;
  }
}
