package org.metadatacenter.artifacts.model.reader;

import org.metadatacenter.artifacts.model.core.fields.BooleanDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.DurationDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.constraints.BooleanValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.DurationValueConstraints;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.TemporalRules;
import org.metadatacenter.model.validation.CodedEntries;
import org.metadatacenter.model.validation.TextPolicy;
import org.metadatacenter.model.validation.VocabularySystem;

import static org.metadatacenter.model.ModelNodeNames.TEMPLATE_INSTANCE_ARTIFACT_KEYWORDS;
import static org.metadatacenter.model.ModelNodeNames.FIELD_INSTANCE_ARTIFACT_KEYWORDS;
import static org.metadatacenter.model.ModelNodeNames.ELEMENT_INSTANCE_ARTIFACT_KEYWORDS;

import org.metadatacenter.artifacts.model.core.Annotations;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.BooleanFieldInstance;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ReservedNames;
import org.metadatacenter.artifacts.model.core.TermProvenance;
import org.metadatacenter.artifacts.model.yaml.YamlConstants;
import org.metadatacenter.artifacts.model.yaml.YamlVocabulary;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemporalField;
import org.metadatacenter.artifacts.model.core.SchemaArtifact;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.ControlledTermDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.LinkDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.FieldInputType;
import org.metadatacenter.artifacts.model.core.fields.InputTimeFormat;
import org.metadatacenter.artifacts.model.core.fields.NumericDefaultValue;
import org.metadatacenter.model.validation.NumericPolicy;
import org.metadatacenter.artifacts.model.core.fields.TemporalDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.TextDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.XsdDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchOperator;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraintsAction;
import org.metadatacenter.artifacts.model.core.fields.constraints.LinkValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.LiteralValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.NumericValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.TemporalValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.TextValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.core.ui.ElementUi;
import org.metadatacenter.artifacts.model.core.ui.FieldUi;
import org.metadatacenter.artifacts.model.core.ui.NumericFieldUi;
import org.metadatacenter.artifacts.model.core.ui.StaticFieldUi;
import org.metadatacenter.artifacts.model.core.ui.TemplateUi;
import org.metadatacenter.artifacts.model.core.ui.TemporalFieldUi;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBinding;
import org.metadatacenter.model.ModelNodeNames;
import org.metadatacenter.model.validation.AnnotationPolicy;
import org.metadatacenter.model.validation.IdentifierPolicy;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ACTION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ACTIONS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ACTION_TO;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ALT_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ANNOTATIONS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ATTRIBUTE_VALUE_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.BRANCH;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DOI_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.EMAIL_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.LINK_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.NIH_GRANT_ID_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ORCID_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PFAS_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PHONE_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PUBMED_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ROR_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.RRID_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.STATIC_IMAGE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.STATIC_PAGE_BREAK;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.STATIC_RICH_TEXT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.STATIC_SECTION_BREAK;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.STATIC_YOUTUBE_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.BOOLEAN_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CHECKBOX_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DATATYPE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DECIMAL_PLACES;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DELETE_ACTION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.FIELD_TYPES;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.LITERAL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MAX_LENGTH;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MAX_VALUE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MIN_LENGTH;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MIN_VALUE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MOVE_ACTION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.NOTATION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ONTOLOGY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.RECOMMENDED;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.REGEX;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.REQUIRED;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SELECTED_BY_DEFAULT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ACRONYM;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DEFAULT_LIST_SOURCE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SERVICE_URI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SYSTEM;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VOCABULARY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE_ACRONYM;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE_IRI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE_SERVICE_URI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE_SYSTEM;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE_NAME;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_BASE_IRI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_BASE_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_MAX_DEPTH;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.OPERATOR;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.INCLUDE_INACTIVE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_COUNT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.LINKS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.LANDING_PAGE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ICON;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VERSION_ID;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VERSION_EFFECTIVE_DATE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VERSION_DECLARED_VERSION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_IRI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_DISPLAY_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.UNIT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CONTENT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CONTINUE_PREVIOUS_LINE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CONTROLLED_TERM_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CREATED_BY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CREATED_ON;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DERIVED_FROM;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DESCRIPTION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DRAFT_STATUS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ELEMENT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.FIELD_TYPES;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.FOOTER;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.GRANULARITY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.HEADER;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.HEIGHT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.HIDDEN;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ID;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.IRI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.IDENTIFIER;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ELEMENT_INSTANCE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.INSTANCE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.INSTANCE_TYPE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.IS_BASED_ON;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VALUE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CHILDREN;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CONFIGURATION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CONSTRAINT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DEFAULT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DURATION_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.INPUT_TIME_FORMAT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TIMEZONE_ENABLED;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.KEY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.LANGUAGE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MAX_ITEMS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MIN_ITEMS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MODEL_VERSION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MODIFIED_BY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MODIFIED_ON;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MULTIPLE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MULTI_SELECT_LIST_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.NAME;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.NUMERIC_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.OVERRIDE_DESCRIPTION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.OVERRIDE_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PREF_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PREVIOUS_VERSION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PROPERTY_IRI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PUBLISHED_STATUS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.RADIO_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SINGLE_SELECT_LIST_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.STATUS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TEMPLATE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TEMPORAL_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TEXT_AREA_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TEXT_FIELD;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TYPE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VALUES;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VALUE_RECOMMENDATION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VERSION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.WIDTH;
import static org.metadatacenter.model.ModelNodeNames.ELEMENT_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeNames.XSD_IRI;
import static org.metadatacenter.model.ModelNodeNames.PARENT_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.STATIC_FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.STATIC_FIELD_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeNames.TEMPLATE_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeValues.TIME_FORMATS;
import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintException;
import org.metadatacenter.artifacts.model.yaml.YamlFieldKeys;

public class YamlArtifactReader implements ArtifactReader<LinkedHashMap<String, Object>>
{
  /**
   * The classes a template, an element, an instance or an element occurrence states under {@code instanceType}. A
   * string is one class and a list several in order. Each is a standalone IRI, and none occurs twice.
   */
  private List<URI> readInstanceTypes(LinkedHashMap<String, Object> sourceNode, String path) {
    Object value = sourceNode.get(INSTANCE_TYPE);
    if (value == null) return List.of();
    List<?> values = value instanceof List<?> list ? list : List.of(value);
    if (values.isEmpty()) throw new ArtifactParseException("Instance types must not be empty", INSTANCE_TYPE, path);
    List<URI> types = new ArrayList<>();
    for (Object item : values) {
      if (!(item instanceof String text)) throw new ArtifactParseException("Instance type must be an IRI string", INSTANCE_TYPE, path);
      try {
        URI type = IriSyntax.standalone(text);
        if (types.contains(type))
          throw new ArtifactParseException("Instance type " + text + " occurs more than once", INSTANCE_TYPE, path);
        types.add(type);
      } catch (URISyntaxException e) {
        throw new ArtifactParseException("Instance type " + text + " " + IdentifierPolicy.standaloneRequirement(text),
          INSTANCE_TYPE, path);
      }
    }
    return types;
  }

  /** What a YAML value is, in words for a message. */
  static String kind(@Nullable Object value)
  {
    return switch (value) {
      case null -> "null";
      case Map<?, ?> ignored -> "a mapping";
      case List<?> ignored -> "a list";
      case Number ignored -> "a number";
      case Boolean ignored -> "a Boolean";
      case com.fasterxml.jackson.databind.JsonNode node when node.isObject() -> "a mapping";
      case com.fasterxml.jackson.databind.JsonNode node when node.isNumber() -> "a number";
      case com.fasterxml.jackson.databind.JsonNode node when node.isArray() -> "a list";
      case com.fasterxml.jackson.databind.JsonNode node when node.isBoolean() -> "a Boolean";
      default -> "a string";
    };
  }

  /**
   * What {@code read} builds, with a refusal by the model reported at {@code path}. The model checks rules that relate
   * several keys, such as a minimum and a maximum.
   */
  private static <T> T built(String path, java.util.function.Supplier<T> read)
  {
    try {
      return read.get();
    } catch (ValueConstraintException e) {
      throw new ValueConstraintParseException(e.failure(), e.detail(), "",
        e.path().isEmpty() || e.path().equals("/") ? path : below(path, e.path().substring(1)));
    } catch (IllegalArgumentException | IllegalStateException e) {
      // The JSON form names the rule decimalPlace.
      throw new ArtifactParseException(String.valueOf(e.getMessage()).replaceFirst("^decimalPlace\\b", DECIMAL_PLACES), "", path);
    }
  }

  private final Version modelVersion = Version.fromString(ModelNodeNames.MODEL_VERSION);
  private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER = new com.fasterxml.jackson.databind.ObjectMapper();
  private final boolean isCompact;
  // Standalone JSON operands share the field parser, but retain the original JSON vocabulary.
  private final boolean jsonOperand;

  public YamlArtifactReader()
  {
    this(false);
  }

  /**
   * @param isCompact when {@code true}, accept compact-form YAML as authored against the
   *   matching {@link org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer}
   *   compact output. Minimal and compact schemas may omit the root {@code modelVersion} and
   *   child {@code configuration.propertyIri} bindings. A supplied {@code modelVersion}
   *   must still match the artifact's content,
   *   {@code 1.7.0} for one holding a value-constraint binding and
   *   {@link ModelNodeNames#MODEL_VERSION} otherwise.
   */
  public YamlArtifactReader(boolean isCompact)
  {
    this(isCompact, ValueConstraintRulesReader.Mode.YAML);
  }

  YamlArtifactReader(boolean isCompact, ValueConstraintRulesReader.Mode format)
  {
    this.isCompact = isCompact;
    this.jsonOperand = format != ValueConstraintRulesReader.Mode.YAML;
  }

  /**
   * Read a template and its ordered children. In full YAML every child element and every input field
   * except an attribute-value group requires an absolute property IRI. For example,
   * <pre>
   * type: template
   * name: "Study"
   * modelVersion: 1.6.0
   * children:
   *   - key: "title"
   *     type: text-field
   *     name: "Title"
   *     modelVersion: 1.6.0
   *     configuration:
   *       propertyIri: "https://schema.org/name"
   *       required: true
   * </pre>
   */
  @Override public TemplateSchemaArtifact readTemplateSchemaArtifact(LinkedHashMap<String, Object> source)
  {
    LinkedHashMap<String, Object> sourceNode = YamlKeyTracking.track(source);
    String path = "/";
    rejectNullAndEmptyValues(sourceNode, path, true);
    String artifactType = readRequiredString(sourceNode, path, TYPE, false);

    if (!artifactType.equals(TEMPLATE))
      throw new ArtifactParseException("invalid artifact type " + artifactType + "; should be " + TEMPLATE, TYPE, path);

    Optional<Version> declaredModelVersion = checkSchemaArtifactModelVersion(sourceNode, path);
    TemplateSchemaArtifact artifact = readTemplateSchemaArtifact(sourceNode, path);
    ValueConstraintBindingReader.checkModelVersion(declaredModelVersion, artifact, MODEL_VERSION, path);
    YamlKeyTracking.requireUsed(sourceNode);
    return artifact;
  }

  /**
   * Read a standalone element. Its children follow the same rules as a template's children.
   * A parent supplies the element's own {@code key} and {@code configuration} only when nesting it.
   */
  @Override public ElementSchemaArtifact readElementSchemaArtifact(LinkedHashMap<String, Object> source)
  {
    LinkedHashMap<String, Object> sourceNode = YamlKeyTracking.track(source);
    String path = "/";
    rejectNullAndEmptyValues(sourceNode, path, true);
    String artifactType = readRequiredString(sourceNode, path, TYPE, false);

    if (!artifactType.equals(ELEMENT))
      throw new ArtifactParseException("invalid artifact type " + artifactType + "; should be " + ELEMENT, TYPE, path);

    Optional<Version> declaredModelVersion = checkSchemaArtifactModelVersion(sourceNode, path);
    ElementSchemaArtifact artifact = readElementSchemaArtifact(sourceNode, path);
    ValueConstraintBindingReader.checkModelVersion(declaredModelVersion, artifact, MODEL_VERSION, path);
    YamlKeyTracking.requireUsed(sourceNode);
    return artifact;
  }

  /**
   * Read a standalone field. An inline controlled-term field can name individual terms as follows.
   * <pre>
   * type: controlled-term-field
   * name: "Assay"
   * modelVersion: 1.6.0
   * datatype: iri
   * values:
   *   - type: term
   *     vocabulary:
   *       acronym: "OBI"
   *       system: "bioportal"
   *     termIri: "http://purl.obolibrary.org/obo/OBI_0000185"
   *     termLabel: "imaging assay"
   * </pre>
   */
  @Override public FieldSchemaArtifact readFieldSchemaArtifact(LinkedHashMap<String, Object> source)
  {
    LinkedHashMap<String, Object> sourceNode = YamlKeyTracking.track(source);
    String path = "/";
    rejectNullAndEmptyValues(sourceNode, path, true);

    Optional<Version> declaredModelVersion = checkSchemaArtifactModelVersion(sourceNode, path);
    FieldSchemaArtifact artifact = readFieldSchemaArtifact(sourceNode, path);
    ValueConstraintBindingReader.checkModelVersion(declaredModelVersion, artifact, MODEL_VERSION, path);
    YamlKeyTracking.requireUsed(sourceNode);
    return artifact;
  }

  @Override public TemplateInstanceArtifact readTemplateInstanceArtifact(LinkedHashMap<String, Object> source)
  {
    LinkedHashMap<String, Object> sourceNode = YamlKeyTracking.track(source);
    String path = "/";
    rejectNullAndEmptyValues(sourceNode, path);
    String artifactType = readRequiredString(sourceNode, path, TYPE, false);

    if (!artifactType.equals(INSTANCE))
      throw new ArtifactParseException("invalid artifact type " + artifactType + "; should be " + INSTANCE, TYPE, path);

    TemplateInstanceArtifact.Builder builder = TemplateInstanceArtifact.builder();
    builder.withName(readRequiredString(sourceNode, path, NAME, false));
    readString(sourceNode, path, DESCRIPTION).ifPresent(builder::withDescription);
    readAbsoluteUri(sourceNode, path, ID).ifPresent(builder::withJsonLdId);
    readInstanceTypes(sourceNode, path).forEach(builder::withJsonLdType);
    builder.withIsBasedOn(readRequiredAbsoluteUri(sourceNode, path, IS_BASED_ON));
    readAbsoluteUri(sourceNode, path, DERIVED_FROM).ifPresent(builder::withDerivedFrom);
    readUri(sourceNode, path, CREATED_BY).ifPresent(builder::withCreatedBy);
    readUri(sourceNode, path, MODIFIED_BY).ifPresent(builder::withModifiedBy);
    readOffsetDatetime(sourceNode, path, CREATED_ON).ifPresent(builder::withCreatedOn);
    readOffsetDatetime(sourceNode, path, MODIFIED_ON).ifPresent(builder::withLastUpdatedOn);

    readChildInstanceArtifacts(sourceNode, path).accept(new InstanceChildVisitor() {
      @Override public void visitSingleField(String key, FieldInstanceArtifact f) {
        builder.withSingleInstanceFieldInstance(key, f);
      }

      @Override public void visitSingleElement(String key, ElementInstanceArtifact e) {
        builder.withSingleInstanceElementInstance(key, e);
      }

      @Override public void visitMultiField(String key, List<FieldInstanceArtifact> fs) {
        builder.withMultiInstanceFieldInstances(key, fs);
      }

      @Override public void visitMultiElement(String key, List<ElementInstanceArtifact> es) {
        builder.withMultiInstanceElementInstances(key, es);
      }

      @Override public void visitAttributeGroup(String key, LinkedHashMap<String, FieldInstanceArtifact> attributes,
        Map<String, URI> propertyIris) {
        built(below(below(path, CHILDREN), key), () -> builder.withAttributeValueFieldGroup(key, attributes));
        propertyIris.forEach(builder::withJsonLdContextEntry);
      }
    });

    readAnnotations(sourceNode, path).ifPresent(builder::withAnnotations);

    TemplateInstanceArtifact artifact = built(path, builder::build);
    YamlKeyTracking.requireUsed(sourceNode);
    return artifact;
  }

