package org.metadatacenter.artifacts.model.core;

/** A field builder accepting a single xsd:duration literal as its default. */
public sealed interface DurationDefaultableFieldBuilder permits DurationField.DurationFieldBuilder
{
  FieldSchemaArtifactBuilder<?> withDefaultValue(String defaultValue);
}
