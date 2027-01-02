package org.metadatacenter.artifacts.model.reader;

import org.metadatacenter.model.validation.IdentifierPolicy;
import org.metadatacenter.model.validation.TextPolicy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.AnnotationValue;
import org.metadatacenter.artifacts.model.core.Annotations;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.BooleanFieldInstance;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TermProvenance;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.model.validation.TermProvenancePolicy;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.ReservedNames;
import org.metadatacenter.artifacts.model.core.SchemaArtifact;
import org.metadatacenter.artifacts.model.core.StoredValueRequirements;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.FieldInputType;

import org.metadatacenter.artifacts.model.core.fields.InputTimeFormat;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.core.ui.ElementUi;
import org.metadatacenter.artifacts.model.core.ui.FieldUi;
import org.metadatacenter.artifacts.model.core.ui.NumericFieldUi;
import org.metadatacenter.artifacts.model.core.ui.StaticFieldUi;
import org.metadatacenter.artifacts.model.core.ui.TemplateUi;
import org.metadatacenter.artifacts.model.core.ui.TemporalFieldUi;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBinding;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.metadatacenter.model.ModelNodeNames.ANNOTATIONS;
import static org.metadatacenter.model.ModelNodeNames.ARTIFACT_CONTEXT_ENTRIES;
import static org.metadatacenter.model.ModelNodeNames.BIBO_STATUS;
import static org.metadatacenter.model.ModelNodeNames.ELEMENT_INSTANCE_ARTIFACT_KEYWORDS;
import static org.metadatacenter.model.ModelNodeNames.ELEMENT_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeNames.FIELD_INSTANCE_ARTIFACT_KEYWORDS;
import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeNames.INPUT_TYPES;
import static org.metadatacenter.model.ModelNodeNames.INSTANCE_ARTIFACT_KEYWORDS;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_CONTEXT;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_ID;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_LANGUAGE;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_NEST;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_TYPE;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_VALUE;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_ARRAY;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_DESCRIPTION;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_ENUM;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_ITEMS;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_MAX_ITEMS;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_MIN_ITEMS;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_OBJECT;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_PROPERTIES;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_REQUIRED;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_TITLE;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_TYPE;
import static org.metadatacenter.model.ModelNodeNames.OSLC_MODIFIED_BY;
import static org.metadatacenter.model.ModelNodeNames.PAV_CREATED_BY;
import static org.metadatacenter.model.ModelNodeNames.PAV_CREATED_ON;
import static org.metadatacenter.model.ModelNodeNames.PAV_DERIVED_FROM;
import static org.metadatacenter.model.ModelNodeNames.PAV_LAST_UPDATED_ON;
import static org.metadatacenter.model.ModelNodeNames.PAV_PREVIOUS_VERSION;
import static org.metadatacenter.model.ModelNodeNames.PAV_VERSION;
import static org.metadatacenter.model.ModelNodeNames.RDFS_LABEL;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_IS_BASED_ON;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_DESCRIPTION;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_IDENTIFIER;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_NAME;
import static org.metadatacenter.model.ModelNodeNames.SKOS_ALTLABEL;
import static org.metadatacenter.model.ModelNodeNames.SKOS_NOTATION;
import static org.metadatacenter.model.ModelNodeNames.SKOS_PREFLABEL;
import static org.metadatacenter.model.ModelNodeNames.STATIC_FIELD_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeNames.TEMPLATE_INSTANCE_ARTIFACT_KEYWORDS;
import static org.metadatacenter.model.ModelNodeNames.TEMPLATE_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeNames.UI;
import static org.metadatacenter.model.ModelNodeNames.UI_CONTENT;
import static org.metadatacenter.model.ModelNodeNames.UI_CONTINUE_PREVIOUS_LINE;
import static org.metadatacenter.model.ModelNodeNames.FIELD_INPUT_TYPE_ATTRIBUTE_VALUE;
import static org.metadatacenter.model.ModelNodeNames.UI_FIELD_INPUT_TYPE;
import static org.metadatacenter.model.ModelNodeNames.UI_FOOTER;
import static org.metadatacenter.model.ModelNodeNames.UI_HEADER;
import static org.metadatacenter.model.ModelNodeNames.UI_HEIGHT;
import static org.metadatacenter.model.ModelNodeNames.UI_HIDDEN;
import static org.metadatacenter.model.ModelNodeNames.UI_INPUT_TIME_FORMAT;
import static org.metadatacenter.model.ModelNodeNames.UI_ORDER;
import static org.metadatacenter.model.ModelNodeNames.UI_PROPERTY_DESCRIPTIONS;
import static org.metadatacenter.model.ModelNodeNames.UI_PROPERTY_LABELS;
import static org.metadatacenter.model.ModelNodeNames.UI_TEMPORAL_GRANULARITY;
import static org.metadatacenter.model.ModelNodeNames.UI_TIMEZONE_ENABLED;
import static org.metadatacenter.model.ModelNodeNames.UI_VALUE_RECOMMENDATION_ENABLED;
import static org.metadatacenter.model.ModelNodeNames.UI_SIZE;
import static org.metadatacenter.model.ModelNodeNames.UI_WIDTH;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_RECOMMENDED_VALUE;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_REQUIRED_VALUE;
import static org.metadatacenter.model.ModelNodeValues.TEMPORAL_GRANULARITIES;
import static org.metadatacenter.model.ModelNodeValues.TIME_FORMATS;
import static org.metadatacenter.model.core.CedarModelVocabulary.VALUE_LABEL;

import static org.metadatacenter.artifacts.model.reader.JsonArtifactShapeChecks.*;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_SCHEMA_VERSION;
import static org.metadatacenter.artifacts.model.reader.JsonNodeReaders.*;
import static org.metadatacenter.artifacts.model.reader.JsonValueConstraintsReader.*;

public class JsonArtifactReader implements ArtifactReader<ObjectNode> {

  private final boolean requireChildPropertyIris;

  public JsonArtifactReader() {
    this(true);
  }

  private JsonArtifactReader(boolean requireChildPropertyIris) {
    this.requireChildPropertyIris = requireChildPropertyIris;
  }

  /**
   * Returns a reader for pre-minting authoring drafts whose ordinary child fields and elements may
   * omit {@code @context} property IRIs until server normalization assigns them. Any mapping that
   * is present must still be a valid absolute IRI.
   */
  public static JsonArtifactReader forAuthoring() {
    return new JsonArtifactReader(false);
  }

  /**
   * Read a JSON Schema specification for a template schema artifact
   * <p></p>
   * An example template schema artifact specification could look as follows:
   * <pre>
   * {
   *   "$schema": "http://json-schema.org/draft-04/schema#",
   *   "type": "object",
   *   "title": "Study template schema", "description": "Study template schema generated by the CEDAR Artifact Library",
   *   "schema:name": "Study", "schema:description": "Study template",
   *   "schema:schemaVersion": "1.6.0", "schema:identifier": "id1212132",
   *   "pav:version": "0.0.1", "bibo:status": "bibo:draft",
   *   "pav:previousVersion": "https://repo.metadatacenter.org/templates/54343",
   *   "pav:derivedFrom": "https://repo.metadatacenter.org/templates/232323",
   *   "@id": "https://repo.metadatacenter.org/templates/474378",
   *   "pav:createdOn": "2023-07-28T11:10:41-07:00", "pav:createdBy": "https://metadatacenter.org/users/656433",
   *   "pav:lastUpdatedOn": "2023-07-28T11:10:41-07:00", "oslc:modifiedBy": "https://metadatacenter.org/users/524332",
   *   "@context": { ... },
   *   "properties": { ... },
   *   "required": [ "@context", "@id",
   *                 "schema:isBasedOn", "schema:name", "schema:description",
   *                 "pav:createdOn", "pav:createdBy", "pav:lastUpdatedOn", "oslc:modifiedBy",
   *                 "Child Name 1", ... "Child Name n"],
   *   "additionalProperties": false,
   *   "_ui": { ... }
   *  }
   * </pre>
   */
  public TemplateSchemaArtifact readTemplateSchemaArtifact(ObjectNode sourceNode) {
    return readTemplateSchemaArtifact(sourceNode, "");
  }

  /**
   * The terms a schema artifact's {@code @context} maps to IRIs. The context also states the artifact's
   * language, which the model holds as its language.
   */
  private static LinkedHashMap<String, URI> readSchemaContext(ObjectNode sourceNode, String path) {
    JsonNode term = sourceNode.path(JSON_LD_CONTEXT).get(ANNOTATIONS);
    if (term != null && !JSON_LD_NEST.equals(term.textValue()))
      throw new ArtifactParseException("_annotations must map to @nest", ANNOTATIONS, path + "/" + JSON_LD_CONTEXT);
    LinkedHashMap<String, URI> context = readContextTerms(sourceNode, path);
    context.remove(JSON_LD_LANGUAGE);
    return context;
  }

  /** True for the top-level artifact's path; recursive child reads use a deeper path. */
  private static boolean isRootPath(String path) {
    return path.isEmpty() || "/".equals(path);
  }

  /**
   * Read a JSON Schema specification for an element schema artifact
   * <p></p>
   * An example JSON Schema element artifact specification could look as follows:
   * <pre>
   * {
   *   "$schema": "http://json-schema.org/draft-04/schema#",
   *   "type": "object",
   *   "title": "Address element schema", "description": "Address element schema generated by the CEDAR Template Editor 2.6.19",
   *   "schema:name": "Address", "schema:description": "Address element",
   *   "schema:schemaVersion": "1.6.0", "schema:identifier": "id999434",
   *   "pav:version": "0.0.1", "bibo:status": "bibo:draft",
   *   "pav:previousVersion": "https://repo.metadatacenter.org/template-elements/54343",
   *   "pav:derivedFrom": "https://repo.metadatacenter.org/template-elements/232323",
   *   "@type": "https://schema.metadatacenter.org/core/TemplateElement",
   *   "@id": "https://repo.metadatacenter.org/template-elements/474378",
   *   "pav:createdOn": "2023-07-28T11:10:41-07:00", "pav:createdBy": "https://metadatacenter.org/users/656433",
   *   "pav:lastUpdatedOn": "2023-07-28T11:10:41-07:00", "oslc:modifiedBy": "https://metadatacenter.org/users/524332",
   *   "@context": { ... },
   *   "properties": { ... },
   *   "required": [ "@context", "@id", "Child Name 1", ... "Child Name n"],
   *   "additionalProperties": false,
   *   "_ui": { ... }
   *  }
   * </pre>
   */
  public ElementSchemaArtifact readElementSchemaArtifact(ObjectNode sourceNode) {
    String name = readRequiredNonEmptyString(sourceNode, "/", SCHEMA_ORG_NAME);
    return readElementSchemaArtifact(sourceNode, "", name, false, Optional.empty(), Optional.empty(), Optional.empty());
  }

