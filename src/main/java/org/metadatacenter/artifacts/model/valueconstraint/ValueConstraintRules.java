package org.metadatacenter.artifacts.model.valueconstraint;

import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.NumericValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.TextValueConstraints;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The rules of a standalone value constraint: exactly one datatype and the rule keys that datatype supports.
 *
 * <p>Each family reuses the vocabulary, defaults and consistency checks of the equivalent inline field. A string
 * rule is a text field's length and pattern. A numeric rule is a numeric field's datatype, unit, inclusive bounds
 * and precision. Duration rules bound the amount and its permitted components.
 * Temporal rules may also specify precision and time-zone permission. A coded rule is a union of operands, less an
 * optional set of excluded operands, kept in the order the definition lists them. None holds a default,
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
        String message = String.valueOf(e.getMessage());
        throw invalid(message, message.contains("cannot have decimal places") ? "decimalPlaces"
          : minValue.isPresent() ? "minValue" : "maxValue");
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
        .ifPresent(message -> { throw invalid(message, message.contains("granularity")
          ? coarsestGranularity.isPresent() ? "coarsestGranularity" : "finestGranularity"
          : minValue.isPresent() && !message.contains("maxValue") ? "minValue" : "maxValue"); });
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

  /**
   * A coded rule: the union of its {@code values}, less every term its {@code exclude} operands admit, and whether
   * the rule admits inactive terms.
   *
   * <p>{@code values} holds at least one operand and {@code exclude} may be empty. Each operand is atomic or a
   * one-level intersection of atomic operands. An atomic operand is an ontology, class or branch entry, which wraps
   * the inline field's entry unchanged, or a reference to one exact published coded value constraint. The order of
   * both lists is the order the definition states. {@code includeInactive} defaults to {@code false}.
   *
   * <p>A rule is flat when it holds no reference, no intersection and no exclusion. A flat rule is the grammar of
   * an inline field, and a bound field keeps it in the field's grouped arrays. A composed rule is kept as it is
   * stated, with each reference carrying the referenced rules once a projection resolves it. A standalone
   * definition never carries resolved rules, and no ontology entry of a coded rule states per-source exclusions.
   */
  record CodedRules(List<CodedOperand> values, List<CodedOperand> exclude, boolean includeInactive)
    implements ValueConstraintRules
  {
    /** The entries of a rule that admits no inactive term and excludes nothing. */
    public CodedRules(List<CodedOperand> values)
    {
      this(values, List.of(), false);
    }

    /** The entries of a rule that excludes nothing. */
    public CodedRules(List<CodedOperand> values, boolean includeInactive)
    {
      this(values, List.of(), includeInactive);
    }

    public CodedRules
    {
      Objects.requireNonNull(values, "values");
      Objects.requireNonNull(exclude, "exclude");
      values = List.copyOf(values);
      exclude = List.copyOf(exclude);
      if (values.isEmpty())
        throw invalid("a coded value constraint needs at least one entry", "values");
      checkOperands(values, "/values/");
      checkOperands(exclude, "/exclude/");
    }

    /** Whether the rule holds a reference, an intersection or an exclusion. */
    public boolean isComposed()
    {
      return !exclude.isEmpty() || values.stream().anyMatch(operand -> !(operand instanceof AtomicCodedOperand)
        || operand instanceof CodedOperand.ReferenceOperand);
    }

    /** Whether every reference, at any depth, carries the rules it refers to. */
    public boolean isSelfContained()
    {
      return references().allMatch(reference -> reference.resolved().map(CodedRules::isSelfContained).orElse(false));
    }

    /** Whether any reference of this rule, in values, exclusions or intersections, carries resolved rules. */
    public boolean hasResolvedReference()
    {
      return references().anyMatch(CodedOperand.ReferenceOperand::isResolved);
    }

    /** This rule's references, in values then exclusions, each intersection's in its own order. */
    public java.util.stream.Stream<CodedOperand.ReferenceOperand> references()
    {
      return java.util.stream.Stream.concat(values.stream(), exclude.stream()).flatMap(CodedOperand::atoms)
        .filter(CodedOperand.ReferenceOperand.class::isInstance).map(CodedOperand.ReferenceOperand.class::cast);
    }

    /**
     * The JSON Pointer, relative to the rules, of the first reference that carries resolved rules, if any. A
     * definition refuses such a reference.
     */
    public Optional<String> firstResolvedReference()
    {
      return firstReference(CodedOperand.ReferenceOperand::isResolved,
        org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_RESOLVED);
    }

    /**
     * The JSON Pointer, relative to the rules, of the identifier of the first reference to any version of the
     * value constraint {@code id}, if any. A definition refuses a reference to itself.
     */
    public Optional<String> firstReferenceTo(java.net.URI id)
    {
      return firstReference(reference -> reference.reference().id().equals(id), ValueConstraintModel.REFERENCE_ID);
    }

    private Optional<String> firstReference(java.util.function.Predicate<CodedOperand.ReferenceOperand> wanted, String key)
    {
      Optional<String> found = firstReference(values, "/values/", wanted, key);
      return found.isPresent() ? found : firstReference(exclude, "/exclude/", wanted, key);
    }

    private static Optional<String> firstReference(List<CodedOperand> operands, String prefix,
      java.util.function.Predicate<CodedOperand.ReferenceOperand> wanted, String key)
    {
      for (int i = 0; i < operands.size(); i++) {
        List<AtomicCodedOperand> atoms = operands.get(i).atoms().toList();
        for (int j = 0; j < atoms.size(); j++)
          if (atoms.get(j) instanceof CodedOperand.ReferenceOperand reference && wanted.test(reference))
            return Optional.of(prefix + i + (operands.get(i) instanceof CodedOperand.IntersectionOperand
              ? "/of/" + j : "") + "/" + key);
      }
      return Optional.empty();
    }

    /** This rule with every reference, at any depth, stated without resolved rules. */
    public CodedRules withoutResolvedRules()
    {
      return new CodedRules(unresolved(values), unresolved(exclude), includeInactive);
    }

    private static List<CodedOperand> unresolved(List<CodedOperand> operands)
    {
      List<CodedOperand> result = new java.util.ArrayList<>(operands.size());
      for (CodedOperand operand : operands)
        result.add(operand.withoutResolvedRules());
      return result;
    }

    private static void checkOperands(List<CodedOperand> operands, String prefix)
    {
      for (int i = 0; i < operands.size(); i++) {
        CodedOperand operand = operands.get(i);
        if (operand instanceof CodedOperand.IntersectionOperand intersection)
          for (int j = 0; j < intersection.of().size(); j++)
            checkAtom(intersection.of().get(j), prefix + i + "/of/" + j);
        else
          checkAtom((AtomicCodedOperand)operand, prefix + i);
      }
    }

    private static void checkAtom(AtomicCodedOperand atom, String path)
    {
      if (atom instanceof CodedOperand.BranchOperand branch && branch.constraint().maxDepth() < 0)
        throw new ValueConstraintException(ValueConstraintFailure.INVALID_RULE,
          "a branch depth must be zero, for unrestricted, or greater", path + "/termMaxDepth");
      if (atom instanceof CodedOperand.OntologyOperand ontology && !ontology.constraint().exclusions().isEmpty())
        throw new ValueConstraintException(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY,
          "a coded rule removes terms with exclude; per-source exclusions belong to an inline field",
          path + "/exclusions");
    }

    @Override public String datatype()
    {
      return ValueConstraintModel.IRI_DATATYPE;
    }
  }

  /** One operand of a coded rule: an atomic operand or a one-level intersection of atomic operands. */
  sealed interface CodedOperand permits AtomicCodedOperand, CodedOperand.IntersectionOperand
  {
    /** The atomic operands this operand consists of: itself, or an intersection's operands in order. */
    java.util.stream.Stream<AtomicCodedOperand> atoms();

    /** This operand with every reference stated without resolved rules. */
    CodedOperand withoutResolvedRules();

    record OntologyOperand(OntologyValueConstraint constraint) implements AtomicCodedOperand
    {
      public OntologyOperand { Objects.requireNonNull(constraint, "constraint"); }
    }

    record ClassOperand(ClassValueConstraint constraint) implements AtomicCodedOperand
    {
      public ClassOperand { Objects.requireNonNull(constraint, "constraint"); }
    }

    record BranchOperand(BranchValueConstraint constraint) implements AtomicCodedOperand
    {
      public BranchOperand { Objects.requireNonNull(constraint, "constraint"); }
    }

    /**
     * A reference to one exact published coded value constraint. A definition states only the reference. A bound
     * field's snapshot also carries the referenced revision's rules, resolved in turn, so that the snapshot can be
     * evaluated without access to the referenced revision.
     */
    record ReferenceOperand(ValueConstraintReference reference, Optional<CodedRules> resolved)
      implements AtomicCodedOperand
    {
      /** A reference as a definition states it, without resolved rules. */
      public ReferenceOperand(ValueConstraintReference reference)
      {
        this(reference, Optional.empty());
      }

      public ReferenceOperand
      {
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(resolved, "resolved");
      }

      public boolean isResolved()
      {
        return resolved.isPresent();
      }

      /** This reference carrying the given rules of the revision it identifies. */
      public ReferenceOperand withResolved(CodedRules rules)
      {
        return new ReferenceOperand(reference, Optional.of(Objects.requireNonNull(rules, "rules")));
      }

      @Override public ReferenceOperand withoutResolvedRules()
      {
        return resolved.isEmpty() ? this : new ReferenceOperand(reference);
      }
    }

    /** The terms every listed atomic operand admits. It lists at least two and never nests another intersection. */
    record IntersectionOperand(List<AtomicCodedOperand> of) implements CodedOperand
    {
      public IntersectionOperand
      {
        Objects.requireNonNull(of, "of");
        of = List.copyOf(of);
        if (of.size() < 2)
          throw new ValueConstraintException(ValueConstraintFailure.INVALID_RULE,
            "an intersection lists at least two operands", "/of");
        for (int i = 0; i < of.size(); i++)
          if (of.subList(0, i).contains(of.get(i)))
            throw new ValueConstraintException(ValueConstraintFailure.INVALID_RULE,
              "this entry repeats an earlier one", "/of/" + i);
      }

      @Override public java.util.stream.Stream<AtomicCodedOperand> atoms()
      {
        return of.stream();
      }

      @Override public IntersectionOperand withoutResolvedRules()
      {
        List<AtomicCodedOperand> atoms = new java.util.ArrayList<>(of.size());
        for (AtomicCodedOperand atom : of)
          atoms.add((AtomicCodedOperand)atom.withoutResolvedRules());
        return new IntersectionOperand(atoms);
      }
    }
  }

  /** An operand that is not an intersection: an ontology, class or branch entry, or a reference. */
  sealed interface AtomicCodedOperand extends CodedOperand
    permits CodedOperand.OntologyOperand, CodedOperand.ClassOperand, CodedOperand.BranchOperand,
    CodedOperand.ReferenceOperand
  {
    @Override default java.util.stream.Stream<AtomicCodedOperand> atoms()
    {
      return java.util.stream.Stream.of(this);
    }

    @Override default CodedOperand withoutResolvedRules()
    {
      return this;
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