  @Override public ElementInstanceArtifact readElementInstanceArtifact(LinkedHashMap<String, Object> source)
  {
    LinkedHashMap<String, Object> sourceNode = YamlKeyTracking.track(source);
    String path = "/";
    rejectNullAndEmptyValues(sourceNode, path);
    String artifactType = readRequiredString(sourceNode, path, TYPE, false);

    if (!artifactType.equals(ELEMENT_INSTANCE))
      throw new ArtifactParseException(
        "invalid artifact type " + artifactType + "; should be " + ELEMENT_INSTANCE, TYPE, path);

    ElementInstanceArtifact.Builder builder = ElementInstanceArtifact.builder();
    readAnnotations(sourceNode, path).ifPresent(builder::withAnnotations);
    readString(sourceNode, path, NAME).ifPresent(builder::withName);
    readString(sourceNode, path, DESCRIPTION).ifPresent(builder::withDescription);
    readAbsoluteUri(sourceNode, path, ID).ifPresent(builder::withJsonLdId);
    readInstanceTypes(sourceNode, path).forEach(builder::withJsonLdType);
    readUri(sourceNode, path, CREATED_BY).ifPresent(builder::withCreatedBy);
    readUri(sourceNode, path, MODIFIED_BY).ifPresent(builder::withModifiedBy);
    readOffsetDatetime(sourceNode, path, CREATED_ON).ifPresent(builder::withCreatedOn);
    readOffsetDatetime(sourceNode, path, MODIFIED_ON).ifPresent(builder::withLastUpdatedOn);

    readChildInstanceArtifacts(sourceNode, path).accept(new InstanceChildVisitor() {
      @Override public void visitSingleField(String key, FieldInstanceArtifact f) {
        builder.withSingleInstanceFieldInstance(key, f);
      }

      @Override public void visitSingleElement(String key, ElementInstanceArtifact e) {
        builder.withSingleInstanceElementInstance(key, e);
      }

      @Override public void visitMultiField(String key, List<FieldInstanceArtifact> fs) {
        builder.withMultiInstanceFieldInstances(key, fs);
      }

      @Override public void visitMultiElement(String key, List<ElementInstanceArtifact> es) {
        builder.withMultiInstanceElementInstances(key, es);
      }

      @Override public void visitAttributeGroup(String key, LinkedHashMap<String, FieldInstanceArtifact> attributes,
        Map<String, URI> propertyIris) {
        built(below(below(path, CHILDREN), key), () -> builder.withAttributeValueFieldGroup(key, attributes));
        propertyIris.forEach(builder::withJsonLdContextEntry);
      }
    });

    ElementInstanceArtifact artifact = built(path, builder::build);
    YamlKeyTracking.requireUsed(sourceNode);
    return artifact;
  }

  /**
   * Enforce the YAML contract that none of {@code null}, an empty mapping ({@code {}}), or an
   * empty list ({@code []}) is a valid value. A key whose value is the null literal
   * ({@code key: null}, {@code key:}, {@code key: ~}), an empty mapping ({@code key: {}}), or an
   * empty list ({@code key: []}), and any such list element, is rejected anywhere in the
   * document. For CEDAR properties, the rule is
   * "if something is unknown, omit it"; an explicit null or empty placeholder is an error on read.
   * Run once at each public entry point, so the per-field read helpers never have to tolerate any
   * of them.
   */
  private static void rejectNullAndEmptyValues(Object node, String path)
  {
    rejectNullAndEmptyValues(node, path, false);
  }

  private static void rejectNullAndEmptyValues(Object node, String path, boolean schema)
  {
    YamlKeyTracking.untracked(() -> rejectNullAndEmptyValuesWalk(node, path, schema));
  }

  private static void rejectNullAndEmptyValuesWalk(Object node, String path, boolean schema)
  {
    if (node instanceof Map<?, ?> map) {
      for (Map.Entry<?, ?> entry : map.entrySet()) {
        String key = String.valueOf(entry.getKey());
        if (!schema && key.equals(VALUE) && entry.getValue() == null) {
          Object datatype = map.get(DATATYPE);
          if (datatype instanceof String name && ValueConstraintRulesReader.isBoolean(name)) continue;
        }
        // Retain the literal shape when a field has label metadata but an explicit null value.
        if (!schema && key.equals(VALUE) && entry.getValue() == null
          && (map.get(LABEL) instanceof String || map.get(NOTATION) instanceof String)) continue;
        rejectNullOrEmpty(entry.getValue(), key, path);
        rejectNullAndEmptyValuesWalk(entry.getValue(), below(path, key), schema);
      }
    } else if (node instanceof List<?> list) {
      for (int i = 0; i < list.size(); i++) {
        rejectNullOrEmpty(list.get(i), String.valueOf(i), path);
        rejectNullAndEmptyValuesWalk(list.get(i), below(path, String.valueOf(i)), schema);
      }
    }
  }

  private static void rejectNullOrEmpty(Object value, String key, String path)
  {
    if (value == null)
      throw new ArtifactParseException(
        "null is not a valid value; omit the key if the value is unknown", key, path);
    if (value instanceof Map<?, ?> m && m.isEmpty())
      throw new ArtifactParseException(
        "an empty mapping ({}) is not a valid value; omit the key if the value is unknown", key, path);
    if (value instanceof List<?> l && l.isEmpty())
      throw new ArtifactParseException(
        "an empty list ([]) is not a valid value; omit the key if the value is unknown", key, path);
  }

  /**
   * Walk the {@code children:} map of a template/element instance. Distinguishes single
   * vs. multi-instance by whether the value is a Map or a List; {@link #childKind} distinguishes an
   * element occurrence, an answer and an attribute-value group. Calls the visitor for each bucket.
   */
  @SuppressWarnings("unchecked")
  private ChildInstancesAccumulator readChildInstanceArtifacts(LinkedHashMap<String, Object> sourceNode, String path)
  {
    ChildInstancesAccumulator acc = new ChildInstancesAccumulator();
    LinkedHashMap<String, Object> childrenNode = readChildNode(sourceNode, path, CHILDREN);
    if (childrenNode == null)
      return acc;

    for (Map.Entry<String, Object> entry : childrenNode.entrySet()) {
      String childKey = entry.getKey();
      Object rawValue = entry.getValue();
      String childPath = below(below(path, CHILDREN), childKey);

      switch (rawValue) {
        case List<?> list -> {
          // Multi-instance: every entry is a map, and every entry is of the first entry's kind, element
          // or field instance. The entry point has already refused an empty list, so the list has a
          // first entry.
          for (int i = 0; i < list.size(); i++)
            if (!(list.get(i) instanceof LinkedHashMap<?, ?>))
              throw new ArtifactParseException("Expected a mapping, not " + kind(list.get(i)), String.valueOf(i),
                childPath);
          ChildKind kind = childKind((LinkedHashMap<String, Object>) list.get(0));
          for (int i = 0; i < list.size(); i++) {
            ChildKind entryKind = childKind((LinkedHashMap<String, Object>) list.get(i));
            if (entryKind == ChildKind.ATTRIBUTE_GROUP)
              throw new ArtifactParseException("A list holds answers or element occurrences, and this entry is neither",
                String.valueOf(i), childPath);
            if (entryKind != kind)
              throw new ArtifactParseException("A repeated child mixes element and field entries", String.valueOf(i),
                childPath);
          }
          if (kind == ChildKind.ELEMENT) {
            List<ElementInstanceArtifact> elements = new ArrayList<>();
            for (int i = 0; i < list.size(); i++)
              elements.add(readElementInstanceArtifact((LinkedHashMap<String, Object>) list.get(i),
                below(childPath, String.valueOf(i))));
            acc.multiElement(childKey, elements);
          } else {
            List<FieldInstanceArtifact> fields = new ArrayList<>();
            for (int i = 0; i < list.size(); i++)
              fields.add(readFieldInstanceArtifact((LinkedHashMap<String, Object>) list.get(i),
                below(childPath, String.valueOf(i))));
            acc.multiField(childKey, fields);
          }
        }
        case LinkedHashMap<?, ?> ignored -> {
          LinkedHashMap<String, Object> mapValue = (LinkedHashMap<String, Object>) rawValue;
          refuseReservedAttributeName(mapValue, childPath);
          switch (childKind(mapValue)) {
            case ELEMENT -> acc.singleElement(childKey, readElementInstanceArtifact(mapValue, childPath));
            case ANSWER -> acc.singleField(childKey, readFieldInstanceArtifact(mapValue, childPath));
            case ATTRIBUTE_GROUP -> readAttributeGroup(childKey, mapValue, childPath, acc);
          }
        }
        // null is never a valid value. rejectNullAndEmptyValues refuses it at the entry point, along
        // with an empty mapping ({}) and an empty list ([]), and this states the same rule locally.
        // A field slot with no value is written by leaving its key out.
        case null -> throw new ArtifactParseException(
          "null is not a valid child instance; omit the key of an empty field slot", "", childPath);
        default -> throw new ArtifactParseException(
          "Expected a mapping or a list, not " + kind(rawValue), "", childPath);
      }
    }
    return acc;
  }

  /** What a mapping under {@code children} is. */
  private enum ChildKind { ELEMENT, ANSWER, ATTRIBUTE_GROUP }

  /**
   * What a mapping under {@code children} is, by the keys it has. {@code children} or {@code type} makes it an
   * element occurrence, and any other key of {@link ReservedNames#CHILD_INSTANCE_YAML_KEYS} makes it an answer.
   * A mapping with none of them is an attribute-value group, since no attribute may take one of those names.
   */
  private static ChildKind childKind(LinkedHashMap<String, Object> map)
  {
    if (map.containsKey(CHILDREN) || map.containsKey(TYPE))
      return ChildKind.ELEMENT;
    return YamlKeyTracking.untracked(() -> map.keySet().stream().anyMatch(ReservedNames.CHILD_INSTANCE_YAML_KEYS::contains))
      ? ChildKind.ANSWER : ChildKind.ATTRIBUTE_GROUP;
  }

  /**
   * Refuse a mapping that was meant as an attribute-value group and gives an attribute a reserved name. The name makes
   * the mapping an answer or an element occurrence, so without this check the refusal would describe the attribute as
   * a wrong value of that key. An attribute is a mapping, and no answer has one under these keys. The keys that do take
   * a mapping name an attribute when that mapping states a plain {@code value}.
   */
  private static void refuseReservedAttributeName(LinkedHashMap<String, Object> map, String path)
  {
    YamlKeyTracking.untracked(() -> map.forEach((key, value) -> {
      if (!(value instanceof Map<?, ?> attribute) || !ReservedNames.CHILD_INSTANCE_YAML_KEYS.contains(key)
        || map.containsKey(CHILDREN) && !key.equals(CHILDREN))
        return;
      boolean takesMapping = key.equals(CHILDREN) || key.equals(VOCABULARY) || key.equals(ANNOTATIONS);
      Object stated = attribute.get(VALUE);
      if (!takesMapping || stated != null && !(stated instanceof Map<?, ?>) && !(stated instanceof List<?>))
        throw new ArtifactParseException(ReservedNames.yamlKeyRequirement(key), key, path);
    }));
  }

  private ElementInstanceArtifact readElementInstanceArtifact(LinkedHashMap<String, Object> sourceNode, String path)
  {
    // The children alone identify an element occurrence, so one that has them need not state its type.
    Optional<String> type = readString(sourceNode, path, TYPE);
    if (type.isPresent() && !type.get().equals(ELEMENT_INSTANCE))
      throw new ArtifactParseException("Invalid type \"" + type.get() + "\" for an element occurrence; should be "
        + ELEMENT_INSTANCE, TYPE, path);

    ElementInstanceArtifact.Builder builder = ElementInstanceArtifact.builder();
    readAnnotations(sourceNode, path).ifPresent(builder::withAnnotations);
    readAbsoluteUri(sourceNode, path, ID).ifPresent(builder::withJsonLdId);
    readInstanceTypes(sourceNode, path).forEach(builder::withJsonLdType);

    readChildInstanceArtifacts(sourceNode, path).accept(new InstanceChildVisitor() {
      @Override public void visitSingleField(String key, FieldInstanceArtifact f) {
        builder.withSingleInstanceFieldInstance(key, f);
      }

      @Override public void visitSingleElement(String key, ElementInstanceArtifact e) {
        builder.withSingleInstanceElementInstance(key, e);
      }

      @Override public void visitMultiField(String key, List<FieldInstanceArtifact> fs) {
        builder.withMultiInstanceFieldInstances(key, fs);
      }

      @Override public void visitMultiElement(String key, List<ElementInstanceArtifact> es) {
        builder.withMultiInstanceElementInstances(key, es);
      }

      @Override public void visitAttributeGroup(String key, LinkedHashMap<String, FieldInstanceArtifact> attributes,
        Map<String, URI> propertyIris) {
        built(below(below(path, CHILDREN), key), () -> builder.withAttributeValueFieldGroup(key, attributes));
        propertyIris.forEach(builder::withJsonLdContextEntry);
      }
    });

    return built(path, builder::build);
  }