  /**
   * Read a JSON Schema specification for a field schema artifact
   * <p></p>
   * An example JSON Schema field artifact could look as follows:
   * <pre>
   * {
   *   "$schema": "http://json-schema.org/draft-04/schema#",
   *   "type": "object",
   *   "title": "Disease field schema", "description": "Disease field schema generated by the CEDAR Template Editor 2.6.19",
   *   "schema:name": "Disease", "schema:description": "Please enter a disease",
   *   "schema:schemaVersion": "1.6.0", "schema:identifier": "id5666",
   *   "pav:version": "0.0.1", "bibo:status": "bibo:draft",
   *   "pav:previousVersion": "https://repo.metadatacenter.org/template-fields/435454",
   *   "pav:derivedFrom": "https://repo.metadatacenter.org/template-fields/893443",
   *   "@type": "https://schema.metadatacenter.org/core/TemplateField",
   *   "@id": "https://repo.metadatacenter.org/template-fields/127666",
   *   "pav:createdOn": "2023-07-28T11:10:41-07:00", "pav:createdBy": "https://metadatacenter.org/users/656433",
   *   "pav:lastUpdatedOn": "2023-07-28T11:10:41-07:00", "oslc:modifiedBy": "https://metadatacenter.org/users/524332",
   *   "@context": { ... },
   *   "properties": { ... },
   *   "required": [ "@id" ],
   *   "additionalProperties": false,
   *   "skos:prefLabel": "Condition", "skos:altLabel": [ "Problem", "Illness" ],
   *   "_valueConstraints": { ... },
   *   "_ui": { ... }
   *  }
   * </pre>
   */
  public FieldSchemaArtifact readFieldSchemaArtifact(ObjectNode sourceNode) {
    // Whether a field repeats, and how often, is what a template or element says of its child, so
    // a field written on its own has neither. The one array a standalone field document may be is
    // the meta-schema's form of an attribute-value field, a list of attribute names by nature, and
    // the bounds that array states are no field's. Any other array is refused, as the validator
    // refuses it.
    ObjectNode fieldNode = sourceNode;
    JsonNode jsonSchemaTypeNode = sourceNode.get(JSON_SCHEMA_TYPE);
    if (jsonSchemaTypeNode != null && jsonSchemaTypeNode.isTextual()
        && JSON_SCHEMA_ARRAY.equals(jsonSchemaTypeNode.asText())) {
      JsonNode items = sourceNode.get(JSON_SCHEMA_ITEMS);
      boolean isAttributeValue = items != null && items.isObject()
          && FIELD_INPUT_TYPE_ATTRIBUTE_VALUE.equals(items.path(UI).path(UI_FIELD_INPUT_TYPE).asText());
      if (!isAttributeValue)
        throw new ArtifactParseException("A field written on its own does not repeat, so it is an object, not an "
            + "array; only a template or an element repeats a field", JSON_SCHEMA_TYPE, "/");
      fieldNode = (ObjectNode) items;
    }

    // Whether a field is required or recommended is likewise what a parent says of its child. The
    // meta-schema requires every field to state requiredValue, so a field on its own states false.
    for (String requirement : List.of(VALUE_CONSTRAINTS_REQUIRED_VALUE, VALUE_CONSTRAINTS_RECOMMENDED_VALUE)) {
      if (fieldNode.path(VALUE_CONSTRAINTS).path(requirement).asBoolean(false))
        throw new ArtifactParseException("A field written on its own is not " + (requirement.equals(
            VALUE_CONSTRAINTS_REQUIRED_VALUE) ? "required" : "recommended") + "; only a template or an element "
            + "requires or recommends a field", requirement, "/" + VALUE_CONSTRAINTS);
    }

    String name = readRequiredNonEmptyString(fieldNode, "/", SCHEMA_ORG_NAME);
    return readFieldSchemaArtifact(fieldNode, "", name, false, true, Optional.empty(), Optional.empty(),
        Optional.empty());
  }

  /**
   * Read a JSON-LD template instance artifact
   * <p></p>
   * An example template instance artifact could look as follows:
   * <pre>
   *   {
   *   "@context": {
   *     "xsd": "http://www.w3.org/2001/XMLSchema#",
   *     "pav": "http://purl.org/pav/",
   *     "schema": "http://schema.org/",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "skos": "http://www.w3.org/2004/02/skos/core#",
   *     "schema:name": {"@type": "xsd:string" },
   *     "schema:description": { "@type": "xsd:string" },
   *     "pav:derivedFrom": { "@type": "@id" },
   *     "pav:createdOn": { "@type": "xsd:dateTime" },
   *     "pav:createdBy": { "@type": "@id" },
   *     "pav:lastUpdatedOn": { "@type": "xsd:dateTime" },
   *     "oslc:modifiedBy": { "@type": "@id" },
   *     "schema:isBasedOn": { "@type": "@id" },
   *     "skos:notation": { "@type": "xsd:string" },
   *     "rdfs:label": { "@type": "xsd:string" }
   *   },
   *   "@id": "https://repo.metadatacenter.org/template-instances/66776767"
   *   "schema:isBasedOn": "https://repo.metadatacenter.org/templates/5454545",
   *   "schema:name": "Study metadata", "schema:description": "",
   *   "pav:createdOn": "2023-08-01T11:03:05-07:00",
   *   "pav:createdBy": "https://metadatacenter.org/users/344343",
   *   "pav:lastUpdatedOn": "2023-08-01T11:03:05-07:00",
   *   "oslc:modifiedBy": "https://metadatacenter.org/users/5666565"
   * }
   * </pre>
   */
  public TemplateInstanceArtifact readTemplateInstanceArtifact(ObjectNode sourceNode) {
    return readTemplateInstanceArtifact(sourceNode, "");
  }

  private TemplateSchemaArtifact readTemplateSchemaArtifact(ObjectNode sourceNode, String path) {
    LinkedHashMap<String, URI> jsonLdContext = readSchemaContext(sourceNode, path);
    List<URI> jsonLdTypes = readUriArray(sourceNode, path, JSON_LD_TYPE);
    Optional<URI> jsonLdId = readSchemaJsonLdId(sourceNode, path);
    List<URI> instanceJsonLdType = readInstanceJsonLdTypes(sourceNode, path);
    Optional<URI> createdBy = readStandaloneUri(sourceNode, path, PAV_CREATED_BY);
    Optional<URI> modifiedBy = readStandaloneUri(sourceNode, path, OSLC_MODIFIED_BY);
    Optional<OffsetDateTime> createdOn = readOffsetDateTime(sourceNode, path, PAV_CREATED_ON);
    Optional<OffsetDateTime> lastUpdatedOn = readOffsetDateTime(sourceNode, path, PAV_LAST_UPDATED_ON);
    // `title` is derived, not read: it restates the artifact's name and says what kind of thing the
    // name belongs to. Still required to be present, because the meta-schema demands the key and
    // this reader does not decide that; its stored value is simply not what the model carries.
    readRequiredString(sourceNode, path, JSON_SCHEMA_TITLE);
    String internalDescription = readString(sourceNode, path, JSON_SCHEMA_DESCRIPTION, "");
    String name = readRequiredNonEmptyString(sourceNode, path, SCHEMA_ORG_NAME);
    String internalName = SchemaArtifact.internalNameFor(name, SchemaArtifact.Kind.TEMPLATE);
    String description = readRequiredString(sourceNode, path, SCHEMA_ORG_DESCRIPTION);
    Optional<String> identifier = readString(sourceNode, path, SCHEMA_ORG_IDENTIFIER);
    // Default version/status on the top-level artifact only; preserve absence on nested children.
    ArtifactDefaults.Policy defaultingPolicy =
      isRootPath(path) ? ArtifactDefaults.Policy.APPLY : ArtifactDefaults.Policy.PRESERVE;
    Optional<Version> version = ArtifactDefaults.version(readVersion(sourceNode, path, PAV_VERSION), defaultingPolicy);
    Optional<Status> status = ArtifactDefaults.status(readStatus(sourceNode, path, BIBO_STATUS), defaultingPolicy);
    Optional<URI> previousVersion = readStandaloneUri(sourceNode, path, PAV_PREVIOUS_VERSION);
    Optional<URI> derivedFrom = readDerivedFrom(sourceNode, path);
    LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas = new LinkedHashMap<>();
    LinkedHashMap<String, ElementSchemaArtifact> elementSchemas = new LinkedHashMap<>();
    LinkedHashMap<String, URI> childPropertyUris = getChildPropertyUris(sourceNode, path);
    Optional<String> language = readLanguage(sourceNode, path);
    Optional<Annotations> annotations = readAnnotations(sourceNode, path, ANNOTATIONS);
    LinkedHashMap<String, List<String>> storedValueRequired = new LinkedHashMap<>();
    Map<String, String> childSchemaOrgNames = readNestedFieldAndElementSchemaArtifacts(sourceNode, path, fieldSchemas,
        elementSchemas, childPropertyUris, storedValueRequired);
    TemplateUi templateUi = readTemplateUi(sourceNode, path, UI, childSchemaOrgNames);

    checkArtifactJsonSchemaSchemaUri(sourceNode, path);
    checkArtifactJsonSchemaType(sourceNode, path, JSON_SCHEMA_OBJECT);
    checkTemplateSchemaArtifactJsonLdType(jsonLdTypes, path);
    checkParentSchemaArtifactContext(sourceNode, path);
    Version declaredModelVersion = checkSchemaArtifactModelVersion(sourceNode, path);

    TemplateSchemaArtifact template = TemplateSchemaArtifact.create(jsonLdContext, jsonLdTypes, jsonLdId,
        instanceJsonLdType, name, description, identifier, version, status, previousVersion, derivedFrom, createdBy,
        modifiedBy, createdOn, lastUpdatedOn, fieldSchemas, elementSchemas, language, templateUi, annotations,
        internalName, internalDescription)
        .withStoredValueRequirements(new StoredValueRequirements(storedValueRequired));
    ValueConstraintBindingReader.checkModelVersion(Optional.of(declaredModelVersion), template,
        SCHEMA_ORG_SCHEMA_VERSION, isRootPath(path) ? "/" : path);
    return template;
  }

