package org.metadatacenter.artifacts.model.core;

import org.metadatacenter.artifacts.model.core.ui.ElementUi;
import org.metadatacenter.artifacts.model.core.ui.ParentArtifactUi;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateListFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateOptionalFieldNotNull;
import static org.metadatacenter.model.ModelNodeNames.ELEMENT_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_MAX_ITEMS;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_MIN_ITEMS;
import static org.metadatacenter.model.ModelNodeNames.PARENT_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.SKOS_ALTLABEL;
import static org.metadatacenter.model.ModelNodeNames.SKOS_PREFLABEL;
import org.jspecify.annotations.Nullable;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.requireBuilderValue;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_NAME;

public non-sealed interface ElementSchemaArtifact extends SchemaArtifact, ChildSchemaArtifact, ParentSchemaArtifact
{
  @Override ElementSchemaArtifact withExtensions(SchemaExtensions extensions);

  /** This element, carrying the keys each child field's stored value schema requires. */
  ElementSchemaArtifact withStoredValueRequirements(StoredValueRequirements storedValueRequirements);

  static ElementSchemaArtifact create(String internalName, String internalDescription,
    LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
    Optional<URI> instanceJsonLdType, String name, String description, Optional<String> identifier,
    Optional<Version> version, Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
    Optional<URI> createdBy, Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn,
    Optional<OffsetDateTime> lastUpdatedOn, LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas,
    LinkedHashMap<String, ElementSchemaArtifact> elementSchemas, boolean isMultiple, Optional<Integer> minItems,
    Optional<Integer> maxItems, Optional<URI> propertyUri, Optional<String> language, ElementUi elementUi,
    Optional<Annotations> annotations)
  {
    return create(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId, instanceJsonLdType.stream().toList(), name,
      description, identifier, version, status, previousVersion, derivedFrom, createdBy, modifiedBy, createdOn,
      lastUpdatedOn, Optional.empty(), List.of(), fieldSchemas, elementSchemas, isMultiple, minItems, maxItems,
      propertyUri, language, elementUi, annotations);
  }

  static ElementSchemaArtifact create(String internalName, String internalDescription,
    LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
    Optional<URI> instanceJsonLdType, String name, String description, Optional<String> identifier,
    Optional<Version> version, Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
    Optional<URI> createdBy, Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn,
    Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel, List<String> alternateLabels,
    LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas,
    LinkedHashMap<String, ElementSchemaArtifact> elementSchemas, boolean isMultiple, Optional<Integer> minItems,
    Optional<Integer> maxItems, Optional<URI> propertyUri, Optional<String> language, ElementUi elementUi,
    Optional<Annotations> annotations)
  {
    return new ElementSchemaArtifactRecord(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId,
      instanceJsonLdType.stream().toList(), name, description, identifier, version, status, previousVersion, derivedFrom, createdBy,
      modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, fieldSchemas, elementSchemas, isMultiple,
      minItems, maxItems, propertyUri, language, elementUi, annotations);
  }

  static ElementSchemaArtifact create(String internalName, String internalDescription,
    LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
    List<URI> instanceJsonLdTypes, String name, String description, Optional<String> identifier,
    Optional<Version> version, Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
    Optional<URI> createdBy, Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn,
    Optional<OffsetDateTime> lastUpdatedOn, LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas,
    LinkedHashMap<String, ElementSchemaArtifact> elementSchemas, boolean isMultiple, Optional<Integer> minItems,
    Optional<Integer> maxItems, Optional<URI> propertyUri, Optional<String> language, ElementUi elementUi,
    Optional<Annotations> annotations)
  {
    return create(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId, instanceJsonLdTypes, name,
      description, identifier, version, status, previousVersion, derivedFrom, createdBy, modifiedBy, createdOn,
      lastUpdatedOn, Optional.empty(), List.of(), fieldSchemas, elementSchemas, isMultiple, minItems, maxItems,
      propertyUri, language, elementUi, annotations);
  }

  static ElementSchemaArtifact create(String internalName, String internalDescription,
    LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
    List<URI> instanceJsonLdTypes, String name, String description, Optional<String> identifier,
    Optional<Version> version, Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
    Optional<URI> createdBy, Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn,
    Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel, List<String> alternateLabels,
    LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas,
    LinkedHashMap<String, ElementSchemaArtifact> elementSchemas, boolean isMultiple, Optional<Integer> minItems,
    Optional<Integer> maxItems, Optional<URI> propertyUri, Optional<String> language, ElementUi elementUi,
    Optional<Annotations> annotations)
  {
    return new ElementSchemaArtifactRecord(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId,
      instanceJsonLdTypes, name, description, identifier, version, status, previousVersion, derivedFrom, createdBy,
      modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, fieldSchemas, elementSchemas, isMultiple,
      minItems, maxItems, propertyUri, language, elementUi, annotations);
  }

  default ParentArtifactUi getUi() {return elementUi();}

  ElementUi elementUi();

  Optional<String> preferredLabel();

  List<String> alternateLabels();

  @Override default void accept(SchemaArtifactVisitor visitor, String path)
  {
    visitor.visitElementSchemaArtifact(this, path);

    for (Map.Entry<String, FieldSchemaArtifact> entry : fieldSchemas().entrySet()) {
      String fieldKey = entry.getKey();
      String childPath = path + "/" + fieldKey;
      FieldSchemaArtifact fieldSchemaArtifact = entry.getValue();
      fieldSchemaArtifact.accept(visitor, childPath);
    }

    for (Map.Entry<String, ElementSchemaArtifact> entry : elementSchemas().entrySet()) {
      String fieldKey = entry.getKey();
      String childPath = path + "/" + fieldKey;
      ElementSchemaArtifact elementSchemaArtifact = entry.getValue();
      elementSchemaArtifact.accept(visitor, childPath);
    }
  }

  static Builder builder()
  {
    return new Builder();
  }

  static Builder builder(ElementSchemaArtifact elementSchemaArtifact)
  {
    return new Builder(elementSchemaArtifact);
  }

  class Builder
  {
    private LinkedHashMap<String, URI> jsonLdContext = new LinkedHashMap<>(
      PARENT_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS);
    private List<URI> jsonLdTypes = new ArrayList<>(List.of(URI.create(ELEMENT_SCHEMA_ARTIFACT_TYPE_IRI)));
    private Optional<URI> jsonLdId = Optional.empty();
    private List<URI> instanceJsonLdTypes = List.of();
    private Optional<URI> createdBy = Optional.empty();
    private Optional<URI> modifiedBy = Optional.empty();
    private Optional<OffsetDateTime> createdOn = Optional.empty();
    private Optional<OffsetDateTime> lastUpdatedOn = Optional.empty();
    private String internalName = "";
    private String internalDescription = "";
    private @Nullable String name;
    private String description = "";
    private Optional<String> identifier = Optional.empty();
    private Optional<Version> version = Optional.of(Version.DEFAULT);
    private Optional<Status> status = Optional.of(Status.DRAFT);
    private Optional<URI> previousVersion = Optional.empty();
    private Optional<URI> derivedFrom = Optional.empty();
    private Optional<String> preferredLabel = Optional.empty();
    private List<String> alternateLabels = new ArrayList<>();
    private LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas = new LinkedHashMap<>();
    private LinkedHashMap<String, ElementSchemaArtifact> elementSchemas = new LinkedHashMap<>();
    private boolean isMultiple = false;
    private Optional<Integer> minItems = Optional.empty();
    private Optional<Integer> maxItems = Optional.empty();
    private Optional<URI> propertyUri = Optional.empty();
    private Optional<String> language = Optional.empty();
    private ElementUi.Builder elementUiBuilder = ElementUi.builder();
    private Optional<Annotations> annotations = Optional.empty();
    private SchemaExtensions extensions = SchemaExtensions.empty();

    public Builder withExtensions(SchemaExtensions extensions) {
      this.extensions = java.util.Objects.requireNonNull(extensions);
      return this;
    }

    private Builder()
    {
    }

    private Builder(ElementSchemaArtifact elementSchemaArtifact)
    {
      this.jsonLdContext = new LinkedHashMap<>(elementSchemaArtifact.jsonLdContext());
      this.jsonLdTypes = new ArrayList<>(elementSchemaArtifact.jsonLdTypes());
      this.jsonLdId = elementSchemaArtifact.jsonLdId();
      this.instanceJsonLdTypes = elementSchemaArtifact.instanceJsonLdTypes();
      this.createdBy = elementSchemaArtifact.createdBy();
      this.modifiedBy = elementSchemaArtifact.modifiedBy();
      this.createdOn = elementSchemaArtifact.createdOn();
      this.lastUpdatedOn = elementSchemaArtifact.lastUpdatedOn();
      this.internalName = elementSchemaArtifact.internalName();
      this.internalDescription = elementSchemaArtifact.internalDescription();
      this.name = elementSchemaArtifact.name();
      this.description = elementSchemaArtifact.description();
      this.identifier = elementSchemaArtifact.identifier();
      this.version = elementSchemaArtifact.version();
      this.status = elementSchemaArtifact.status();
      this.previousVersion = elementSchemaArtifact.previousVersion();
      this.derivedFrom = elementSchemaArtifact.derivedFrom();
      this.preferredLabel = elementSchemaArtifact.preferredLabel();
      this.alternateLabels = new ArrayList<>(elementSchemaArtifact.alternateLabels());
      this.fieldSchemas = new LinkedHashMap<>(elementSchemaArtifact.fieldSchemas());
      this.elementSchemas = new LinkedHashMap<>(elementSchemaArtifact.elementSchemas());
      this.isMultiple = elementSchemaArtifact.isMultiple();
      this.minItems = givenMinItems(elementSchemaArtifact);
      this.maxItems = elementSchemaArtifact.maxItems();
      this.propertyUri = elementSchemaArtifact.propertyUri();
      this.language = elementSchemaArtifact.language();
      this.elementUiBuilder = ElementUi.builder(elementSchemaArtifact.elementUi());
      this.annotations = elementSchemaArtifact.annotations();
      this.extensions = elementSchemaArtifact.extensions();
    }

    /**
     * The lower bound a copied element was given.
     * <p>
     * A repeated element given no bound holds zero, and reads back equal to a repeated element given
     * zero. The builder takes that zero as no bound, so the bound follows the multiplicity the copy
     * ends with. A copy that still repeats holds zero again. A copy set not to repeat holds no bound,
     * which is what an element built without repeating holds. Any other bound is kept as given.
     */
    private static Optional<Integer> givenMinItems(ElementSchemaArtifact elementSchemaArtifact)
    {
      Optional<Integer> minItems = elementSchemaArtifact.minItems();
      boolean heldDefault = elementSchemaArtifact.isMultiple()
        && minItems.equals(Optional.of(ChildSchemaArtifact.DEFAULT_MIN_ITEMS));
      return heldDefault ? Optional.empty() : minItems;
    }

    public Builder withJsonLdType(URI jsonLdType)
    {
      this.jsonLdTypes.add(jsonLdType);
      return this;
    }

    public Builder withJsonLdId(URI jsonLdId)
    {
      this.jsonLdId = Optional.ofNullable(jsonLdId);
      return this;
    }

    public Builder withInstanceJsonLdType(URI instanceJsonLdType) {
      this.instanceJsonLdTypes = instanceJsonLdType == null ? List.of() : List.of(instanceJsonLdType);
      return this;
    }

    public Builder withInstanceJsonLdTypes(List<URI> instanceJsonLdTypes) {
      this.instanceJsonLdTypes = List.copyOf(instanceJsonLdTypes);
      return this;
    }

    public Builder withJsonLdContext(LinkedHashMap<String, URI> jsonLdContext)
    {
      this.jsonLdContext = new LinkedHashMap<>(jsonLdContext);
      return this;
    }

    public Builder withCreatedBy(URI createdBy)
    {
      this.createdBy = Optional.ofNullable(createdBy);
      return this;
    }

    public Builder withModifiedBy(URI modifiedBy)
    {
      this.modifiedBy = Optional.ofNullable(modifiedBy);
      return this;
    }

    public Builder withCreatedOn(OffsetDateTime createdOn)
    {
      this.createdOn = Optional.ofNullable(createdOn);
      return this;
    }

    public Builder withLastUpdatedOn(OffsetDateTime lastUpdatedOn)
    {
      this.lastUpdatedOn = Optional.ofNullable(lastUpdatedOn);
      return this;
    }

    public Builder withInternalName(String internalName)
    {
      this.internalName = internalName;
      return this;
    }

    public Builder withInternalDescription(String internalDescription)
    {
      this.internalDescription = internalDescription;
      return this;
    }

    public Builder withJsonLdTypes(List<URI> jsonLdTypes)
    {
      this.jsonLdTypes = new ArrayList<>(jsonLdTypes);
      return this;
    }

    /**
     * Sets the element's {@code schema:name}. A name made only of whitespace is refused. An empty or
     * null name is accepted here and refused by {@link #build()}. The readers construct an element
     * through its record's factory rather than through this builder, and a copy builder keeps the
     * copied element's name without calling this method, so neither meets the whitespace refusal.
     */
    public Builder withName(@Nullable String name)
    {
      if (name != null && !name.isEmpty() && name.isBlank())
        throw new IllegalArgumentException("whitespace-only name passed to builder");

      this.name = name;

      if (this.internalName.isEmpty())
        this.internalName = name + " element schema";

      if (this.internalDescription.isEmpty())
        this.internalDescription = name + " element schema generated by the CEDAR Artifact Library";

      return this;
    }

    public Builder withDescription(String description)
    {
      this.description = description;
      return this;
    }

    public Builder withIdentifier(String identifier)
    {
      this.identifier = Optional.ofNullable(identifier);
      return this;
    }

    public Builder withVersion(Version version)
    {
      this.version = Optional.ofNullable(version);
      return this;
    }

    public Builder withStatus(Status status)
    {
      this.status = Optional.ofNullable(status);
      return this;
    }

    public Builder withPreviousVersion(URI previousVersion)
    {
      this.previousVersion = Optional.ofNullable(previousVersion);
      return this;
    }

    public Builder withDerivedFrom(URI derivedFrom)
    {
      this.derivedFrom = Optional.ofNullable(derivedFrom);
      return this;
    }

    public Builder withPreferredLabel(String preferredLabel)
    {
      this.preferredLabel = Optional.ofNullable(preferredLabel);
      return this;
    }

    public Builder withAlternateLabels(List<String> alternateLabels)
    {
      BuilderChecks.requireDistinctAlternateLabels(alternateLabels);
      this.alternateLabels = new ArrayList<>(alternateLabels);
      return this;
    }

    public Builder withFieldSchema(String fieldKey, FieldSchemaArtifact fieldSchemaArtifact)
    {
      BuilderChecks.requireChildName(fieldKey);
      if (this.fieldSchemas.containsKey(fieldKey) || this.elementSchemas.containsKey(fieldKey))
        throw new IllegalArgumentException("Element already has a child " + fieldKey);

      this.fieldSchemas.put(fieldKey, fieldSchemaArtifact);
      this.elementUiBuilder.withOrder(fieldKey);
      this.elementUiBuilder.withPropertyLabel(fieldKey, fieldSchemaArtifact.name());
      this.elementUiBuilder.withPropertyDescription(fieldKey, fieldSchemaArtifact.description());
      return this;
    }

    public Builder withFieldSchema(FieldSchemaArtifact fieldSchemaArtifact)
    {
      return withFieldSchema(fieldSchemaArtifact.name(), fieldSchemaArtifact);
    }

    public Builder withFieldSchema(String fieldKey, FieldSchemaArtifact fieldSchemaArtifact, String propertyLabel)
    {
      BuilderChecks.requireChildName(fieldKey);
      if (this.fieldSchemas.containsKey(fieldKey) || this.elementSchemas.containsKey(fieldKey))
        throw new IllegalArgumentException("Element already has a child " + fieldKey);

      this.fieldSchemas.put(fieldKey, fieldSchemaArtifact);
      this.elementUiBuilder.withOrder(fieldKey);
      this.elementUiBuilder.withPropertyLabel(fieldKey, propertyLabel);
      return this;
    }

    public Builder withFieldSchema(String fieldKey, FieldSchemaArtifact fieldSchemaArtifact, String propertyLabel,
      String propertyDescription)
    {
      BuilderChecks.requireChildName(fieldKey);
      if (this.fieldSchemas.containsKey(fieldKey) || this.elementSchemas.containsKey(fieldKey))
        throw new IllegalArgumentException("Element already has a child " + fieldKey);

      this.fieldSchemas.put(fieldKey, fieldSchemaArtifact);
      this.elementUiBuilder.withOrder(fieldKey);
      this.elementUiBuilder.withPropertyLabel(fieldKey, propertyLabel);
      this.elementUiBuilder.withPropertyDescription(fieldKey, propertyDescription);
      return this;
    }

    public Builder withFieldSchema(FieldSchemaArtifact fieldSchemaArtifact, String propertyLabel)
    {
      return withFieldSchema(fieldSchemaArtifact.name(), fieldSchemaArtifact, propertyLabel);
    }

    public Builder withFieldSchema(FieldSchemaArtifact fieldSchemaArtifact, String propertyLabel,
      String propertyDescription)
    {
      return withFieldSchema(fieldSchemaArtifact.name(), fieldSchemaArtifact, propertyLabel, propertyDescription);
    }

    public Builder withElementSchema(String elementKey, ElementSchemaArtifact elementSchemaArtifact)
    {
      BuilderChecks.requireChildName(elementKey);
      if (this.fieldSchemas.containsKey(elementKey) || this.elementSchemas.containsKey(elementKey))
        throw new IllegalArgumentException("Element already has a child " + elementKey);

      this.elementSchemas.put(elementKey, elementSchemaArtifact);
      this.elementUiBuilder.withOrder(elementKey);
      this.elementUiBuilder.withPropertyLabel(elementKey, elementSchemaArtifact.name());
      this.elementUiBuilder.withPropertyDescription(elementKey, elementSchemaArtifact.description());
      return this;
    }

    public Builder withElementSchema(ElementSchemaArtifact elementSchemaArtifact)
    {
      return withElementSchema(elementSchemaArtifact.name(), elementSchemaArtifact);
    }

    public Builder withElementSchema(String elementKey, ElementSchemaArtifact elementSchemaArtifact,
      String propertyLabel)
    {
      BuilderChecks.requireChildName(elementKey);
      if (this.fieldSchemas.containsKey(elementKey) || this.elementSchemas.containsKey(elementKey))
        throw new IllegalArgumentException("Element already has a child " + elementKey);

      this.elementSchemas.put(elementKey, elementSchemaArtifact);
      this.elementUiBuilder.withOrder(elementKey);
      this.elementUiBuilder.withPropertyLabel(elementKey, propertyLabel);
      return this;
    }

    public Builder withElementSchema(String elementKey, ElementSchemaArtifact elementSchemaArtifact,
                                     String propertyLabel, String propertyDescription)
    {
      BuilderChecks.requireChildName(elementKey);
      if (this.fieldSchemas.containsKey(elementKey) || this.elementSchemas.containsKey(elementKey))
        throw new IllegalArgumentException("Element already has a child " + elementKey);

      this.elementSchemas.put(elementKey, elementSchemaArtifact);
      this.elementUiBuilder.withOrder(elementKey);
      this.elementUiBuilder.withPropertyLabel(elementKey, propertyLabel);
      this.elementUiBuilder.withPropertyDescription(elementKey, propertyDescription);
      return this;
    }

    public Builder withElementSchema(ElementSchemaArtifact elementSchemaArtifact, String propertyLabel)
    {
      return withElementSchema(elementSchemaArtifact.name(), elementSchemaArtifact, propertyLabel);
    }

    public Builder withElementSchema(ElementSchemaArtifact elementSchemaArtifact, String propertyLabel,
      String propertyDescription)
    {
      return withElementSchema(elementSchemaArtifact.name(), elementSchemaArtifact, propertyLabel, propertyDescription);
    }

    public Builder withoutFieldSchema(String fieldKey)
    {
      if (!this.fieldSchemas.containsKey(fieldKey)) {
        throw new IllegalArgumentException("Element has no field child " + fieldKey);
      }
      this.fieldSchemas.remove(fieldKey);
      this.elementUiBuilder.withoutOrder(fieldKey);
      this.elementUiBuilder.withoutPropertyLabel(fieldKey);
      this.elementUiBuilder.withoutPropertyDescription(fieldKey);
      return this;
    }

    public Builder withoutElementSchema(String elementKey)
    {
      if (!this.elementSchemas.containsKey(elementKey)) {
        throw new IllegalArgumentException("Element has no element child " + elementKey);
      }
      this.elementSchemas.remove(elementKey);
      this.elementUiBuilder.withoutOrder(elementKey);
      this.elementUiBuilder.withoutPropertyLabel(elementKey);
      this.elementUiBuilder.withoutPropertyDescription(elementKey);
      return this;
    }

    public Builder withIsMultiple(boolean isMultiple)
    {
      this.isMultiple = isMultiple;
      return this;
    }

    public Builder withMinItems(Integer minItems)
    {
      this.minItems = Optional.ofNullable(minItems);
      return this;
    }

    public Builder withMaxItems(Integer maxItems)
    {
      this.maxItems = Optional.ofNullable(maxItems);
      return this;
    }

    public Builder withHeader(String header) {
      this.elementUiBuilder.withHeader(header);
      return this;
    }

    public Builder withFooter(String footer) {
      this.elementUiBuilder.withFooter(footer);
      return this;
    }

    public Builder withPropertyUri(URI propertyUri)
    {
      this.propertyUri = Optional.ofNullable(propertyUri);
      return this;
    }

    public Builder withLanguage(String language)
    {
      this.language = Optional.ofNullable(language);
      return this;
    }

    public Builder withAnnotations(Annotations annotations)
    {
      this.annotations = Optional.ofNullable(annotations);
      return this;
    }

    public ElementSchemaArtifact build()
    {
      return new ElementSchemaArtifactRecord(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId,
        instanceJsonLdTypes, requireBuilderValue(this, name, SCHEMA_ORG_NAME), description, identifier, version, status,
        previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels,
        fieldSchemas, elementSchemas, isMultiple, minItems, maxItems, propertyUri, language, elementUiBuilder.build(),
        annotations).withExtensions(extensions);
    }
  }
}