  /**
   * Read one attribute-value group, whose mapping holds its attributes by name. Each attribute is read as a {@link
   * FieldInstanceArtifact}. An attribute's {@code propertyIri}, when stated, is its {@code @context} entry in the
   * instance or element that holds it; no template can supply it, since the attribute's name and IRI are the
   * instance's own.
   */
  @SuppressWarnings("unchecked")
  private void readAttributeGroup(String key, LinkedHashMap<String, Object> group, String path,
    ChildInstancesAccumulator acc)
  {
    LinkedHashMap<String, FieldInstanceArtifact> attributes = new LinkedHashMap<>();
    LinkedHashMap<String, URI> propertyIris = new LinkedHashMap<>();
    for (Map.Entry<String, Object> entry : group.entrySet()) {
      String name = entry.getKey();
      if (TextPolicy.isBlank(name))
        throw new ArtifactParseException("Blank attribute-value field name", name, path);
      if (!(entry.getValue() instanceof LinkedHashMap<?, ?>))
        throw new ArtifactParseException("Expected a mapping for the attribute " + name + " of an attribute-value group", name, path);
      LinkedHashMap<String, Object> attribute = (LinkedHashMap<String, Object>) entry.getValue();
      String attributePath = below(path, name);
      if (attribute.containsKey(ID))
        throw new ArtifactParseException("An attribute takes a value, not an IRI", ID, attributePath);
      readStandaloneUri(attribute, attributePath, PROPERTY_IRI).ifPresent(iri -> propertyIris.put(name, iri));
      // A mapped attribute with only its IRI and optional datatype is an unanswered literal.
      // Its JSON value key is required, and no template declares this dynamic child.
      boolean unanswered = YamlKeyTracking.untracked(() -> attribute.keySet().equals(Set.of(PROPERTY_IRI))
        || attribute.keySet().equals(Set.of(PROPERTY_IRI, DATATYPE)));
      attributes.put(name, readFieldInstanceArtifact(attribute, attributePath, unanswered));
    }
    acc.attributeGroup(key, attributes, propertyIris);
  }

  /**
   * Read a single field-instance YAML map. Literal values carry {@code value:} and optional
   * {@code datatype:}; resource and non-literal values carry {@code id:} (and/or label/notation)
   * and optional {@code instanceType:}, plus optional {@code label:}, {@code notation:} and
   * {@code language:}.
   */
  private FieldInstanceArtifact readFieldInstanceArtifact(LinkedHashMap<String, Object> sourceNode, String path)
  {
    return readFieldInstanceArtifact(sourceNode, path, false);
  }

  private FieldInstanceArtifact readFieldInstanceArtifact(LinkedHashMap<String, Object> sourceNode, String path,
    boolean unansweredAttribute)
  {
    if (sourceNode.containsKey(ID) && sourceNode.containsKey(VALUE))
      throw new ArtifactParseException("A field cannot contain both id and value", VALUE, path);
    if (YamlKeyTracking.untracked(() -> sourceNode.containsKey(PREF_LABEL)))
      throw new ArtifactParseException("An answer takes no " + PREF_LABEL + "; a field definition states a term's preferred "
        + "label under " + TERM_LABEL, PREF_LABEL, path);
    boolean isLiteral = unansweredAttribute || sourceNode.containsKey(VALUE);
    String typeKey = isLiteral ? DATATYPE : INSTANCE_TYPE;
    String wrongTypeKey = isLiteral ? INSTANCE_TYPE : DATATYPE;
    if (YamlKeyTracking.untracked(() -> sourceNode.containsKey(wrongTypeKey)))
      throw new ArtifactParseException(
        isLiteral ? "A literal value uses datatype, not instanceType"
                  : "A resource value uses instanceType, not datatype",
        wrongTypeKey, path);
    List<URI> jsonLdTypes = new ArrayList<>();
    // One type is written as a string and several as a list, as in the JSON form.
    if (sourceNode.get(typeKey) instanceof List<?> stated) {
      if (stated.isEmpty())
        throw new ArtifactParseException("A field value's " + typeKey + " list must not be empty", typeKey, path);
      for (Object entry : stated) {
        if (!(entry instanceof String dt))
          throw new ArtifactParseException("Each " + typeKey + " must be a string", typeKey, path);
        URI type = isLiteral ? readDatatype(dt, typeKey, path) : readAnswerClass(dt, path);
        if (!isLiteral && jsonLdTypes.contains(type))
          throw new ArtifactParseException("Repeated " + typeKey + " \"" + dt + "\"", typeKey, path);
        jsonLdTypes.add(type);
      }
    } else {
      Optional<String> statedType = readEnumOrString(sourceNode, path, typeKey);
      statedType.ifPresent(dt -> jsonLdTypes.add(isLiteral ? readDatatype(dt, typeKey, path) : readAnswerClass(dt, path)));
    }
    // A field or constraint definition takes IRI as its datatype. An answer states its IRI under `id`.
    if (sourceNode.containsKey(VALUE) && jsonLdTypes.contains(URI.create(IRI)))
      throw new ArtifactParseException("An answer with a value takes a literal datatype; write an IRI under id",
        DATATYPE, path);
    if (sourceNode.containsKey(LANGUAGE) && isLiteral && sourceNode.containsKey(DATATYPE))
      throw new ArtifactParseException("A literal takes a language or a datatype, not both", LANGUAGE, path);
    if (sourceNode.containsKey(LANGUAGE) && sourceNode.containsKey(ID))
      throw new ArtifactParseException("An IRI takes no language", LANGUAGE, path);
    Optional<String> jsonLdId = readString(sourceNode, path, ID);
    if (jsonLdId.isPresent()) {
      try {
        if (jsonLdId.get().isEmpty()) throw new IllegalArgumentException("Empty IRI");
        org.metadatacenter.model.validation.IriReference.toUri(jsonLdId.get());
      } catch (java.net.URISyntaxException | IllegalArgumentException e) {
        throw new ArtifactParseException("Value must be a valid nonempty IRI", ID, path);
      }
    }
    if (jsonLdTypes.contains(BooleanFieldInstance.TYPE)) {
      Object value = sourceNode.get(VALUE);
      if (!isLiteral || !(sourceNode.get(DATATYPE) instanceof String) || !sourceNode.keySet().equals(Set.of(DATATYPE, VALUE))
          || (value != null && !(value instanceof Boolean)))
        throw new ArtifactParseException("A Boolean answer states only datatype: xsd:boolean and a value of true, false or null", VALUE, path);
      return BooleanFieldInstance.create(jsonLdTypes, Optional.ofNullable((Boolean)value));
    }
    if (!jsonLdTypes.isEmpty() && sourceNode.get(VALUE) instanceof Boolean)
      throw new ArtifactParseException("A Boolean value takes the datatype xsd:boolean", DATATYPE, path);
    Optional<String> jsonLdValue = readScalarAsString(sourceNode, path, VALUE);
    Optional<String> label = readString(sourceNode, path, LABEL, true);
    Optional<String> notation = readString(sourceNode, path, NOTATION, true);
    Optional<String> language = readLanguage(sourceNode, path);
    // Preserve legacy values for inspection. A null language cannot survive the projection
    // to Optional, so refuse it here before it can turn an invalid literal into a valid one.
    if (jsonLdValue.isPresent() && sourceNode.containsKey(LANGUAGE) && sourceNode.get(LANGUAGE) == null)
      throw new ArtifactParseException("A literal's language must be a tag", LANGUAGE, path);
    TermProvenance provenance = readTermProvenance(sourceNode, path, jsonLdId.isPresent());

    // Say whether the document wrote a value key, rather than letting the overload assume it did.
    // A controlled-term field holding only a label writes no `value:`, and its sub-schema allows no
    // `@value` at all, so assuming one made the JSON renderer emit `"@value": null` beside the
    // label — a shape that is neither of the two empty forms and one the field's own sub-schema
    // rejects.
    return FieldInstanceFactory.create(jsonLdTypes, jsonLdId, jsonLdValue, label, notation,
      Optional.empty(), language, unansweredAttribute || sourceNode.containsKey(VALUE), Set.of(), provenance);
  }

  /**
   * Where the term a field value holds came from. An answer states it under {@code vocabulary}, in the keys a
   * definition uses: {@code system}, {@code iri} and {@code version}, each optional. JSON states the same three parts
   * as {@code sourceSystem}, {@code sourceIri} and {@code version}. The system takes the spelling a definition's takes.
   * The mapping belongs beside an {@code id} only. The
   * version is always a mapping here, since an instance records the release a term was picked from, and its labels
   * must be strings: an unquoted date or number is refused rather than converted.
   */
  private TermProvenance readTermProvenance(LinkedHashMap<String, Object> sourceNode, String path, boolean holdsTerm)
  {
    if (!sourceNode.containsKey(VOCABULARY))
      return TermProvenance.NONE;
    if (!holdsTerm)
      throw new ArtifactParseException("A vocabulary requires a term id", VOCABULARY, path);
    LinkedHashMap<String, Object> vocabulary = readChildNode(sourceNode, path, VOCABULARY);
    if (vocabulary == null)
      throw new ArtifactParseException("Expected a vocabulary mapping", VOCABULARY, path);
    String at = below(path, VOCABULARY);
    String system = vocabulary.containsKey(SYSTEM) ? readRequiredString(vocabulary, at, SYSTEM, false) : null;
    if (system != null && !VocabularySystem.isValid(system))
      throw new ArtifactParseException(VocabularySystem.MESSAGE, SYSTEM, at);
    String iri = vocabulary.containsKey(IRI) ? readRequiredString(vocabulary, at, IRI, false) : null;
    if (iri != null) {
      try {
        org.metadatacenter.model.validation.IriReference.toUri(iri);
      } catch (java.net.URISyntaxException | IllegalArgumentException e) {
        throw new ArtifactParseException("Value must be a valid IRI", IRI, at);
      }
    }
    VersionSpec version = null;
    if (vocabulary.containsKey(VERSION)) {
      if (!(vocabulary.get(VERSION) instanceof LinkedHashMap<?, ?>))
        throw new ArtifactParseException("A term's version must be a mapping", VERSION, at);
      version = readSourceVersion(vocabulary, at).orElseThrow();
    }
    return TermProvenance.of(system, iri, version);
  }

  /** One class of a resource answer, which is a standalone IRI. A datatype's name, such as xsd:string, is no class. */
  private static URI readAnswerClass(String type, String path)
  {
    try {
      return IriSyntax.standalone(type);
    } catch (URISyntaxException e) {
      throw new ArtifactParseException("Invalid " + INSTANCE_TYPE + " \"" + type + "\"; a class "
        + IdentifierPolicy.standaloneRequirement(type), INSTANCE_TYPE, path);
    }
  }

  /**
   * One datatype of a field value. The renderer writes it as an xsd:-prefixed name (e.g. "xsd:int").
   * The in-memory model and the JSON renderer expect the fully-qualified XSD URI, so the prefix is
   * expanded here. Otherwise rendering the instance to JSON throws when it tries to re-prefix a value
   * that is already prefixed.
   */
  private static URI readDatatype(String dt, String fieldKey, String path)
  {
    try {
      // The empty string parses as a relative reference, yet it names no datatype.
      if (dt.isEmpty()) throw new IllegalArgumentException("Empty IRI");
      return dt.startsWith("xsd:") ? URI.create(XSD_IRI + dt.substring("xsd:".length())) : URI.create(dt);
    } catch (IllegalArgumentException e) {
      throw new ArtifactParseException("Invalid " + fieldKey + " \"" + dt + "\"", fieldKey, path);
    }
  }

  /**
   * Read a field-instance {@code value:} as a string. Unlike {@link #readString}, this accepts an
   * unquoted number or boolean and reads it as the text it was written as, so {@code 007} stays
   * {@code 007}. The renderer preserves model values as quoted strings, but accepting scalars keeps
   * the reader useful for human-authored YAML. An absent key or an explicit {@code null} reads as
   * empty.
   */
  private Optional<String> readScalarAsString(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    if (!sourceNode.containsKey(fieldKey))
      return Optional.empty();
    Object raw = sourceNode.get(fieldKey);
    if (raw == null)
      return Optional.empty();
    return switch (raw) {
      case String text -> Optional.of(text);
      case Object scalar when scalar instanceof Number || scalar instanceof Boolean ->
          Optional.of(ArtifactSourceParser.spelling(sourceNode, fieldKey).orElse(scalar.toString()));
      default -> throw new ArtifactParseException("Expected a string, a number or a Boolean, not " + kind(raw),
        fieldKey, path);
    };
  }

  /**
   * Small visitor used to bucket child instances back into the builder without duplicating the
   * four-way dispatch (single field / single element / multi field / multi element) per caller.
   */
  private interface InstanceChildVisitor
  {
    void visitSingleField(String key, FieldInstanceArtifact f);
    void visitSingleElement(String key, ElementInstanceArtifact e);
    void visitMultiField(String key, List<FieldInstanceArtifact> fs);
    void visitMultiElement(String key, List<ElementInstanceArtifact> es);
    void visitAttributeGroup(String key, LinkedHashMap<String, FieldInstanceArtifact> attributes,
      Map<String, URI> propertyIris);
  }

  private static final class ChildInstancesAccumulator
  {
    private final List<Consumer<InstanceChildVisitor>> dispatches = new ArrayList<>();

    void singleField(String key, FieldInstanceArtifact f) {
      dispatches.add(visitor -> visitor.visitSingleField(key, f));
    }

    void singleElement(String key, ElementInstanceArtifact e) {
      dispatches.add(visitor -> visitor.visitSingleElement(key, e));
    }

    void multiField(String key, List<FieldInstanceArtifact> fs) {
      dispatches.add(visitor -> visitor.visitMultiField(key, fs));
    }

    void multiElement(String key, List<ElementInstanceArtifact> es) {
      dispatches.add(visitor -> visitor.visitMultiElement(key, es));
    }

    void attributeGroup(String key, LinkedHashMap<String, FieldInstanceArtifact> attributes,
      Map<String, URI> propertyIris) {
      dispatches.add(visitor -> visitor.visitAttributeGroup(key, attributes, propertyIris));
    }

    void accept(InstanceChildVisitor visitor) {
      for (var dispatch : dispatches) dispatch.accept(visitor);
    }
  }