  private ElementSchemaArtifact readElementSchemaArtifact(ObjectNode sourceNode, String path, String childKey,
                                                          boolean isMultiInstance, Optional<Integer> minItems,
                                                          Optional<Integer> maxItems, Optional<URI> propertyUri) {
    LinkedHashMap<String, URI> jsonLdContext = readSchemaContext(sourceNode, path);
    List<URI> jsonLdTypes = readUriArray(sourceNode, path, JSON_LD_TYPE);
    Optional<URI> jsonLdId = readSchemaJsonLdId(sourceNode, path);
    List<URI> instanceJsonLdType = readInstanceJsonLdTypes(sourceNode, path);
    Optional<URI> createdBy = readStandaloneUri(sourceNode, path, PAV_CREATED_BY);
    Optional<URI> modifiedBy = readStandaloneUri(sourceNode, path, OSLC_MODIFIED_BY);
    Optional<OffsetDateTime> createdOn = readOffsetDateTime(sourceNode, path, PAV_CREATED_ON);
    Optional<OffsetDateTime> lastUpdatedOn = readOffsetDateTime(sourceNode, path, PAV_LAST_UPDATED_ON);
    readRequiredString(sourceNode, path, JSON_SCHEMA_TITLE);
    String internalDescription = readString(sourceNode, path, JSON_SCHEMA_DESCRIPTION, "");
    String schemaOrgName = readRequiredNonEmptyString(sourceNode, path, SCHEMA_ORG_NAME);
    String internalName = SchemaArtifact.internalNameFor(schemaOrgName, SchemaArtifact.Kind.ELEMENT);
    String schemaOrgDescription = readRequiredString(sourceNode, path, SCHEMA_ORG_DESCRIPTION);
    Optional<String> schemaOrgIdentifier = readString(sourceNode, path, SCHEMA_ORG_IDENTIFIER);
    // Default version/status on the top-level artifact only; preserve absence on nested children.
    ArtifactDefaults.Policy defaultingPolicy =
      isRootPath(path) ? ArtifactDefaults.Policy.APPLY : ArtifactDefaults.Policy.PRESERVE;
    Optional<Version> version = ArtifactDefaults.version(readVersion(sourceNode, path, PAV_VERSION), defaultingPolicy);
    Optional<Status> status = ArtifactDefaults.status(readStatus(sourceNode, path, BIBO_STATUS), defaultingPolicy);
    Optional<URI> previousVersion = readStandaloneUri(sourceNode, path, PAV_PREVIOUS_VERSION);
    Optional<URI> derivedFrom = readDerivedFrom(sourceNode, path);
    Optional<String> preferredLabel = readString(sourceNode, path, SKOS_PREFLABEL);
    List<String> alternateLabels = readStringArray(sourceNode, path, SKOS_ALTLABEL);
    LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas = new LinkedHashMap<>();
    LinkedHashMap<String, ElementSchemaArtifact> elementSchemas = new LinkedHashMap<>();
    Optional<String> language = readLanguage(sourceNode, path);
    LinkedHashMap<String, URI> childPropertyUris = getChildPropertyUris(sourceNode, path);
    Optional<Annotations> annotations = readAnnotations(sourceNode, path, ANNOTATIONS);

    checkArtifactJsonSchemaSchemaUri(sourceNode, path, isRootPath(path));
    checkArtifactJsonSchemaType(sourceNode, path, JSON_SCHEMA_OBJECT);
    checkElementSchemaArtifactJsonLdType(jsonLdTypes, path);
    checkParentSchemaArtifactContext(sourceNode, path);
    Version declaredModelVersion = checkSchemaArtifactModelVersion(sourceNode, path);

    LinkedHashMap<String, List<String>> storedValueRequired = new LinkedHashMap<>();
    Map<String, String> childSchemaOrgNames = readNestedFieldAndElementSchemaArtifacts(sourceNode, path, fieldSchemas,
        elementSchemas, childPropertyUris, storedValueRequired);

    ElementUi elementUi = readElementUi(sourceNode, path, UI, childSchemaOrgNames);

    ElementSchemaArtifact element = ElementSchemaArtifact.create(internalName, internalDescription, jsonLdContext,
        jsonLdTypes, jsonLdId, instanceJsonLdType, schemaOrgName, schemaOrgDescription, schemaOrgIdentifier, version,
        status, previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel,
        alternateLabels, fieldSchemas, elementSchemas, isMultiInstance, minItems, maxItems, propertyUri, language,
        elementUi, annotations)
        .withStoredValueRequirements(new StoredValueRequirements(storedValueRequired));
    ValueConstraintBindingReader.checkModelVersion(Optional.of(declaredModelVersion), element,
        SCHEMA_ORG_SCHEMA_VERSION, isRootPath(path) ? "/" : path);
    return element;
  }

  private FieldSchemaArtifact readFieldSchemaArtifact(ObjectNode sourceNode, String path, String childKey,
                                                      boolean isMultiInstance, boolean isStandalone,
                                                      Optional<Integer> minItems, Optional<Integer> maxItems,
                                                      Optional<URI> propertyUri) {
    LinkedHashMap<String, URI> jsonLdContext = readSchemaContext(sourceNode, path);
    List<URI> jsonLdTypes = readUriArray(sourceNode, path, JSON_LD_TYPE);
    Optional<URI> jsonLdId = readSchemaJsonLdId(sourceNode, path);
    Optional<URI> createdBy = readStandaloneUri(sourceNode, path, PAV_CREATED_BY);
    Optional<URI> modifiedBy = readStandaloneUri(sourceNode, path, OSLC_MODIFIED_BY);
    Optional<OffsetDateTime> createdOn = readOffsetDateTime(sourceNode, path, PAV_CREATED_ON);
    Optional<OffsetDateTime> lastUpdatedOn = readOffsetDateTime(sourceNode, path, PAV_LAST_UPDATED_ON);
    readRequiredString(sourceNode, path, JSON_SCHEMA_TITLE);
    String internalDescription = readString(sourceNode, path, JSON_SCHEMA_DESCRIPTION, "");
    String schemaOrgName = readRequiredNonEmptyString(sourceNode, path, SCHEMA_ORG_NAME);
    String internalName = SchemaArtifact.internalNameFor(schemaOrgName, SchemaArtifact.Kind.FIELD);
    String schemaOrgDescription = readRequiredString(sourceNode, path, SCHEMA_ORG_DESCRIPTION);
    Optional<String> schemaOrgIdentifier = readString(sourceNode, path, SCHEMA_ORG_IDENTIFIER);
    // Default version/status on the top-level artifact only; preserve absence on nested children.
    ArtifactDefaults.Policy defaultingPolicy =
      isRootPath(path) ? ArtifactDefaults.Policy.APPLY : ArtifactDefaults.Policy.PRESERVE;
    Optional<Version> version = ArtifactDefaults.version(readVersion(sourceNode, path, PAV_VERSION), defaultingPolicy);
    Optional<Status> status = ArtifactDefaults.status(readStatus(sourceNode, path, BIBO_STATUS), defaultingPolicy);
    Optional<URI> previousVersion = readStandaloneUri(sourceNode, path, PAV_PREVIOUS_VERSION);
    Optional<URI> derivedFrom = readDerivedFrom(sourceNode, path);
    Optional<String> preferredLabel = readString(sourceNode, path, SKOS_PREFLABEL);
    List<String> alternateLabels = readStringArray(sourceNode, path, SKOS_ALTLABEL);
    Optional<String> language = readLanguage(sourceNode, path);
    FieldUi fieldUi = readFieldUi(sourceNode, path, UI);
    String fieldPath = isRootPath(path) ? "/" : path;
    Optional<ValueConstraintBinding> valueConstraintBinding = ValueConstraintBindingReader.json(sourceNode, fieldPath);
    if (valueConstraintBinding.isPresent())
      ValueConstraintBindingReader.checkJsonField(sourceNode, fieldPath, fieldUi.inputType());
    Optional<ValueConstraints> valueConstraints = readValueConstraints(sourceNode, path, VALUE_CONSTRAINTS,
        fieldUi.inputType(), isMultiInstance, isStandalone);
    Optional<Annotations> annotations = readAnnotations(sourceNode, path, ANNOTATIONS);

    checkArtifactJsonSchemaSchemaUri(sourceNode, path, isRootPath(path));
    checkFieldSchemaArtifactJsonLdType(jsonLdTypes, path);
    checkFieldSchemaArtifactContext(sourceNode, jsonLdTypes, path);
    Version declaredModelVersion = checkSchemaArtifactModelVersion(sourceNode, path);

    // A composed snapshot is valid only together with its binding, which is attached after the field is built.
    // The field is first built with empty controlled-term constraints, which select its type.
    boolean composed = valueConstraints.orElse(null) instanceof ControlledTermValueConstraints coded
        && coded.isComposed();
    Optional<ValueConstraints> unboundConstraints = composed
        ? Optional.of(ControlledTermValueConstraints.create(List.of(), List.of(), List.of(),
            Optional.empty(), false, false, false))
        : valueConstraints;
    List<URI> instanceJsonLdTypes = readInstanceJsonLdTypes(sourceNode, path);
    FieldSchemaArtifact field = FieldSchemaArtifact.create(internalName, internalDescription, jsonLdContext,
        jsonLdTypes, jsonLdId, schemaOrgName, schemaOrgDescription, schemaOrgIdentifier, version, status,
        previousVersion, derivedFrom, isMultiInstance, minItems, maxItems, propertyUri, createdBy, modifiedBy,
        createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, unboundConstraints,
        annotations);
    if (!instanceJsonLdTypes.isEmpty()) {
      if (!field.takesInstanceJsonLdTypes())
        throw new ArtifactParseException("This field type cannot restrict answer @type", JSON_LD_TYPE,
            path + "/properties/@type");
      field = field.withInstanceJsonLdTypes(instanceJsonLdTypes);
    }
    field = ValueConstraintBindingReader.bind(field, valueConstraintBinding, valueConstraints, fieldPath);
    ValueConstraintBindingReader.checkModelVersion(Optional.of(declaredModelVersion), field,
        SCHEMA_ORG_SCHEMA_VERSION, fieldPath);
    return field;
  }

