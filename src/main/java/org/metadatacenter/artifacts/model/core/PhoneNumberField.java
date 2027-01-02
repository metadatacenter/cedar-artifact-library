package org.metadatacenter.artifacts.model.core;

import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.fields.FieldInputType;
import org.metadatacenter.artifacts.model.core.fields.constraints.TextValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.core.ui.FieldUi;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_TYPE_URI;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_OBJECT;

public sealed interface PhoneNumberField extends FieldSchemaArtifact
{
  @Override default boolean takesInstanceJsonLdTypes() { return true; }

  @Override PhoneNumberField withInstanceJsonLdTypes(List<URI> instanceJsonLdTypes);

  static PhoneNumberField create(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes,
    Optional<URI> jsonLdId, String name, String description, Optional<String> identifier, Optional<Version> version,
    Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom, boolean isMultiple,
    Optional<Integer> minItems, Optional<Integer> maxItems, Optional<URI> propertyUri, Optional<URI> createdBy,
    Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
    Optional<String> preferredLabel, List<String> alternateLabels, Optional<String> language, FieldUi fieldUi,
    Optional<ValueConstraints> valueConstraints, Optional<Annotations> annotations, String internalName,
    String internalDescription)
  {
    return new PhoneNumberFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId,
      name, description, identifier, version, status, previousVersion, derivedFrom, isMultiple, minItems, maxItems,
      propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi,
      valueConstraints, annotations, internalName, internalDescription);
  }

  static PhoneNumberFieldBuilder builder() {return new PhoneNumberFieldBuilder();}

  static PhoneNumberFieldBuilder builder(PhoneNumberField phoneNumberField)
  {
    return new PhoneNumberFieldBuilder(phoneNumberField);
  }

  final class PhoneNumberFieldBuilder extends FieldSchemaArtifactBuilder<PhoneNumberField.PhoneNumberFieldBuilder>
      implements LiteralDefaultableFieldBuilder
  {
    private final FieldUi.Builder fieldUiBuilder;
    private final TextValueConstraints.TextValueConstraintsBuilder valueConstraintsBuilder;

    public PhoneNumberFieldBuilder()
    {
      super(JSON_SCHEMA_OBJECT, FIELD_SCHEMA_ARTIFACT_TYPE_URI);
      withJsonLdContext(new LinkedHashMap<>(FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS));
      this.fieldUiBuilder = FieldUi.builder().withInputType(FieldInputType.PHONE_NUMBER);
      this.valueConstraintsBuilder = TextValueConstraints.builder();
    }

    public PhoneNumberFieldBuilder(PhoneNumberField phoneNumberField)
    {
      super(phoneNumberField);
      this.fieldUiBuilder = FieldUi.builder(phoneNumberField.fieldUi());
      this.valueConstraintsBuilder = phoneNumberField.valueConstraints()
        .map(vc -> TextValueConstraints.builder(vc.asTextValueConstraints()))
        .orElseGet(TextValueConstraints::builder);
    }

    @Override public PhoneNumberFieldBuilder withRequiredValue(boolean requiredValue)
    {
      valueConstraintsBuilder.withRequiredValue(requiredValue);
      return this;
    }

    @Override public PhoneNumberFieldBuilder withRecommendedValue(boolean recommendedValue)
    {
      valueConstraintsBuilder.withRecommendedValue(recommendedValue);
      return this;
    }

    @Override public PhoneNumberFieldBuilder withHidden(boolean hidden)
    {
      fieldUiBuilder.withHidden(hidden);
      return this;
    }


    public PhoneNumberFieldBuilder withContinuePreviousLine(boolean continuePreviousLine)
    {
      fieldUiBuilder.withContinuePreviousLine(continuePreviousLine);
      return this;
    }

    public PhoneNumberFieldBuilder withDefaultValue(String defaultValue)
    {
      valueConstraintsBuilder.withDefaultValue(defaultValue);
      return this;
    }

    public PhoneNumberFieldBuilder withMinLength(Integer minLength)
    {
      valueConstraintsBuilder.withMinLength(minLength);
      return this;
    }

    public PhoneNumberFieldBuilder withMaxLength(Integer maxLength)
    {
      valueConstraintsBuilder.withMaxLength(maxLength);
      return this;
    }

    public PhoneNumberFieldBuilder withInstanceJsonLdType(@Nullable URI instanceJsonLdType)
    {
      this.instanceJsonLdTypes = instanceJsonLdType == null ? List.of() : List.of(instanceJsonLdType);
      return this;
    }

    public PhoneNumberFieldBuilder withInstanceJsonLdTypes(List<URI> instanceJsonLdTypes)
    {
      this.instanceJsonLdTypes = List.copyOf(instanceJsonLdTypes);
      return this;
    }

    public PhoneNumberField build()
    {
      withFieldUi(fieldUiBuilder.build());
      withValueConstraints(valueConstraintsBuilder.build());
      return create(jsonLdContext, jsonLdTypes, jsonLdId, nameToBuild(), description,
        identifier, version, status, previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri,
        createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUiToBuild(),
        valueConstraints, annotations, internalName, internalDescription).withInstanceJsonLdTypes(instanceJsonLdTypes);
    }
  }
}

record PhoneNumberFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                              String name, String description, Optional<String> identifier, Optional<Version> version,
                              Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                              boolean isMultiple, Optional<Integer> minItems, Optional<Integer> maxItems,
                              Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy,
                              Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                              Optional<String> preferredLabel, List<String> alternateLabels, Optional<String> language,
                              FieldUi fieldUi, Optional<ValueConstraints> valueConstraints,
                              Optional<Annotations> annotations, String internalName, String internalDescription,
                       List<URI> instanceJsonLdTypes) implements PhoneNumberField
{
  public PhoneNumberFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                              String name, String description, Optional<String> identifier, Optional<Version> version,
                              Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                              boolean isMultiple, Optional<Integer> minItems, Optional<Integer> maxItems,
                              Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy,
                              Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                              Optional<String> preferredLabel, List<String> alternateLabels, Optional<String> language,
                              FieldUi fieldUi, Optional<ValueConstraints> valueConstraints,
                              Optional<Annotations> annotations, String internalName, String internalDescription) {
    this(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status, previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName, internalDescription, List.of());
  }

  @Override public PhoneNumberField withInstanceJsonLdTypes(List<URI> instanceJsonLdTypes) {
    return new PhoneNumberFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status, previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName, internalDescription, instanceJsonLdTypes);
  }



  public PhoneNumberFieldRecord
  {
    FieldSchemaArtifactInvariants.validateMetadata(this, jsonLdId, description, identifier, version, status,
      previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, internalName, internalDescription);
    FieldSchemaArtifactInvariants.validate(this, name, jsonLdContext, jsonLdTypes,
      preferredLabel, alternateLabels, minItems, maxItems, propertyUri, language,
      fieldUi, valueConstraints, annotations);
    minItems = FieldSchemaArtifactInvariants.heldMinItems(isMultiple, minItems);
    jsonLdContext = FieldSchemaArtifactInvariants.canonicalContext(fieldUi);
    jsonLdTypes = List.copyOf(jsonLdTypes);
    instanceJsonLdTypes = FieldSchemaArtifactInvariants.validateInstanceJsonLdTypes(this, instanceJsonLdTypes);
    alternateLabels = List.copyOf(alternateLabels);
  }

  @Override public LinkedHashMap<String, URI> jsonLdContext()
  {
    return ModelCollections.copyMap(jsonLdContext);
  }
}
