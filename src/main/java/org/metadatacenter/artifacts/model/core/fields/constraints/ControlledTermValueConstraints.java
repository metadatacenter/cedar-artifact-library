package org.metadatacenter.artifacts.model.core.fields.constraints;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.metadatacenter.artifacts.model.core.fields.ControlledTermDefaultValue;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateListFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateOptionalFieldNotNull;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_ACTIONS;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_BRANCHES;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_CLASSES;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_DEFAULT_VALUE;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_ONTOLOGIES;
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

  default boolean hasExplicitConstraints() {
    return !ontologies().isEmpty() || !valueSets().isEmpty() || !classes().isEmpty() || !branches().isEmpty();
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
      defaultValue, requiredValue, recommendedValue, multipleChoice, includeInactive);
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
    }

    public ControlledTermValueConstraintsBuilder withOntologyValueConstraint(OntologyValueConstraint constraint)
    {
      ontologies.add(constraint);
      return this;
    }

    public ControlledTermValueConstraintsBuilder withValueSetValueConstraint(ValueSetValueConstraint constraint)
    {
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

    public ControlledTermValueConstraintsBuilder withValueConstraintsAction(ControlledTermValueConstraintsAction action)
    {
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

    public ControlledTermValueConstraints build()
    {
      return new ControlledTermValueConstraintsRecord(ontologies, valueSets, classes, branches, actions,
        defaultValue, requiredValue, recommendedValue, multipleChoice, includeInactive);
    }
  }
}

record ControlledTermValueConstraintsRecord(List<OntologyValueConstraint> ontologies,
                              List<ValueSetValueConstraint> valueSets, List<ClassValueConstraint> classes,
                              List<BranchValueConstraint> branches, List<ControlledTermValueConstraintsAction> actions,
                              Optional<ControlledTermDefaultValue> defaultValue,
                              boolean requiredValue, boolean recommendedValue, boolean multipleChoice,
                              boolean includeInactive)
  implements ControlledTermValueConstraints {

  public ControlledTermValueConstraintsRecord
  {
    validateListFieldNotNull(this, ontologies, VALUE_CONSTRAINTS_ONTOLOGIES);
    validateListFieldNotNull(this, valueSets, VALUE_CONSTRAINTS_VALUE_SETS);
    validateListFieldNotNull(this, classes, VALUE_CONSTRAINTS_CLASSES);
    validateListFieldNotNull(this, branches, VALUE_CONSTRAINTS_BRANCHES);
    validateListFieldNotNull(this, actions, VALUE_CONSTRAINTS_ACTIONS);
    validateOptionalFieldNotNull(this, defaultValue, VALUE_CONSTRAINTS_DEFAULT_VALUE);

    ontologies = List.copyOf(ontologies);
    valueSets = List.copyOf(valueSets);
    classes = List.copyOf(classes);
    branches = List.copyOf(branches);
    actions = List.copyOf(actions);
  }
}