  private Map<String, String> readNestedFieldAndElementSchemaArtifacts(ObjectNode parentNode, String path,
                                                                       Map<String, FieldSchemaArtifact> fieldSchemas,
                                                                       Map<String, ElementSchemaArtifact> elementSchemas,
                                                                       Map<String, URI> childPropertyUris,
                                                                       Map<String, List<String>> storedValueRequired) {
    JsonNode propertiesNode = parentNode.get(JSON_SCHEMA_PROPERTIES);
    Map<String, String> childSchemaOrgNames = new LinkedHashMap<>();

    if (propertiesNode == null || !propertiesNode.isObject()) {
      throw new ArtifactParseException("Invalid JSON Schema properties node", JSON_SCHEMA_PROPERTIES, path);
    }

    Iterator<String> jsonChildKeys = propertiesNode.fieldNames();

    while (jsonChildKeys.hasNext()) {
      String childKey = jsonChildKeys.next();
      // A key with no visible character names an instance property no reader of it can tell apart.
      if (TextPolicy.isBlank(childKey))
        throw new ArtifactParseException("A child key must not be blank", childKey, path + "/properties");
      if (TEMPLATE_INSTANCE_ARTIFACT_KEYWORDS.contains(childKey)
          || FIELD_INSTANCE_ARTIFACT_KEYWORDS.contains(childKey)
          || ELEMENT_INSTANCE_ARTIFACT_KEYWORDS.contains(childKey)) {
        JsonNode declaration = propertiesNode.get(childKey);
        if (JSON_SCHEMA_ARRAY.equals(declaration.path(JSON_SCHEMA_TYPE).asText())) {
          declaration = declaration.path(JSON_SCHEMA_ITEMS);
        }
        JsonNode types = declaration.path(JSON_LD_TYPE);
        List<JsonNode> declaredTypes = new ArrayList<>();
        if (types.isArray()) types.forEach(declaredTypes::add);
        else declaredTypes.add(types);
        for (JsonNode type : declaredTypes) {
          if (Set.of(TEMPLATE_SCHEMA_ARTIFACT_TYPE_IRI, ELEMENT_SCHEMA_ARTIFACT_TYPE_IRI,
              FIELD_SCHEMA_ARTIFACT_TYPE_IRI, STATIC_FIELD_SCHEMA_ARTIFACT_TYPE_IRI).contains(type.asText())) {
            throw new ArtifactParseException("Child schema uses a reserved instance property name", childKey,
                path + "/properties/" + childKey);
          }
        }
      }
      boolean isMultiInstance = false;
      Optional<Integer> minItems = Optional.empty();
      Optional<Integer> maxItems = Optional.empty();

      // The /properties field for each schema artifact contains entries constraining fields in instances
      if (!TEMPLATE_INSTANCE_ARTIFACT_KEYWORDS.contains(childKey)) {
        if (!FIELD_INSTANCE_ARTIFACT_KEYWORDS.contains(childKey) && !ELEMENT_INSTANCE_ARTIFACT_KEYWORDS.contains(
            childKey)) {
          JsonNode jsonFieldOrElementSchemaArtifactNode = propertiesNode.get(childKey);
          String fieldOrElementPath = path + "/properties/" + childKey;

          if (jsonFieldOrElementSchemaArtifactNode.isObject()) {

            String jsonSchemaType = readRequiredString((ObjectNode) jsonFieldOrElementSchemaArtifactNode,
                fieldOrElementPath, JSON_SCHEMA_TYPE);

            if (jsonSchemaType.equals(JSON_SCHEMA_ARRAY)) {

              isMultiInstance = true;

              minItems = readInteger((ObjectNode) jsonFieldOrElementSchemaArtifactNode, fieldOrElementPath,
                  JSON_SCHEMA_MIN_ITEMS);

              maxItems = readInteger((ObjectNode) jsonFieldOrElementSchemaArtifactNode, fieldOrElementPath,
                  JSON_SCHEMA_MAX_ITEMS);

              jsonFieldOrElementSchemaArtifactNode = jsonFieldOrElementSchemaArtifactNode.get(JSON_SCHEMA_ITEMS);

              if (jsonFieldOrElementSchemaArtifactNode == null) {
                throw new ArtifactParseException("No items field in array", JSON_SCHEMA_ITEMS, fieldOrElementPath);
              }

              fieldOrElementPath += "/items";

              if (!jsonFieldOrElementSchemaArtifactNode.isObject()) {
                throw new ArtifactParseException("Non-object items content in array", JSON_SCHEMA_ITEMS,
                    fieldOrElementPath);
              }
            } else if (!jsonSchemaType.equals(JSON_SCHEMA_OBJECT)) {
              throw new ArtifactParseException("Expecting array or object, got " + jsonSchemaType, JSON_SCHEMA_ITEMS,
                  fieldOrElementPath);
            }

            List<URI> subSchemaArtifactJsonLdTypes = readUriArray((ObjectNode) jsonFieldOrElementSchemaArtifactNode,
                fieldOrElementPath, JSON_LD_TYPE);

            checkSchemaArtifactJsonLdType(subSchemaArtifactJsonLdTypes, fieldOrElementPath);

            URI subSchemaArtifactJsonLdType = subSchemaArtifactJsonLdTypes.get(0);
            Optional<URI> propertyUri = childPropertyUris.containsKey(childKey) ?
                Optional.of(childPropertyUris.get(childKey)) :
                Optional.empty();

            switch (subSchemaArtifactJsonLdType.toString()) {
              case TEMPLATE_SCHEMA_ARTIFACT_TYPE_IRI ->
                  throw new ArtifactParseException("Invalid nesting of template schema artifact", childKey,
                      fieldOrElementPath);
              case ELEMENT_SCHEMA_ARTIFACT_TYPE_IRI -> {
                if (requireChildPropertyIris && (propertyUri.isEmpty() || !propertyUri.get().isAbsolute())) {
                  throw new ArtifactParseException("Missing property IRI for child element", childKey,
                      path + "/properties/@context/properties");
                }
                ElementSchemaArtifact elementSchemaArtifact = readElementSchemaArtifact(
                    (ObjectNode) jsonFieldOrElementSchemaArtifactNode, fieldOrElementPath, childKey, isMultiInstance,
                    minItems, maxItems, propertyUri);
                elementSchemas.put(childKey, elementSchemaArtifact);
                childSchemaOrgNames.put(childKey, elementSchemaArtifact.name());
              }
              case FIELD_SCHEMA_ARTIFACT_TYPE_IRI, STATIC_FIELD_SCHEMA_ARTIFACT_TYPE_IRI -> {
                FieldSchemaArtifact fieldSchemaArtifact = readFieldSchemaArtifact(
                    (ObjectNode) jsonFieldOrElementSchemaArtifactNode, fieldOrElementPath, childKey, isMultiInstance,
                    false,
                    minItems, maxItems, propertyUri);
                if (requireChildPropertyIris
                    && FIELD_SCHEMA_ARTIFACT_TYPE_IRI.equals(subSchemaArtifactJsonLdType.toString())
                    && !fieldSchemaArtifact.isAttributeValue()
                    && (propertyUri.isEmpty() || !propertyUri.get().isAbsolute())) {
                  throw new ArtifactParseException("Missing property IRI for child field", childKey,
                      path + "/properties/@context/properties");
                }
                fieldSchemas.put(childKey, fieldSchemaArtifact);
                childSchemaOrgNames.put(childKey, fieldSchemaArtifact.name());
                storedValueRequired.put(childKey, storedRequiredKeys(jsonFieldOrElementSchemaArtifactNode));
              }
              default ->
                  throw new ArtifactParseException("Unknown JSON-LD @type " + subSchemaArtifactJsonLdType, childKey,
                      fieldOrElementPath);
            }

          } else {
            throw new ArtifactParseException("Unknown non-object schema artifact", childKey, fieldOrElementPath);
          }
        }
      }
    }
    return childSchemaOrgNames;
  }

  private TemplateInstanceArtifact readTemplateInstanceArtifact(ObjectNode sourceNode, String path) {
    LinkedHashMap<String, URI> jsonLdContext = readInstanceContextTerms(sourceNode, path);
    List<URI> jsonLdTypes = readInstanceTypes(sourceNode, path);
    Optional<URI> jsonLdId = readJsonLdId(sourceNode, path);
    Optional<URI> createdBy = readStandaloneUri(sourceNode, path, PAV_CREATED_BY);
    Optional<URI> modifiedBy = readStandaloneUri(sourceNode, path, OSLC_MODIFIED_BY);
    Optional<OffsetDateTime> createdOn = readOffsetDateTime(sourceNode, path, PAV_CREATED_ON);
    Optional<OffsetDateTime> lastUpdatedOn = readOffsetDateTime(sourceNode, path, PAV_LAST_UPDATED_ON);
    URI isBasedOn = readRequiredStandaloneUri(sourceNode, path, SCHEMA_IS_BASED_ON);
    Optional<URI> derivedFrom = readDerivedFrom(sourceNode, path);
    Optional<String> name = readString(sourceNode, path, SCHEMA_ORG_NAME);
    Optional<String> description = readString(sourceNode, path, SCHEMA_ORG_DESCRIPTION);
    List<String> childKeys = new ArrayList<>();
    LinkedHashMap<String, FieldInstanceArtifact> singleInstanceFieldInstances = new LinkedHashMap<>();
    LinkedHashMap<String, List<FieldInstanceArtifact>> multiInstanceFieldInstances = new LinkedHashMap<>();
    LinkedHashMap<String, ElementInstanceArtifact> singleInstanceElementInstances = new LinkedHashMap<>();
    LinkedHashMap<String, List<ElementInstanceArtifact>> multiInstanceElementInstances = new LinkedHashMap<>();
    LinkedHashMap<String, Map<String, FieldInstanceArtifact>> attributeValueFieldInstances = new LinkedHashMap<>();
    Optional<Annotations> annotations = readAnnotations(sourceNode, path, ANNOTATIONS);

    readNestedInstanceArtifacts(sourceNode, path, childKeys, singleInstanceFieldInstances, multiInstanceFieldInstances,
        singleInstanceElementInstances, multiInstanceElementInstances, attributeValueFieldInstances);

    return TemplateInstanceArtifact.create(jsonLdContext, jsonLdTypes, jsonLdId, name, description, createdBy,
        modifiedBy, createdOn, lastUpdatedOn, isBasedOn, derivedFrom, childKeys, singleInstanceFieldInstances,
        multiInstanceFieldInstances, singleInstanceElementInstances, multiInstanceElementInstances,
        attributeValueFieldInstances, annotations);
  }

  /**
   * Read a standalone element instance. The JSON form is the same object that appears
   * nested inside a template instance ({@code @context} / {@code @id} / child values) —
   * JSON-LD needs no document-kind discriminator.
   */
  public ElementInstanceArtifact readElementInstanceArtifact(ObjectNode sourceNode) {
    return readElementInstanceArtifact(sourceNode, "/");
  }

