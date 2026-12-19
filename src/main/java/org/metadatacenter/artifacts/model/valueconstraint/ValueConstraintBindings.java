package org.metadatacenter.artifacts.model.valueconstraint;

import org.metadatacenter.artifacts.model.core.BooleanField;
import org.metadatacenter.artifacts.model.core.DurationField;
import org.metadatacenter.artifacts.model.core.fields.constraints.BooleanValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.DurationValueConstraints;
import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.NumericField;
import org.metadatacenter.artifacts.model.core.TemporalField;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.NumericValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.TemporalValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.TextValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;

import java.util.Objects;
import java.util.Optional;

/**
 * The rules a bound field keeps, whichever reader, builder or projection made it.
 *
 * <p>Six field families can bind: a Boolean field to a Boolean rule, a duration field to a duration rule, a text field to a string rule, a numeric field to a numeric rule, a temporal
 * field to a temporal rule and a controlled-term field to a coded rule. A field with an unresolved binding holds none of its source's rules, so
 * that an unresolved field is never mistaken for an unconstrained one or for a resolved one. A field with a
 * snapshot holds the rules beside its own settings and never legacy {@code actions} or literal choices, which no
 * definition supplies. Only a bound controlled-term field's snapshot holds a composed rule.
 */
public final class ValueConstraintBindings
{
  private ValueConstraintBindings() {}

  /** The kinds of field that can bind. */
  public enum BindableKind
  {
    TEXT("text-field"), NUMERIC("numeric-field"), BOOLEAN("boolean-field"), DURATION("duration-field"), TEMPORAL("temporal-field"),
    CONTROLLED_TERM("controlled-term-field");

    private final String yamlType;

    BindableKind(String yamlType)
    {
      this.yamlType = yamlType;
    }

    public String yamlType()
    {
      return yamlType;
    }
  }

  /** The bindable kind of a field, or empty for a field type that has no mapping to a value constraint. */
  public static Optional<BindableKind> kindOf(FieldSchemaArtifact field)
  {
    if (field instanceof ControlledTermField)
      return Optional.of(BindableKind.CONTROLLED_TERM);
    if (field instanceof NumericField)
      return Optional.of(BindableKind.NUMERIC);
    if (field instanceof TextField)
      return Optional.of(BindableKind.TEXT);
    if (field instanceof BooleanField) return Optional.of(BindableKind.BOOLEAN);
    if (field instanceof DurationField) return Optional.of(BindableKind.DURATION);
    if (field instanceof TemporalField)
      return Optional.of(BindableKind.TEMPORAL);
    return Optional.empty();
  }

  /** Whether the rules a definition states suit the kind of field binding to it. */
  public static boolean suits(BindableKind kind, ValueConstraintRules rules)
  {
    return switch (kind) {
      case TEXT -> rules instanceof ValueConstraintRules.StringRules;
      case NUMERIC -> rules instanceof ValueConstraintRules.NumericRules;
      case BOOLEAN -> rules instanceof ValueConstraintRules.BooleanRules;
      case DURATION -> rules instanceof ValueConstraintRules.DurationRules;
      case TEMPORAL -> rules instanceof ValueConstraintRules.TemporalRules;
      case CONTROLLED_TERM -> rules instanceof ValueConstraintRules.CodedRules;
    };
  }

  /**
   * Refuses a field whose value constraints contradict its binding. Called by each bindable field record.
   */
  public static void validate(BindableKind kind, Optional<ValueConstraints> valueConstraints,
    Optional<ValueConstraintBinding> binding)
  {
    Objects.requireNonNull(binding, "valueConstraintBinding");
    if (binding.isEmpty()) {
      // Composition is a definition's grammar. An inline field states flat entries only.
      // A null component is left to the field record's own guard.
      if (valueConstraints != null
        && valueConstraints.orElse(null) instanceof ControlledTermValueConstraints coded && coded.isComposed())
        throw new ValueConstraintException(ValueConstraintFailure.UNSUPPORTED_OPERATOR,
          "an inline controlled-term field states flat entries; values and exclude belong to a bound field's snapshot",
          "/values");
      return;
    }
    ValueConstraintBinding bound = binding.get();
    ValueConstraints constraints = valueConstraints.orElseThrow(() -> new ValueConstraintException(
      ValueConstraintFailure.MALFORMED_SNAPSHOT, "a bound field must hold value constraints", "/_valueConstraints"));
    boolean unresolved = bound.state() == ValueConstraintBinding.State.UNRESOLVED;
    switch (kind) {
      case TEXT -> {
        if (!(constraints instanceof TextValueConstraints text))
          throw new ValueConstraintException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
            "a bound text field must hold text value constraints", "/_valueConstraints");
        if (!text.literals().isEmpty())
          throw mixed("a bound text field must not state literal choices", "literals");
        if (unresolved && (text.minLength().isPresent() || text.maxLength().isPresent() || text.regex().isPresent()))
          throw mixed("an unresolved bound text field must not state length or pattern rules", "minLength");
      }
      case NUMERIC -> {
        if (!(constraints instanceof NumericValueConstraints numeric))
          throw new ValueConstraintException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
            "a bound numeric field must hold numeric value constraints", "/_valueConstraints");
        if (unresolved && (numeric.minValue().isPresent() || numeric.maxValue().isPresent()
          || numeric.decimalPlace().isPresent() || numeric.unitOfMeasure().isPresent()
          || numeric.numberType() != XsdNumericDatatype.DECIMAL))
          throw mixed("an unresolved bound numeric field must not state numeric rules", "numberType");
      }
      case BOOLEAN -> {
        if (!(constraints instanceof BooleanValueConstraints))
          throw new ValueConstraintException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
            "Expected Boolean constraints", "/_valueConstraints");
      }
      case DURATION -> {
        if (!(constraints instanceof DurationValueConstraints duration))
          throw new ValueConstraintException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
            "Expected duration constraints", "/_valueConstraints");
        if (unresolved && (duration.minValue().isPresent() || duration.maxValue().isPresent()
          || duration.coarsestGranularity().isPresent() || duration.finestGranularity().isPresent()))
          throw mixed("A bound duration field cannot supply local rules", "durationType");
      }
      case TEMPORAL -> {
        // An unresolved field holds a placeholder type that depends on the
        // field's own presentation and default, so the temporal field record checks it.
        if (!(constraints instanceof TemporalValueConstraints))
          throw new ValueConstraintException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
            "a bound temporal field must hold temporal value constraints", "/_valueConstraints");
      }
      case CONTROLLED_TERM -> {
        if (!(constraints instanceof ControlledTermValueConstraints coded))
          throw new ValueConstraintException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
            "a bound controlled-term field must hold controlled-term value constraints", "/_valueConstraints");
        if (!coded.actions().isEmpty())
          throw mixed("a bound controlled-term field must not state legacy actions", "actions");
        if (unresolved && coded.hasExplicitConstraints())
          throw mixed("an unresolved bound controlled-term field must not state values", "values");
        if (unresolved && coded.includeInactive())
          throw mixed("an unresolved bound controlled-term field must not state includeInactive", "includeInactive");
        if (!unresolved && !coded.hasExplicitConstraints())
          throw new ValueConstraintException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
            "a bound controlled-term field's snapshot holds no entries", "/_valueConstraints");
      }
    }
  }

  private static ValueConstraintException mixed(String message, String key)
  {
    return new ValueConstraintException(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, message, "/" + key);
  }
}