  private TemplateSchemaArtifact readTemplateSchemaArtifact(LinkedHashMap<String, Object> sourceNode, String path)
  {
    String templateName = readRequiredString(sourceNode, path, NAME, false);
    String internalName = SchemaArtifact.internalNameFor(templateName, SchemaArtifact.Kind.TEMPLATE);
    String internalDescription = templateName + " template schema generated by the CEDAR Artifact Library";
    LinkedHashMap<String, URI> jsonLdContext = new LinkedHashMap<>(PARENT_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS);
    List<URI> jsonLdTypes = List.of(URI.create(TEMPLATE_SCHEMA_ARTIFACT_TYPE_IRI));
    Optional<URI> jsonLdId = readSchemaId(sourceNode, path);
    List<URI> instanceJsonLdType = readInstanceTypes(sourceNode, path);
    String description = readString(sourceNode, path, DESCRIPTION, "");
    Optional<String> identifier = readString(sourceNode, path, IDENTIFIER, true);
    // Default version/status on the top-level artifact only; preserve absence on nested children.
    ArtifactDefaults.Policy defaultingPolicy =
      isRootPath(path) ? ArtifactDefaults.Policy.APPLY : ArtifactDefaults.Policy.PRESERVE;
    Optional<Version> version = ArtifactDefaults.version(readVersion(sourceNode, path, VERSION), defaultingPolicy);
    Optional<Status> status = ArtifactDefaults.status(readStatus(sourceNode, path, STATUS), defaultingPolicy);
    Optional<URI> previousVersion = readAbsoluteUri(sourceNode, path, PREVIOUS_VERSION);
    Optional<URI> derivedFrom = readAbsoluteUri(sourceNode, path, DERIVED_FROM);
    Optional<URI> createdBy = readUri(sourceNode, path, CREATED_BY);
    Optional<URI> modifiedBy = readUri(sourceNode, path, MODIFIED_BY);
    Optional<OffsetDateTime> createdOn = readOffsetDatetime(sourceNode, path, CREATED_ON);
    Optional<OffsetDateTime> lastUpdatedOn = readOffsetDatetime(sourceNode, path, MODIFIED_ON);
    LinkedHashMap<String, ElementSchemaArtifact> elementSchemas = new LinkedHashMap<>();
    LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas = new LinkedHashMap<>();
    List<String> childOrder = new ArrayList<>();
    LinkedHashMap<String, String> childLabels = new LinkedHashMap<>();
    LinkedHashMap<String, String> childDescriptions = new LinkedHashMap<>();
    readChildSchemas(sourceNode, path, fieldSchemas, elementSchemas, childOrder, childLabels, childDescriptions);
    Optional<String> language = readLanguage(sourceNode, path);
    TemplateUi templateUi = readTemplateUi(sourceNode, path, childOrder, childLabels, childDescriptions);
    Optional<Annotations> annotations = readAnnotations(sourceNode, path);

    return built(path, () -> TemplateSchemaArtifact.create(jsonLdContext, jsonLdTypes, jsonLdId, instanceJsonLdType,
      templateName, description, identifier, version, status, previousVersion, derivedFrom, createdBy, modifiedBy,
      createdOn, lastUpdatedOn, fieldSchemas, elementSchemas, language, templateUi, annotations, internalName,
      internalDescription));
  }

  private ElementSchemaArtifact readElementSchemaArtifact(LinkedHashMap<String, Object> sourceNode, String path)
  {
    String elementName = readRequiredString(sourceNode, path, NAME, false);
    String internalName = SchemaArtifact.internalNameFor(elementName, SchemaArtifact.Kind.ELEMENT);
    String internalDescription = elementName + " element schema generated by the CEDAR Artifact Library";
    LinkedHashMap<String, URI> jsonLdContext = new LinkedHashMap<>(PARENT_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS);
    List<URI> jsonLdTypes = List.of(URI.create(ELEMENT_SCHEMA_ARTIFACT_TYPE_IRI));
    Optional<URI> jsonLdId = readSchemaId(sourceNode, path);
    List<URI> instanceJsonLdType = readInstanceTypes(sourceNode, path);
    String description = readString(sourceNode, path, DESCRIPTION, "");
    Optional<String> identifier = readString(sourceNode, path, IDENTIFIER, true);
    // Default version/status on the top-level artifact only; preserve absence on nested children.
    ArtifactDefaults.Policy defaultingPolicy =
      isRootPath(path) ? ArtifactDefaults.Policy.APPLY : ArtifactDefaults.Policy.PRESERVE;
    Optional<Version> version = ArtifactDefaults.version(readVersion(sourceNode, path, VERSION), defaultingPolicy);
    Optional<Status> status = ArtifactDefaults.status(readStatus(sourceNode, path, STATUS), defaultingPolicy);
    Optional<URI> previousVersion = readAbsoluteUri(sourceNode, path, PREVIOUS_VERSION);
    Optional<URI> derivedFrom = readAbsoluteUri(sourceNode, path, DERIVED_FROM);
    Optional<URI> createdBy = readUri(sourceNode, path, CREATED_BY);
    Optional<URI> modifiedBy = readUri(sourceNode, path, MODIFIED_BY);
    Optional<OffsetDateTime> createdOn = readOffsetDatetime(sourceNode, path, CREATED_ON);
    Optional<OffsetDateTime> lastUpdatedOn = readOffsetDatetime(sourceNode, path, MODIFIED_ON);
    LinkedHashMap<String, ElementSchemaArtifact> elementSchemas = new LinkedHashMap<>();
    LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas = new LinkedHashMap<>();
    List<String> childOrder = new ArrayList<>();
    LinkedHashMap<String, String> childLabels = new LinkedHashMap<>();
    LinkedHashMap<String, String> childDescriptions = new LinkedHashMap<>();
    readChildSchemas(sourceNode, path, fieldSchemas, elementSchemas, childOrder, childLabels, childDescriptions);
    Optional<String> preferredLabel = readString(sourceNode, path, PREF_LABEL);
    List<String> alternateLabels = readStringArray(sourceNode, path, ALT_LABEL);
    Optional<String> language = readLanguage(sourceNode, path);
    ElementUi elementUi = readElementUi(sourceNode, path, childOrder, childLabels, childDescriptions);
    Optional<Annotations> annotations = readAnnotations(sourceNode, path);

    // isMultiple / minItems / maxItems / propertyUri are what a parent says of its child, written
    // by the renderer under a nested element's `configuration:` sub-block, and only there.
    @Nullable LinkedHashMap<String, Object> configNode = isRootPath(path) ? null : readChildNode(sourceNode, path, CONFIGURATION);
    LinkedHashMap<String, Object> configSource = configNode != null ? configNode : new LinkedHashMap<>();
    String configPath = below(path, CONFIGURATION);
    boolean isMultiple = readBoolean(configSource, configPath, MULTIPLE, false);
    if (!isMultiple)
      refuseBounds(configSource, configPath);
    Optional<Integer> minItems = isMultiple ? readInteger(configSource, configPath, MIN_ITEMS) : Optional.empty();
    Optional<Integer> maxItems = isMultiple ? readInteger(configSource, configPath, MAX_ITEMS) : Optional.empty();
    Optional<URI> propertyUri = readStandaloneUri(configSource, configPath, PROPERTY_IRI);
    if (!isRootPath(path) && !isCompact && propertyUri.isEmpty()) {
      throw new ArtifactParseException("Missing propertyIri for child element", PROPERTY_IRI, configPath);
    }

    return built(path, () -> ElementSchemaArtifact.create(internalName, internalDescription, jsonLdContext, jsonLdTypes,
      jsonLdId, instanceJsonLdType, elementName, description, identifier, version, status, previousVersion,
      derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, fieldSchemas,
      elementSchemas, isMultiple, minItems, maxItems, propertyUri, language, elementUi, annotations));
  }

  /** Refuse a bound on a child that does not repeat. */
  private static void refuseBounds(LinkedHashMap<String, Object> configuration, String path)
  {
    for (String bound : List.of(MIN_ITEMS, MAX_ITEMS))
      if (YamlKeyTracking.untracked(() -> configuration.containsKey(bound)))
        throw new ArtifactParseException("Only a child that repeats takes " + bound + "; a repeating child states "
          + MULTIPLE + ": true", bound, path);
  }

  private FieldSchemaArtifact readFieldSchemaArtifact(LinkedHashMap<String, Object> sourceNode, String path)
  {
    String fieldName = readRequiredString(sourceNode, path, NAME, false);
    String internalName = SchemaArtifact.internalNameFor(fieldName, SchemaArtifact.Kind.FIELD);
    String internalDescription = fieldName + " field schema generated by the CEDAR Artifact Library";
    // Static fields (page-break, section-break, richtext, image, youtube) have a
    // distinct JSON-LD @type and a different @context prefix-mappings table than
    // ordinary fields. Determine the input type up front so the @type and
    // @context match what the JSON reader / renderer expect for static content.
    FieldInputType fieldInputType = readFieldInputType(sourceNode, path, TYPE);
    boolean isStaticField = fieldInputType.isStatic();
    LinkedHashMap<String, URI> jsonLdContext = new LinkedHashMap<>(
      isStaticField ? STATIC_FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS
                    : FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS);
    List<URI> jsonLdTypes = List.of(URI.create(
      isStaticField ? STATIC_FIELD_SCHEMA_ARTIFACT_TYPE_IRI : FIELD_SCHEMA_ARTIFACT_TYPE_IRI));
    Optional<URI> jsonLdId = readSchemaId(sourceNode, path);
    String description = readString(sourceNode, path, DESCRIPTION, "");
    Optional<String> identifier = readString(sourceNode, path, IDENTIFIER, true);
    // Default version/status on the top-level artifact only; preserve absence on nested children.
    ArtifactDefaults.Policy defaultingPolicy =
      isRootPath(path) ? ArtifactDefaults.Policy.APPLY : ArtifactDefaults.Policy.PRESERVE;
    Optional<Version> version = ArtifactDefaults.version(readVersion(sourceNode, path, VERSION), defaultingPolicy);
    Optional<Status> status = ArtifactDefaults.status(readStatus(sourceNode, path, STATUS), defaultingPolicy);
    Optional<URI> previousVersion = readAbsoluteUri(sourceNode, path, PREVIOUS_VERSION);
    Optional<URI> derivedFrom = readAbsoluteUri(sourceNode, path, DERIVED_FROM);
    Optional<URI> createdBy = readUri(sourceNode, path, CREATED_BY);
    Optional<URI> modifiedBy = readUri(sourceNode, path, MODIFIED_BY);
    Optional<OffsetDateTime> createdOn = readOffsetDatetime(sourceNode, path, CREATED_ON);
    Optional<OffsetDateTime> lastUpdatedOn = readOffsetDatetime(sourceNode, path, MODIFIED_ON);
    // A child's configuration is what its parent says of it. A field written on its own has no
    // parent, so it has none, and a document stating one is refused.
    @Nullable LinkedHashMap<String, Object> configNode = isRootPath(path) ? null
      : readChildNode(sourceNode, path, CONFIGURATION);
    String configPath = below(path, CONFIGURATION);
    FieldUi fieldUi = readFieldUi(sourceNode, path, fieldInputType, configNode);
    Optional<ValueConstraintBinding> valueConstraintBinding = ValueConstraintBindingReader.yaml(sourceNode, path);
    Optional<ValueConstraints> valueConstraints = built(path, () -> readValueConstraints(sourceNode, path,
      fieldInputType, configNode, fieldUi, valueConstraintBinding.isPresent()));
    Optional<String> preferredLabel = readString(sourceNode, path, PREF_LABEL);
    List<String> alternateLabels = readStringArray(sourceNode, path, ALT_LABEL);
    Optional<String> language = readLanguage(sourceNode, path);
    Optional<Annotations> annotations = readAnnotations(sourceNode, path);

    // isMultiple / minItems / maxItems / propertyUri are what a parent says of its child, under the
    // child's `configuration:` sub-block. A child states a bound where there is one to bound: when
    // it repeats, or when its type always holds a list.
    LinkedHashMap<String, Object> configSource = configNode != null ? configNode : new LinkedHashMap<>();
    // A type that always holds a list states no `multiple`, and a static field has no property to map,
    // so neither key is read there and a document stating one is refused.
    boolean alwaysMultiple = fieldInputType == FieldInputType.CHECKBOX
      || fieldInputType == FieldInputType.ATTRIBUTE_VALUE
      || MULTI_SELECT_LIST_FIELD.equals(YamlKeyTracking.untracked(() -> sourceNode.get(TYPE)));
    boolean isMultiple = !alwaysMultiple && readBoolean(configSource, configPath, MULTIPLE, false);
    if (isMultiple && (isStaticField || fieldInputType == FieldInputType.RADIO))
      throw new ArtifactParseException("Radio and static fields cannot repeat", MULTIPLE, configPath);
    boolean bounded = isMultiple || alwaysMultiple;
    if (!bounded && !isStaticField && fieldInputType != FieldInputType.RADIO)
      refuseBounds(configSource, configPath);
    Optional<Integer> minItems = bounded ? readInteger(configSource, configPath, MIN_ITEMS) : Optional.empty();
    Optional<Integer> maxItems = bounded ? readInteger(configSource, configPath, MAX_ITEMS) : Optional.empty();
    Optional<URI> propertyUri = isStaticField ? Optional.empty()
      : readStandaloneUri(configSource, configPath, PROPERTY_IRI);
    if (!isRootPath(path) && !isCompact && !isStaticField && fieldInputType != FieldInputType.ATTRIBUTE_VALUE
        && propertyUri.isEmpty()) {
      throw new ArtifactParseException("Missing propertyIri for child field", PROPERTY_IRI, configPath);
    }

    FieldSchemaArtifact field = built(path, () -> FieldSchemaArtifact.create(internalName, internalDescription,
      jsonLdContext, jsonLdTypes, jsonLdId, fieldName, description, identifier, version, status, previousVersion,
      derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn,
      preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations));
    return ValueConstraintBindingReader.bind(field, valueConstraintBinding, path);
  }

  private TemplateUi readTemplateUi(LinkedHashMap<String, Object> sourceNode, String path,
    List<String> derivedOrder, LinkedHashMap<String, String> derivedLabels,
    LinkedHashMap<String, String> derivedDescriptions)
  {
    // The order, labels and descriptions follow from the children as the document lists them. No
    // writer states them apart from the children, and the TypeScript library reads them the same way.
    List<String> order = derivedOrder;
    LinkedHashMap<String, String> propertyLabels = derivedLabels;
    LinkedHashMap<String, String> propertyDescriptions = derivedDescriptions;
    Optional<String> header = readString(sourceNode, path, HEADER);
    Optional<String> footer = readString(sourceNode, path, FOOTER);

    return TemplateUi.create(order, propertyLabels, propertyDescriptions, header, footer);
  }

  private ElementUi readElementUi(LinkedHashMap<String, Object> sourceNode, String path,
    List<String> derivedOrder, LinkedHashMap<String, String> derivedLabels,
    LinkedHashMap<String, String> derivedDescriptions)
  {
    // The order, labels and descriptions follow from the children as the document lists them. No
    // writer states them apart from the children, and the TypeScript library reads them the same way.
    List<String> order = derivedOrder;
    LinkedHashMap<String, String> propertyLabels = derivedLabels;
    LinkedHashMap<String, String> propertyDescriptions = derivedDescriptions;
    Optional<String> header = readString(sourceNode, path, HEADER);
    Optional<String> footer = readString(sourceNode, path, FOOTER);

    return ElementUi.create(order, propertyLabels, propertyDescriptions, header, footer);
  }

