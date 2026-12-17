package org.metadatacenter.artifacts.model.valueconstraint;

import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.NumericValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.TextValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueSetValueConstraint;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The rules of a standalone value constraint: exactly one datatype and the rule keys that datatype supports.
 *
 * <p>Each family reuses the vocabulary, defaults and consistency checks of the equivalent inline field. A string
 * rule is a text field's length and pattern. A numeric rule is a numeric field's datatype, unit, inclusive bounds
 * and precision. Duration rules bound the amount and its permitted components.
 * Temporal rules may also specify precision and time-zone permission. A coded rule is a controlled-term field's
 * ontology, class, branch and value-set entries, kept in the order the definition lists them. None holds a default,
 * a requiredness, a presentation or any other setting of a field.
 */
public sealed interface ValueConstraintRules
{
  /**
   * The datatype as the wire forms spell it, such as {@code xsd:string}, {@code xsd:decimal}, {@code xsd:date} or
   * {@code iri}.
   */
  String datatype();

  /** A text field's rules. The datatype is {@code xsd:string}. */
  record StringRules(Optional<Integer> minLength, Optional<Integer> maxLength, Optional<String> regex)
    implements ValueConstraintRules
  {
    public StringRules
    {
      Objects.requireNonNull(minLength, "minLength");
      Objects.requireNonNull(maxLength, "maxLength");
      Objects.requireNonNull(regex, "regex");
      minLength.ifPresent(value -> requireNonNegative(value, "minLength"));
      maxLength.ifPresent(value -> requireNonNegative(value, "maxLength"));
      if (minLength.isPresent() && maxLength.isPresent() && minLength.get() > maxLength.get())
        throw invalid("minLength " + minLength.get() + " exceeds maxLength " + maxLength.get(), "minLength");
      // The inline field's own consistency rules, regex syntax included, are the definition's too.
      try {
        TextValueConstraints.create(minLength, maxLength, Optional.empty(), List.of(), false, false, false, regex);
      } catch (IllegalStateException | IllegalArgumentException e) {
        throw invalid(String.valueOf(e.getMessage()), "regex");
      }
    }

    @Override public String datatype()
    {
      return ValueConstraintModel.STRING_DATATYPE;
    }
  }

  /** A numeric field's rules, with the field's datatype vocabulary, inclusive bounds and unit. */
  record NumericRules(XsdNumericDatatype numberType, Optional<String> unit, Optional<Number> minValue,
                      Optional<Number> maxValue, Optional<Integer> decimalPlaces) implements ValueConstraintRules
  {
    public NumericRules
    {
      Objects.requireNonNull(numberType, "numberType");
      Objects.requireNonNull(unit, "unit");
      Objects.requireNonNull(minValue, "minValue");
      Objects.requireNonNull(maxValue, "maxValue");
      Objects.requireNonNull(decimalPlaces, "decimalPlaces");
      decimalPlaces.ifPresent(value -> requireNonNegative(value, "decimalPlaces"));
      if (minValue.isPresent() && maxValue.isPresent()
        && new java.math.BigDecimal(minValue.get().toString()).compareTo(
        new java.math.BigDecimal(maxValue.get().toString())) > 0)
        throw invalid("minValue " + minValue.get() + " exceeds maxValue " + maxValue.get(), "minValue");
      try {
        NumericValueConstraints.create(numberType, minValue, maxValue, decimalPlaces, unit, Optional.empty(), false,
          false, false);
      } catch (IllegalStateException | IllegalArgumentException e) {
        throw invalid(String.valueOf(e.getMessage()), "minValue");
      }
    }

    @Override public String datatype()
    {
      return numberType.getText();
    }
  }

  record BooleanRules() implements ValueConstraintRules {
    @Override public String datatype() { return org.metadatacenter.model.ModelNodeNames.XSD_BOOLEAN; }
  }

