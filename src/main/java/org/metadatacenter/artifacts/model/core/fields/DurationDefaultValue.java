package org.metadatacenter.artifacts.model.core.fields;

import com.fasterxml.jackson.annotation.JsonValue;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateStringFieldNotNull;

public record DurationDefaultValue(@JsonValue String value) implements DefaultValue<String>
{
  public DurationDefaultValue {
    validateStringFieldNotNull(this, value, "value");
    if (!org.metadatacenter.model.validation.DurationPolicy.isValidLiteral(value))
      throw new IllegalArgumentException("Invalid xsd:duration default");
  }

  @Override public DefaultValueType getValueType()
  {
    return DefaultValueType.DURATION;
  }
}
