package org.metadatacenter.artifacts.model.core;

import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.fields.FieldInputType;
import org.metadatacenter.artifacts.model.core.fields.constraints.LinkValueConstraints;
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

public sealed interface LinkField extends FieldSchemaArtifact
{
  @Override default boolean takesInstanceJsonLdTypes() { return true; }

  @Override LinkField withInstanceJsonLdTypes(List<URI> instanceJsonLdTypes);

  static LinkField create(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
    String name, String description, Optional<String> identifier, Optional<Version> version, Optional<Status> status,
    Optional<URI> previousVersion, Optional<URI> derivedFrom, boolean isMultiple, Optional<Integer> minItems,
    Optional<Integer> maxItems, Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy,
    Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel,
    List<String> alternateLabels, Optional<String> language, FieldUi fieldUi,
    Optional<ValueConstraints> valueConstraints, Optional<Annotations> annotations, String internalName,
    String internalDescription)
  {
    return new LinkFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status,
      previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn,
      lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName,
      internalDescription);
  }

  static LinkFieldBuilder builder() {return new LinkFieldBuilder();}

  static LinkFieldBuilder builder(LinkField linkField) {return new LinkFieldBuilder(linkField);}

  final class LinkFieldBuilder extends FieldSchemaArtifactBuilder<LinkField.LinkFieldBuilder>
      implements IriDefaultableFieldBuilder
  {
    private final FieldUi.Builder fieldUiBuilder;
    private final LinkValueConstraints.LinkValueConstraintsBuilder valueConstraintsBuilder;

    public LinkFieldBuilder()
    {
      super(JSON_SCHEMA_OBJECT, FIELD_SCHEMA_ARTIFACT_TYPE_URI);
      withJsonLdContext(new LinkedHashMap<>(FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS));
      this.fieldUiBuilder = FieldUi.builder().withInputType(FieldInputType.LINK);
      this.valueConstraintsBuilder = LinkValueConstraints.builder();
    }

    public LinkFieldBuilder(LinkField linkField)
    {
      super(linkField);
      this.fieldUiBuilder = FieldUi.builder(linkField.fieldUi());
      this.valueConstraintsBuilder = linkField.valueConstraints()
        .map(vc -> LinkValueConstraints.builder(vc.asLinkValueConstraints()))
        .orElseGet(LinkValueConstraints::builder);
    }

    @Override public LinkFieldBuilder withRequiredValue(boolean requiredValue)
    {
      valueConstraintsBuilder.withRequiredValue(requiredValue);
      return this;
    }

    @Override public LinkFieldBuilder withRecommendedValue(boolean recommendedValue)
    {
      valueConstraintsBuilder.withRecommendedValue(recommendedValue);
      return this;
    }

    @Override public LinkFieldBuilder withHidden(boolean hidden)
    {
      fieldUiBuilder.withHidden(hidden);
      return this;
    }


    public LinkFieldBuilder withContinuePreviousLine(boolean continuePreviousLine)
    {
      fieldUiBuilder.withContinuePreviousLine(continuePreviousLine);
      return this;
    }

    public LinkFieldBuilder withDefaultValue(URI uri)
    {
      valueConstraintsBuilder.withDefaultValue(uri);
      return this;
    }

    public LinkFieldBuilder withInstanceJsonLdType(@Nullable URI instanceJsonLdType)
    {
      this.instanceJsonLdTypes = instanceJsonLdType == null ? List.of() : List.of(instanceJsonLdType);
      return this;
    }

    public LinkFieldBuilder withInstanceJsonLdTypes(List<URI> instanceJsonLdTypes)
    {
      this.instanceJsonLdTypes = List.copyOf(instanceJsonLdTypes);
      return this;
    }

    public LinkField build()
    {
      withFieldUi(fieldUiBuilder.build());
      withValueConstraints(valueConstraintsBuilder.build());
      return create(jsonLdContext, jsonLdTypes, jsonLdId, nameToBuild(), description, identifier, version, status,
        previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn,
        lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUiToBuild(), valueConstraints, annotations,
        internalName, internalDescription).withInstanceJsonLdTypes(instanceJsonLdTypes);
    }
  }
}

record LinkFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                       String name, String description, Optional<String> identifier, Optional<Version> version,
                       Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                       boolean isMultiple, Optional<Integer> minItems, Optional<Integer> maxItems,
                       Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy,
                       Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                       Optional<String> preferredLabel, List<String> alternateLabels, Optional<String> language,
                       FieldUi fieldUi, Optional<ValueConstraints> valueConstraints, Optional<Annotations> annotations,
                       String internalName, String internalDescription,
                       List<URI> instanceJsonLdTypes) implements LinkField
{
  public LinkFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                       String name, String description, Optional<String> identifier, Optional<Version> version,
                       Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                       boolean isMultiple, Optional<Integer> minItems, Optional<Integer> maxItems,
                       Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy,
                       Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                       Optional<String> preferredLabel, List<String> alternateLabels, Optional<String> language,
                       FieldUi fieldUi, Optional<ValueConstraints> valueConstraints, Optional<Annotations> annotations,
                       String internalName, String internalDescription) {
    this(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status, previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName, internalDescription, List.of());
  }

  @Override public LinkField withInstanceJsonLdTypes(List<URI> instanceJsonLdTypes) {
    return new LinkFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status, previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName, internalDescription, instanceJsonLdTypes);
  }



  public LinkFieldRecord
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
