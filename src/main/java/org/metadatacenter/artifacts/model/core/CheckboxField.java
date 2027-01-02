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

public sealed interface CheckboxField extends FieldSchemaArtifact
{
  @Override default boolean takesInstanceJsonLdTypes() { return true; }

  @Override CheckboxField withInstanceJsonLdTypes(List<URI> instanceJsonLdTypes);

  static CheckboxField create(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
    String name, String description, Optional<String> identifier, Optional<Version> version, Optional<Status> status,
    Optional<URI> previousVersion, Optional<URI> derivedFrom, Optional<Integer> minItems, Optional<Integer> maxItems,
    Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn,
    Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel, List<String> alternateLabels,
    Optional<String> language, FieldUi fieldUi, Optional<ValueConstraints> valueConstraints,
    Optional<Annotations> annotations, String internalName, String internalDescription)
  {
    return new CheckboxFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status,
      previousVersion, derivedFrom, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn,
      preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName,
      internalDescription);
  }

  default boolean isMultiple() {return true;}

  @Override default boolean isMultipleByNature() {return true;}

  static CheckboxFieldBuilder builder() {return new CheckboxFieldBuilder();}

  static CheckboxFieldBuilder builder(CheckboxField checkboxField) {return new CheckboxFieldBuilder(checkboxField);}

  final class CheckboxFieldBuilder extends FieldSchemaArtifactBuilder<CheckboxField.CheckboxFieldBuilder>
      implements LiteralDefaultableFieldBuilder
  {
    private final FieldUi.Builder fieldUiBuilder;
    private final TextValueConstraints.TextValueConstraintsBuilder valueConstraintsBuilder;

    public CheckboxFieldBuilder()
    {
      super(JSON_SCHEMA_OBJECT, FIELD_SCHEMA_ARTIFACT_TYPE_URI);
      withJsonLdContext(new LinkedHashMap<>(FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS));
      this.fieldUiBuilder = FieldUi.builder().withInputType(FieldInputType.CHECKBOX);
      this.valueConstraintsBuilder = TextValueConstraints.builder().withMultipleChoice(true);
    }

    public CheckboxFieldBuilder(CheckboxField checkboxField)
    {
      super(checkboxField);
      this.fieldUiBuilder = FieldUi.builder(checkboxField.fieldUi());
      this.valueConstraintsBuilder = checkboxField.valueConstraints()
        .map(vc -> TextValueConstraints.builder(vc.asTextValueConstraints()))
        .orElseGet(TextValueConstraints::builder);
    }

    @Override public CheckboxFieldBuilder withRequiredValue(boolean requiredValue)
    {
      valueConstraintsBuilder.withRequiredValue(requiredValue);
      return this;
    }

    @Override public CheckboxFieldBuilder withRecommendedValue(boolean recommendedValue)
    {
      valueConstraintsBuilder.withRecommendedValue(recommendedValue);
      return this;
    }

    @Override public CheckboxFieldBuilder withHidden(boolean hidden)
    {
      fieldUiBuilder.withHidden(hidden);
      return this;
    }


    public CheckboxFieldBuilder withContinuePreviousLine(boolean continuePreviousLine)
    {
      fieldUiBuilder.withContinuePreviousLine(continuePreviousLine);
      return this;
    }

    public CheckboxFieldBuilder withDefaultValue(String defaultValue)
    {
      valueConstraintsBuilder.withDefaultValue(defaultValue);
      return this;
    }

    public CheckboxFieldBuilder withOption(String choice, boolean selectedByDefault)
    {
      valueConstraintsBuilder.withChoice(choice, selectedByDefault);
      return this;
    }

    public CheckboxFieldBuilder withOption(String choice)
    {
      valueConstraintsBuilder.withChoice(choice);
      return this;
    }

    public CheckboxFieldBuilder withInstanceJsonLdType(@Nullable URI instanceJsonLdType)
    {
      this.instanceJsonLdTypes = instanceJsonLdType == null ? List.of() : List.of(instanceJsonLdType);
      return this;
    }

    public CheckboxFieldBuilder withInstanceJsonLdTypes(List<URI> instanceJsonLdTypes)
    {
      this.instanceJsonLdTypes = List.copyOf(instanceJsonLdTypes);
      return this;
    }

    public CheckboxField build()
    {
      withFieldUi(fieldUiBuilder.build());
      withValueConstraints(valueConstraintsBuilder.build());
      return create(jsonLdContext, jsonLdTypes, jsonLdId, nameToBuild(), description, identifier, version, status,
        previousVersion, derivedFrom, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn,
        preferredLabel, alternateLabels, language, fieldUiToBuild(), valueConstraints, annotations, internalName,
        internalDescription).withInstanceJsonLdTypes(instanceJsonLdTypes);
    }
  }
}

record CheckboxFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                           String name, String description, Optional<String> identifier, Optional<Version> version,
                           Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                           Optional<Integer> minItems, Optional<Integer> maxItems, Optional<URI> propertyUri,
                           Optional<URI> createdBy, Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn,
                           Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel,
                           List<String> alternateLabels, Optional<String> language, FieldUi fieldUi,
                           Optional<ValueConstraints> valueConstraints, Optional<Annotations> annotations,
                           String internalName, String internalDescription,
                       List<URI> instanceJsonLdTypes) implements CheckboxField
{
  public CheckboxFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                           String name, String description, Optional<String> identifier, Optional<Version> version,
                           Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                           Optional<Integer> minItems, Optional<Integer> maxItems, Optional<URI> propertyUri,
                           Optional<URI> createdBy, Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn,
                           Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel,
                           List<String> alternateLabels, Optional<String> language, FieldUi fieldUi,
                           Optional<ValueConstraints> valueConstraints, Optional<Annotations> annotations,
                           String internalName, String internalDescription) {
    this(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status, previousVersion, derivedFrom, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName, internalDescription, List.of());
  }

  @Override public CheckboxField withInstanceJsonLdTypes(List<URI> instanceJsonLdTypes) {
    return new CheckboxFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status, previousVersion, derivedFrom, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName, internalDescription, instanceJsonLdTypes);
  }



  public CheckboxFieldRecord
  {
    FieldSchemaArtifactInvariants.validateMetadata(this, jsonLdId, description, identifier, version, status,
      previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, internalName, internalDescription);
    FieldSchemaArtifactInvariants.validate(this, name, jsonLdContext, jsonLdTypes,
      preferredLabel, alternateLabels, minItems, maxItems, propertyUri, language,
      fieldUi, valueConstraints, annotations);
    minItems = FieldSchemaArtifactInvariants.heldMinItems(true, minItems);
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