  private ElementInstanceArtifact readElementInstanceArtifact(ObjectNode sourceNode, String path) {
    Optional<Annotations> annotations = readAnnotations(sourceNode, path, ANNOTATIONS);
    LinkedHashMap<String, URI> jsonLdContext = readInstanceContextTerms(sourceNode, path);
    List<URI> jsonLdTypes = readInstanceTypes(sourceNode, path);
    Optional<URI> jsonLdId = readJsonLdId(sourceNode, path);
    Optional<URI> createdBy = readStandaloneUri(sourceNode, path, PAV_CREATED_BY);
    Optional<URI> modifiedBy = readStandaloneUri(sourceNode, path, OSLC_MODIFIED_BY);
    Optional<OffsetDateTime> createdOn = readOffsetDateTime(sourceNode, path, PAV_CREATED_ON);
    Optional<OffsetDateTime> lastUpdatedOn = readOffsetDateTime(sourceNode, path, PAV_LAST_UPDATED_ON);
    Optional<String> name = readString(sourceNode, path, SCHEMA_ORG_NAME);
    Optional<String> description = readString(sourceNode, path, SCHEMA_ORG_DESCRIPTION);
    List<String> childKeys = new ArrayList<>();
    LinkedHashMap<String, FieldInstanceArtifact> singleInstanceFieldInstances = new LinkedHashMap<>();
    LinkedHashMap<String, ElementInstanceArtifact> singleInstanceElementInstances = new LinkedHashMap<>();
    LinkedHashMap<String, List<FieldInstanceArtifact>> multiInstanceFieldInstances = new LinkedHashMap<>();
    LinkedHashMap<String, List<ElementInstanceArtifact>> multiInstanceElementInstances = new LinkedHashMap<>();
    LinkedHashMap<String, Map<String, FieldInstanceArtifact>> attributeValueFieldInstances = new LinkedHashMap<>();

    readNestedInstanceArtifacts(sourceNode, path, childKeys, singleInstanceFieldInstances, multiInstanceFieldInstances,
        singleInstanceElementInstances, multiInstanceElementInstances, attributeValueFieldInstances);

    return ElementInstanceArtifact.create(jsonLdContext, jsonLdTypes, jsonLdId, name, description, createdBy,
        modifiedBy, createdOn, lastUpdatedOn, childKeys, singleInstanceFieldInstances, multiInstanceFieldInstances,
        singleInstanceElementInstances, multiInstanceElementInstances, attributeValueFieldInstances, annotations);
  }

  /** An instance's or an element occurrence's {@code @id}, which is a standalone IRI at every depth. */
  private Optional<URI> readJsonLdId(ObjectNode sourceNode, String path) {
    return readIdentifier(sourceNode, path, JSON_LD_ID);
  }

  /** A schema artifact's {@code @id}, which is a standalone IRI at every depth. */
  private Optional<URI> readSchemaJsonLdId(ObjectNode sourceNode, String path) {
    return readIdentifier(sourceNode, path, JSON_LD_ID);
  }

  private Optional<URI> readDerivedFrom(ObjectNode sourceNode, String path) {
    return readIdentifier(sourceNode, path, PAV_DERIVED_FROM);
  }

  private Optional<URI> readIdentifier(ObjectNode sourceNode, String path, String key) {
    JsonNode node = sourceNode.get(key);

    if (node != null && node.isTextual() && TextPolicy.isBlank(node.asText()))
      throw new ArtifactParseException(
          "An empty string is not a URI; write null or leave the key out where there is no value",
          key, path);

    return readStandaloneUri(sourceNode, path, key);
  }

  /** The refusal of an object that lacks {@code @context} and carries a child. */
  private static final String CHILD_WITHOUT_CONTEXT =
      "An element value must carry @context, and an object without one cannot carry a child key";

  /**
   * Refuse an object without {@code @context} that carries a child key.
   *
   * {@code @context} is what marks an element value. An object without one is read as a field value
   * or, in a repeated element whose other entries carry one, as an empty or identifier-only occurrence.
   * Neither has children. A key that a child could take therefore marks an element written without
   * its {@code @context}, and reading that object as a field value would drop its children. The keys no
   * child can take are the reserved names, and the legacy {@code _valueLabel} is a field-value key the
   * validator takes for no child's name either. An object holding only those keys is read as a field
   * value, or as an occurrence beside one that carries {@code @context}.
   */
  private static void refuseChildWithoutContext(ObjectNode sourceNode, String path) {
    refuseChildWithoutContext(sourceNode, path, Set.of());
  }

  /** As above, where the object is a field value and {@code valueKeys} are keys a field value may also carry. */
  private static void refuseChildWithoutContext(ObjectNode sourceNode, String path, Collection<String> valueKeys) {
    Iterator<String> keys = sourceNode.fieldNames();
    while (keys.hasNext()) {
      String key = keys.next();
      if (!ReservedNames.isReservedName(key) && !VALUE_LABEL.equals(key) && !valueKeys.contains(key))
        throw new ArtifactParseException(CHILD_WITHOUT_CONTEXT, key, path);
    }
  }

  /**
   * Where the term a field value holds came from: its {@code sourceSystem}, {@code sourceIri} and
   * {@code version}. Each is optional, but none may be null, and they belong only beside an {@code @id}.
   * The version is the triple a value constraint pins, always an object here: an instance records the
   * release a term was picked from, never {@code latest}.
   */
  private static TermProvenance readTermProvenance(ObjectNode sourceNode, String path, boolean holdsTerm) {
    for (String key : TermProvenancePolicy.KEYS) {
      if (sourceNode.has(key) && !holdsTerm)
        throw new ArtifactParseException("Vocabulary provenance requires a term @id", key, path);
    }
    Optional<String> sourceSystem = readProvenanceString(sourceNode, path, TermProvenancePolicy.SOURCE_SYSTEM);
    Optional<String> sourceIri = readProvenanceString(sourceNode, path, TermProvenancePolicy.SOURCE_IRI);
    validateStandaloneIri(sourceIri, TermProvenancePolicy.SOURCE_IRI, path);
    Optional<VersionSpec> version = Optional.empty();
    JsonNode versionNode = sourceNode.get(TermProvenancePolicy.VERSION);
    if (versionNode != null) {
      String versionPath = path + "/" + TermProvenancePolicy.VERSION;
      if (!versionNode.isObject())
        throw new ArtifactParseException("A term's version must be an object", TermProvenancePolicy.VERSION, path);
      Iterator<String> keys = versionNode.fieldNames();
      while (keys.hasNext()) {
        String key = keys.next();
        if (!Set.of(TermProvenancePolicy.VERSION_ID, TermProvenancePolicy.VERSION_EFFECTIVE_DATE,
            TermProvenancePolicy.VERSION_DECLARED_VERSION).contains(key))
          throw new ArtifactParseException("Unknown key in a term's version", key, versionPath);
      }
      ObjectNode versionObject = (ObjectNode) versionNode;
      String id = readProvenanceString(versionObject, versionPath, TermProvenancePolicy.VERSION_ID)
          .orElseThrow(() -> new ArtifactParseException("A term's version requires an id",
              TermProvenancePolicy.VERSION_ID, versionPath));
      if (TextPolicy.isBlank(id))
        throw new ArtifactParseException("A version id must not be blank", TermProvenancePolicy.VERSION_ID, versionPath);
      version = Optional.of(new VersionSpec(id,
          readVersionLabel(versionObject, versionPath, TermProvenancePolicy.VERSION_EFFECTIVE_DATE),
          readVersionLabel(versionObject, versionPath, TermProvenancePolicy.VERSION_DECLARED_VERSION)));
    }
    return TermProvenance.of(sourceSystem.orElse(null), sourceIri.orElse(null), version.orElse(null));
  }

  /** An optional provenance string: absent, or a string with at least one character. */
  private static Optional<String> readProvenanceString(ObjectNode sourceNode, String path, String key) {
    JsonNode node = sourceNode.get(key);
    if (node == null) return Optional.empty();
    if (!node.isTextual())
      throw new ArtifactParseException("Value must be textual", key, path);
    if (node.asText().isEmpty())
      throw new ArtifactParseException("Expecting non-empty string value", key, path);
    return Optional.of(node.asText());
  }

  /** An optional version label: absent, or a string, which may be empty, as a constraint's may. */
  private static Optional<String> readVersionLabel(ObjectNode sourceNode, String path, String key) {
    JsonNode node = sourceNode.get(key);
    if (node == null) return Optional.empty();
    if (!node.isTextual())
      throw new ArtifactParseException("Value must be textual", key, path);
    return Optional.of(node.asText());
  }

  /**
   * The keys a field's stored value schema lists as required, the items schema of a repeated field.
   * <p>
   * Each entry is read as the server's validator reads it, as the text Jackson gives it: a string as
   * itself, a number as its digits, a boolean or null as its literal, and an object or a list as the
   * empty name. Draft-04 and the meta-schemas allow only strings, but a template can hold another value.
   */
  private static List<String> storedRequiredKeys(JsonNode valueSchema) {
    List<String> required = new ArrayList<>();
    JsonNode stated = valueSchema.path(JSON_SCHEMA_REQUIRED);
    if (stated.isArray()) stated.forEach(key -> required.add(key.asText()));
    return required;
  }

  /** The optional value keys a document may state as null, which the model keeps as no value. */
  private static final List<String> NULLABLE_VALUE_KEYS = List.of(RDFS_LABEL, SKOS_NOTATION, SKOS_PREFLABEL,
      JSON_LD_LANGUAGE);

  private FieldInstanceArtifact readFieldInstanceArtifact(ObjectNode sourceNode, String path) {
    refuseChildWithoutContext(sourceNode, path, TermProvenancePolicy.KEYS);
    if (sourceNode.has(JSON_LD_ID) && sourceNode.has(JSON_LD_VALUE))
      throw new ArtifactParseException("A field cannot contain both @id and @value", JSON_LD_VALUE, path);
    // JSON-LD gives a null @id no meaning, and no template allows one. Reading it as an unfilled value would
    // turn a document the validator refuses into one it accepts.
    if (sourceNode.path(JSON_LD_ID).isNull())
      throw new ArtifactParseException("An IRI-valued field with nothing in it is an empty object, not a null @id",
          JSON_LD_ID, path);
    JsonNode type = sourceNode.path(JSON_LD_TYPE);
    if (sourceNode.has(JSON_LD_VALUE) && type.isArray())
      throw new ArtifactParseException("A literal value takes a single @type, not an array", JSON_LD_TYPE, path);
    // The empty string parses as a relative reference, yet it names no datatype.
    if (type.isTextual() && type.asText().isEmpty())
      throw new ArtifactParseException("Invalid datatype \"\"", JSON_LD_TYPE, path);
    // A literal's type is a datatype, and any other answer's is a class.
    if (!sourceNode.has(JSON_LD_VALUE)) refusePrefixedClasses(sourceNode, path);
    List<URI> jsonLdTypes = readUriArray(sourceNode, path, JSON_LD_TYPE);
    if (!sourceNode.has(JSON_LD_VALUE)) refuseDuplicateTypes(jsonLdTypes, path);
    Optional<String> jsonLdId = readString(sourceNode, path, JSON_LD_ID);
    validateFieldIri(jsonLdId, JSON_LD_ID, path);
    if (jsonLdTypes.contains(BooleanFieldInstance.TYPE)) {
      JsonNode value = sourceNode.path(JSON_LD_VALUE);
      if (!type.isTextual() || sourceNode.size() != 2 || !(value.isBoolean() || value.isNull()))
        throw new ArtifactParseException("Expected only xsd:boolean and a Boolean or null value", JSON_LD_VALUE, path);
      return BooleanFieldInstance.create(jsonLdTypes, value.isNull() ? Optional.empty() : Optional.of(value.booleanValue()));
    }
    Optional<String> jsonLdValue = readPossiblyNullString(sourceNode, path, JSON_LD_VALUE);
    Optional<String> rdfsLabel = readString(sourceNode, path, RDFS_LABEL);
    Optional<String> language = readString(sourceNode, path, JSON_LD_LANGUAGE);
    Optional<String> notation = readString(sourceNode, path, SKOS_NOTATION);
    Optional<String> preferredLabel = readString(sourceNode, path, SKOS_PREFLABEL);
    TermProvenance provenance = readTermProvenance(sourceNode, path, jsonLdId.isPresent());

    // Whether the document wrote an @value key at all, which is the only thing distinguishing an
    // unfilled literal field from an unfilled controlled-term or link field once the value is gone.
    boolean carriesValueKey = sourceNode.has(JSON_LD_VALUE);

    Set<String> statedNulls = new LinkedHashSet<>();
    for (String key : NULLABLE_VALUE_KEYS)
      if (sourceNode.has(key) && sourceNode.get(key).isNull())
        statedNulls.add(key);

    return FieldInstanceFactory.create(jsonLdTypes, jsonLdId, jsonLdValue, rdfsLabel, notation, preferredLabel,
        language, carriesValueKey, statedNulls, provenance);
  }

