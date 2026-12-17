package org.metadatacenter.artifacts.model.core.fields;

import com.fasterxml.jackson.annotation.JsonValue;

public record BooleanDefaultValue(@JsonValue Boolean value) implements DefaultValue<Boolean>
{
  public BooleanDefaultValue {
    java.util.Objects.requireNonNull(value, "value");
  }

  @Override public DefaultValueType getValueType()
  {
    return DefaultValueType.BOOLEAN;
  }
}
