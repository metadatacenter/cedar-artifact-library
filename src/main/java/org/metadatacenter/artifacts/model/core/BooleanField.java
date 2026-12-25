package org.metadatacenter.artifacts.model.core;

import org.metadatacenter.artifacts.model.core.fields.constraints.BooleanValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.core.ui.FieldUi;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBinding;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBindings;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_TYPE_URI;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_OBJECT;

public sealed interface BooleanField extends FieldSchemaArtifact
{
  @Override BooleanField withExtensions(SchemaExtensions extensions);

  @Override BooleanField withValueConstraintBinding(Optional<ValueConstraintBinding> binding,
    Optional<ValueConstraints> valueConstraints);

  static BooleanField create(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
    String name, String description, Optional<String> identifier, Optional<Version> version, Optional<Status> status,
    Optional<URI> previousVersion, Optional<URI> derivedFrom, boolean isMultiple, Optional<Integer> minItems,
    Optional<Integer> maxItems, Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy,
    Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel,
    List<String> alternateLabels, Optional<String> language, FieldUi fieldUi,
    Optional<ValueConstraints> valueConstraints, Optional<Annotations> annotations, String internalName,
    String internalDescription)
  {
    return new BooleanFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status,
      previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn,
      lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName,
      internalDescription);
  }

  static BooleanFieldBuilder builder() {return new BooleanFieldBuilder();}

  static BooleanFieldBuilder builder(BooleanField booleanField) {return new BooleanFieldBuilder(booleanField);}

  final class BooleanFieldBuilder extends FieldSchemaArtifactBuilder<BooleanField.BooleanFieldBuilder>
    implements BooleanDefaultableFieldBuilder
  {
    private final FieldUi.Builder fieldUiBuilder;
    private final BooleanValueConstraints.BooleanValueConstraintsBuilder valueConstraintsBuilder;
    private Optional<ValueConstraintBinding> valueConstraintBinding = Optional.empty();

    public BooleanFieldBuilder()
    {
      super(JSON_SCHEMA_OBJECT, FIELD_SCHEMA_ARTIFACT_TYPE_URI);
      withJsonLdContext(new LinkedHashMap<>(FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS));
      this.fieldUiBuilder = FieldUi.builder().withInputType(org.metadatacenter.artifacts.model.core.fields.FieldInputType.BOOLEAN);
      this.valueConstraintsBuilder = BooleanValueConstraints.builder();
    }

    /** A builder from an existing field. The field's binding, if any, carries over to what the builder builds. */
    public BooleanFieldBuilder(BooleanField booleanField)
    {
      super(booleanField);
      this.fieldUiBuilder = FieldUi.builder(booleanField.fieldUi());
      this.valueConstraintsBuilder = booleanField.valueConstraints()
        .map(vc -> BooleanValueConstraints.builder(vc.asBooleanValueConstraints()))
        .orElseGet(BooleanValueConstraints::builder);
      this.valueConstraintBinding = booleanField.valueConstraintBinding();
    }


    public BooleanFieldBuilder withValueConstraintBinding(ValueConstraintReference reference)
    {
      withJsonLdContext(new LinkedHashMap<>(FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS));
      this.valueConstraintBinding = Optional.of(ValueConstraintBinding.unresolved(reference));
      return this;
    }

    @Override public BooleanFieldBuilder withRequiredValue(boolean requiredValue)
    {
      valueConstraintsBuilder.withRequiredValue(requiredValue);
      return this;
    }

    @Override public BooleanFieldBuilder withRecommendedValue(boolean recommendedValue)
    {
      valueConstraintsBuilder.withRecommendedValue(recommendedValue);
      return this;
    }

    @Override public BooleanFieldBuilder withHidden(boolean hidden)
    {
      fieldUiBuilder.withHidden(hidden);
      return this;
    }

    public BooleanFieldBuilder withContinuePreviousLine(boolean continuePreviousLine)
    {
      fieldUiBuilder.withContinuePreviousLine(continuePreviousLine);
      return this;
    }

    /** @deprecated This field type does not support value recommendations. */
    @Deprecated
    public BooleanFieldBuilder withValueRecommendationEnabled(boolean valueRecommendationEnabled)
    {
      fieldUiBuilder.withValueRecommendationEnabled(valueRecommendationEnabled);
      return this;
    }

    @Override public BooleanFieldBuilder withDefaultValue(boolean defaultValue)
    {
      valueConstraintsBuilder.withDefaultValue(defaultValue);
      return this;
    }

    public BooleanFieldBuilder withoutDefaultValue()
    {
      valueConstraintsBuilder.withoutDefaultValue();
      return this;
    }

    public BooleanField build()
    {
      FieldUi fieldUi = fieldUiBuilder.build();
      withFieldUi(fieldUi);
      withValueConstraints(valueConstraintsBuilder.build());
      return create(jsonLdContext, jsonLdTypes, jsonLdId, nameToBuild(), description, identifier, version, status,
        previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn,
        lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUiToBuild(), valueConstraints,
        annotations, internalName, internalDescription).withExtensions(extensions)
        .withValueConstraintBinding(valueConstraintBinding, valueConstraints);
    }
  }
}

record BooleanFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                           String name, String description, Optional<String> identifier, Optional<Version> version,
                           Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                           boolean isMultiple, Optional<Integer> minItems, Optional<Integer> maxItems,
                           Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy,
                           Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                           Optional<String> preferredLabel, List<String> alternateLabels, Optional<String> language,
                           FieldUi fieldUi, Optional<ValueConstraints> valueConstraints,
                           Optional<Annotations> annotations, String internalName, String internalDescription, SchemaExtensions extensions,
                           Optional<ValueConstraintBinding> valueConstraintBinding)
  implements BooleanField
{
  public BooleanFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                           String name, String description, Optional<String> identifier, Optional<Version> version,
                           Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                           boolean isMultiple, Optional<Integer> minItems, Optional<Integer> maxItems,
                           Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy,
                           Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                           Optional<String> preferredLabel, List<String> alternateLabels, Optional<String> language,
                           FieldUi fieldUi, Optional<ValueConstraints> valueConstraints,
                           Optional<Annotations> annotations, String internalName, String internalDescription) {
    this(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status, previousVersion,
      derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn,
      preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName,
      internalDescription, SchemaExtensions.empty(), Optional.empty());
  }

  @Override public BooleanField withExtensions(SchemaExtensions extensions) {
    return new BooleanFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version,
      status, previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy,
      createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations,
      internalName, internalDescription, extensions, valueConstraintBinding);
  }

  @Override public BooleanField withValueConstraintBinding(Optional<ValueConstraintBinding> valueConstraintBinding,
    Optional<ValueConstraints> valueConstraints) {
    return new BooleanFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version,
      status, previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy,
      createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations,
      internalName, internalDescription, extensions, valueConstraintBinding);
  }

  public BooleanFieldRecord
  {
    java.util.Objects.requireNonNull(extensions, "extensions");
    ValueConstraintBindings.validate(ValueConstraintBindings.BindableKind.BOOLEAN, valueConstraints,
      valueConstraintBinding);
    FieldSchemaArtifactInvariants.validateMetadata(this, jsonLdId, description, identifier, version, status,
      previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, internalName, internalDescription);
    FieldSchemaArtifactInvariants.validate(this, name, jsonLdContext, jsonLdTypes,
      preferredLabel, alternateLabels, minItems, maxItems, propertyUri, language,
      fieldUi, valueConstraints, annotations);
    if (!fieldUi.isBoolean() || !(valueConstraints.orElseThrow() instanceof BooleanValueConstraints))
      throw new IllegalArgumentException("Expected boolean UI and constraints");
    minItems = FieldSchemaArtifactInvariants.heldMinItems(isMultiple, minItems);
    jsonLdContext = FieldSchemaArtifactInvariants.canonicalContext(fieldUi);
    jsonLdTypes = List.copyOf(jsonLdTypes);
    alternateLabels = List.copyOf(alternateLabels);
  }

  @Override public LinkedHashMap<String, URI> jsonLdContext()
  {
    return ModelCollections.copyMap(jsonLdContext);
  }
}