  private static void validateStandaloneIri(Optional<String> value, String key, String path) {
    if (value.isEmpty()) return;
    try {
      if (value.get().isEmpty()) throw new IllegalArgumentException("Empty IRI");
      if (!IdentifierPolicy.isStandalone(value.get()))
        throw new ArtifactParseException("Value " + value.get() + " " + IdentifierPolicy.standaloneRequirement(value.get()), key, path);
      org.metadatacenter.model.validation.IriReference.toUri(value.get());
    } catch (java.net.URISyntaxException | IllegalArgumentException e) {
      throw new ArtifactParseException("Value must be a valid nonempty IRI", key, path);
    }
  }

  private static void validateFieldIri(Optional<String> value, String key, String path) {
    if (value.isEmpty()) return;
    try {
      if (value.get().isEmpty()) throw new IllegalArgumentException("Empty IRI");
      if (!IdentifierPolicy.isStandaloneReference(value.get()))
        throw new ArtifactParseException("Value " + value.get() + " " + IdentifierPolicy.standaloneRequirement(value.get()), key, path);
      org.metadatacenter.model.validation.IriReference.toUri(value.get());
    } catch (java.net.URISyntaxException | IllegalArgumentException e) {
      throw new ArtifactParseException("Value must be a valid nonempty IRI", key, path);
    }
  }

  private void readNestedInstanceArtifacts(ObjectNode parentNode, String path, List<String> childKeys,
                                           LinkedHashMap<String, FieldInstanceArtifact> singleInstanceFieldInstances,
                                           LinkedHashMap<String, List<FieldInstanceArtifact>> multiInstanceFieldInstances,
                                           LinkedHashMap<String, ElementInstanceArtifact> singleInstanceElementInstances,
                                           LinkedHashMap<String, List<ElementInstanceArtifact>> multiInstanceElementInstances,
                                           LinkedHashMap<String, Map<String, FieldInstanceArtifact>> attributeValueFieldInstanceGroups) {
    LinkedHashMap<String, List<String>> attributeValueFieldGroupInstanceNames = new LinkedHashMap<>();
    Iterator<String> instanceArtifactFieldKeys = parentNode.fieldNames();

    while (instanceArtifactFieldKeys.hasNext()) {
      String instanceArtifactFieldKey = instanceArtifactFieldKeys.next();

      // INSTANCE_ARTIFACT_KEYWORDS lists the reserved instance-level keys (including the
      // separately-read _annotations block); anything else is a child field/element instance.
      if (!INSTANCE_ARTIFACT_KEYWORDS.contains(instanceArtifactFieldKey)) {
        JsonNode nestedNode = parentNode.get(instanceArtifactFieldKey);
        String nestedInstanceArtifactPath = path + "/" + instanceArtifactFieldKey;

        if (nestedNode.isObject()) {
          ObjectNode nestedInstanceArtifactNode = (ObjectNode) nestedNode;

          readNestedSingleInstanceArtifact(instanceArtifactFieldKey, nestedInstanceArtifactPath,
              nestedInstanceArtifactNode, childKeys, singleInstanceFieldInstances, singleInstanceElementInstances);

        } else if (nestedNode.isArray()) {
          Iterator<JsonNode> nodeIterator = nestedNode.iterator();
          // A context-bearing sibling disambiguates identifier-only occurrences as elements.
          // Classifying each entry separately splits a single list between two model maps,
          // and the renderer then silently loses one of those maps.
          boolean elementArray = false;
          for (JsonNode entry : nestedNode) {
            if (entry.isObject() && hasJsonLdContextField((ObjectNode) entry)) elementArray = true;
          }

          if (childKeys.contains(instanceArtifactFieldKey)) {
            throw new ArtifactParseException("Duplicate field " + instanceArtifactFieldKey, instanceArtifactFieldKey,
                instanceArtifactFieldKey);
          }
          childKeys.add(instanceArtifactFieldKey);

          if (!nodeIterator.hasNext()) { // Array is empty
            // We do not know if this is (1) an empty attribute-value field array, (2) an empty multi-instance field
            // array, or (3) an empty multi-instance element array. We'll arbitrarily pick (2).
            multiInstanceFieldInstances.put(instanceArtifactFieldKey, Collections.emptyList());
          } else {
            int arrayIndex = 0;
            while (nodeIterator.hasNext()) {
              String arrayEnclosedInstanceArtifactPath = nestedInstanceArtifactPath + "[" + arrayIndex + "]";
              JsonNode instanceNode = nodeIterator.next();
              if (instanceNode == null || instanceNode.isNull()) {
                throw new ArtifactParseException(
                    "Expecting field or element instance or attribute-value field name in array, got null",
                    instanceArtifactFieldKey, arrayEnclosedInstanceArtifactPath);
              } else {
                if (instanceNode.isObject()) {
                  ObjectNode arrayEnclosedInstanceArtifactNode = (ObjectNode) instanceNode;
                  readNestedMultiInstanceArtifact(instanceArtifactFieldKey, arrayEnclosedInstanceArtifactPath,
                      arrayEnclosedInstanceArtifactNode, elementArray, childKeys, multiInstanceFieldInstances,
                      multiInstanceElementInstances);
                } else if (instanceNode.isTextual()) { // A list of attribute-value field names
                  String attributeValueFieldName = instanceNode.asText();
                  if (TextPolicy.isBlank(attributeValueFieldName)) {
                    throw new ArtifactParseException("Blank attribute-value field name in array",
                        instanceArtifactFieldKey, arrayEnclosedInstanceArtifactPath);
                  }

                  if (attributeValueFieldGroupInstanceNames.containsKey(instanceArtifactFieldKey)) {
                    if (attributeValueFieldGroupInstanceNames.get(instanceArtifactFieldKey)
                      .contains(attributeValueFieldName))
                      throw new ArtifactParseException("Duplicate attribute-value field name "
                        + attributeValueFieldName + " in group " + instanceArtifactFieldKey,
                        instanceArtifactFieldKey, arrayEnclosedInstanceArtifactPath);
                    attributeValueFieldGroupInstanceNames.get(instanceArtifactFieldKey).add(attributeValueFieldName);
                  } else {
                    List<String> attributeValueFieldInstanceNames = new ArrayList<>();
                    attributeValueFieldInstanceNames.add(attributeValueFieldName);
                    attributeValueFieldGroupInstanceNames.put(instanceArtifactFieldKey,
                        attributeValueFieldInstanceNames);
                  }
                } else {
                  throw new ArtifactParseException(
                      "Expecting field or element instance or attribute-value field name in array",
                      instanceArtifactFieldKey, arrayEnclosedInstanceArtifactPath);
                }
              }
              arrayIndex++;
            }
          }
        }
      }
    }
    processAttributeValueFields(path, singleInstanceFieldInstances, attributeValueFieldGroupInstanceNames,
        attributeValueFieldInstanceGroups);
  }

  /**
   * A template or element instance may contain attribute-value fields.
   * <p></p>
   * Their definition could look as follows:
   * <pre>
   *   "Attribute-values field A": [ "Attribute-values field instance name 1", "Attribute-values field instance name 2" ],
   *   "Attribute-values field instance name 1": { "@value": "v1" },
   *   "Attribute-values field instance name 2": { "@value": "v2" },
   *
   *   "Attribute-values field B": [ "Attribute-values field instance name 3", "Attribute-values field instance name 4" ],
   *   "Attribute-values field instance name 3": { "@value": "v3" },
   *   "Attribute-values field instance name 4": { "@value": "v4" },
   * </pre>
   * The individual attribute-value field instances will have ended up in our singleInstanceFieldInstances map when
   * parsing. We thus need to post-process and move these fields from the singleInstanceFieldInstances map to the
   * specialized attributeValueFieldInstances map.
   */
  private void processAttributeValueFields(String path, Map<String, FieldInstanceArtifact> singleInstanceFieldInstances,
                                           Map<String, List<String>> attributeValueFieldGroupInstanceNames,
                                           Map<String, Map<String, FieldInstanceArtifact>> attributeValueFieldInstanceGroups) {
    for (var attributeValueFieldGroupsEntry : attributeValueFieldGroupInstanceNames.entrySet()) {
      String attributeValueFieldGroupName = attributeValueFieldGroupsEntry.getKey();
      List<String> attributeValueFieldInstanceNames = attributeValueFieldGroupsEntry.getValue();

      for (String attributeValueFieldInstanceName : attributeValueFieldInstanceNames) {

        if (!singleInstanceFieldInstances.containsKey(attributeValueFieldInstanceName)) {
          throw new ArtifactParseException(
              "Attribute-value field group " + attributeValueFieldGroupName + " specifies an instance field "
                  + attributeValueFieldInstanceName + " that is not present in the template or element instance",
              attributeValueFieldGroupName, path);
        }

        FieldInstanceArtifact perAttributeFieldInstance = singleInstanceFieldInstances.get(
            attributeValueFieldInstanceName);
        if (perAttributeFieldInstance instanceof BooleanFieldInstance
            || perAttributeFieldInstance.jsonLdTypes().contains(BooleanFieldInstance.TYPE)) {
          throw new ArtifactParseException("An attribute-value entry cannot have datatype xsd:boolean",
              attributeValueFieldInstanceName, path);
        }

        if (attributeValueFieldInstanceGroups.containsKey(attributeValueFieldGroupName)) {
          attributeValueFieldInstanceGroups.get(attributeValueFieldGroupName)
              .put(attributeValueFieldInstanceName, perAttributeFieldInstance);
        } else {
          attributeValueFieldInstanceGroups.put(attributeValueFieldGroupName, new LinkedHashMap<>());
          attributeValueFieldInstanceGroups.get(attributeValueFieldGroupName)
              .put(attributeValueFieldInstanceName, perAttributeFieldInstance);
        }
        singleInstanceFieldInstances.remove(
            attributeValueFieldInstanceName); // Remove it from the single-instance fields
      }
    }
  }

