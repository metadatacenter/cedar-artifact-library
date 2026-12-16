package org.metadatacenter.artifacts.model.core.fields.constraints;

import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.TemporalRules;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.TemporalDefaultValue;

import java.util.Optional;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateOptionalFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateXsdTemporalDatatypeFieldNotNull;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_DEFAULT_VALUE;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_TEMPORAL_TYPE;
import org.jspecify.annotations.Nullable;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.requireBuilderValue;

public non-sealed interface TemporalValueConstraints extends ValueConstraints
{
  XsdTemporalDatatype temporalType();

  Optional<TemporalDefaultValue> defaultValue();

  default Optional<TemporalGranularity> temporalGranularity() { return Optional.empty(); }
  default Optional<Boolean> timezoneEnabled() { return Optional.empty(); }

  default TemporalRules rules() { return new TemporalRules(temporalType(), temporalGranularity(), timezoneEnabled()); }

  static TemporalValueConstraints create(TemporalRules rules, Optional<TemporalDefaultValue> defaultValue,
    boolean requiredValue, boolean recommendedValue, boolean multipleChoice)
  {
    return new TemporalValueConstraintsRecord(rules.temporalType(), rules.granularity(), rules.timezoneEnabled(),
      defaultValue, requiredValue, recommendedValue, multipleChoice);
  }

  static TemporalValueConstraints create(XsdTemporalDatatype temporalType, Optional<TemporalDefaultValue> defaultValue,
    boolean requiredValue, boolean recommendedValue, boolean multipleChoice)
  {
    return create(new TemporalRules(temporalType), defaultValue, requiredValue, recommendedValue, multipleChoice);
  }

  static TemporalValueConstraintsBuilder builder() {
    return new TemporalValueConstraintsBuilder();
  }

  static TemporalValueConstraintsBuilder builder(TemporalValueConstraints temporalValueConstraints) {
    return new TemporalValueConstraintsBuilder(temporalValueConstraints);
  }

  final class TemporalValueConstraintsBuilder implements ValueConstraintsBuilder
  {
    private Optional<TemporalGranularity> granularity = Optional.empty();
    private Optional<Boolean> timezoneEnabled = Optional.empty();
    private @Nullable XsdTemporalDatatype temporalType;
    private Optional<TemporalDefaultValue> defaultValue = Optional.empty();
    private boolean requiredValue = false;
    private boolean recommendedValue = false;
    private boolean multipleChoice = false;

    private TemporalValueConstraintsBuilder() {
    }

    private TemporalValueConstraintsBuilder(TemporalValueConstraints temporalValueConstraints) {
      withTemporalRules(temporalValueConstraints.rules());
      this.defaultValue = temporalValueConstraints.defaultValue();
      this.requiredValue = temporalValueConstraints.requiredValue();
      this.recommendedValue = temporalValueConstraints.recommendedValue();
      this.multipleChoice = temporalValueConstraints.multipleChoice();
    }

    public TemporalValueConstraintsBuilder withTemporalRules(TemporalRules rules) {
      temporalType = rules.temporalType();
      granularity = rules.granularity();
      timezoneEnabled = rules.timezoneEnabled();
      return this;
    }

    public TemporalValueConstraintsBuilder withTemporalType(XsdTemporalDatatype temporalType) {
      this.temporalType = temporalType;
      return this;
    }

    public TemporalValueConstraintsBuilder withDefaultValue(String defaultValue) {
      this.defaultValue = Optional.of(new TemporalDefaultValue(defaultValue));
      return this;
    }

    public TemporalValueConstraintsBuilder withRequiredValue(boolean requiredValue) {
      this.requiredValue = requiredValue;
      return this;
    }

    public TemporalValueConstraintsBuilder withRecommendedValue(boolean recommendedValue) {
      this.recommendedValue = recommendedValue;
      return this;
    }

    public TemporalValueConstraintsBuilder withMultipleChoice(boolean multipleChoice) {
      this.multipleChoice = multipleChoice;
      return this;
    }

    public TemporalValueConstraints build()
    {
      return create(new TemporalRules(requireBuilderValue(this, temporalType, VALUE_CONSTRAINTS_TEMPORAL_TYPE),
        granularity, timezoneEnabled),
        defaultValue, requiredValue, recommendedValue, multipleChoice);
    }
  }
}

record TemporalValueConstraintsRecord(XsdTemporalDatatype temporalType,
  Optional<TemporalGranularity> temporalGranularity, Optional<Boolean> timezoneEnabled, Optional<TemporalDefaultValue> defaultValue,
                                      boolean requiredValue, boolean recommendedValue, boolean multipleChoice)
  implements TemporalValueConstraints
{
  public TemporalValueConstraintsRecord
  {
    validateOptionalFieldNotNull(this, temporalGranularity, "temporalGranularity");
    validateOptionalFieldNotNull(this, timezoneEnabled, "timezoneEnabled");
    validateXsdTemporalDatatypeFieldNotNull(this, temporalType, VALUE_CONSTRAINTS_TEMPORAL_TYPE);
    validateOptionalFieldNotNull(this, defaultValue, VALUE_CONSTRAINTS_DEFAULT_VALUE);

    var field = ConstraintConsistency.field("temporal");
    field.withObject("/_valueConstraints").put("temporalType", temporalType.getText());
    if (temporalGranularity.isPresent()) {
      field.withObject("/_ui").remove("timezoneEnabled");
      var rules = field.withObject("/_valueConstraints");
      rules.put("temporalGranularity", temporalGranularity.get().getText());
      timezoneEnabled.ifPresent(zone -> rules.put("timezoneEnabled", zone));
    }
    ConstraintConsistency.validate(field, defaultValue.map(TemporalDefaultValue::value));
  }
}
