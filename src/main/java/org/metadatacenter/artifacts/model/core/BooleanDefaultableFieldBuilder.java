package org.metadatacenter.artifacts.model.core;

/** A field builder accepting a native Boolean default, including false. */
public sealed interface BooleanDefaultableFieldBuilder permits BooleanField.BooleanFieldBuilder
{
  FieldSchemaArtifactBuilder<?> withDefaultValue(boolean defaultValue);
}
