package org.metadatacenter.artifacts.model.core;

public sealed interface LiteralFieldInstance permits TextFieldInstance, TextAreaFieldInstance, NumericFieldInstance,
    PhoneNumberFieldInstance, DurationFieldInstance, TemporalFieldInstance, RadioFieldInstance, EmailFieldInstance, CheckboxFieldInstance,
    ListFieldInstance {
}