record ElementSchemaArtifactRecord(String internalName, String internalDescription,
                                   LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes,
                                   Optional<URI> jsonLdId, List<URI> instanceJsonLdTypes, String name,
                                   String description, Optional<String> identifier, Optional<Version> version,
                                   Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                                   Optional<URI> createdBy, Optional<URI> modifiedBy,
                                   Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                                   Optional<String> preferredLabel, List<String> alternateLabels,
                                   LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas,
                                   LinkedHashMap<String, ElementSchemaArtifact> elementSchemas, boolean isMultiple,
                                   Optional<Integer> minItems, Optional<Integer> maxItems, Optional<URI> propertyUri,
                                   Optional<String> language, ElementUi elementUi, Optional<Annotations> annotations, SchemaExtensions extensions,
                                   @com.fasterxml.jackson.annotation.JsonIgnore StoredValueRequirements storedValueRequirements)
  implements ElementSchemaArtifact
{
  public ElementSchemaArtifactRecord(String internalName, String internalDescription,
                                   LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes,
                                   Optional<URI> jsonLdId, List<URI> instanceJsonLdTypes, String name,
                                   String description, Optional<String> identifier, Optional<Version> version,
                                   Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                                   Optional<URI> createdBy, Optional<URI> modifiedBy,
                                   Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                                   Optional<String> preferredLabel, List<String> alternateLabels,
                                   LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas,
                                   LinkedHashMap<String, ElementSchemaArtifact> elementSchemas, boolean isMultiple,
                                   Optional<Integer> minItems, Optional<Integer> maxItems, Optional<URI> propertyUri,
                                   Optional<String> language, ElementUi elementUi, Optional<Annotations> annotations) {
    this(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId, instanceJsonLdTypes, name, description, identifier, version, status, previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, fieldSchemas, elementSchemas, isMultiple, minItems, maxItems, propertyUri, language, elementUi, annotations, SchemaExtensions.empty(), StoredValueRequirements.NONE);
  }

  @Override public ElementSchemaArtifact withExtensions(SchemaExtensions extensions) {
    return new ElementSchemaArtifactRecord(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId,
      instanceJsonLdTypes, name, description, identifier, version, status, previousVersion, derivedFrom, createdBy,
      modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, fieldSchemas, elementSchemas,
      isMultiple, minItems, maxItems, propertyUri, language, elementUi, annotations, extensions,
      storedValueRequirements);
  }

  @Override public ElementSchemaArtifact withStoredValueRequirements(StoredValueRequirements storedValueRequirements) {
    return new ElementSchemaArtifactRecord(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId,
      instanceJsonLdTypes, name, description, identifier, version, status, previousVersion, derivedFrom, createdBy,
      modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, fieldSchemas, elementSchemas,
      isMultiple, minItems, maxItems, propertyUri, language, elementUi, annotations, extensions,
      storedValueRequirements);
  }

  public ElementSchemaArtifactRecord
  {
    java.util.Objects.requireNonNull(extensions, "extensions");
    java.util.Objects.requireNonNull(storedValueRequirements, "storedValueRequirements");
    ParentSchemaArtifactInvariants.validate(this, internalName, internalDescription, name, description,
      jsonLdContext, jsonLdTypes, URI.create(ELEMENT_SCHEMA_ARTIFACT_TYPE_IRI), jsonLdId, instanceJsonLdTypes,
      version, status, previousVersion, derivedFrom, fieldSchemas, elementSchemas, language, elementUi, annotations);
    SchemaArtifactInvariants.validateProvenance(this, identifier, createdBy, modifiedBy, createdOn, lastUpdatedOn);
    ParentSchemaArtifactInvariants.validateChildNames(this, fieldSchemas, elementSchemas,
      ReservedNames.AttributeValueFieldParent.ELEMENT);
    validateOptionalFieldNotNull(this, preferredLabel, SKOS_PREFLABEL);
    validateListFieldNotNull(this, alternateLabels, SKOS_ALTLABEL);
    validateOptionalFieldNotNull(this, propertyUri, "propertyUri");
    validateOptionalFieldNotNull(this, minItems, JSON_SCHEMA_MIN_ITEMS);
    validateOptionalFieldNotNull(this, maxItems, JSON_SCHEMA_MAX_ITEMS);

    ValidationHelper.validateItemBounds(this, name(), minItems, maxItems);

    // The meta-schema requires every document to state a repeated element's lower bound, and both
    // writers state one, zero included. A repeated element given no bound holds zero, so it reads
    // back equal to the element that was built.
    if (isMultiple)
      minItems = Optional.of(minItems.orElse(DEFAULT_MIN_ITEMS));

    jsonLdContext = new LinkedHashMap<>(jsonLdContext);
    jsonLdTypes = List.copyOf(jsonLdTypes);
    instanceJsonLdTypes = List.copyOf(instanceJsonLdTypes);
    alternateLabels = List.copyOf(alternateLabels);
    fieldSchemas = ParentSchemaArtifactInvariants.prunedToOrder(fieldSchemas, elementUi.order());
    elementSchemas = ParentSchemaArtifactInvariants.prunedToOrder(elementSchemas, elementUi.order());
  }

  @Override public LinkedHashMap<String, URI> jsonLdContext()
  {
    return ModelCollections.copyMap(jsonLdContext);
  }

  @Override public LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas()
  {
    return ModelCollections.copyMap(fieldSchemas);
  }

  @Override public LinkedHashMap<String, ElementSchemaArtifact> elementSchemas()
  {
    return ModelCollections.copyMap(elementSchemas);
  }
}
