package org.metadatacenter.artifacts.model.core.fields.constraints;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.metadatacenter.artifacts.model.core.fields.ControlledTermDefaultValue;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintException;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFailure;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedOperand;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedRules;
import org.metadatacenter.model.validation.IriReference;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateListFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateOptionalFieldNotNull;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_ACTIONS;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_BRANCHES;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_CLASSES;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_DEFAULT_VALUE;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_EXCLUDE;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_ONTOLOGIES;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_VALUES;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_VALUE_SETS;

public non-sealed interface ControlledTermValueConstraints extends ValueConstraints
{
  List<OntologyValueConstraint> ontologies();

  List<ValueSetValueConstraint> valueSets();

  List<ClassValueConstraint> classes();

  List<BranchValueConstraint> branches();

  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  List<ControlledTermValueConstraintsAction> actions();

  /**
   * Whether the constraint admits inactive terms, such as retired or deprecated ones. The default is
   * {@code false}, which the writers leave out, so a document that predates the flag writes unchanged.
   */
  @JsonInclude(JsonInclude.Include.NON_DEFAULT)
  boolean includeInactive();

  /**
   * The operands of a composed rule, which only a bound field's snapshot holds. Each reference carries the rules
   * it refers to. A field with composed operands holds no grouped ontologies, value sets, classes or branches and
   * no actions. The JSON writer writes these under {@code values}, so Jackson ignores them.
   */
  @JsonIgnore
  List<CodedOperand> values();

  /** The excluded operands of a composed rule, which only a bound field's snapshot holds. */
  @JsonIgnore
  List<CodedOperand> exclude();

  /** Whether the field holds a composed rule rather than grouped entries. */
  @JsonIgnore
  default boolean isComposed() {
    return !values().isEmpty();
  }

  /** The composed rule this field holds, when it holds one. */
  @JsonIgnore
  default Optional<CodedRules> composedRules() {
    return isComposed() ? Optional.of(new CodedRules(values(), exclude(), includeInactive())) : Optional.empty();
  }

  default boolean hasExplicitConstraints() {
    return !ontologies().isEmpty() || !valueSets().isEmpty() || !classes().isEmpty() || !branches().isEmpty()
      || !values().isEmpty();
  }

  @Override Optional<ControlledTermDefaultValue> defaultValue();

  static ValueConstraints create(List<OntologyValueConstraint> ontologies, List<ValueSetValueConstraint> valueSets, List<ClassValueConstraint> classes, List<BranchValueConstraint> branches,
    Optional<ControlledTermDefaultValue> defaultValue, List<ControlledTermValueConstraintsAction> actions,
    boolean requiredValue, boolean recommendedValue, boolean multipleChoice)
  {
    return create(ontologies, valueSets, classes, branches, defaultValue, actions, requiredValue, recommendedValue,
      multipleChoice, false);
  }

  static ValueConstraints create(List<OntologyValueConstraint> ontologies, List<ValueSetValueConstraint> valueSets, List<ClassValueConstraint> classes, List<BranchValueConstraint> branches,
    Optional<ControlledTermDefaultValue> defaultValue, List<ControlledTermValueConstraintsAction> actions,
    boolean requiredValue, boolean recommendedValue, boolean multipleChoice, boolean includeInactive)
  {
    return new ControlledTermValueConstraintsRecord(ontologies, valueSets, classes, branches, actions,
      defaultValue, requiredValue, recommendedValue, multipleChoice, includeInactive, List.of(), List.of());
  }

  /** A bound field's snapshot of a composed rule, with the field's own settings. */
  static ValueConstraints createComposed(CodedRules rules, Optional<ControlledTermDefaultValue> defaultValue,
    boolean requiredValue, boolean recommendedValue, boolean multipleChoice)
  {
    return new ControlledTermValueConstraintsRecord(List.of(), List.of(), List.of(), List.of(), List.of(),
      defaultValue, requiredValue, recommendedValue, multipleChoice, rules.includeInactive(), rules.values(),
      rules.exclude());
  }

  static ControlledTermValueConstraintsBuilder builder()
  {
    return new ControlledTermValueConstraintsBuilder();
  }

  static ControlledTermValueConstraintsBuilder builder(ControlledTermValueConstraints controlledTermValueConstraints)
  {
    return new ControlledTermValueConstraintsBuilder(controlledTermValueConstraints);
  }

  final class ControlledTermValueConstraintsBuilder implements ValueConstraintsBuilder
  {
    private List<OntologyValueConstraint> ontologies = new ArrayList<>();
    private List<ValueSetValueConstraint> valueSets = new ArrayList<>();
    private List<ClassValueConstraint> classes = new ArrayList<>();
    private List<BranchValueConstraint> branches = new ArrayList<>();
    private List<ControlledTermValueConstraintsAction> actions = new ArrayList<>();
    private Optional<ControlledTermDefaultValue> defaultValue = Optional.empty();
    private boolean requiredValue = false;
    private boolean recommendedValue = false;
    private boolean multipleChoice = false;
    private boolean includeInactive = false;
    private List<CodedOperand> values = new ArrayList<>();
    private List<CodedOperand> exclude = new ArrayList<>();

    private ControlledTermValueConstraintsBuilder()
    {
    }

    private ControlledTermValueConstraintsBuilder(ControlledTermValueConstraints controlledTermValueConstraints)
    {
      // Mutable copies: the with*ValueConstraint methods append, so a builder cloned from
      // an existing constraints object must be able to accumulate further entries.
      this.ontologies = new ArrayList<>(controlledTermValueConstraints.ontologies());
      this.valueSets = new ArrayList<>(controlledTermValueConstraints.valueSets());
      this.classes = new ArrayList<>(controlledTermValueConstraints.classes());
      this.branches = new ArrayList<>(controlledTermValueConstraints.branches());
      this.actions = new ArrayList<>(controlledTermValueConstraints.actions());
      this.defaultValue = controlledTermValueConstraints.defaultValue();
      this.requiredValue = controlledTermValueConstraints.requiredValue();
      this.recommendedValue = controlledTermValueConstraints.recommendedValue();
      this.multipleChoice = controlledTermValueConstraints.multipleChoice();
      this.includeInactive = controlledTermValueConstraints.includeInactive();
      this.values = new ArrayList<>(controlledTermValueConstraints.values());
      this.exclude = new ArrayList<>(controlledTermValueConstraints.exclude());
    }

    public ControlledTermValueConstraintsBuilder withOntologyValueConstraint(OntologyValueConstraint constraint)
    {
      ontologies.add(constraint);
      return this;
    }

    /**
     * Adds a value set. A collection that cannot be written as an IRI reference is refused, because the
     * validator refuses the field that holds it. A bare acronym is a reference, so it is accepted.
     */
    public ControlledTermValueConstraintsBuilder withValueSetValueConstraint(ValueSetValueConstraint constraint)
    {
      try {
        IriReference.toUri(constraint.vsCollection());
      } catch (URISyntaxException e) {
        throw new IllegalArgumentException(
          "value-set collection \"" + constraint.vsCollection() + "\" passed to builder is not an IRI reference", e);
      }

      valueSets.add(constraint);
      return this;
    }

    public ControlledTermValueConstraintsBuilder withClassValueConstraint(ClassValueConstraint constraint)
    {
      classes.add(constraint);
      return this;
    }

    public ControlledTermValueConstraintsBuilder withBranchValueConstraint(BranchValueConstraint constraint)
    {
      branches.add(constraint);
      return this;
    }

    /** Adds an action. An action with no source IRI is refused, because the validator requires one. */
    public ControlledTermValueConstraintsBuilder withValueConstraintsAction(ControlledTermValueConstraintsAction action)
    {
      if (action.sourceUri().isEmpty())
        throw new IllegalArgumentException(
          "controlled-term action on " + action.termUri() + " passed to builder has no source IRI");

      actions.add(action);
      return this;
    }

    public ControlledTermValueConstraintsBuilder withDefaultValue(URI uri, String label)
    {
      this.defaultValue = Optional.of(new ControlledTermDefaultValue(uri, label));
      return this;
    }

    public ControlledTermValueConstraintsBuilder withRequiredValue(boolean requiredValue)
    {
      this.requiredValue = requiredValue;
      return this;
    }

    public ControlledTermValueConstraintsBuilder withRecommendedValue(boolean recommendedValue) {
      this.recommendedValue = recommendedValue;
      return this;
    }
    public ControlledTermValueConstraintsBuilder withMultipleChoice(boolean multipleChoice)
    {
      this.multipleChoice = multipleChoice;
      return this;
    }

    public ControlledTermValueConstraintsBuilder withIncludeInactive(boolean includeInactive)
    {
      this.includeInactive = includeInactive;
      return this;
    }

    /** Replaces the composed rule's operands, which only a bound field's snapshot holds. */
    public ControlledTermValueConstraintsBuilder withComposedRules(CodedRules rules)
    {
      this.values = new ArrayList<>(rules.values());
      this.exclude = new ArrayList<>(rules.exclude());
      this.includeInactive = rules.includeInactive();
      return this;
    }

    public ControlledTermValueConstraints build()
    {
      return new ControlledTermValueConstraintsRecord(ontologies, valueSets, classes, branches, actions,
        defaultValue, requiredValue, recommendedValue, multipleChoice, includeInactive, values, exclude);
    }
  }
}

