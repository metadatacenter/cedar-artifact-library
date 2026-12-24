package org.metadatacenter.artifacts.model.core.fields;

import com.fasterxml.jackson.annotation.JsonValue;
import org.metadatacenter.artifacts.util.DecimalText;
import org.metadatacenter.model.validation.NumericPolicy;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateNumberFieldNotNull;

public record NumericDefaultValue(Number value) implements DefaultValue<Number>
{
  public NumericDefaultValue
  {
    validateNumberFieldNotNull(this, value, "value");
    NumericPolicy.parse(value.toString());
  }

  // The CEDAR JSON Schema for _valueConstraints.defaultValue allows only a string or a
  // URI/label object; a bare JSON number is rejected by the validator. Serialize the
  // numeric default as its string representation. The reader recognises numeric strings
  // when the enclosing field input type is NUMERIC and re-hydrates a NumericDefaultValue.
  @JsonValue
  public String jsonValue()
  {
    return DecimalText.of(value);
  }

  @Override public DefaultValueType getValueType()
  {
    return DefaultValueType.NUMERIC;
  }

  // Compare by the text that is written, so that numerically equal defaults are equal whatever
  // Number class holds them and however they were spelled. The reader chooses the class itself, so
  // without this a default does not equal its own round trip.
  @Override public boolean equals(Object o)
  {
    if (this == o) return true;
    if (!(o instanceof NumericDefaultValue other)) return false;
    return jsonValue().equals(other.jsonValue());
  }

  @Override public int hashCode()
  {
    return jsonValue().hashCode();
  }
}
