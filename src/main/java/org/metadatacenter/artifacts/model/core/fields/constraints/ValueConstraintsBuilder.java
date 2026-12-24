package org.metadatacenter.artifacts.model.core.fields.constraints;

public sealed interface ValueConstraintsBuilder permits
  TextValueConstraints.TextValueConstraintsBuilder,
  NumericValueConstraints.NumericValueConstraintsBuilder,
  ControlledTermValueConstraints.ControlledTermValueConstraintsBuilder,
  BooleanValueConstraints.BooleanValueConstraintsBuilder, DurationValueConstraints.DurationValueConstraintsBuilder, TemporalValueConstraints.TemporalValueConstraintsBuilder,
  LinkValueConstraints.LinkValueConstraintsBuilder,
  EmailValueConstraints.EmailValueConstraintsBuilder,
  PhoneNumberValueConstraints.PhoneNumberValueConstraintsBuilder
{
  ValueConstraintsBuilder withRequiredValue(boolean requiredValue);

  ValueConstraintsBuilder withRecommendedValue(boolean recommendedValue);

  static ValueConstraintsBuilder builder(ValueConstraints valueConstraints)
  {
    return switch (valueConstraints) {
      case TextValueConstraints text -> TextValueConstraints.builder(text);
      case NumericValueConstraints numeric -> NumericValueConstraints.builder(numeric);
      case ControlledTermValueConstraints controlledTerm -> ControlledTermValueConstraints.builder(controlledTerm);
      case BooleanValueConstraints bool -> BooleanValueConstraints.builder(bool);
      case DurationValueConstraints duration -> DurationValueConstraints.builder(duration);
      case TemporalValueConstraints temporal -> TemporalValueConstraints.builder(temporal);
      case LinkValueConstraints link -> LinkValueConstraints.builder(link);
      case EmailValueConstraints email -> EmailValueConstraints.builder(email);
      case PhoneNumberValueConstraints phoneNumber -> PhoneNumberValueConstraints.builder(phoneNumber);
    };
  }

  ValueConstraints build();
}