  /**
   * Read the optional {@code annotations:} sub-map. Each entry is keyed by annotation name and
   * its value is a one-key map: {@code {value: <literal>}} for a literal annotation, or
   * {@code {id: <iri>}} for an IRI annotation. Mirrors the renderer at
   * {@link org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer#renderAnnotations}.
   */
  @SuppressWarnings("unchecked")
  private Optional<Annotations> readAnnotations(LinkedHashMap<String, Object> sourceNode, String path)
  {
    LinkedHashMap<String, Object> annotationsNode = readChildNode(sourceNode, path, ANNOTATIONS);
    if (annotationsNode == null)
      return Optional.empty();

    Annotations.Builder builder = Annotations.builder();
    for (Map.Entry<String, Object> entry : annotationsNode.entrySet()) {
      String annotationName = entry.getKey();
      Object rawValue = entry.getValue();
      String annotationPath = below(below(path, ANNOTATIONS), annotationName);
      if (!AnnotationPolicy.isValidKey(annotationName)) {
        throw new ArtifactParseException("An annotation key must be an absolute IRI", annotationName,
          below(path, ANNOTATIONS));
      }
      if (!(rawValue instanceof LinkedHashMap<?, ?>))
        throw new ArtifactParseException("Expected a mapping with a value or an id, not " + kind(rawValue),
          annotationName, below(path, ANNOTATIONS));
      LinkedHashMap<String, Object> valueNode = (LinkedHashMap<String, Object>) rawValue;
      if (valueNode.containsKey(VALUE))
        builder.withLiteralAnnotation(annotationName, readRequiredString(valueNode, annotationPath, VALUE, true));
      else if (valueNode.containsKey(ID))
        builder.withIriAnnotation(annotationName, readRequiredAbsoluteUri(valueNode, annotationPath, ID));
      else
        throw new ArtifactParseException("An annotation takes a value or an id", "", annotationPath);
    }
    return Optional.of(builder.build());
  }

  private FieldUi readFieldUi(LinkedHashMap<String, Object> sourceNode, String path, FieldInputType fieldInputType,
    @Nullable LinkedHashMap<String, Object> configNode)
  {
    // A standalone field carries its own presentation settings at the top level. A nested child
    // places them under `configuration:` and nowhere else. Each setting is read only for the field
    // types the model keeps it for, so a misplaced or unsupported setting is refused.
    LinkedHashMap<String, Object> uiSource = isRootPath(path) ? sourceNode
      : (configNode != null ? configNode : new LinkedHashMap<>());
    String uiPath = isRootPath(path) ? path : below(path, CONFIGURATION);
    boolean valueRecommendationEnabled = YamlFieldKeys.takesValueRecommendation(fieldInputType)
      && readBoolean(uiSource, uiPath, VALUE_RECOMMENDATION, false);
    boolean hidden = readBoolean(uiSource, uiPath, HIDDEN, false);
    boolean continuePreviousLine = YamlFieldKeys.takesContinuePreviousLine(fieldInputType)
      && readBoolean(uiSource, uiPath, CONTINUE_PREVIOUS_LINE, false);
    boolean sized = YamlFieldKeys.takesSize(fieldInputType);
    Optional<Integer> width = sized ? readInteger(uiSource, uiPath, WIDTH) : Optional.empty();
    Optional<Integer> height = sized ? readInteger(uiSource, uiPath, HEIGHT) : Optional.empty();

    if (fieldInputType.isTemporal()) {
      // A field may state that its values carry a time zone, state that they do not, or state nothing,
      // and its JSON keeps the three apart. The renderer writes the key whenever the field states it,
      // so an absent key states nothing, as an absent `timezoneEnabled` does in the JSON.
      Optional<Boolean> zone = readOptionalBoolean(sourceNode, path, TIMEZONE_ENABLED);
      if (sourceNode.containsKey(TIMEZONE_ENABLED) && zone.isEmpty())
        throw new ArtifactParseException("Expected Boolean timezoneEnabled", TIMEZONE_ENABLED, path);
      if (sourceNode.containsKey(CONSTRAINT) && !sourceNode.containsKey(GRANULARITY)) {
        if (zone.isPresent())
          throw new ArtifactParseException("Cannot override a bound timezone", TIMEZONE_ENABLED, path);
        var builder = TemporalFieldUi.builder().withHidden(hidden).withContinuePreviousLine(continuePreviousLine);
        readInputTimeFormat(sourceNode, path, INPUT_TIME_FORMAT).ifPresent(builder::withInputTimeFormat);
        return builder.buildBound();
      }
      TemporalGranularity temporalGranularity = readTemporalGranularity(sourceNode, path, GRANULARITY);
      // A year, month or day has no time to format, so the key is read only where the precision has one.
      boolean hasTime = !temporalGranularity.isYear() && !temporalGranularity.isMonth() && !temporalGranularity.isDay();
      Optional<InputTimeFormat> inputTimeFormat = hasTime
        ? readInputTimeFormat(sourceNode, path, INPUT_TIME_FORMAT) : Optional.empty();
      return TemporalFieldUi.create(temporalGranularity, inputTimeFormat, zone, hidden,
        continuePreviousLine);
    } else if (fieldInputType.isNumeric()) {
      return NumericFieldUi.create(hidden, continuePreviousLine);
    } else if (fieldInputType.isStatic()) {
      Optional<String> content = readString(sourceNode, path, CONTENT, true);
      return StaticFieldUi.create(fieldInputType, content, hidden, width, height);
    } else {
      return FieldUi.create(fieldInputType, hidden, continuePreviousLine, valueRecommendationEnabled);
    }
  }

  /**
   * Read value constraints for a field. Unlike the JSON-Schema serialization (which nests
   * constraints under a {@code _valueConstraints} object), the YAML renderer inlines them at the
   * field level: {@code minLength}, {@code maxLength}, {@code regex}, {@code default},
   * {@code datatype}, {@code minValue}, {@code maxValue}, {@code decimalPlaces}, {@code unit},
   * plus a {@code values:} list for controlled-term / literal constraints and an {@code actions:}
   * list. {@code required} and {@code recommended} come from the {@code configuration:} sub-block
   * (when this field is a child of a template or element).
   */
  private Optional<ValueConstraints> readValueConstraints(LinkedHashMap<String, Object> sourceNode, String path,
    FieldInputType fieldInputType, @Nullable LinkedHashMap<String, Object> configNode, FieldUi fieldUi, boolean bound)
  {
    // Whether a field is required or recommended is what a parent says of its child, under
    // `configuration:`, and only for field types that record a requirement.
    boolean nested = !isRootPath(path);
    boolean recordsRequirement = fieldInputType.recordsRequirement();
    boolean requiredValue = false;
    boolean recommendedValue = false;
    if (nested && recordsRequirement && configNode != null) {
      requiredValue = readBoolean(configNode, below(path, CONFIGURATION), REQUIRED, false);
      recommendedValue = readBoolean(configNode, below(path, CONFIGURATION), RECOMMENDED, false);
    }
    // A static or attribute-value field records no requirement and carries no value constraints, as
    // the builders and the JSON reader give it none.
    if (!recordsRequirement)
      return Optional.empty();
    // Checkbox is inherently multi-select. Lists can be either single or multi; the YAML
    // serialization encodes that via the multi-select-list-field vs single-select-list-field
    // discriminator. Both map to FieldInputType.LIST upstream, so we peek at the original
    // type string here to recover the multi-select bit.
    String yamlType = readString(sourceNode, path, TYPE).orElse(null);
    boolean isMultiSelectList = MULTI_SELECT_LIST_FIELD.equals(yamlType);
    boolean multipleChoice = fieldInputType == FieldInputType.CHECKBOX || isMultiSelectList;

    // Each key below is read only for the field types that have it, so a document stating one for
    // another type, a unit on a text field say, is refused rather than read and dropped.
    if (fieldInputType.isBoolean()) {
      checkSingleDatatype(sourceNode, path, XsdDatatype.BOOLEAN, bound);
      Object value = sourceNode.get(DEFAULT);
      if (sourceNode.containsKey(DEFAULT) && !(value instanceof Boolean))
        throw new ArtifactParseException("Expected a Boolean default", DEFAULT, path);
      return Optional.of(BooleanValueConstraints.create(new org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.BooleanRules(),
        Optional.ofNullable((Boolean)value).map(BooleanDefaultValue::new), requiredValue, recommendedValue, false));
    }
    if (fieldInputType.isDuration()) {
      checkSingleDatatype(sourceNode, path, XsdDatatype.DURATION, bound);
      for (String key : ValueConstraintRulesReader.DURATION_KEYS)
        if (sourceNode.containsKey(key) && sourceNode.get(key) == null)
          throw new ArtifactParseException("Expected a duration rule", key, path);
      if (sourceNode.containsKey(DEFAULT) && sourceNode.get(DEFAULT) == null)
        throw new ArtifactParseException("Expected a duration default", DEFAULT, path);
      return Optional.of(DurationValueConstraints.create(ValueConstraintRulesReader.duration(sourceNode, path, ValueConstraintRulesReader.Mode.YAML),
        readString(sourceNode, path, DEFAULT).map(DurationDefaultValue::new), requiredValue, recommendedValue, false));
    } else if (fieldInputType == FieldInputType.NUMERIC) {
      Optional<XsdNumericDatatype> numberType = readNumberType(sourceNode, path, DATATYPE);
      Optional<String> unitOfMeasure = readString(sourceNode, path, UNIT);
      Optional<Number> minValue = readNumber(sourceNode, path, MIN_VALUE);
      Optional<Number> maxValue = readNumber(sourceNode, path, MAX_VALUE);
      Optional<Integer> decimalPlaces = readInteger(sourceNode, path, DECIMAL_PLACES);
      Optional<NumericDefaultValue> numericDefaultValue = readNumericDefaultValue(sourceNode, path);
      return Optional.of(NumericValueConstraints.create(numberType.orElse(XsdNumericDatatype.DECIMAL), minValue,
        maxValue, decimalPlaces, unitOfMeasure, numericDefaultValue, requiredValue, recommendedValue, multipleChoice));
    } else if (fieldInputType == FieldInputType.TEMPORAL) {
      Optional<XsdTemporalDatatype> temporalType = readTemporalType(sourceNode, path, DATATYPE);
      Optional<TemporalDefaultValue> temporalDefaultValue = readTemporalDefaultValue(sourceNode, path);
      // A bound field states no datatype, which the binding reader has checked, so its temporal type is the
      // placeholder its own presentation and default select until a projection supplies the revision's.
      XsdTemporalDatatype placeholder = bound
        ? TemporalField.unresolvedTemporalType(fieldUi.asTemporalFieldUi(), temporalDefaultValue)
        : XsdTemporalDatatype.DATETIME;
      if (!bound) {
        TemporalFieldUi ui = fieldUi.asTemporalFieldUi();
        TemporalGranularity granularity = ui.temporalGranularity();
        Optional<Boolean> zone = readOptionalBoolean(sourceNode, path, TIMEZONE_ENABLED);
        boolean isDatePrecision = granularity.isYear() || granularity.isMonth() || granularity.isDay();
        if (!isDatePrecision && temporalType.orElse(placeholder) == XsdTemporalDatatype.DATE)
          throw new ArtifactParseException("A date cannot have clock precision", GRANULARITY, path);
        if (isDatePrecision || zone.isPresent()) {
          TemporalRules rules = new TemporalRules(temporalType.orElse(placeholder), Optional.of(granularity), zone);
          return Optional.of(TemporalValueConstraints.create(rules, temporalDefaultValue, requiredValue,
            recommendedValue, multipleChoice));
        }
      }
      return Optional.of(TemporalValueConstraints.create(temporalType.orElse(placeholder),
        temporalDefaultValue, requiredValue, recommendedValue, multipleChoice));
    } else if (fieldInputType.isIri()) {
      // LINK and the ext-* identifier fields (ROR, ORCID, PFAS, RRID, PubMed, NIH grant id,
      // DOI) are all IRI-valued and carry LinkValueConstraints. Keying on isIri() rather than
      // == LINK ensures the ext-* fields round-trip: FieldSchemaArtifact.create dispatches them
      // to RorField/OrcidField/etc., whose builders require LinkValueConstraints (a plain
      // TextValueConstraints here throws a ClassCastException).
      Optional<LinkDefaultValue> linkDefaultValue = readLinkDefaultValue(sourceNode, path);
      return Optional.of(
        LinkValueConstraints.create(linkDefaultValue, requiredValue, recommendedValue, multipleChoice));
    } else if (CONTROLLED_TERM_FIELD.equals(yamlType)) {
      List<OntologyValueConstraint> ontologies = readOntologyValueConstraints(sourceNode, path);
      List<ClassValueConstraint> classes = readClassValueConstraints(sourceNode, path);
      List<BranchValueConstraint> branches = readBranchValueConstraints(sourceNode, path);
      if (!jsonOperand)
        firstRepeat(readMappings(sourceNode, VALUES, path)).ifPresent(i -> {
          throw new ArtifactParseException("This entry repeats an earlier one", "",
            below(below(path, VALUES), String.valueOf(i)));
        });
      List<ControlledTermValueConstraintsAction> actions = readValueConstraintsActions(sourceNode, path, ontologies, classes, branches);
      Optional<String> datatype = readString(sourceNode, path, DATATYPE);
      if (datatype.isPresent() && !datatype.get().equals(IRI))
        throw new ArtifactParseException("A controlled-term field's datatype is " + IRI + ", not " + datatype.get(),
          DATATYPE, path);
      Optional<ControlledTermDefaultValue> controlledTermDefaultValue = readControlledTermDefaultValue(sourceNode, path);
      return Optional.of(
        ControlledTermValueConstraints.create(ontologies, classes, branches, controlledTermDefaultValue,
          actions, requiredValue, recommendedValue, multipleChoice, readIncludeInactive(sourceNode, path)));
    } else {
      boolean isText = fieldInputType == FieldInputType.TEXTFIELD;
      if (isText)
        checkSingleDatatype(sourceNode, path, XsdDatatype.STRING, bound);
      boolean hasLength = YamlFieldKeys.takesLength(fieldInputType);
      boolean isChoice = YamlFieldKeys.takesOptions(fieldInputType);
      Optional<Integer> minLength = hasLength ? readInteger(sourceNode, path, MIN_LENGTH) : Optional.empty();
      Optional<Integer> maxLength = hasLength ? readInteger(sourceNode, path, MAX_LENGTH) : Optional.empty();
      Optional<String> regex = YamlFieldKeys.takesRegex(fieldInputType) ? readString(sourceNode, path, REGEX) : Optional.empty();
      List<LiteralValueConstraint> literals = isChoice ? readLiteralValueConstraints(sourceNode, path) : List.of();
      Optional<TextDefaultValue> textDefaultValue = readTextDefaultValue(sourceNode, path);
      // Selection is per answer, independent of field repetition and the field-level fallback.
      if (isChoice) {
        if (literals.stream().map(LiteralValueConstraint::label).distinct().count() != literals.size())
          throw new ArtifactParseException("Option labels must be unique", VALUES, path);
        if (!multipleChoice && literals.stream().filter(LiteralValueConstraint::isSelectedByDefault).count() > 1)
          throw new ArtifactParseException("A single-choice field can select only one option", VALUES, path);
        if (!multipleChoice && textDefaultValue.isPresent() && literals.stream().anyMatch(option ->
          option.isSelectedByDefault() && !option.label().equals(textDefaultValue.get().value())))
          throw new ArtifactParseException("The default of a single-choice field must be its selected option", DEFAULT,
            path);
      }
      return Optional.of(TextValueConstraints.create(minLength, maxLength, textDefaultValue, literals, requiredValue,
        recommendedValue, multipleChoice, regex));
    }
  }

