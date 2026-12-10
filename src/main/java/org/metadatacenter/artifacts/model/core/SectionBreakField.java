package org.metadatacenter.artifacts.model.core;

import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.core.ui.FieldUi;
import org.metadatacenter.artifacts.model.core.ui.StaticFieldUi;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import static org.metadatacenter.model.ModelNodeNames.STATIC_FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.STATIC_FIELD_SCHEMA_ARTIFACT_TYPE_URI;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_OBJECT;

public sealed interface SectionBreakField extends FieldSchemaArtifact
{
  @Override SectionBreakField withExtensions(SchemaExtensions extensions);

  static SectionBreakField create(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes,
    Optional<URI> jsonLdId, String name, String description, Optional<String> identifier, Optional<Version> version,
    Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom, Optional<URI> createdBy,
    Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
    Optional<String> preferredLabel, Optional<String> language, FieldUi fieldUi, Optional<Annotations> annotations,
    String internalName, String internalDescription)
  {
    return new SectionBreakFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version,
        status, previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel,
      Collections.emptyList(), language, fieldUi, Optional.empty(), annotations, internalName,
      internalDescription);
  }

  /** Full metadata overload; the legacy factory remains source-compatible. */
  static SectionBreakField create(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
    String name, String description, Optional<String> identifier, Optional<Version> version, Optional<Status> status,
    Optional<URI> previousVersion, Optional<URI> derivedFrom, Optional<URI> createdBy, Optional<URI> modifiedBy,
    Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel,
    List<String> alternateLabels, Optional<String> language, FieldUi fieldUi,
    Optional<ValueConstraints> valueConstraints, Optional<Annotations> annotations, String internalName,
    String internalDescription)
  {
    return new SectionBreakFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version,
        status, previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel,
        alternateLabels, language, fieldUi, valueConstraints, annotations, internalName, internalDescription);
  }

  default boolean isMultiple() {return false;}

  default Optional<Integer> minItems() {return Optional.empty();}

  default Optional<Integer> maxItems() {return Optional.empty();}

  default Optional<URI> propertyUri() {return Optional.empty();}

  static SectionBreakFieldBuilder builder() {return new SectionBreakFieldBuilder();}

  static SectionBreakFieldBuilder builder(SectionBreakField sectionBreakField)
  {
    return new SectionBreakFieldBuilder(sectionBreakField);
  }

  final class SectionBreakFieldBuilder extends FieldSchemaArtifactBuilder<SectionBreakField.SectionBreakFieldBuilder>
  {
    private final StaticFieldUi.SectionBreakFieldUiBuilder fieldUiBuilder;

    public SectionBreakFieldBuilder()
    {
      super(JSON_SCHEMA_OBJECT, STATIC_FIELD_SCHEMA_ARTIFACT_TYPE_URI);
      withJsonLdContext(new LinkedHashMap<>(STATIC_FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS));
      this.fieldUiBuilder = StaticFieldUi.sectionBreakFieldUiBuilder();
    }

    public SectionBreakFieldBuilder(SectionBreakField sectionBreakField)
    {
      super(sectionBreakField);
      this.fieldUiBuilder = StaticFieldUi.sectionBreakFieldUiBuilder(sectionBreakField.fieldUi().asStaticFieldUi());
    }

    @Override public SectionBreakFieldBuilder withRequiredValue(boolean requiredValue)
    {
      return this;
    }

    @Override public SectionBreakFieldBuilder withRecommendedValue(boolean recommendedValue)
    {
      return this;
    }

    @Override public SectionBreakFieldBuilder withHidden(boolean hidden)
    {
      fieldUiBuilder.withHidden(hidden);
      return this;
    }

    public SectionBreakFieldBuilder withContent(String content)
    {
      fieldUiBuilder.withContent(content);
      return this;
    }

    public SectionBreakField build()
    {
      withFieldUi(fieldUiBuilder.build());
      return create(jsonLdContext, jsonLdTypes, jsonLdId, nameToBuild(), description, identifier, version,
        status, previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel,
        alternateLabels, language, fieldUiToBuild(), valueConstraints, annotations, internalName, internalDescription).withExtensions(extensions);
    }
  }
}

record SectionBreakFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                               String name, String description, Optional<String> identifier, Optional<Version> version,
                               Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                               Optional<URI> createdBy, Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn,
                               Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel,
                               List<String> alternateLabels, Optional<String> language, FieldUi fieldUi,
                               Optional<ValueConstraints> valueConstraints, Optional<Annotations> annotations,
                               String internalName, String internalDescription, SchemaExtensions extensions) implements SectionBreakField
{
  public SectionBreakFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                               String name, String description, Optional<String> identifier, Optional<Version> version,
                               Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                               Optional<URI> createdBy, Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn,
                               Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel,
                               List<String> alternateLabels, Optional<String> language, FieldUi fieldUi,
                               Optional<ValueConstraints> valueConstraints, Optional<Annotations> annotations,
                               String internalName, String internalDescription) {
    this(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status, previousVersion,
      derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language,
      fieldUi, valueConstraints, annotations, internalName, internalDescription, SchemaExtensions.empty());
  }

  @Override public SectionBreakField withExtensions(SchemaExtensions extensions) {
    return new SectionBreakFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier,
      version, status, previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn,
      preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName,
      internalDescription, extensions);
  }

  public SectionBreakFieldRecord
  {
    java.util.Objects.requireNonNull(extensions, "extensions");
    FieldSchemaArtifactInvariants.validateMetadata(this, jsonLdId, description, identifier, version, status,
      previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, internalName, internalDescription);
    FieldSchemaArtifactInvariants.validateStatic(this, name, jsonLdContext, jsonLdTypes,
      preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations);
    jsonLdContext = FieldSchemaArtifactInvariants.staticContext();
    jsonLdTypes = List.copyOf(jsonLdTypes);
    alternateLabels = List.copyOf(alternateLabels);
  }

  @Override public LinkedHashMap<String, URI> jsonLdContext()
  {
    return ModelCollections.copyMap(jsonLdContext);
  }
}
