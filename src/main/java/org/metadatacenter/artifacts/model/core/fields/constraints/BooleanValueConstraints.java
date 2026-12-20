package org.metadatacenter.artifacts.model.core.fields.constraints;

import org.metadatacenter.artifacts.model.core.fields.BooleanDefaultValue;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.BooleanRules;

import java.util.Optional;

public sealed interface BooleanValueConstraints extends ValueConstraints
{
  @com.fasterxml.jackson.annotation.JsonProperty(org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_BOOLEAN_TYPE)
  default String booleanType() { return org.metadatacenter.model.ModelNodeNames.XSD_BOOLEAN; }

  Optional<BooleanDefaultValue> defaultValue();

  default BooleanRules rules() {
    return new BooleanRules();
  }

  static BooleanValueConstraints create(BooleanRules rules, Optional<BooleanDefaultValue> defaultValue,
    boolean requiredValue, boolean recommendedValue, boolean multipleChoice)
  {
    java.util.Objects.requireNonNull(rules);
    return new BooleanValueConstraintsRecord(defaultValue, requiredValue, recommendedValue, multipleChoice);
  }

  static BooleanValueConstraintsBuilder builder() {
    return new BooleanValueConstraintsBuilder();
  }

  static BooleanValueConstraintsBuilder builder(BooleanValueConstraints booleanValueConstraints) {
    return new BooleanValueConstraintsBuilder(booleanValueConstraints);
  }

  final class BooleanValueConstraintsBuilder implements ValueConstraintsBuilder
  {
    private Optional<BooleanDefaultValue> defaultValue = Optional.empty();
    private boolean requiredValue = false;
    private boolean recommendedValue = false;
    private boolean multipleChoice = false;

    private BooleanValueConstraintsBuilder() {
    }

    private BooleanValueConstraintsBuilder(BooleanValueConstraints booleanValueConstraints) {
      this.defaultValue = booleanValueConstraints.defaultValue();
      this.requiredValue = booleanValueConstraints.requiredValue();
      this.recommendedValue = booleanValueConstraints.recommendedValue();
      this.multipleChoice = booleanValueConstraints.multipleChoice();
    }

    public BooleanValueConstraintsBuilder withDefaultValue(boolean defaultValue) {
      this.defaultValue = Optional.of(new BooleanDefaultValue(defaultValue));
      return this;
    }

    public BooleanValueConstraintsBuilder withoutDefaultValue() {
      defaultValue = Optional.empty();
      return this;
    }

    public BooleanValueConstraintsBuilder withRequiredValue(boolean requiredValue) {
      this.requiredValue = requiredValue;
      return this;
    }

    public BooleanValueConstraintsBuilder withRecommendedValue(boolean recommendedValue) {
      this.recommendedValue = recommendedValue;
      return this;
    }

    public BooleanValueConstraintsBuilder withMultipleChoice(boolean multipleChoice) {
      this.multipleChoice = multipleChoice;
      return this;
    }

    public BooleanValueConstraints build()
    {
      return new BooleanValueConstraintsRecord(defaultValue, requiredValue, recommendedValue, multipleChoice);
    }
  }
}

record BooleanValueConstraintsRecord(Optional<BooleanDefaultValue> defaultValue, boolean requiredValue, boolean recommendedValue, boolean multipleChoice)
  implements BooleanValueConstraints
{
  BooleanValueConstraintsRecord {
    java.util.Objects.requireNonNull(defaultValue, "defaultValue");
    if (multipleChoice) throw new IllegalArgumentException("Boolean cannot be multiple choice");
  }
}