  /**
   * The datatype of a field type that has only one. An inline field can leave it out, and a stated one is that
   * datatype. A bound field takes it from its value constraint.
   */
  private void checkSingleDatatype(LinkedHashMap<String, Object> sourceNode, String path, XsdDatatype datatype,
    boolean bound)
  {
    if (!bound && sourceNode.containsKey(DATATYPE)
      && !datatype.getText().equals(readString(sourceNode, path, DATATYPE).orElse("")))
      throw new ArtifactParseException("Expected " + datatype.getText(), DATATYPE, path);
  }

  private String readRequiredString(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey,
    boolean allowEmpty)
  {
    if (!sourceNode.containsKey(fieldKey))
      throw new ArtifactParseException("Missing required key", fieldKey, path);

    Object rawValue = sourceNode.get(fieldKey);

    if (rawValue == null)
      throw new ArtifactParseException("No value", fieldKey, path);

    if (!(rawValue instanceof String))
      throw new ArtifactParseException("Expected a string, not " + kind(rawValue), fieldKey, path);

    String value = (String)rawValue;

    if (value.isEmpty() && !allowEmpty)
      throw new ArtifactParseException("Expected a nonempty string", fieldKey, path);

    return value;
  }

  private String readString(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey, String defaultValue)
  {
    Optional<String> optionalString = readString(sourceNode, path, fieldKey, true);

    return optionalString.orElse(defaultValue);
  }

  /** A language tag. An empty string names no language, so a document with none leaves the key out. */
  private Optional<String> readLanguage(LinkedHashMap<String, Object> sourceNode, String path)
  {
    Optional<String> language = readString(sourceNode, path, LANGUAGE);
    if (language.isPresent() && language.get().isEmpty())
      throw new ArtifactParseException("A language must be a nonempty tag; omit the key if the language is unknown",
        LANGUAGE, path);
    return language;
  }

  private Optional<String> readString(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    return readString(sourceNode, path, fieldKey, true);
  }

  private Optional<String> readString(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey,
    boolean allowEmpty)
  {
    if (!sourceNode.containsKey(fieldKey))
      return Optional.empty();

    Object rawValue = sourceNode.get(fieldKey);

    if (rawValue == null) {
      return Optional.empty();
    }

    if (!(rawValue instanceof String))
      throw new ArtifactParseException("Expected a string, not " + kind(rawValue), fieldKey, path);

    String value = (String)rawValue;

    if (value.isEmpty() && !allowEmpty) {
      return Optional.empty();
    }

    return Optional.of(value);
  }

  private Optional<Integer> readInteger(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    Object rawValue = sourceNode.get(fieldKey);

    if (rawValue == null) {
      return Optional.empty();
    }

    if (!(rawValue instanceof Integer))
      throw new ArtifactParseException("Value must be an integer", fieldKey, path);

    if (!jsonOperand && (TERM_COUNT.equals(fieldKey) || TERM_MAX_DEPTH.equals(fieldKey)) && (Integer)rawValue < 0)
      throw new ArtifactParseException("Value must be a nonnegative integer", fieldKey, path);
    return Optional.of((Integer)rawValue);
  }

  private Optional<Number> readNumber(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    Object rawValue = sourceNode.get(fieldKey);

    if (rawValue == null) {
      return Optional.empty();
    }

    if (!(rawValue instanceof Number))
      throw new ArtifactParseException("Value must be a number", fieldKey, path);

    return Optional.of((Number)rawValue);
  }

  private boolean readBoolean(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey,
    boolean defaultValue)
  {
    if (!sourceNode.containsKey(fieldKey))
      return defaultValue;

    Object rawValue = sourceNode.get(fieldKey);

    if (rawValue == null) {
      if (SELECTED_BY_DEFAULT.equals(fieldKey))
        throw new ArtifactParseException("Expected a Boolean", fieldKey, path);
      return defaultValue;
    }

    if (!(rawValue instanceof Boolean))
      throw new ArtifactParseException("Expected a Boolean, not " + kind(rawValue), fieldKey, path);

    return (Boolean)rawValue;
  }

  private Optional<Boolean> readOptionalBoolean(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    Object rawValue = sourceNode.get(fieldKey);

    if (rawValue == null)
      return Optional.empty();

    if (!(rawValue instanceof Boolean))
      throw new ArtifactParseException("Expected a Boolean, not " + kind(rawValue), fieldKey, path);

    return Optional.of((Boolean)rawValue);
  }

  private List<String> readStringArray(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    if (!sourceNode.containsKey(fieldKey)) return List.of();
    if (!(sourceNode.get(fieldKey) instanceof List<?> labels))
      throw new ArtifactParseException("Expected a list of strings", fieldKey, path);
    List<String> result = new ArrayList<>();
    for (int i = 0; i < labels.size(); i++) {
      if (!(labels.get(i) instanceof String label) || label.isEmpty())
        throw new ArtifactParseException("Expected a nonempty string", String.valueOf(i), below(path, fieldKey));
      if (result.contains(label))
        throw new ArtifactParseException("\"" + label + "\" occurs more than once", String.valueOf(i), below(path, fieldKey));
      result.add(label);
    }
    return result;
  }

  private List<?> readMappings(LinkedHashMap<String, Object> source, String key, String path)
  {
    if (!source.containsKey(key)) return List.of();
    if (!(source.get(key) instanceof List<?> entries))
      throw new ArtifactParseException("Expected a list of mappings", key, path);
    for (int i = 0; i < entries.size(); i++)
      if (!(entries.get(i) instanceof LinkedHashMap<?, ?> entry) || entry.isEmpty())
        throw new ArtifactParseException("Expected a nonempty mapping", String.valueOf(i), below(path, key));
    return entries;
  }

  private TemporalGranularity readTemporalGranularity(LinkedHashMap<String, Object> sourceNode, String path,
    String fieldKey)
  {
    String granularityString = readEnumOrString(sourceNode, path, fieldKey)
      .orElseThrow(() -> new ArtifactParseException("Missing required key", fieldKey, path));

    for (TemporalGranularity unit : TemporalGranularity.values())
      if (YamlConstants.granularity(unit).equals(granularityString)) return unit;
    List<String> spellings = Arrays.stream(TemporalGranularity.values()).map(YamlConstants::granularity).toList();
    throw new ArtifactParseException("Invalid granularity \"" + granularityString + "\"; should be "
      + JsonNodeReaders.alternatives(spellings), fieldKey, path);
  }

  private Optional<InputTimeFormat> readInputTimeFormat(LinkedHashMap<String, Object> sourceNode, String path,
    String fieldKey)
  {
    Optional<String> inputTimeFormatString = readEnumOrString(sourceNode, path, fieldKey);

    if (inputTimeFormatString.isEmpty()) {
      return Optional.empty();
    }

    // An input time format takes exactly the spellings the renderer writes.
    if (!TIME_FORMATS.contains(inputTimeFormatString.get())) {
      List<String> spellings = Arrays.stream(InputTimeFormat.values()).map(InputTimeFormat::getText).toList();
      throw new ArtifactParseException("Invalid input time format \"" + inputTimeFormatString.get() + "\"; should be "
        + JsonNodeReaders.alternatives(spellings), fieldKey, path);
    }

    return Optional.of(InputTimeFormat.fromString(inputTimeFormatString.get()));
  }

  private FieldInputType readFieldInputType(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    String inputTypeString = readRequiredString(sourceNode, path, fieldKey, false);

    if (!FIELD_TYPES.contains(inputTypeString))
      throw new ArtifactParseException("Invalid field type " + inputTypeString, TYPE, path);

    if (inputTypeString.equals(TEXT_FIELD)) return FieldInputType.TEXTFIELD;
    if (inputTypeString.equals(CONTROLLED_TERM_FIELD)) return FieldInputType.TEXTFIELD;
    if (inputTypeString.equals(TEXT_AREA_FIELD)) return FieldInputType.TEXTAREA;
    if (inputTypeString.equals(NUMERIC_FIELD)) return FieldInputType.NUMERIC;
    if (inputTypeString.equals(BOOLEAN_FIELD)) return FieldInputType.BOOLEAN;
    if (inputTypeString.equals(DURATION_FIELD)) return FieldInputType.DURATION;
    if (inputTypeString.equals(TEMPORAL_FIELD)) return FieldInputType.TEMPORAL;
    if (inputTypeString.equals(RADIO_FIELD)) return FieldInputType.RADIO;
    if (inputTypeString.equals(CHECKBOX_FIELD)) return FieldInputType.CHECKBOX;
    if (inputTypeString.equals(SINGLE_SELECT_LIST_FIELD)) return FieldInputType.LIST;
    if (inputTypeString.equals(MULTI_SELECT_LIST_FIELD)) return FieldInputType.LIST;
    if (inputTypeString.equals(PHONE_FIELD)) return FieldInputType.PHONE_NUMBER;
    if (inputTypeString.equals(EMAIL_FIELD)) return FieldInputType.EMAIL;
    if (inputTypeString.equals(LINK_FIELD)) return FieldInputType.LINK;
    if (inputTypeString.equals(ROR_FIELD)) return FieldInputType.ROR;
    if (inputTypeString.equals(ORCID_FIELD)) return FieldInputType.ORCID;
    if (inputTypeString.equals(PFAS_FIELD)) return FieldInputType.PFAS;
    if (inputTypeString.equals(RRID_FIELD)) return FieldInputType.RRID;
    if (inputTypeString.equals(PUBMED_FIELD)) return FieldInputType.PUBMED;
    if (inputTypeString.equals(NIH_GRANT_ID_FIELD)) return FieldInputType.NIH_GRANT_ID;
    if (inputTypeString.equals(DOI_FIELD)) return FieldInputType.DOI;
    if (inputTypeString.equals(ATTRIBUTE_VALUE_FIELD)) return FieldInputType.ATTRIBUTE_VALUE;
    if (inputTypeString.equals(STATIC_PAGE_BREAK)) return FieldInputType.PAGE_BREAK;
    if (inputTypeString.equals(STATIC_SECTION_BREAK)) return FieldInputType.SECTION_BREAK;
    if (inputTypeString.equals(STATIC_RICH_TEXT)) return FieldInputType.RICHTEXT;
    if (inputTypeString.equals(STATIC_IMAGE)) return FieldInputType.IMAGE;
    if (inputTypeString.equals(STATIC_YOUTUBE_FIELD)) return FieldInputType.YOUTUBE;

    return FieldInputType.fromString(inputTypeString);
  }

  /** True for the top-level artifact's path; recursive child reads use a deeper path. */
  private static boolean isRootPath(String path)
  {
    return path.isEmpty() || "/".equals(path);
  }

  /** The path of {@code key} below {@code path}, which is "/" at the root. */
  private static String below(String path, String key)
  {
    return (path.endsWith("/") ? path : path + "/") + key;
  }

  private Optional<Version> readVersion(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    Optional<String> versionString = readString(sourceNode, path, fieldKey, false);

    if (versionString.isEmpty()) {
      // An absent version takes the default, but an empty one is a version that is not one.
      if ("".equals(sourceNode.get(fieldKey)))
        throw new ArtifactParseException("Invalid version \"\"", fieldKey, path);
      return Optional.empty();
    }

    if (Version.isValidVersion(versionString.get()))
      return Optional.of(Version.fromString(versionString.get()));
    else
      throw new ArtifactParseException("Invalid version " + versionString.get(), fieldKey,
        path);
  }

  private Version readRequiredVersion(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    String versionString = readRequiredString(sourceNode, path, fieldKey, false);

    if (Version.isValidVersion(versionString))
      return Version.fromString(versionString);
    else
      throw new ArtifactParseException("Invalid version " + versionString, fieldKey, path);
  }

  /**
   * Read a value that may be either a {@link String} or an enum/object that resolves to a string
   * via {@link Object#toString()}. The renderer leaves some values (e.g. datatype enums) as enum
   * instances rather than strings in the in-memory map; YAML serialization later turns them into
   * strings. For an in-memory round-trip we need to accept both forms.
   */
  private Optional<String> readEnumOrString(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    if (!sourceNode.containsKey(fieldKey)) return Optional.empty();
    Object raw = sourceNode.get(fieldKey);
    if (raw == null) return Optional.empty();
    // Unwrap Optional<...> — the renderer occasionally puts an Optional in the map
    // (e.g. for inputTimeFormat) rather than its inner value.
    if (raw instanceof Optional<?>) {
      Optional<?> opt = (Optional<?>) raw;
      if (opt.isEmpty()) return Optional.empty();
      raw = opt.get();
    }
    return switch (raw) {
      case String text -> Optional.of(text);
      case Enum<?> constant -> Optional.of(constant.toString());
      default ->
          throw new ArtifactParseException("Expected a string, not " + kind(raw), fieldKey, path);
    };
  }

  // A datatype is spelled exactly as the form writes it, in a field as in a value constraint.
  private Optional<XsdNumericDatatype> readNumberType(LinkedHashMap<String, Object> sourceNode, String path,
    String fieldKey)
  {
    Optional<String> numberType = readEnumOrString(sourceNode, path, fieldKey);

    return numberType.map(stated -> ValueConstraintRulesReader.numericDatatype(stated).orElseThrow(() -> {
      List<String> spellings = Arrays.stream(XsdNumericDatatype.values()).map(XsdNumericDatatype::getText).toList();
      return new ArtifactParseException("Invalid number type \"" + stated + "\"; should be "
        + JsonNodeReaders.alternatives(spellings), fieldKey, path);
    }));
  }

  private Optional<XsdTemporalDatatype> readTemporalType(LinkedHashMap<String, Object> sourceNode, String path,
    String fieldKey)
  {
    Optional<String> temporalType = readEnumOrString(sourceNode, path, fieldKey);

    return temporalType.map(stated -> ValueConstraintRulesReader.temporalDatatype(stated).orElseThrow(() -> {
      List<String> spellings = Arrays.stream(XsdTemporalDatatype.values()).map(XsdTemporalDatatype::getText).toList();
      return new ArtifactParseException("Invalid temporal type \"" + stated + "\"; should be "
        + JsonNodeReaders.alternatives(spellings), fieldKey, path);
    }));
  }