  record DurationRules(Optional<String> minValue, Optional<String> maxValue,
    Optional<TemporalGranularity> coarsestGranularity, Optional<TemporalGranularity> finestGranularity)
    implements ValueConstraintRules
  {
    public DurationRules {
      org.metadatacenter.model.validation.DurationPolicy.validateRules(minValue.orElse(null), maxValue.orElse(null),
        coarsestGranularity.map(TemporalGranularity::getText).orElse(null),
        finestGranularity.map(TemporalGranularity::getText).orElse(null))
        .ifPresent(message -> { throw invalid(message, "durationType"); });
    }

    @Override public String datatype() { return org.metadatacenter.model.ModelNodeNames.XSD_DURATION; }
  }

  /** Absence of granularity denotes a legacy datatype-only revision. */
  record TemporalRules(XsdTemporalDatatype temporalType, Optional<TemporalGranularity> granularity,
    Optional<Boolean> timezoneEnabled) implements ValueConstraintRules
  {
    public TemporalRules(XsdTemporalDatatype temporalType) {
      this(temporalType, Optional.empty(), Optional.empty());
    }

    public TemporalRules {
      Objects.requireNonNull(temporalType);
      if (granularity.isPresent() && !compatible(temporalType, granularity.get()))
        throw invalid("Incompatible precision for " + temporalType, "granularity");
      if (granularity.filter(TemporalRules::clock).isPresent() != timezoneEnabled.isPresent())
        throw invalid("Only clock-bearing precision requires timezoneEnabled", "timezoneEnabled");
    }

    private static boolean clock(TemporalGranularity g) {
      return !g.isYear() && !g.isMonth() && !g.isDay();
    }

    static boolean compatible(XsdTemporalDatatype type, TemporalGranularity precision) {
      return switch (type) {
        case DATE -> !clock(precision);
        case TIME -> clock(precision);
        case DATETIME -> clock(precision) || precision.isDay();
      };
    }

    @Override public String datatype()
    {
      return temporalType.getText();
    }
  }

  /** A controlled-term field's entries, at least one, in the order the definition lists them. */
  record CodedRules(List<CodedOperand> values) implements ValueConstraintRules
  {
    public CodedRules
    {
      Objects.requireNonNull(values, "values");
      values = List.copyOf(values);
      if (values.isEmpty())
        throw invalid("a coded value constraint needs at least one entry", "values");
      for (int i = 0; i < values.size(); i++)
        if (values.get(i) instanceof CodedOperand.BranchOperand branch && branch.constraint().maxDepth() < 0)
          throw new ValueConstraintException(ValueConstraintFailure.INVALID_RULE,
            "a branch depth must be zero, for unrestricted, or greater", "/values/" + i + "/termMaxDepth");
    }

    @Override public String datatype()
    {
      return ValueConstraintModel.IRI_DATATYPE;
    }
  }

  /** One positive entry of a coded rule. Each wraps the existing inline entry unchanged. */
  sealed interface CodedOperand
  {
    record OntologyOperand(OntologyValueConstraint constraint) implements CodedOperand
    {
      public OntologyOperand { Objects.requireNonNull(constraint, "constraint"); }
    }

    record ClassOperand(ClassValueConstraint constraint) implements CodedOperand
    {
      public ClassOperand { Objects.requireNonNull(constraint, "constraint"); }
    }

    record BranchOperand(BranchValueConstraint constraint) implements CodedOperand
    {
      public BranchOperand { Objects.requireNonNull(constraint, "constraint"); }
    }

    record ValueSetOperand(ValueSetValueConstraint constraint) implements CodedOperand
    {
      public ValueSetOperand { Objects.requireNonNull(constraint, "constraint"); }
    }
  }

  private static void requireNonNegative(int value, String key)
  {
    if (value < 0)
      throw invalid(key + " must not be negative", key);
  }

  private static ValueConstraintException invalid(String message, String key)
  {
    return new ValueConstraintException(ValueConstraintFailure.INVALID_RULE, message, "/" + key);
  }
}