  private void readNestedSingleInstanceArtifact(String instanceArtifactFieldKey, String instanceArtifactPath,
                                                ObjectNode instanceArtifactNode, List<String> childKeys,
                                                Map<String, FieldInstanceArtifact> singleInstanceFieldInstances,
                                                Map<String, ElementInstanceArtifact> singleInstanceElementInstances) {
    if (childKeys.contains(instanceArtifactFieldKey)) {
      throw new ArtifactParseException("duplicate field " + instanceArtifactFieldKey, instanceArtifactFieldKey,
          instanceArtifactPath);
    }

    childKeys.add(instanceArtifactFieldKey);

    if (hasJsonLdContextField(instanceArtifactNode)) { // Element instance artifacts have @context fields
      ObjectNode elementInstanceArtifactNode = instanceArtifactNode;
      ElementInstanceArtifact elementInstanceArtifact = readElementInstanceArtifact(elementInstanceArtifactNode,
          instanceArtifactPath);
      singleInstanceElementInstances.put(instanceArtifactFieldKey, elementInstanceArtifact);
    } else { // Field instance artifacts do not
      FieldInstanceArtifact fieldInstanceArtifact = readFieldInstanceArtifact(instanceArtifactNode,
          instanceArtifactPath);
      singleInstanceFieldInstances.put(instanceArtifactFieldKey, fieldInstanceArtifact);
    }
  }

  /** The keys of a field value that an element occurrence cannot carry. */
  private static final Set<String> FIELD_VALUE_ONLY_KEYS = Set.of(JSON_LD_VALUE, JSON_LD_LANGUAGE, RDFS_LABEL,
      SKOS_NOTATION, SKOS_PREFLABEL, SKOS_ALTLABEL);

  private void readNestedMultiInstanceArtifact(String instanceArtifactFieldKey, String instanceArtifactPath,
                                               ObjectNode instanceArtifactArrayNode, boolean elementArray, List<String> childKeys,
                                               LinkedHashMap<String, List<FieldInstanceArtifact>> multiInstanceFieldInstances,
                                               LinkedHashMap<String, List<ElementInstanceArtifact>> multiInstanceElementInstances) {

    if (instanceArtifactArrayNode == null || instanceArtifactArrayNode.isNull()) {
      throw new ArtifactParseException("Value in instance array must not be null", instanceArtifactFieldKey,
          instanceArtifactPath);
    }

    if (elementArray) {
      // A key only a field value carries marks the entry as a field, and an element occurrence never
      // has a child of that name. Each is a JSON-LD keyword or a reserved instance property.
      if (FIELD_VALUE_ONLY_KEYS.stream().anyMatch(instanceArtifactArrayNode::has))
        throw new ArtifactParseException("A repeated child mixes element and field entries",
          instanceArtifactFieldKey, instanceArtifactPath);
      // Empty and identifier-only occurrences still belong to this repeated element. One that
      // carries a child without its @context does not.
      if (!hasJsonLdContextField(instanceArtifactArrayNode))
        refuseChildWithoutContext(instanceArtifactArrayNode, instanceArtifactPath);
      ObjectNode elementInstanceArtifactNode = instanceArtifactArrayNode;
      ElementInstanceArtifact elementInstanceArtifact = readElementInstanceArtifact(elementInstanceArtifactNode,
          instanceArtifactPath);

      if (!multiInstanceElementInstances.containsKey(instanceArtifactFieldKey)) {
        multiInstanceElementInstances.put(instanceArtifactFieldKey, new ArrayList<>());
      }

      multiInstanceElementInstances.get(instanceArtifactFieldKey).add(elementInstanceArtifact);
    } else { // Field instance artifacts do not
      FieldInstanceArtifact fieldInstanceArtifact = readFieldInstanceArtifact(instanceArtifactArrayNode,
          instanceArtifactPath);

      if (!multiInstanceFieldInstances.containsKey(instanceArtifactFieldKey)) {
        multiInstanceFieldInstances.put(instanceArtifactFieldKey, new ArrayList<>());
      }

      multiInstanceFieldInstances.get(instanceArtifactFieldKey).add(fieldInstanceArtifact);
    }
  }

  // A parent schema artifact's JSON Schema 'properties' object contains a specification for a JSON-LD @context for
  // the corresponding instance; this @context maps each child name to a URI that represents a property specification
  // for each child.
  //
  // e.g.,
  //
  //    "properties": {
  //      "@context": {
  //         "type": "object",
  //          ....
  //          "Study ID": { "enum": [ "http://semantic-dicom.org/dcm#StudyID" ]
  //          "Disease": { "enum": [ "http://semantic-dicom.org/dcm#Disease" ]
  //      }
  //    }
  private LinkedHashMap<String, URI> getChildPropertyUris(ObjectNode sourceNode, String path) {
    LinkedHashMap<String, URI> childKey2URI = new LinkedHashMap<>();
    String contextPath = "/" + JSON_SCHEMA_PROPERTIES + "/" + JSON_LD_CONTEXT + "/" + JSON_SCHEMA_PROPERTIES;
    JsonNode contextNode = sourceNode.at(contextPath);

    if (contextNode != null && contextNode.isObject()) {
      ObjectNode jsonSchemaContextSpecificationNode = (ObjectNode) contextNode;
      Iterator<String> childKeys = jsonSchemaContextSpecificationNode.fieldNames();

      while (childKeys.hasNext()) {
        String childKey = childKeys.next();
        JsonNode declaration = sourceNode.path(JSON_SCHEMA_PROPERTIES).path(childKey);
        if (JSON_SCHEMA_ARRAY.equals(declaration.path(JSON_SCHEMA_TYPE).asText())) {
          declaration = declaration.path(JSON_SCHEMA_ITEMS);
        }
        if (!ARTIFACT_CONTEXT_ENTRIES.contains(childKey)
            || (!ReservedNames.isReservedName(childKey) && declaration.has(JSON_LD_TYPE))) {
          // A namespace prefix can also name a declared child; retain that child's property IRI.
          JsonNode enumNode = jsonSchemaContextSpecificationNode.get(childKey);

          if (enumNode != null) { // A property URI specification for a child is optional
            if (!enumNode.isObject()) {
              throw new ArtifactParseException("Expecting object node with property URI enum specification", childKey,
                  path + contextPath);
            }

            JsonNode enumArray = enumNode.get(JSON_SCHEMA_ENUM);

            if (enumArray == null || !enumArray.isArray()) {
              throw new ArtifactParseException("Expecting array for property URI enum specification", JSON_SCHEMA_ENUM,
                  path + contextPath + childKey);
            }

            if (enumArray.size() != 1) {
              throw new ArtifactParseException(
                  "Expecting exactly one value for property URI enum specification, got " + enumArray.size(),
                  JSON_SCHEMA_ENUM, path + contextPath + childKey);
            }

            JsonNode elementNode = enumArray.get(0);

            if (!elementNode.isTextual()) {
              throw new ArtifactParseException(
                  "Expecting text node for property URI enum entry, got " + elementNode.getNodeType(), JSON_SCHEMA_ENUM,
                  path + contextPath + childKey);
            }

            // A property IRI is a standalone IRI. The `@nest` that `_annotations` maps to is a JSON-LD
            // keyword and not an IRI at all.
            String mapped = elementNode.asText();
            try {
              boolean nest = childKey.equals(ANNOTATIONS) && mapped.equals(JSON_LD_NEST);
              URI propertyUri = nest ? IriSyntax.uri(mapped) : IriSyntax.standalone(mapped);
              childKey2URI.put(childKey, propertyUri);
            } catch (URISyntaxException e) {
              throw new ArtifactParseException("Invalid URI " + mapped + " for enum specification; a property IRI "
                  + IdentifierPolicy.standaloneRequirement(mapped), JSON_SCHEMA_ENUM, path + contextPath + childKey);
            }
          }
        }
      }
    }
    return childKey2URI;
  }

  /** The classes an instance or an element occurrence states as its @type, each a distinct standalone IRI. */
  private List<URI> readInstanceTypes(ObjectNode sourceNode, String path) {
    refusePrefixedClasses(sourceNode, path);
    List<URI> types = readUriArray(sourceNode, path, JSON_LD_TYPE);
    refuseDuplicateTypes(types, path);
    return types;
  }

  private static void refuseDuplicateTypes(List<URI> types, String path) {
    Set<URI> seen = new HashSet<>();
    for (URI type : types) {
      if (!seen.add(type))
        throw new ArtifactParseException("Instance type " + type + " occurs more than once", JSON_LD_TYPE, path);
    }
  }

  /** Refuse a class that is not a standalone IRI. A datatype's name, such as xsd:string, is no class. */
  private static void refusePrefixedClasses(ObjectNode sourceNode, String path) {
    JsonNode stated = sourceNode.path(JSON_LD_TYPE);
    for (JsonNode type : stated.isArray() ? stated : List.of(stated)) {
      if (type.isTextual() && !IdentifierPolicy.isStandalone(type.asText()))
        throw new ArtifactParseException("Class " + type.asText() + " "
            + IdentifierPolicy.standaloneRequirement(type.asText()), JSON_LD_TYPE, path);
    }
  }

  /**
   * <pre>
   *   "@type": {
   *     "oneOf": [
   *       { "type": "string", "format": "uri", "enum": [ "https://example.com/T1" ] },
   *       {
   *         "type": "array", "minItems": 1,
   *         "items": { "type": "string", "format": "uri", "enum": [ "https://example.com/T1" ] },
   *         "uniqueItems": true
   *       }
   *     ]
   *   }
   * </pre>
   */
  private List<URI> readInstanceJsonLdTypes(ObjectNode sourceNode, String path) {
    JsonNode values = sourceNode.at("/properties/@type/oneOf/0/enum");
    JsonNode arrayValues = sourceNode.at("/properties/@type/oneOf/1/items/enum");
    if (values.isMissingNode() && arrayValues.isMissingNode()) return List.of();
    if (!values.isArray() || values.isEmpty())
      throw new ArtifactParseException("Instance types must be a nonempty array of IRIs", "enum", path);
    if (!arrayValues.isMissingNode() && !values.equals(arrayValues))
      throw new ArtifactParseException("Both forms of @type must allow the same types", "enum", path);
    List<URI> types = new ArrayList<>();
    for (JsonNode value : values) {
      if (!value.isTextual()) throw new ArtifactParseException("Instance type must be an IRI string", "enum", path);
      try {
        URI uri = IriSyntax.standalone(value.asText());
        if (types.contains(uri)) throw new IllegalArgumentException();
        types.add(uri);
      } catch (IllegalArgumentException | URISyntaxException e) {
        throw new ArtifactParseException("Instance types must be unique absolute IRIs written in full", "enum", path);
      }
    }
    return types;
  }