  private Optional<Status> readStatus(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    Optional<String> statusString = readString(sourceNode, path, fieldKey, false);

    if (statusString.isEmpty())
      return Optional.empty();

    if (statusString.get().equals(DRAFT_STATUS))
      return Optional.of(Status.DRAFT);
    else if (statusString.get().equals(PUBLISHED_STATUS))
      return Optional.of(Status.PUBLISHED);
    else
      throw new ArtifactParseException("Invalid status " + statusString.get(), fieldKey, path);
  }

  private URI readRequiredUri(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    if (!sourceNode.containsKey(fieldKey))
      throw new ArtifactParseException("Missing required key", fieldKey, path);

    Object rawValue = sourceNode.get(fieldKey);

    if (rawValue == null)
      throw new ArtifactParseException("Missing required key", fieldKey, path);

    switch (rawValue) {
      case URI uri -> { return uri; }
      case String text -> {
        rejectEmptyUri(text, fieldKey, path, true);
        try {
          return IriSyntax.uri(text);
        } catch (URISyntaxException e) {
          throw new ArtifactParseException("Invalid URI " + rawValue, fieldKey, path);
        }
      }
      default ->
          throw new ArtifactParseException("Expected an IRI, not " + kind(rawValue), fieldKey, path);
    }
  }

  /**
   * A schema artifact's {@code id}. A nested child's may be a temporary, relative one, which the server
   * replaces on a write; the artifact's own is an identifier.
   */
  private Optional<URI> readSchemaId(LinkedHashMap<String, Object> sourceNode, String path)
  {
    return isRootPath(path) ? readAbsoluteUri(sourceNode, path, ID) : readUri(sourceNode, path, ID);
  }

  /** An identifier-valued key: absent or null reads as no value, and a stated one is an absolute IRI. */
  private Optional<URI> readAbsoluteUri(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    Object rawValue = sourceNode.get(fieldKey);
    if (rawValue == null)
      return Optional.empty();
    if (rawValue instanceof String text)
      rejectEmptyUri(text, fieldKey, path, false);
    return Optional.of(readRequiredAbsoluteUri(sourceNode, path, fieldKey));
  }

  private URI readRequiredAbsoluteUri(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    URI uri = readRequiredUri(sourceNode, path, fieldKey);
    try {
      return IriSyntax.absolute(uri.toString());
    } catch (URISyntaxException e) {
      throw new ArtifactParseException("Invalid URI " + uri + "; an identifier must be an absolute IRI", fieldKey,
        path);
    }
  }

  /** The IRI of a property: absent or null reads as no value, and a stated one is a standalone IRI. */
  private Optional<URI> readStandaloneUri(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    return readAbsoluteUri(sourceNode, path, fieldKey).map(uri -> standalone(uri, fieldKey, path));
  }

  /** The IRI of a term or a class, which is a standalone IRI. */
  private URI readRequiredStandaloneUri(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    return standalone(readRequiredAbsoluteUri(sourceNode, path, fieldKey), fieldKey, path);
  }

  private static URI standalone(URI uri, String fieldKey, String path)
  {
    if (!IdentifierPolicy.isStandalone(uri.toString()))
      throw new ArtifactParseException("Invalid URI " + uri + "; it " + IdentifierPolicy.standaloneRequirement(uri.toString()),
        fieldKey, path);
    return uri;
  }

  private Optional<URI> readUri(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    if (!sourceNode.containsKey(fieldKey))
      return Optional.empty();

    Object rawValue = sourceNode.get(fieldKey);

    if (rawValue == null)
      return Optional.empty();

    switch (rawValue) {
      case URI uri -> { return Optional.of(uri); }
      case String text -> {
        rejectEmptyUri(text, fieldKey, path, false);
        try {
          return Optional.of(IriSyntax.uri(text));
        } catch (URISyntaxException e) {
          throw new ArtifactParseException("Invalid URI " + rawValue, fieldKey, path);
        }
      }
      default ->
          throw new ArtifactParseException("Expected an IRI, not " + kind(rawValue), fieldKey, path);
    }
  }

  /**
   * An empty string is not a URI, and it is not an absence of one either.
   *
   * Documents carry it where an identifier has not been assigned — half the element occurrences in the
   * shared corpus once did — and reading it as though the key were absent hides that from whoever wrote
   * it. YAML refuses a stated {@code null} everywhere, so an optional key that is not to be answered yet
   * is left out, and a required key has no way to state that it has no value.
   */
  private static void rejectEmptyUri(String rawValue, String fieldKey, String path, boolean required)
  {
    if (TextPolicy.isBlank(rawValue))
      throw new ArtifactParseException(required
        ? "An empty string is not a URI; the key requires one"
        : "An empty string is not a URI; omit the key if the value is unknown",
        fieldKey, path);
  }

  private Optional<OffsetDateTime> readOffsetDatetime(LinkedHashMap<String, Object> sourceNode, String path,
    String fieldKey)
  {
    Optional<String> dateTimeValue = readString(sourceNode, path, fieldKey, false);

    try {
      if (dateTimeValue.isPresent()) {
        return Optional.of(OffsetDateTimes.parse(dateTimeValue.get()));
      } else {
        return Optional.empty();
      }
    } catch (DateTimeParseException e) {
      throw new ArtifactParseException("Expected a date and time with a UTC offset, such as 2026-05-01T09:30:00-07:00, not \""
        + dateTimeValue.orElse("") + "\"", fieldKey, path);
    }
  }

  // The type spellings the renderer writes on a values: entry, which are the only ones read.
  @SuppressWarnings("unchecked")
  private <T> List<T> readValuesEntriesOfType(LinkedHashMap<String, Object> sourceNode, String path,
    String typeDiscriminator,
    java.util.function.BiFunction<LinkedHashMap<String, Object>, String, T> mapper)
  {
    List<?> raw = readMappings(sourceNode, VALUES, path);
    List<T> result = new ArrayList<>();
    for (int i = 0; i < raw.size(); i++) {
      LinkedHashMap<String, Object> entry = (LinkedHashMap<String, Object>) raw.get(i);
      String entryPath = below(below(path, VALUES), String.valueOf(i));
      Object t = entry.get(TYPE);
      String singleTerm = jsonOperand ? "class" : TERM;
      if (!entry.containsKey(TYPE))
        throw new ArtifactParseException("An entry states its type: " + ONTOLOGY + ", " + singleTerm + " or " + BRANCH,
          TYPE, entryPath);
      if (!ONTOLOGY.equals(t) && !singleTerm.equals(t) && !BRANCH.equals(t))
        throw new ArtifactParseException("Invalid value constraint type \"" + t + "\"; should be " + ONTOLOGY + ", "
          + singleTerm + " or " + BRANCH, TYPE, entryPath);
      if (typeDiscriminator.equals(t))
        result.add(mapper.apply(entry, entryPath));
    }
    return result;
  }

  private Optional<org.metadatacenter.artifacts.model.core.fields.constraints.ConstraintLinks> readLinks(LinkedHashMap<String, Object> entry, String path) {
    if (!entry.containsKey(LINKS)) return Optional.empty();
    Object links = entry.get(LINKS);
    // Both keys are part of the links vocabulary whether or not this entry states them, as the TypeScript
    // reader reads them; the whole mapping is still validated, so another key is refused.
    if (links instanceof Map<?, ?> stated) {
      stated.get(LANDING_PAGE);
      stated.get(ICON);
    }
    try {
      return Optional.of(org.metadatacenter.artifacts.model.core.fields.constraints.ConstraintLinks.read(
          MAPPER.valueToTree(links)));
    } catch (IllegalArgumentException e) { throw new ArtifactParseException(String.valueOf(e.getMessage()), LINKS, path); }
  }

  // Reusable JSON operands use flat keys and an explicit termType. In YAML only a
  // vocabulary binding requests resolution, even when the two source strings agree.
  private LinkedHashMap<String, Object> vocabulary(LinkedHashMap<String, Object> entry, String path)
  {
    if (jsonOperand) return entry;
    LinkedHashMap<String, Object> binding = readChildNode(entry, path, VOCABULARY);
    if (binding == null)
      throw new ArtifactParseException("Expected a vocabulary mapping", VOCABULARY, path);
    if (entry.containsKey(SOURCE))
      throw new ArtifactParseException("A vocabulary cannot also specify a list source", SOURCE, path);
    bindingText(binding, below(path, VOCABULARY), SYSTEM);
    return binding;
  }

  /** The system that holds the vocabulary. A YAML vocabulary states one, and a JSON operand can omit it. */
  private Optional<String> readSystem(LinkedHashMap<String, Object> binding, String path)
  {
    String key = jsonOperand ? SOURCE_SYSTEM : SYSTEM;
    Optional<String> system = readString(binding, path, key);
    if (system.isPresent() && !VocabularySystem.isValid(system.get()))
      throw new ArtifactParseException(VocabularySystem.MESSAGE, key, path);
    return system;
  }

  private String listSource(LinkedHashMap<String, Object> entry, String path)
  {
    return entry.containsKey(SOURCE) ? bindingText(entry, path, SOURCE) : DEFAULT_LIST_SOURCE;
  }

  private String bindingText(LinkedHashMap<String, Object> node, String path, String key)
  {
    String text = readRequiredString(node, path, key, false);
    if (!jsonOperand && TextPolicy.isBlank(text))
      throw new ArtifactParseException("Expected a nonblank string", key, path);
    return text;
  }

  /**
   * The position of the first entry of a list that repeats an earlier one, whatever defaults either states. The
   * entries are inspected without counting their keys as read.
   */
  static Optional<Integer> firstRepeat(List<?> entries)
  {
    return YamlKeyTracking.untracked(() -> CodedEntries.repeats(MAPPER.valueToTree(entries))).stream().findFirst();
  }

  private List<OntologyValueConstraint> readOntologyValueConstraints(LinkedHashMap<String, Object> sourceNode,
    String fieldPath)
  {
    return readValuesEntriesOfType(sourceNode, fieldPath, ONTOLOGY, (entry, path) -> {
      LinkedHashMap<String, Object> binding = vocabulary(entry, path);
      String at = jsonOperand ? path : below(path, VOCABULARY);
      String acronym = bindingText(binding, at, jsonOperand ? SOURCE_ACRONYM : ACRONYM);
      String name = bindingText(binding, at, jsonOperand ? SOURCE_NAME : NAME);
      Optional<Integer> numTerms = readInteger(entry, path, TERM_COUNT);
      Optional<URI> uri = readAbsoluteUri(binding, at, jsonOperand ? "sourceUri" : SERVICE_URI);
      List<URI> exclusions = List.of();
      if (YamlKeyTracking.untracked(() -> entry.containsKey(YamlConstants.EXCLUSIONS))) {
        exclusions = JsonValueConstraintsReader.readExclusions(MAPPER.valueToTree(entry.get(YamlConstants.EXCLUSIONS)), path);
        if (exclusions.isEmpty())
          throw new ArtifactParseException("Expected at least one excluded term", YamlConstants.EXCLUSIONS, path);
      }
      return new OntologyValueConstraint(uri, acronym, name, numTerms,
        readUri(binding, at, jsonOperand ? SOURCE_IRI : IRI), readSystem(binding, at),
        readSourceVersion(binding, at), readLinks(entry, path),
        exclusions);
    });
  }

  private List<ClassValueConstraint> readClassValueConstraints(LinkedHashMap<String, Object> sourceNode,
    String fieldPath)
  {
    return readValuesEntriesOfType(sourceNode, fieldPath, jsonOperand ? "class" : TERM, (entry, path) -> {
      boolean listed = !jsonOperand && !entry.containsKey(VOCABULARY);
      LinkedHashMap<String, Object> binding = listed ? new LinkedHashMap<>() : vocabulary(entry, path);
      String at = jsonOperand ? path : below(path, VOCABULARY);
      String acronym = listed ? listSource(entry, path) : bindingText(binding, at, jsonOperand ? SOURCE_ACRONYM : ACRONYM);
      ValueType valueType = jsonOperand ? readTermType(entry, path, "termType")
        : listed ? ValueType.VALUE : ValueType.ONTOLOGY_CLASS;
      String termLabel = readRequiredString(entry, path, TERM_LABEL, false);
      URI uri = readRequiredStandaloneUri(entry, path, TERM_IRI);
      // A display label of the template's own where the author set one, and the ontology's preferred
      // label otherwise. The model and the JSON Schema carry both either way.
      String displayLabel = readString(entry, path, TERM_DISPLAY_LABEL).orElse(termLabel);
      return new ClassValueConstraint(uri, acronym, displayLabel, termLabel, valueType,
        readUri(binding, at, jsonOperand ? SOURCE_IRI : IRI), readSystem(binding, at),
        readSourceVersion(binding, at), readLinks(entry, path));
    });
  }

  private List<BranchValueConstraint> readBranchValueConstraints(LinkedHashMap<String, Object> sourceNode,
    String fieldPath)
  {
    return readValuesEntriesOfType(sourceNode, fieldPath, BRANCH, (entry, path) -> {
      LinkedHashMap<String, Object> binding = vocabulary(entry, path);
      String at = jsonOperand ? path : below(path, VOCABULARY);
      String acronym = bindingText(binding, at, jsonOperand ? SOURCE_ACRONYM : ACRONYM);
      String ontologyName = bindingText(binding, at, jsonOperand ? SOURCE_NAME : NAME);
      String termLabel = readRequiredString(entry, path, TERM_BASE_LABEL, false);
      URI uri = readRequiredStandaloneUri(entry, path, TERM_BASE_IRI);
      Optional<Integer> maxDepth = readInteger(entry, path, TERM_MAX_DEPTH);
      return new BranchValueConstraint(uri, ontologyName, acronym, termLabel, maxDepth.orElse(0),
        readUri(binding, at, jsonOperand ? SOURCE_IRI : IRI), readSystem(binding, at),
        readSourceVersion(binding, at), readLinks(entry, path),
        readBranchOperator(entry, path));
    });
  }

  /**
   * A branch's hierarchy operator. Absent means is-a; a present operator is one of the defined tokens. The key is
   * looked up without tracking, so an entry that omits it asks for the same keys as before.
   */
  private Optional<BranchOperator> readBranchOperator(LinkedHashMap<String, Object> entry, String path)
  {
    if (!YamlKeyTracking.untracked(() -> entry.containsKey(OPERATOR)))
      return Optional.empty();
    Object value = entry.get(OPERATOR);
    if (!(value instanceof String text))
      throw new ArtifactParseException("A branch operator is a string: is-a, descendant-of or descendant-leaf",
        OPERATOR, path);
    return Optional.of(BranchOperator.fromText(text).orElseThrow(() -> new ArtifactParseException(
      "Unknown branch operator \"" + text + "\"; should be is-a, descendant-of or descendant-leaf", OPERATOR, path)));
  }