record ControlledTermValueConstraintsRecord(List<OntologyValueConstraint> ontologies,
                              List<ValueSetValueConstraint> valueSets, List<ClassValueConstraint> classes,
                              List<BranchValueConstraint> branches, List<ControlledTermValueConstraintsAction> actions,
                              Optional<ControlledTermDefaultValue> defaultValue,
                              boolean requiredValue, boolean recommendedValue, boolean multipleChoice,
                              boolean includeInactive, List<CodedOperand> values, List<CodedOperand> exclude)
  implements ControlledTermValueConstraints {

  public ControlledTermValueConstraintsRecord
  {
    validateListFieldNotNull(this, ontologies, VALUE_CONSTRAINTS_ONTOLOGIES);
    validateListFieldNotNull(this, valueSets, VALUE_CONSTRAINTS_VALUE_SETS);
    validateListFieldNotNull(this, classes, VALUE_CONSTRAINTS_CLASSES);
    validateListFieldNotNull(this, branches, VALUE_CONSTRAINTS_BRANCHES);
    validateListFieldNotNull(this, actions, VALUE_CONSTRAINTS_ACTIONS);
    validateListFieldNotNull(this, values, VALUE_CONSTRAINTS_VALUES);
    validateListFieldNotNull(this, exclude, VALUE_CONSTRAINTS_EXCLUDE);
    validateOptionalFieldNotNull(this, defaultValue, VALUE_CONSTRAINTS_DEFAULT_VALUE);

    ontologies = List.copyOf(ontologies);
    valueSets = List.copyOf(valueSets);
    classes = List.copyOf(classes);
    branches = List.copyOf(branches);
    actions = List.copyOf(actions);
    values = List.copyOf(values);
    exclude = List.copyOf(exclude);

    if (values.isEmpty() && !exclude.isEmpty())
      throw new ValueConstraintException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
        "excluded operands need at least one operand to exclude from", "/" + VALUE_CONSTRAINTS_EXCLUDE);
    if (!values.isEmpty()) {
      if (!ontologies.isEmpty() || !valueSets.isEmpty() || !classes.isEmpty() || !branches.isEmpty()
        || !actions.isEmpty())
        throw new ValueConstraintException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
          "a composed rule replaces the grouped entries and actions", "/" + VALUE_CONSTRAINTS_VALUES);
      // The record's own checks: a non-empty union, one-level intersections, no per-source exclusions.
      CodedRules rules = new CodedRules(values, exclude, includeInactive);
      if (!rules.isSelfContained())
        throw new ValueConstraintException(ValueConstraintFailure.UNRESOLVED_REFERENCE,
          "every reference of a field's composed rule carries the rules it refers to", "/" + VALUE_CONSTRAINTS_VALUES);
    }
  }
}
