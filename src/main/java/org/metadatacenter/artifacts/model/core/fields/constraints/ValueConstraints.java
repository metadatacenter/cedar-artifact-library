package org.metadatacenter.artifacts.model.core.fields.constraints;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.metadatacenter.artifacts.model.core.fields.DefaultValue;

import java.util.Optional;

public sealed interface ValueConstraints permits TextValueConstraints, NumericValueConstraints,
  ControlledTermValueConstraints, BooleanValueConstraints, DurationValueConstraints, TemporalValueConstraints, LinkValueConstraints, EmailValueConstraints,
  PhoneNumberValueConstraints
{
  boolean requiredValue();

  @JsonInclude(JsonInclude.Include.NON_DEFAULT)
  boolean recommendedValue();

  @JsonInclude(JsonInclude.Include.NON_DEFAULT)
  boolean multipleChoice();

  Optional<? extends DefaultValue> defaultValue();

  @JsonIgnore
  default boolean isTextValueConstraint() { return this instanceof TextValueConstraints; }

  @JsonIgnore
  default boolean isNumericValueConstraint() { return this instanceof NumericValueConstraints; }

  @JsonIgnore
  default boolean isControlledTermValueConstraint() { return this instanceof ControlledTermValueConstraints; }

  @JsonIgnore
  default boolean isBooleanValueConstraint() { return this instanceof BooleanValueConstraints; }

  @JsonIgnore
  default boolean isDurationValueConstraint() { return this instanceof DurationValueConstraints; }
  @JsonIgnore
  default boolean isTemporalValueConstraint() { return this instanceof TemporalValueConstraints; }

  @JsonIgnore
  default boolean isLinkValueConstraint() { return this instanceof LinkValueConstraints; }

  @JsonIgnore
  default boolean isEmailValueConstraint() { return this instanceof EmailValueConstraints; }

  @JsonIgnore
  default boolean isPhoneNumberValueConstraint() { return this instanceof PhoneNumberValueConstraints; }

  default TextValueConstraints asTextValueConstraints()
  {
    if (this instanceof TextValueConstraints)
      return (TextValueConstraints)this;
    else
      throw new ClassCastException("Cannot convert " + this.getClass().getName() + " to " + TextValueConstraints.class.getName());
  }

  default LinkValueConstraints asLinkValueConstraints()
  {
    if (this instanceof LinkValueConstraints)
      return (LinkValueConstraints)this;
    else
      throw new ClassCastException("Cannot convert " + this.getClass().getName() + " to " + LinkValueConstraints.class.getName());
  }

  default NumericValueConstraints asNumericValueConstraints()
  {
    if (this instanceof NumericValueConstraints)
      return (NumericValueConstraints)this;
    else
      throw new ClassCastException("Cannot convert " + this.getClass().getName() + " to " + NumericValueConstraints.class.getName());
  }

  default ControlledTermValueConstraints asControlledTermValueConstraints()
  {
    if (this instanceof ControlledTermValueConstraints)
      return (ControlledTermValueConstraints)this;
    else
      throw new ClassCastException("Cannot convert " + this.getClass().getName() + " to " + ControlledTermValueConstraints.class.getName());
  }

  default BooleanValueConstraints asBooleanValueConstraints()
  {
    if (this instanceof BooleanValueConstraints)
      return (BooleanValueConstraints)this;
    else
      throw new ClassCastException("Cannot convert " + this.getClass().getName() + " to " + BooleanValueConstraints.class.getName());
  }

  default DurationValueConstraints asDurationValueConstraints()
  {
    if (this instanceof DurationValueConstraints)
      return (DurationValueConstraints)this;
    else
      throw new ClassCastException("Cannot convert " + this.getClass().getName() + " to " + DurationValueConstraints.class.getName());
  }
  default TemporalValueConstraints asTemporalValueConstraints()
  {
    if (this instanceof TemporalValueConstraints)
      return (TemporalValueConstraints)this;
    else
      throw new ClassCastException("Cannot convert " + this.getClass().getName() + " to " + TemporalValueConstraints.class.getName());
  }

  default EmailValueConstraints asEmailValueConstraints()
  {
    if (this instanceof EmailValueConstraints)
      return (EmailValueConstraints)this;
    else
      throw new ClassCastException("Cannot convert " + this.getClass().getName() + " to " + EmailValueConstraints.class.getName());
  }

  default PhoneNumberValueConstraints asPhoneNumberValueConstraints()
  {
    if (this instanceof PhoneNumberValueConstraints)
      return (PhoneNumberValueConstraints)this;
    else
      throw new ClassCastException("Cannot convert " + this.getClass().getName() + " to " + PhoneNumberValueConstraints.class.getName());
  }

}