  /**
   * A controlled-term field's inactive-term flag. Absent means false; a present flag is a Boolean. The key is looked
   * up without tracking, so a field that omits it asks for the same keys as before.
   */
  private boolean readIncludeInactive(LinkedHashMap<String, Object> sourceNode, String path)
  {
    if (!YamlKeyTracking.untracked(() -> sourceNode.containsKey(INCLUDE_INACTIVE)))
      return false;
    Object value = sourceNode.get(INCLUDE_INACTIVE);
    if (!(value instanceof Boolean flag))
      throw new ArtifactParseException("includeInactive is a Boolean", INCLUDE_INACTIVE, path);
    return flag;
  }

  /** Only omission and the literal {@code latest} leave a source unpinned. */
  private Optional<VersionSpec> readSourceVersion(LinkedHashMap<String, Object> entry, String path)
  {
    String key = VERSION;
    Object v = entry.get(key);
    if (!entry.containsKey(key) || "latest".equals(v))
      return Optional.empty();
    if (!(v instanceof LinkedHashMap))
      throw new ArtifactParseException("A source version must be a mapping or the string latest", key, path);
    @SuppressWarnings("unchecked")
    LinkedHashMap<String, Object> versionMap = (LinkedHashMap<String, Object>) v;
    String versionPath = below(path, key);
    String id = readRequiredString(versionMap, versionPath, VERSION_ID, false);
    if (TextPolicy.isBlank(id))
      throw new ArtifactParseException("A version id must not be blank", VERSION_ID, versionPath);
    Optional<String> effectiveDate = readString(versionMap, versionPath, VERSION_EFFECTIVE_DATE);
    Optional<String> declaredVersion = readString(versionMap, versionPath, VERSION_DECLARED_VERSION);
    return Optional.of(new VersionSpec(id, effectiveDate, declaredVersion));
  }

  /**
   * A literal choice carries a {@code label} and an optional {@code selected} flag.
   * Only controlled-term entries use a {@code type} discriminator.
   */
  @SuppressWarnings("unchecked")
  private List<LiteralValueConstraint> readLiteralValueConstraints(LinkedHashMap<String, Object> sourceNode,
    String path)
  {
    List<?> raw = readMappings(sourceNode, VALUES, path);
    List<LiteralValueConstraint> result = new ArrayList<>();
    for (int i = 0; i < raw.size(); i++) {
      LinkedHashMap<String, Object> entry = (LinkedHashMap<String, Object>) raw.get(i);
      String entryPath = below(below(path, VALUES), String.valueOf(i));
      String label = readRequiredString(entry, entryPath, LITERAL, false);
      result.add(entry.containsKey(SELECTED_BY_DEFAULT)
        ? new LiteralValueConstraint(label, readBoolean(entry, entryPath, SELECTED_BY_DEFAULT, false))
        : new LiteralValueConstraint(label));
    }
    return result;
  }

  @SuppressWarnings("unchecked")
  private List<ControlledTermValueConstraintsAction> readValueConstraintsActions(
    LinkedHashMap<String, Object> sourceNode, String fieldPath, List<OntologyValueConstraint> ontologies,
    List<ClassValueConstraint> classes, List<BranchValueConstraint> branches)
  {
    List<?> raw = readMappings(sourceNode, ACTIONS, fieldPath);
    List<ControlledTermValueConstraintsAction> result = new ArrayList<>();
    for (int i = 0; i < raw.size(); i++) {
      LinkedHashMap<String, Object> entry = (LinkedHashMap<String, Object>) raw.get(i);
      String path = below(below(fieldPath, ACTIONS), String.valueOf(i));

      ValueConstraintsActionType actionType = readActionType(entry, path);
      Optional<Integer> to = readInteger(entry, path, ACTION_TO);
      URI termIri = readRequiredStandaloneUri(entry, path, TERM_IRI);
      // Not an identifier: the legacy editor writes "template" here for one of the template's own classes.
      // The meta-schema requires it, so an action that leaves it out is refused, as the TypeScript reader
      // refuses it, rather than read into a field the validator rejects.
      boolean listed = !entry.containsKey(VOCABULARY);
      LinkedHashMap<String, Object> binding = listed ? entry : vocabulary(entry, path);
      String at = listed ? path : below(path, VOCABULARY);
      Optional<URI> sourceUri = Optional.of(readRequiredUri(binding, at, listed ? SOURCE_SERVICE_URI : SERVICE_URI));
      String sourceAcronym = listed ? listSource(entry, path) : bindingText(binding, at, ACRONYM);
      ValueType valueType = listed ? ValueType.VALUE : ValueType.ONTOLOGY_CLASS;

      if (!listed && !YamlVocabulary.actionSystem(sourceAcronym, ontologies, classes, branches)
          .filter(system -> system.equals(binding.get(SYSTEM))).isPresent())
        throw new ArtifactParseException("The action system must match one unambiguous field vocabulary or "
          + "be bioportal for an unmatched acronym", SYSTEM, at);
      ControlledTermValueConstraintsAction action = new ControlledTermValueConstraintsAction(termIri, sourceAcronym,
        valueType, actionType, sourceUri, to);
      if (result.contains(action))
        throw new ArtifactParseException("This action repeats an earlier one", "", path);
      result.add(action);
    }
    return result;
  }

  // The explicit discriminator is present only on JSON coded operands.
  private ValueType readTermType(LinkedHashMap<String, Object> entry, String path, String fieldKey)
  {
    String termType = readRequiredString(entry, path, fieldKey, false);

    if (termType.equals("class"))
      return ValueType.ONTOLOGY_CLASS;
    else if (termType.equals(VALUE))
      return ValueType.VALUE;
    else
      throw new ArtifactParseException(
        "Invalid term type \"" + termType + "\"; should be class or " + VALUE, fieldKey, path);
  }

  private ValueConstraintsActionType readActionType(LinkedHashMap<String, Object> entry, String path)
  {
    String action = readRequiredString(entry, path, ACTION, false);

    if (action.equals(DELETE_ACTION))
      return ValueConstraintsActionType.DELETE;
    else if (action.equals(MOVE_ACTION))
      return ValueConstraintsActionType.MOVE;
    else
      throw new ArtifactParseException(
        "Invalid action \"" + action + "\"; should be " + DELETE_ACTION + " or " + MOVE_ACTION, ACTION, path);
  }

  private Optional<TextDefaultValue> readTextDefaultValue(LinkedHashMap<String, Object> sourceNode, String path)
  {
    Optional<String> raw = readString(sourceNode, path, DEFAULT);
    requireNonemptyDefault(raw, path);
    return raw.map(TextDefaultValue::new);
  }

  private static void requireNonemptyDefault(Optional<String> text, String path)
  {
    if (text.filter(String::isEmpty).isPresent())
      throw new ArtifactParseException("Expected a nonempty string", DEFAULT, path);
  }

  private Optional<NumericDefaultValue> readNumericDefaultValue(LinkedHashMap<String, Object> sourceNode, String path)
  {
    Object raw = sourceNode.get(DEFAULT);
    if (raw == null) return Optional.empty();
    if (raw instanceof Number) return Optional.of(new NumericDefaultValue((Number) raw));
    if (raw instanceof String) {
      String text = (String) raw;
      if (text.isEmpty()) return Optional.empty();
      Number parsed;
      try {
        parsed = NumericPolicy.number(text);
      } catch (NumberFormatException e) {
        throw new ArtifactParseException(
          "Expected a number, not \"" + text + "\"", DEFAULT, path);
      }
      return Optional.of(new NumericDefaultValue(parsed));
    }
    throw new ArtifactParseException(
      "Expected a number or a string that holds one, not " + kind(raw),
      DEFAULT, path);
  }

  /** An empty default is no default, as the JSON reader takes it; production stores one that way. */
  private Optional<LinkDefaultValue> readLinkDefaultValue(LinkedHashMap<String, Object> sourceNode, String path)
  {
    if ("".equals(sourceNode.get(DEFAULT)))
      return Optional.empty();
    return readAbsoluteUri(sourceNode, path, DEFAULT).map(LinkDefaultValue::new);
  }

  private Optional<TemporalDefaultValue> readTemporalDefaultValue(LinkedHashMap<String, Object> sourceNode, String path)
  {
    Optional<String> raw = readString(sourceNode, path, DEFAULT);
    requireNonemptyDefault(raw, path);
    return raw.map(TemporalDefaultValue::new);
  }

  /**
   * The controlled-term default is a map with {@code id:} (an IRI) and {@code label:} keys.
   */
  private Optional<ControlledTermDefaultValue> readControlledTermDefaultValue(
    LinkedHashMap<String, Object> sourceNode, String path)
  {
    LinkedHashMap<String, Object> defaultNode = readChildNode(sourceNode, path, DEFAULT);
    if (defaultNode == null)
      return Optional.empty();
    String defaultPath = below(path, DEFAULT);
    URI uri = readRequiredStandaloneUri(defaultNode, defaultPath, ID);
    String label = readRequiredString(defaultNode, defaultPath, LABEL, false);
    return Optional.of(new ControlledTermDefaultValue(uri, label));
  }

  /**
   * Returns the child map at {@code parentNode[fieldKey]} or {@code null} if the field is absent
   * or {@code null}-valued.
   */
  @SuppressWarnings("unchecked")
  private @Nullable LinkedHashMap<String, Object> readChildNode(LinkedHashMap<String, Object> parentNode, String path,
    String fieldKey)
  {
    Object raw = parentNode.get(fieldKey);
    if (raw == null)
      return null;
    if (!(raw instanceof LinkedHashMap<?, ?>))
      throw new ArtifactParseException("Expected a mapping, not " + kind(raw), fieldKey, path);
    return (LinkedHashMap<String, Object>) raw;
  }

  /**
   * Walk a YAML list under {@code fieldKey}, dispatching each entry to the appropriate reader
   * (field vs element) by its {@code type} discriminator. Populates the supplied maps with the
   * parsed children, builds the {@code order} list in document order, and builds
   * {@code propertyLabels} / {@code propertyDescriptions} from each child's name/description
   * (mirroring what the builder does when assembling templates/elements in code).
   */
  @SuppressWarnings("unchecked")
  private void readChildSchemas(LinkedHashMap<String, Object> sourceNode, String path,
    LinkedHashMap<String, FieldSchemaArtifact> fieldSchemas,
    LinkedHashMap<String, ElementSchemaArtifact> elementSchemas,
    List<String> order,
    LinkedHashMap<String, String> propertyLabels,
    LinkedHashMap<String, String> propertyDescriptions)
  {
    Object raw = sourceNode.get(CHILDREN);
    if (raw == null)
      return;
    if (!(raw instanceof List<?>))
      throw new ArtifactParseException("Expected a list, not " + kind(raw), CHILDREN, path);

    String childrenPath = below(path, CHILDREN);
    for (int i = 0; i < ((List<?>) raw).size(); i++) {
      Object rawChild = ((List<?>) raw).get(i);
      if (!(rawChild instanceof LinkedHashMap<?, ?>))
        throw new ArtifactParseException("Expected a mapping, not " + kind(rawChild), String.valueOf(i), childrenPath);
      LinkedHashMap<String, Object> childNode = (LinkedHashMap<String, Object>) rawChild;

      String childKey = readRequiredString(childNode, below(childrenPath, String.valueOf(i)), KEY, false);
      if (TEMPLATE_INSTANCE_ARTIFACT_KEYWORDS.contains(childKey)
          || FIELD_INSTANCE_ARTIFACT_KEYWORDS.contains(childKey)
          || ELEMENT_INSTANCE_ARTIFACT_KEYWORDS.contains(childKey)) {
        throw new ArtifactParseException("Child schema uses a reserved instance property name", childKey, childrenPath);
      }
      String childPath = below(childrenPath, childKey);
      if (order.contains(childKey))
        throw new ArtifactParseException("Duplicate child key \"" + childKey + "\"", KEY, childPath);
      String childType = readRequiredString(childNode, childPath, TYPE, false);

      // Read override-label / override-description from the child's configuration block if present;
      // otherwise default to the child's own name / description.
      LinkedHashMap<String, Object> childConfig = readChildNode(childNode, childPath, CONFIGURATION);
      String overrideLabel = childConfig != null
        ? readString(childConfig, below(childPath, CONFIGURATION), OVERRIDE_LABEL).orElse(null)
        : null;
      String overrideDescription = childConfig != null
        ? readString(childConfig, below(childPath, CONFIGURATION), OVERRIDE_DESCRIPTION).orElse(null)
        : null;

      // The document states the model version it is written against. A writer states each child's
      // too, and a hand-written child may leave it to the document; one that states it states this one.
      Optional<Version> declaredModelVersion = Optional.empty();
      if ((childType.equals(ELEMENT) || FIELD_TYPES.contains(childType)) && childNode.containsKey(MODEL_VERSION))
        declaredModelVersion = checkSchemaArtifactModelVersion(childNode, childPath);

      if (childType.equals(ELEMENT)) {
        ElementSchemaArtifact element = readElementSchemaArtifact(childNode, childPath);
        ValueConstraintBindingReader.checkModelVersion(declaredModelVersion, element, MODEL_VERSION, childPath);
        elementSchemas.put(childKey, element);
        order.add(childKey);
        propertyLabels.put(childKey, overrideLabel != null ? overrideLabel : element.name());
        propertyDescriptions.put(childKey, overrideDescription != null ? overrideDescription : element.description());
      } else if (FIELD_TYPES.contains(childType)) {
        FieldSchemaArtifact field = readFieldSchemaArtifact(childNode, childPath);
        ValueConstraintBindingReader.checkModelVersion(declaredModelVersion, field, MODEL_VERSION, childPath);
        fieldSchemas.put(childKey, field);
        order.add(childKey);
        propertyLabels.put(childKey, overrideLabel != null ? overrideLabel : field.name());
        propertyDescriptions.put(childKey, overrideDescription != null ? overrideDescription : field.description());
      } else {
        throw new ArtifactParseException("Unknown child type " + childType, TYPE, childPath);
      }
    }
  }

  /**
   * The model version the document states, when it is one the reader knows. Whether it is the one the artifact's
   * content requires is checked once the artifact is read.
   */
  private Optional<Version> checkSchemaArtifactModelVersion(LinkedHashMap<String, Object> sourceNode, String path)
  {
    if (isCompact && !sourceNode.containsKey(MODEL_VERSION))
      return Optional.empty();

    Version artifactModelVersion = readRequiredVersion(sourceNode, path, MODEL_VERSION);

    if (!ValueConstraintBindingReader.isKnownModelVersion(artifactModelVersion)) {
      throw new ArtifactParseException("Expecting model version " + modelVersion + ", got " + artifactModelVersion,
        MODEL_VERSION, path);
    }
    return Optional.of(artifactModelVersion);
  }

}