  static ObjectNode effectiveTemporalUi(ObjectNode sourceNode, ObjectNode uiNode, String path) {
    JsonNode rules = sourceNode.path(VALUE_CONSTRAINTS);
    uiNode = uiNode.deepCopy();
    for (String key : List.of(UI_TEMPORAL_GRANULARITY, UI_TIMEZONE_ENABLED)) {
      if (rules.has(key)) {
        if (uiNode.has(key) && !rules.path(key).equals(uiNode.path(key)))
          throw new ArtifactParseException("Conflicting _ui/" + key + " and _valueConstraints/" + key, key, path);
        if (rules.path(key).isNull())
          throw new ArtifactParseException("Null temporal setting", key, path);
        uiNode.set(key, rules.path(key));
      }
    }
    return uiNode;
  }

  private FieldUi readFieldUi(ObjectNode sourceNode, String path, String fieldKey) {
    ObjectNode uiNode = readChildNode(sourceNode, path, fieldKey);
    String uiPath = path + "/" + fieldKey;

    FieldInputType fieldInputType = readFieldInputType(uiNode, uiPath, UI_FIELD_INPUT_TYPE);
    if (uiNode.has(UI_VALUE_RECOMMENDATION_ENABLED))
      throw new ArtifactParseException("valueRecommendationEnabled is not supported", UI_VALUE_RECOMMENDATION_ENABLED, uiPath);
    boolean hidden = readBoolean(uiNode, uiPath, UI_HIDDEN, false);
    boolean continuePreviousLine = readBoolean(uiNode, uiPath, UI_CONTINUE_PREVIOUS_LINE, false);
    // The canonical wire form nests static dimensions as _ui._size {width, height}; the
    // flat keys are accepted as a fallback for artifacts serialized by older versions.
    Optional<Integer> width;
    Optional<Integer> height;
    if (uiNode.has(UI_SIZE) && uiNode.get(UI_SIZE).isObject()) {
      ObjectNode sizeNode = (ObjectNode) uiNode.get(UI_SIZE);
      width = readInteger(sizeNode, uiPath + "/" + UI_SIZE, UI_WIDTH);
      height = readInteger(sizeNode, uiPath + "/" + UI_SIZE, UI_HEIGHT);
    } else {
      width = readInteger(uiNode, uiPath, UI_WIDTH);
      height = readInteger(uiNode, uiPath, UI_HEIGHT);
    }

    if (fieldInputType.isTemporal()) {
      uiNode = effectiveTemporalUi(sourceNode, uiNode, path);
      TemporalGranularity temporalGranularity = readTemporalGranularity(uiNode, uiPath, UI_TEMPORAL_GRANULARITY);
      Optional<InputTimeFormat> inputTimeFormat = readInputTimeFormat(uiNode, uiPath, UI_INPUT_TIME_FORMAT);
      Optional<Boolean> timeZoneEnabled = readOptionalBoolean(uiNode, uiPath, UI_TIMEZONE_ENABLED);

      return TemporalFieldUi.create(temporalGranularity, inputTimeFormat, timeZoneEnabled, hidden,
          continuePreviousLine);
    } else if (fieldInputType.isNumeric()) {
      return NumericFieldUi.create(hidden, continuePreviousLine);
    } else if (fieldInputType.isStatic()) {
      Optional<String> content = readString(uiNode, uiPath, UI_CONTENT);
      if (fieldInputType == FieldInputType.IMAGE && content.isPresent() && !content.get().isEmpty()
          && !IdentifierPolicy.isStandalone(content.get()))
        throw new ArtifactParseException("An image URL " + IdentifierPolicy.standaloneRequirement(content.get()),
            UI_CONTENT, uiPath);
      return StaticFieldUi.create(fieldInputType, content, hidden, width, height);
    } else {
      return FieldUi.create(fieldInputType, hidden, continuePreviousLine);
    }
  }

  // Validation refuses incomplete display order. Reading a historical definition must still
  // preserve its children, in declaration order after those the UI places explicitly.
  private static void includeUnorderedChildren(List<String> order, Map<String, String> children) {
    Set<String> listed = new HashSet<>(order);
    for (String key : children.keySet()) if (!listed.contains(key)) order.add(key);
  }

  private TemplateUi readTemplateUi(ObjectNode sourceNode, String path, String fieldKey,
                                    Map<String, String> childKey2Name) {
    ObjectNode uiNode = readChildNode(sourceNode, path, fieldKey);
    String uiPath = path + "/" + fieldKey;

    List<String> order = readStringArray(uiNode, uiPath, UI_ORDER);
    includeUnorderedChildren(order, childKey2Name);
    LinkedHashMap<String, String> originalPropertyLabels = readString2StringMap(uiNode, uiPath, UI_PROPERTY_LABELS);
    LinkedHashMap<String, String> originalPropertyDescriptions = readString2StringMap(uiNode, uiPath,
        UI_PROPERTY_DESCRIPTIONS);
    Optional<String> header = readString(uiNode, uiPath, UI_HEADER);
    Optional<String> footer = readString(uiNode, uiPath, UI_FOOTER);

    LinkedHashMap<String, String> reorderedPropertyLabels = new LinkedHashMap<>();
    LinkedHashMap<String, String> reorderedPropertyDescriptions = new LinkedHashMap<>();

    Set<String> orderEntriesToRemove = new HashSet<>();

    // Reorder to follow the order list
    for (String childKey : order) {
      if (childKey2Name.containsKey(childKey)) {
        if (originalPropertyLabels.containsKey(childKey)) {
          reorderedPropertyLabels.put(childKey, originalPropertyLabels.get(childKey));
        }

        if (originalPropertyDescriptions.containsKey(childKey)) {
          reorderedPropertyDescriptions.put(childKey, originalPropertyDescriptions.get(childKey));
        }
      } else {
        orderEntriesToRemove.add(childKey);
      }
    }

    order.removeAll(orderEntriesToRemove); // Silently remove order entries with no corresponding children

    return TemplateUi.create(order, reorderedPropertyLabels, reorderedPropertyDescriptions, header, footer);
  }

  private ElementUi readElementUi(ObjectNode sourceNode, String path, String fieldKey,
                                  Map<String, String> childKey2Name) {
    ObjectNode uiNode = readChildNode(sourceNode, path, fieldKey);
    String uiPath = path + "/" + fieldKey;

    List<String> order = readStringArray(uiNode, uiPath, UI_ORDER);
    includeUnorderedChildren(order, childKey2Name);
    LinkedHashMap<String, String> originalPropertyLabels = readString2StringMap(uiNode, uiPath, UI_PROPERTY_LABELS);
    LinkedHashMap<String, String> originalPropertyDescriptions = readString2StringMap(uiNode, uiPath,
        UI_PROPERTY_DESCRIPTIONS);
    Optional<String> header = readString(uiNode, uiPath, UI_HEADER);
    Optional<String> footer = readString(uiNode, uiPath, UI_FOOTER);

    LinkedHashMap<String, String> reorderedPropertyLabels = new LinkedHashMap<>();
    LinkedHashMap<String, String> reorderedPropertyDescriptions = new LinkedHashMap<>();

    Set<String> orderEntriesToRemove = new HashSet<>();

    // Reorder to follow the order list
    for (String childKey : order) {
      if (childKey2Name.containsKey(childKey)) {
        if (originalPropertyLabels.containsKey(childKey)) {
          reorderedPropertyLabels.put(childKey, originalPropertyLabels.get(childKey));
        }

        if (originalPropertyDescriptions.containsKey(childKey)) {
          reorderedPropertyDescriptions.put(childKey, originalPropertyDescriptions.get(childKey));
        }
      } else {
        orderEntriesToRemove.add(childKey);
      }
    }

    order.removeAll(orderEntriesToRemove); // Silently remove order entries with no corresponding children

    return ElementUi.create(order, reorderedPropertyLabels, reorderedPropertyDescriptions, header, footer);
  }

  private Optional<Annotations> readAnnotations(ObjectNode sourceNode, String path, String fieldKey) {
    LinkedHashMap<String, AnnotationValue> annotations = new LinkedHashMap<>();
    ObjectNode annotationNode = readAnnotationsNode(sourceNode, path, fieldKey);

    if (annotationNode == null) {
      return Optional.empty();
    }

    String annotationPath = (path.endsWith("/") ? path : path + "/") + fieldKey;

    Iterator<Map.Entry<String, JsonNode>> fieldEntries = annotationNode.fields();

    while (fieldEntries.hasNext()) {
      var fieldEntry = fieldEntries.next();
      String annotationName = fieldEntry.getKey();

      if (annotations.containsKey(annotationName)) {
        throw new ArtifactParseException("Duplicate value for annotation", annotationName, annotationPath);
      }

      annotations.put(annotationName, readAnnotationValue(annotationName, fieldEntry.getValue(), annotationPath));
    }
    if (!annotations.isEmpty()) {
      return Optional.of(new Annotations(annotations));
    } else {
      return Optional.empty();
    }
  }

  private FieldInputType readFieldInputType(ObjectNode sourceNode, String path, String fieldKey) {
    String inputType = readRequiredString(sourceNode, path, fieldKey);

    if (!INPUT_TYPES.contains(inputType)) {
      throw new ArtifactParseException("Invalid field input type " + inputType, fieldKey, path);
    }

    return FieldInputType.fromString(inputType);
  }

  private TemporalGranularity readTemporalGranularity(ObjectNode sourceNode, String path, String fieldKey) {
    String granularityString = readRequiredString(sourceNode, path, fieldKey);

    if (!TEMPORAL_GRANULARITIES.contains(granularityString)) {
      throw new ArtifactParseException("Invalid granularity " + granularityString, fieldKey, path);
    }

    return TemporalGranularity.fromString(granularityString);
  }

  private Optional<InputTimeFormat> readInputTimeFormat(ObjectNode sourceNode, String path, String fieldKey) {
    Optional<String> timeFormatString = readString(sourceNode, path, fieldKey);

    if (timeFormatString.isEmpty()) {
      return Optional.empty();
    }

    if (!TIME_FORMATS.contains(timeFormatString.get())) {
      throw new ArtifactParseException("Invalid time format " + timeFormatString.get(), UI_INPUT_TIME_FORMAT, path);
    }

    return Optional.of(InputTimeFormat.fromString(timeFormatString.get()));
  }
}
