package org.metadatacenter.artifacts.model.core.fields.constraints;

import org.metadatacenter.artifacts.model.core.fields.DurationDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.DurationRules;
import org.metadatacenter.model.validation.DurationPolicy;

import java.util.Optional;

public sealed interface DurationValueConstraints extends ValueConstraints
{
  @com.fasterxml.jackson.annotation.JsonProperty("durationType")
  default String durationType() { return org.metadatacenter.model.ModelNodeNames.XSD_DURATION; }

  Optional<String> minValue();
  Optional<String> maxValue();
  Optional<TemporalGranularity> coarsestGranularity();
  Optional<TemporalGranularity> finestGranularity();
  Optional<DurationDefaultValue> defaultValue();

  default DurationRules rules() {
    return new DurationRules(minValue(), maxValue(), coarsestGranularity(), finestGranularity());
  }

  static DurationValueConstraints create(DurationRules rules, Optional<DurationDefaultValue> defaultValue,
    boolean requiredValue, boolean recommendedValue, boolean multipleChoice)
  {
    return new DurationValueConstraintsRecord(rules.minValue(), rules.maxValue(), rules.coarsestGranularity(),
      rules.finestGranularity(), defaultValue, requiredValue, recommendedValue, multipleChoice);
  }

  static DurationValueConstraintsBuilder builder() {
    return new DurationValueConstraintsBuilder();
  }

  static DurationValueConstraintsBuilder builder(DurationValueConstraints durationValueConstraints) {
    return new DurationValueConstraintsBuilder(durationValueConstraints);
  }

  final class DurationValueConstraintsBuilder implements ValueConstraintsBuilder
  {
    private Optional<String> minValue = Optional.empty();
    private Optional<String> maxValue = Optional.empty();
    private Optional<TemporalGranularity> coarsestGranularity = Optional.empty();
    private Optional<TemporalGranularity> finestGranularity = Optional.empty();
    private Optional<DurationDefaultValue> defaultValue = Optional.empty();
    private boolean requiredValue = false;
    private boolean recommendedValue = false;
    private boolean multipleChoice = false;

    private DurationValueConstraintsBuilder() {
    }

    private DurationValueConstraintsBuilder(DurationValueConstraints durationValueConstraints) {
      this.minValue = durationValueConstraints.minValue();
      this.maxValue = durationValueConstraints.maxValue();
      this.coarsestGranularity = durationValueConstraints.coarsestGranularity();
      this.finestGranularity = durationValueConstraints.finestGranularity();
      this.defaultValue = durationValueConstraints.defaultValue();
      this.requiredValue = durationValueConstraints.requiredValue();
      this.recommendedValue = durationValueConstraints.recommendedValue();
      this.multipleChoice = durationValueConstraints.multipleChoice();
    }

    public DurationValueConstraintsBuilder withMinValue(String minValue) {
      this.minValue = Optional.of(minValue);
      return this;
    }

    public DurationValueConstraintsBuilder withMaxValue(String maxValue) {
      this.maxValue = Optional.of(maxValue);
      return this;
    }

    public DurationValueConstraintsBuilder withCoarsestGranularity(TemporalGranularity coarsestGranularity) {
      this.coarsestGranularity = Optional.of(coarsestGranularity);
      return this;
    }

    public DurationValueConstraintsBuilder withFinestGranularity(TemporalGranularity finestGranularity) {
      this.finestGranularity = Optional.of(finestGranularity);
      return this;
    }

    public DurationValueConstraintsBuilder withDefaultValue(String defaultValue) {
      this.defaultValue = Optional.of(new DurationDefaultValue(defaultValue));
      return this;
    }

    public DurationValueConstraintsBuilder withRequiredValue(boolean requiredValue) {
      this.requiredValue = requiredValue;
      return this;
    }

    public DurationValueConstraintsBuilder withRecommendedValue(boolean recommendedValue) {
      this.recommendedValue = recommendedValue;
      return this;
    }

    public DurationValueConstraintsBuilder withMultipleChoice(boolean multipleChoice) {
      this.multipleChoice = multipleChoice;
      return this;
    }

    public DurationValueConstraints build()
    {
      return create(new DurationRules(minValue, maxValue, coarsestGranularity, finestGranularity),
        defaultValue, requiredValue, recommendedValue, multipleChoice);
    }
  }
}

record DurationValueConstraintsRecord(Optional<String> minValue, Optional<String> maxValue,
  Optional<TemporalGranularity> coarsestGranularity, Optional<TemporalGranularity> finestGranularity,
  Optional<DurationDefaultValue> defaultValue, boolean requiredValue, boolean recommendedValue, boolean multipleChoice)
  implements DurationValueConstraints
{
  DurationValueConstraintsRecord {
    java.util.Objects.requireNonNull(minValue, "minValue");
    java.util.Objects.requireNonNull(maxValue, "maxValue");
    java.util.Objects.requireNonNull(coarsestGranularity, "coarsestGranularity");
    java.util.Objects.requireNonNull(finestGranularity, "finestGranularity");
    java.util.Objects.requireNonNull(defaultValue, "defaultValue");
    defaultValue.ifPresent(value -> DurationPolicy.validateDefault(value.value(), minValue.orElse(null),
      maxValue.orElse(null), coarsestGranularity.map(TemporalGranularity::getText).orElse(null),
      finestGranularity.map(TemporalGranularity::getText).orElse(null))
      .ifPresent(message -> { throw new IllegalStateException(message); }));
  }
}
