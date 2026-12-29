package org.metadatacenter.artifacts.model.reader;

import org.metadatacenter.artifacts.model.core.fields.BooleanDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.DurationDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.constraints.BooleanValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.DurationValueConstraints;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.TemporalRules;
import org.metadatacenter.model.validation.TextPolicy;

import static org.metadatacenter.model.ModelNodeNames.TEMPLATE_INSTANCE_ARTIFACT_KEYWORDS;
import static org.metadatacenter.model.ModelNodeNames.FIELD_INSTANCE_ARTIFACT_KEYWORDS;
import static org.metadatacenter.model.ModelNodeNames.ELEMENT_INSTANCE_ARTIFACT_KEYWORDS;

import org.metadatacenter.artifacts.model.core.Annotations;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.BooleanFieldInstance;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TermProvenance;
import org.metadatacenter.model.validation.TermProvenancePolicy;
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
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueSetValueConstraint;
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

import java.net.URI;
import java.net.URISyntaxException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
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
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CLASS;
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
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE_ACRONYM;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE_IRI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE_URI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE_SYSTEM;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE_NAME;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_BASE_IRI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_BASE_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_MAX_DEPTH;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.OPERATOR;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.INCLUDE_INACTIVE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_COUNT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.EXCLUSIONS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VERSION_ID;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VERSION_EFFECTIVE_DATE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VERSION_DECLARED_VERSION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_IRI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_DISPLAY_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TERM_TYPE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.UNIT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VALUE_SET;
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
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DEFAULT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DEFAULT_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DEFAULT_VALUE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.INPUT_TIME_FORMAT;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.INPUT_TIME_ZONE;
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
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TEMPORAL_RULES;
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
import static org.metadatacenter.model.ModelNodeValues.TEMPORAL_GRANULARITIES;
import static org.metadatacenter.model.ModelNodeValues.TIME_FORMATS;
import org.jspecify.annotations.Nullable;

public class YamlArtifactReader implements ArtifactReader<LinkedHashMap<String, Object>>
{
  /**
   * The classes an instance or an element occurrence states under {@code instanceType}, its JSON-LD
   * {@code @type}, as the JSON reader reads them: a string is one class, a list several in order, and
   * each an absolute IRI.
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
        types.add(IriSyntax.absolute(text));
      } catch (URISyntaxException e) {
        throw new ArtifactParseException("Instance types must be absolute IRIs", INSTANCE_TYPE, path);
      }
    }
    return types;
  }

  private List<URI> readInstanceJsonLdTypes(LinkedHashMap<String, Object> sourceNode, String path) {
    Object value = sourceNode.get(INSTANCE_TYPE);
    if (value == null) return List.of();
    if (!(value instanceof List<?>)) return readUri(sourceNode, path, INSTANCE_TYPE).stream().toList();
    List<?> values = (List<?>) value;
    if (values.isEmpty()) throw new ArtifactParseException("Instance types must not be empty", INSTANCE_TYPE, path);
    List<URI> types = new ArrayList<>();
    for (Object item : values) {
      if (!(item instanceof String)) throw new ArtifactParseException("Instance type must be an IRI string", INSTANCE_TYPE, path);
      try {
        URI uri = IriSyntax.uri((String) item);
        if (!uri.isAbsolute() || types.contains(uri)) throw new IllegalArgumentException();
        types.add(uri);
      } catch (IllegalArgumentException | URISyntaxException e) {
        throw new ArtifactParseException("Instance types must be unique absolute IRIs", INSTANCE_TYPE, path);
      }
    }
    return types;
  }

  private final Version modelVersion = Version.fromString(ModelNodeNames.MODEL_VERSION);
  private final boolean isCompact;

  public YamlArtifactReader()
  {
    this(false);
  }

  /**
   * @param isCompact when {@code true}, accept compact-form YAML as authored against the
   *   matching {@link org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer}
   *   compact output. Currently this means: tolerate an absent {@code modelVersion} key. A
   *   present value is still checked against the version the artifact's content requires,
   *   {@code 1.7.0} for one holding a value-constraint binding and
   *   {@link ModelNodeNames#MODEL_VERSION} otherwise.
   */
  public YamlArtifactReader(boolean isCompact)
  {
    this.isCompact = isCompact;
  }

  /**
   * Read a YAML specification of a template schema artifact
   * <p>
   * e.g.,
   * <pre>
   *   type: template
   *   name: Study
   *   description: Study template
   *   identifier: SFY343
   *   version: 1.0.0
   *   status: published
   *   children:
   *   - key: study-name
   *     type: text-field
   *     name: Study Name
   *     description: Study name field
   *     configuration:
   *       required: true
   *   - type: text-field
   *     name: Study ID
   *     description: Study ID field
   *     minLength: 2
   *     configuration:
   *       required: true
   *   - key: address
   *     type: element
   *     name: Address
   *     description: Address element
   *     configuration:
   *       isMultiple: true
   *       minItems: 0
   *       maxItems: 4
   *     children:
   *       - key: address-1
   *         type: text-field
   *         name: field: Address 1
   *       - key: zip
   *         type: text-field
   *         name: ZIP
   *         minLength: 5
   *         maxLength: 5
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
   * Read a YAML specification of an element schema artifact
   * <p></p>
   * e.g.,
   * <pre>
   *   - key: address
   *     type: element
   *     name: Address
   *     description: Address element
   *     configuration:
   *       isMultiple: true
   *       minItems: 0
   *       maxItems: 4
   *     children:
   *       - key: address-1
   *         type: text-field
   *         name: field: Address 1
   *       - key: zip
   *         type: text-field
   *         name: field: ZIP
   *         configuration:
   *           minLength: 5
   *           maxLength: 5
   * </pre>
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
   * Read a YAML specification of a field schema artifact
   * <p>
   * e.g.,
   * <pre>
   * type: controlled-term-field
   * name: Disease
   * values:
   *   - type: ontology
   *     sourceAcronym: DOID
   *     sourceName: Human Disease Ontology
   *     sourceIri: http://purl.obolibrary.org/obo/doid
   *   - type: branch
   *     sourceAcronym: DPCO
   *     sourceName: Diabetes Pharmacology Ontology
   *     termBaseIri: http://purl.org/twc/dpo/ont/Disease
   *     termBaseLabel: Disease
   *     termMaxDepth: 0
   *   - type: class
   *     sourceAcronym: DATACITE-VOCAB
   *     termIri: http://purl.org/datacite/v4.4/TranslatedTitle
   *     termType: class
   *     termLabel: Translated Title
   *     label: Translated Title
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
    });

    readAttributeValueFieldInstanceGroups(sourceNode, path, TEMPLATE_INSTANCE_RESERVED_KEYS,
      builder::withAttributeValueFieldGroup, builder::withJsonLdContextEntry);

    readAnnotations(sourceNode, path).ifPresent(builder::withAnnotations);

    TemplateInstanceArtifact artifact = builder.build();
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
    // An element can have an attribute group called annotations. Its reserved JSON key is unambiguous.
    readAnnotations(sourceNode, path, "_annotations").ifPresent(builder::withAnnotations);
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
    });

    readAttributeValueFieldInstanceGroups(sourceNode, path, STANDALONE_ELEMENT_INSTANCE_RESERVED_KEYS,
      builder::withAttributeValueFieldGroup, builder::withJsonLdContextEntry);

    ElementInstanceArtifact artifact = builder.build();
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
          && (map.get(LABEL) instanceof String || map.get(PREF_LABEL) instanceof String
            || map.get(NOTATION) instanceof String)) continue;
        rejectNullOrEmpty(entry.getValue(), key, path);
        rejectNullAndEmptyValuesWalk(entry.getValue(), path + (path.endsWith("/") ? "" : "/") + key, schema);
      }
    } else if (node instanceof List<?> list) {
      for (int i = 0; i < list.size(); i++) {
        rejectNullOrEmpty(list.get(i), "[" + i + "]", path);
        rejectNullAndEmptyValuesWalk(list.get(i), path + "[" + i + "]", schema);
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
   * vs. multi-instance by whether the value is a Map or a List; distinguishes field vs.
   * element instances by presence of a {@code children:} key (element) or absence (field).
   * Calls the visitor for each bucket.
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
      String childPath = below(path, childKey);

      switch (rawValue) {
        case List<?> list -> {
          // Multi-instance: every entry is a map, and every entry is of the first entry's kind, element
          // or field instance. The entry point has already refused an empty list, so the list has a
          // first entry.
          for (int i = 0; i < list.size(); i++)
            if (!(list.get(i) instanceof LinkedHashMap<?, ?>))
              throw new ArtifactParseException("Expected map entries in multi-instance list", childKey,
                childPath + "[" + i + "]");
          boolean isElement = isElementInstanceMap((LinkedHashMap<String, Object>) list.get(0));
          for (int i = 1; i < list.size(); i++)
            if (isElementInstanceMap((LinkedHashMap<String, Object>) list.get(i)) != isElement)
              throw new ArtifactParseException("A repeated child mixes element and field entries", childKey,
                childPath + "[" + i + "]");
          if (isElement) {
            List<ElementInstanceArtifact> elements = new ArrayList<>();
            for (Object e : list)
              elements.add(readElementInstanceArtifact((LinkedHashMap<String, Object>) e, childPath));
            acc.multiElement(childKey, elements);
          } else {
            List<FieldInstanceArtifact> fields = new ArrayList<>();
            for (Object f : list)
              fields.add(readFieldInstanceArtifact((LinkedHashMap<String, Object>) f, childPath));
            acc.multiField(childKey, fields);
          }
        }
        case LinkedHashMap<?, ?> ignored -> {
          LinkedHashMap<String, Object> mapValue = (LinkedHashMap<String, Object>) rawValue;
          if (isElementInstanceMap(mapValue)) {
            acc.singleElement(childKey, readElementInstanceArtifact(mapValue, childPath));
          } else {
            acc.singleField(childKey, readFieldInstanceArtifact(mapValue, childPath));
          }
        }
        // null is never a valid value. rejectNullAndEmptyValues refuses it at the entry point, along
        // with an empty mapping ({}) and an empty list ([]), and this states the same rule locally.
        // A field slot with no value is written by leaving its key out.
        case null -> throw new ArtifactParseException(
          "null is not a valid child instance; omit the key of an empty field slot", childKey, path);
        default -> throw new ArtifactParseException(
          "Expected map or list value for child instance, got " + rawValue.getClass(), childKey, path);
      }
    }
    return acc;
  }

  /**
   * A child-instance map is an element instance when it carries a {@code children:} block, or
   * when it is an all-empty element instance stub carrying the {@code type: element-instance}
   * discriminator (the renderer emits the stub for empty entries in a multi-instance list,
   * whose count must survive the round trip).
   */
  private static boolean isElementInstanceMap(LinkedHashMap<String, Object> map)
  {
    return map.containsKey(CHILDREN) || ELEMENT_INSTANCE.equals(map.get(TYPE));
  }

  private ElementInstanceArtifact readElementInstanceArtifact(LinkedHashMap<String, Object> sourceNode, String path)
  {
    ElementInstanceArtifact.Builder builder = ElementInstanceArtifact.builder();
    // An element can have an attribute group called annotations. Its reserved JSON key is unambiguous.
    readAnnotations(sourceNode, path, "_annotations").ifPresent(builder::withAnnotations);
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
    });

    readAttributeValueFieldInstanceGroups(sourceNode, path, ELEMENT_INSTANCE_RESERVED_KEYS,
      builder::withAttributeValueFieldGroup, builder::withJsonLdContextEntry);

    return builder.build();
  }

  /**
   * Top-level YAML keys reserved by the template-instance renderer. Any other top-level key is
   * treated as an attribute-value field instance group whose value is a map of attribute names
   * to field instances.
   */
  private static final Set<String> TEMPLATE_INSTANCE_RESERVED_KEYS = Set.of(
    TYPE, NAME, DESCRIPTION, ID, INSTANCE_TYPE, IS_BASED_ON, DERIVED_FROM,
    CREATED_BY, MODIFIED_BY, CREATED_ON, MODIFIED_ON,
    CHILDREN, ANNOTATIONS);

  /**
   * Top-level YAML keys reserved by the element-instance renderer. Element instances are nested
   * (they appear as values in a parent's {@code children:} map) and carry {@code type}, {@code id},
   * {@code instanceType}, and {@code children} as reserved keys.
   */
  private static final Set<String> ELEMENT_INSTANCE_RESERVED_KEYS = Set.of(TYPE, ID, INSTANCE_TYPE, CHILDREN, "_annotations");

  /**
   * Top-level YAML keys reserved by the standalone element-instance form ({@code type:
   * element-instance}) — the nested set plus the document-level keys the standalone
   * renderer emits.
   */
  private static final Set<String> STANDALONE_ELEMENT_INSTANCE_RESERVED_KEYS = Set.of(
    TYPE, NAME, DESCRIPTION, ID, INSTANCE_TYPE, CREATED_BY, MODIFIED_BY, CREATED_ON, MODIFIED_ON, CHILDREN, "_annotations");

  /**
   * Walk top-level keys of an instance YAML map looking for attribute-value field groups. Each
   * non-reserved key whose value is a map is treated as a group; each entry in that map is
   * read as a {@link FieldInstanceArtifact} (so the inner shape is the same one written by
   * {@code renderAttributeValueFieldInstanceGroupFields}). An attribute's {@code propertyIri}, when
   * stated, is its {@code @context} entry in the instance or element that holds it; no template can
   * supply it, since the attribute's name and IRI are the instance's own.
   */
  @SuppressWarnings("unchecked")
  private void readAttributeValueFieldInstanceGroups(LinkedHashMap<String, Object> sourceNode, String path,
    Set<String> reservedKeys, java.util.function.BiConsumer<String, LinkedHashMap<String, FieldInstanceArtifact>> sink,
    java.util.function.BiConsumer<String, URI> contextSink)
  {
    // A template-free reader can not tell a misspelled key holding a mapping from a group whose name
    // the form-filler chose, so every mapping-valued key is a group and the template judges it. A key
    // holding anything else is no group, and is left unread, so the document is refused for it.
    for (Map.Entry<String, Object> entry : YamlKeyTracking.untracked(() -> new java.util.ArrayList<>(sourceNode.entrySet()))) {
      String key = entry.getKey();
      if (reservedKeys.contains(key))
        continue;
      Object rawValue = entry.getValue();
      if (!(rawValue instanceof LinkedHashMap<?, ?>))
        continue;
      YamlKeyTracking.use(sourceNode, key);
      LinkedHashMap<String, Object> groupNode = (LinkedHashMap<String, Object>) rawValue;
      LinkedHashMap<String, FieldInstanceArtifact> groupFields = new LinkedHashMap<>();
      for (Map.Entry<String, Object> fieldEntry : groupNode.entrySet()) {
        String fieldName = fieldEntry.getKey();
        Object fieldRaw = fieldEntry.getValue();
        if (TextPolicy.isBlank(fieldName))
          throw new ArtifactParseException("Blank attribute-value field name", key, path);
        if (!(fieldRaw instanceof LinkedHashMap<?, ?>))
          throw new ArtifactParseException("Expected map value for attribute-value field " + fieldName, key, path);
        LinkedHashMap<String, Object> fieldNode = (LinkedHashMap<String, Object>) fieldRaw;
        String fieldPath = below(below(path, key), fieldName);
        readAbsoluteUri(fieldNode, fieldPath, PROPERTY_IRI).ifPresent(iri -> contextSink.accept(fieldName, iri));
        // A mapped attribute with only its IRI and optional datatype is an unanswered literal.
        // Its JSON value key is required, and no template declares this dynamic child.
        boolean unanswered = YamlKeyTracking.untracked(() -> fieldNode.keySet().equals(Set.of(PROPERTY_IRI))
          || fieldNode.keySet().equals(Set.of(PROPERTY_IRI, DATATYPE)));
        groupFields.put(fieldName, readFieldInstanceArtifact(fieldNode, fieldPath, unanswered));
      }
      sink.accept(key, groupFields);
    }
  }

  /**
   * Read a single field-instance YAML map. The renderer writes:
   * {@code datatype:} (optional, an XSD-prefixed URI), {@code id:} (optional URI),
   * {@code value:} (optional, may be explicit {@code null}), plus optional
   * {@code label:}, {@code notation:}, {@code prefLabel:}, {@code language:}.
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
    List<URI> jsonLdTypes = new ArrayList<>();
    // One type is written as a string and several as a list, as in the JSON form.
    if (sourceNode.get(DATATYPE) instanceof List<?> stated) {
      if (stated.isEmpty())
        throw new ArtifactParseException("A field value's datatype list must not be empty", DATATYPE, path);
      for (Object entry : stated) {
        if (!(entry instanceof String dt))
          throw new ArtifactParseException("Each datatype must be a string", DATATYPE, path);
        jsonLdTypes.add(readDatatype(dt, path));
      }
    } else {
      Optional<String> datatype = readEnumOrString(sourceNode, path, DATATYPE);
      datatype.ifPresent(dt -> jsonLdTypes.add(readDatatype(dt, path)));
    }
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
      if (!(sourceNode.get(DATATYPE) instanceof String) || !sourceNode.keySet().equals(Set.of(DATATYPE, VALUE))
          || (value != null && !(value instanceof Boolean)))
        throw new ArtifactParseException("Expected only xsd:boolean and a Boolean or null value", VALUE, path);
      return BooleanFieldInstance.create(jsonLdTypes, Optional.ofNullable((Boolean)value));
    }
    if (!jsonLdTypes.isEmpty() && sourceNode.get(VALUE) instanceof Boolean)
      throw new ArtifactParseException("Conflicting Boolean datatype", DATATYPE, path);
    Optional<String> jsonLdValue = readScalarAsString(sourceNode, path, VALUE);
    Optional<String> label = readString(sourceNode, path, LABEL, true);
    Optional<String> notation = readString(sourceNode, path, NOTATION, true);
    Optional<String> preferredLabel = readString(sourceNode, path, PREF_LABEL, true);
    Optional<String> language = readString(sourceNode, path, LANGUAGE);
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
    return FieldInstanceArtifact.createWithIri(jsonLdTypes, jsonLdId, jsonLdValue, label, notation,
      preferredLabel, language, unansweredAttribute || sourceNode.containsKey(VALUE), Set.of(), provenance);
  }

  /**
   * Where the term a field value holds came from, as the JSON reader reads it: {@code sourceSystem},
   * {@code sourceIri} and a {@code version} map, each optional, each beside an {@code id} only. The
   * version is always a map here, since an instance records the release a term was picked from, and
   * its labels must be strings: an unquoted date or number is refused rather than converted.
   */
  private TermProvenance readTermProvenance(LinkedHashMap<String, Object> sourceNode, String path, boolean holdsTerm)
  {
    for (String key : TermProvenancePolicy.KEYS) {
      if (sourceNode.containsKey(key) && !holdsTerm)
        throw new ArtifactParseException("Vocabulary provenance requires a term id", key, path);
    }
    Optional<String> sourceSystem = readString(sourceNode, path, SOURCE_SYSTEM, false);
    Optional<String> sourceIri = readString(sourceNode, path, SOURCE_IRI, false);
    if (sourceIri.isPresent()) {
      try {
        org.metadatacenter.model.validation.IriReference.toUri(sourceIri.get());
      } catch (java.net.URISyntaxException | IllegalArgumentException e) {
        throw new ArtifactParseException("Value must be a valid nonempty IRI", SOURCE_IRI, path);
      }
    }
    Optional<VersionSpec> version = Optional.empty();
    if (sourceNode.containsKey(VERSION)) {
      if (!(sourceNode.get(VERSION) instanceof LinkedHashMap<?, ?>))
        throw new ArtifactParseException("A term's version must be a map", VERSION, path);
      @SuppressWarnings("unchecked")
      LinkedHashMap<String, Object> versionMap = (LinkedHashMap<String, Object>) sourceNode.get(VERSION);
      String versionPath = below(path, VERSION);
      String id = readRequiredString(versionMap, versionPath, VERSION_ID, false);
      if (TextPolicy.isBlank(id))
        throw new ArtifactParseException("A version id must not be blank", VERSION_ID, versionPath);
      version = Optional.of(new VersionSpec(id, readString(versionMap, versionPath, VERSION_EFFECTIVE_DATE),
        readString(versionMap, versionPath, VERSION_DECLARED_VERSION)));
    }
    return TermProvenance.of(sourceSystem.orElse(null), sourceIri.orElse(null), version.orElse(null));
  }

  /**
   * One datatype of a field value. The renderer writes it as an xsd:-prefixed name (e.g. "xsd:int").
   * The in-memory model and the JSON renderer expect the fully-qualified XSD URI, so the prefix is
   * expanded here. Otherwise rendering the instance to JSON throws when it tries to re-prefix a value
   * that is already prefixed.
   */
  private static URI readDatatype(String dt, String path)
  {
    try {
      // The empty string parses as a relative reference, yet it names no datatype.
      if (dt.isEmpty()) throw new IllegalArgumentException("Empty IRI");
      return dt.startsWith("xsd:") ? URI.create(XSD_IRI + dt.substring("xsd:".length())) : URI.create(dt);
    } catch (IllegalArgumentException e) {
      throw new ArtifactParseException("Invalid datatype \"" + dt + "\"", DATATYPE, path);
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
      default -> throw new ArtifactParseException("Expecting a scalar value (string, number, or boolean), got "
        + raw.getClass(), fieldKey, path);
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
    List<URI> instanceJsonLdType = readInstanceJsonLdTypes(sourceNode, path);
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
    Optional<String> language = readString(sourceNode, path, LANGUAGE);
    TemplateUi templateUi = readTemplateUi(sourceNode, path, childOrder, childLabels, childDescriptions);
    Optional<Annotations> annotations = readAnnotations(sourceNode, path);

    return TemplateSchemaArtifact.create(jsonLdContext, jsonLdTypes, jsonLdId, instanceJsonLdType, templateName,
      description, identifier, version, status, previousVersion, derivedFrom, createdBy, modifiedBy, createdOn,
      lastUpdatedOn, fieldSchemas, elementSchemas, language, templateUi, annotations, internalName,
      internalDescription);
  }

  private ElementSchemaArtifact readElementSchemaArtifact(LinkedHashMap<String, Object> sourceNode, String path)
  {
    String elementName = readRequiredString(sourceNode, path, NAME, false);
    String internalName = SchemaArtifact.internalNameFor(elementName, SchemaArtifact.Kind.ELEMENT);
    String internalDescription = elementName + " element schema generated by the CEDAR Artifact Library";
    LinkedHashMap<String, URI> jsonLdContext = new LinkedHashMap<>(PARENT_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS);
    List<URI> jsonLdTypes = List.of(URI.create(ELEMENT_SCHEMA_ARTIFACT_TYPE_IRI));
    Optional<URI> jsonLdId = readSchemaId(sourceNode, path);
    List<URI> instanceJsonLdType = readInstanceJsonLdTypes(sourceNode, path);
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
    Optional<String> language = readString(sourceNode, path, LANGUAGE);
    ElementUi elementUi = readElementUi(sourceNode, path, childOrder, childLabels, childDescriptions);
    Optional<Annotations> annotations = readAnnotations(sourceNode, path);

    // isMultiple / minItems / maxItems / propertyUri are what a parent says of its child, written
    // by the renderer under a nested element's `configuration:` sub-block, and only there.
    @Nullable LinkedHashMap<String, Object> configNode = isRootPath(path) ? null : readChildNode(sourceNode, path, CONFIGURATION);
    LinkedHashMap<String, Object> configSource = configNode != null ? configNode : new LinkedHashMap<>();
    boolean isMultiple = readBoolean(configSource, path, MULTIPLE, false);
    Optional<Integer> minItems = isMultiple ? readInteger(configSource, path, MIN_ITEMS) : Optional.empty();
    Optional<Integer> maxItems = isMultiple ? readInteger(configSource, path, MAX_ITEMS) : Optional.empty();
    Optional<URI> propertyUri = readAbsoluteUri(configSource, path, PROPERTY_IRI);
    // The model gives an element none of a field's settings. A document stating one for an element
    // is read past, as it always has been, rather than refused.
    for (String fieldSetting : List.of(CONTINUE_PREVIOUS_LINE, VALUE_RECOMMENDATION, HIDDEN, REQUIRED, RECOMMENDED))
      YamlKeyTracking.use(configSource, fieldSetting);

    return ElementSchemaArtifact.create(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId,
      instanceJsonLdType, elementName, description, identifier, version, status, previousVersion, derivedFrom,
      createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, fieldSchemas, elementSchemas,
      isMultiple, minItems, maxItems, propertyUri, language, elementUi, annotations);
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
    FieldUi fieldUi = readFieldUi(sourceNode, path, fieldInputType, configNode);
    Optional<ValueConstraintBinding> valueConstraintBinding = ValueConstraintBindingReader.yaml(sourceNode, path);
    Optional<ValueConstraints> valueConstraints = readValueConstraints(sourceNode, path, fieldInputType, configNode,
      fieldUi, valueConstraintBinding.isPresent());
    Optional<String> preferredLabel = readString(sourceNode, path, PREF_LABEL);
    List<String> alternateLabels = readStringArray(sourceNode, path, ALT_LABEL);
    Optional<String> language = readString(sourceNode, path, LANGUAGE);
    Optional<Annotations> annotations = readAnnotations(sourceNode, path);

    // isMultiple / minItems / maxItems / propertyUri are what a parent says of its child, under the
    // child's `configuration:` sub-block. A child states a bound where there is one to bound: when
    // it repeats, or when its type always holds a list.
    LinkedHashMap<String, Object> configSource = configNode != null ? configNode : new LinkedHashMap<>();
    boolean isMultiple = readBoolean(configSource, path, MULTIPLE, false);
    boolean bounded = isMultiple || fieldInputType == FieldInputType.CHECKBOX
      || fieldInputType == FieldInputType.ATTRIBUTE_VALUE
      || MULTI_SELECT_LIST_FIELD.equals(YamlKeyTracking.untracked(() -> sourceNode.get(TYPE)));
    Optional<Integer> minItems = bounded ? readInteger(configSource, path, MIN_ITEMS) : Optional.empty();
    Optional<Integer> maxItems = bounded ? readInteger(configSource, path, MAX_ITEMS) : Optional.empty();
    Optional<URI> propertyUri = readAbsoluteUri(configSource, path, PROPERTY_IRI);

    FieldSchemaArtifact field = FieldSchemaArtifact.create(internalName, internalDescription, jsonLdContext,
      jsonLdTypes, jsonLdId, fieldName, description, identifier, version, status, previousVersion, derivedFrom,
      isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel,
      alternateLabels, language, fieldUi, valueConstraints, annotations);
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
    return readAnnotations(sourceNode, path, ANNOTATIONS);
  }

  @SuppressWarnings("unchecked")
  private Optional<Annotations> readAnnotations(LinkedHashMap<String, Object> sourceNode, String path, String key)
  {
    LinkedHashMap<String, Object> annotationsNode = readChildNode(sourceNode, path, key);
    if (annotationsNode == null)
      return Optional.empty();

    Annotations.Builder builder = Annotations.builder();
    for (Map.Entry<String, Object> entry : annotationsNode.entrySet()) {
      String annotationName = entry.getKey();
      Object rawValue = entry.getValue();
      String annotationPath = path + "/" + key + "/" + annotationName;
      if (!AnnotationPolicy.isValidKey(annotationName)) {
        throw new ArtifactParseException("An annotation key must be an absolute IRI", annotationName,
          (path.endsWith("/") ? path : path + "/") + key);
      }
      if (!(rawValue instanceof LinkedHashMap<?, ?>))
        throw new ArtifactParseException("Expected map value for annotation " + annotationName,
          key, path);
      LinkedHashMap<String, Object> valueNode = (LinkedHashMap<String, Object>) rawValue;
      if (valueNode.containsKey(VALUE))
        builder.withLiteralAnnotation(annotationName, readRequiredString(valueNode, annotationPath, VALUE, true));
      else if (valueNode.containsKey(ID))
        builder.withIriAnnotation(annotationName, readRequiredAbsoluteUri(valueNode, annotationPath, ID));
      else
        throw new ArtifactParseException("Annotation " + annotationName + " must have either a `value:` or `id:` key",
          key, path);
    }
    return Optional.of(builder.build());
  }

  /**
   * Reads a boolean that may live either under a field's {@code configuration:} sub-block
   * (where the renderer puts it) or at the field level (where older or hand-authored YAML
   * sometimes does). Returns {@code false} if absent from both locations.
   */
  private boolean readBooleanFromConfigOrField(@Nullable LinkedHashMap<String, Object> configNode,
    LinkedHashMap<String, Object> sourceNode, String path, String key)
  {
    // Both are read, so neither is refused as unknown; where both state it, configuration wins.
    boolean own = readBoolean(sourceNode, path, key, false);
    if (configNode != null && configNode.containsKey(key))
      return readBoolean(configNode, path, key, false);
    return own;
  }

  /**
   * Reads an integer that may live either under a field's {@code configuration:} sub-block
   * (where the renderer puts it for a nested child) or at the field level (where it renders a
   * standalone field, and where hand-authored YAML sometimes puts it). Returns an empty
   * Optional if absent from both locations.
   */
  private Optional<Integer> readIntegerFromConfigOrField(@Nullable LinkedHashMap<String, Object> configNode,
    LinkedHashMap<String, Object> sourceNode, String path, String key)
  {
    Optional<Integer> own = readInteger(sourceNode, path, key);
    if (configNode != null && configNode.containsKey(key))
      return readInteger(configNode, path, key);
    return own;
  }

  private FieldUi readFieldUi(LinkedHashMap<String, Object> sourceNode, String path, FieldInputType fieldInputType,
    @Nullable LinkedHashMap<String, Object> configNode)
  {
    // The renderer emits hidden / valueRecommendation / continuePreviousLine, and the static
    // width / height, under the `configuration:` sub-block for nested fields. Older YAML or
    // hand-authored YAML may place them at the field level, as does the renderer for a
    // standalone field. Accept either, preferring configuration when present.
    // Each setting is read only for the field types the model keeps it for, so a document stating it
    // for another type is refused rather than read and dropped.
    boolean valueRecommendationEnabled = fieldInputType == FieldInputType.TEXTFIELD
      && readBooleanFromConfigOrField(configNode, sourceNode, path, VALUE_RECOMMENDATION);
    boolean hidden = readBooleanFromConfigOrField(configNode, sourceNode, path, HIDDEN);
    boolean continuePreviousLine = readBooleanFromConfigOrField(configNode, sourceNode, path, CONTINUE_PREVIOUS_LINE);
    boolean sized = fieldInputType == FieldInputType.IMAGE || fieldInputType == FieldInputType.YOUTUBE;
    Optional<Integer> width = sized ? readIntegerFromConfigOrField(configNode, sourceNode, path, WIDTH) : Optional.empty();
    Optional<Integer> height = sized ? readIntegerFromConfigOrField(configNode, sourceNode, path, HEIGHT) : Optional.empty();

    if (fieldInputType.isTemporal()) {

      Optional<InputTimeFormat> inputTimeFormat = readInputTimeFormat(sourceNode, path, INPUT_TIME_FORMAT);
      // A field may state that its values carry a time zone, state that they do not, or state nothing,
      // and its JSON keeps the three apart. The renderer writes the key whenever the field states it,
      // so an absent key states nothing, as an absent `timezoneEnabled` does in the JSON.
      Optional<Boolean> timeZoneEnabled = readOptionalBoolean(sourceNode, path, INPUT_TIME_ZONE);

      Optional<Boolean> zone = readOptionalBoolean(sourceNode, path, "timezoneEnabled");
      if (sourceNode.containsKey("timezoneEnabled") && zone.isEmpty())
        throw new ArtifactParseException("Expected Boolean timezoneEnabled", "timezoneEnabled", path);
      if (zone.isPresent() && timeZoneEnabled.isPresent() && !zone.equals(timeZoneEnabled))
        throw new ArtifactParseException("Conflicting inputTimeZone and timezoneEnabled", "timezoneEnabled", path);
      // Both profiles use granularity. A date has no timezone key to identify the inline rule profile.
      if (sourceNode.containsKey(TEMPORAL_RULES) && (!Boolean.TRUE.equals(sourceNode.get(TEMPORAL_RULES))
        || sourceNode.containsKey("constraint") || zone.isPresent() || timeZoneEnabled.isPresent()))
        throw new ArtifactParseException("Expected temporalRules: true only on inline fields without a timezone setting",
          TEMPORAL_RULES, path);
      if (sourceNode.containsKey("constraint") && !sourceNode.containsKey(GRANULARITY)) {
        if (zone.isPresent() || timeZoneEnabled.isPresent())
          throw new ArtifactParseException("Cannot override a bound timezone", "timezoneEnabled", path);
        var builder = TemporalFieldUi.builder().withHidden(hidden).withContinuePreviousLine(continuePreviousLine);
        inputTimeFormat.ifPresent(builder::withInputTimeFormat);
        return builder.buildBound();
      }
      if (sourceNode.containsKey("constraint") && zone.isPresent())
        throw new ArtifactParseException("Cannot override a bound timezone", "timezoneEnabled", path);
      TemporalGranularity temporalGranularity = readTemporalGranularity(sourceNode, path, GRANULARITY);
      return TemporalFieldUi.create(temporalGranularity, inputTimeFormat, zone.or(() -> timeZoneEnabled), hidden,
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
   * list. {@code required}, {@code recommended}, and {@code multipleChoice} come from the
   * {@code configuration:} sub-block (when this field is a child of a template or element).
   */
  private Optional<ValueConstraints> readValueConstraints(LinkedHashMap<String, Object> sourceNode, String path,
    FieldInputType fieldInputType, @Nullable LinkedHashMap<String, Object> configNode, FieldUi fieldUi, boolean bound)
  {
    // Only where the type records one, which is what the renderer now writes. Honouring a
    // requirement found on an attribute-value field in an older document would put one in the model
    // that no writer emits, and a form built from that model would enforce something the stored
    // JSON never said. That older document is read past rather than refused.
    // Whether a field is required or recommended is what a parent says of its child, so a field
    // written on its own is neither.
    boolean nested = !isRootPath(path);
    boolean recordsRequirement = fieldInputType.recordsRequirement();
    boolean requiredValue = false;
    boolean recommendedValue = false;
    if (nested && recordsRequirement) {
      requiredValue = readBooleanFromConfigOrField(configNode, sourceNode, path, REQUIRED);
      recommendedValue = readBooleanFromConfigOrField(configNode, sourceNode, path, RECOMMENDED);
    } else if (nested) {
      for (LinkedHashMap<String, Object> node : configNode != null ? List.of(configNode, sourceNode)
        : List.of(sourceNode)) {
        YamlKeyTracking.use(node, REQUIRED);
        YamlKeyTracking.use(node, RECOMMENDED);
      }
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
      if (!bound && !ValueConstraintRulesReader.isBoolean(readString(sourceNode, path, DATATYPE).orElse("")))
        throw new ArtifactParseException("Expected xsd:boolean", DATATYPE, path);
      Object value = sourceNode.get(DEFAULT);
      if (sourceNode.containsKey(DEFAULT) && !(value instanceof Boolean))
        throw new ArtifactParseException("Expected a Boolean default", DEFAULT, path);
      return Optional.of(BooleanValueConstraints.create(new org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.BooleanRules(),
        Optional.ofNullable((Boolean)value).map(BooleanDefaultValue::new), requiredValue, recommendedValue, false));
    }
    if (fieldInputType.isDuration()) {
      if (!bound && !ValueConstraintRulesReader.isDuration(readString(sourceNode, path, DATATYPE).orElse("")))
        throw new ArtifactParseException("Expected xsd:duration", DATATYPE, path);
      for (String key : ValueConstraintRulesReader.DURATION_KEYS)
        if (sourceNode.containsKey(key) && sourceNode.get(key) == null)
          throw new ArtifactParseException("Expected a duration rule", key, path);
      if (sourceNode.containsKey(DEFAULT) && sourceNode.get(DEFAULT) == null)
        throw new ArtifactParseException("Expected a duration default", DEFAULT, path);
      return Optional.of(DurationValueConstraints.create(ValueConstraintRulesReader.duration(sourceNode, path),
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
      if (sourceNode.containsKey("timezoneEnabled") || sourceNode.containsKey(TEMPORAL_RULES)) {
        var ui = fieldUi.asTemporalFieldUi();
        TemporalRules rules = new TemporalRules(temporalType.orElse(placeholder), Optional.of(ui.temporalGranularity()),
          readOptionalBoolean(sourceNode, path, "timezoneEnabled"));
        return Optional.of(TemporalValueConstraints.create(rules, temporalDefaultValue, requiredValue, recommendedValue,
          multipleChoice));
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
      List<ValueSetValueConstraint> valueSets = readValueSetValueConstraints(sourceNode, path);
      List<ClassValueConstraint> classes = readClassValueConstraints(sourceNode, path);
      List<BranchValueConstraint> branches = readBranchValueConstraints(sourceNode, path);
      List<ControlledTermValueConstraintsAction> actions = readValueConstraintsActions(sourceNode, path);
      Optional<String> datatype = readString(sourceNode, path, DATATYPE);
      if (datatype.isPresent() && !datatype.get().equals(IRI))
        throw new ArtifactParseException("A controlled-term field's datatype is " + IRI + ", not " + datatype.get(),
          DATATYPE, path);
      Optional<ControlledTermDefaultValue> controlledTermDefaultValue = readControlledTermDefaultValue(sourceNode, path);
      return Optional.of(
        ControlledTermValueConstraints.create(ontologies, valueSets, classes, branches, controlledTermDefaultValue,
          actions, requiredValue, recommendedValue, multipleChoice, readIncludeInactive(sourceNode, path)));
    } else {
      boolean isText = fieldInputType == FieldInputType.TEXTFIELD;
      boolean hasLength = isText || fieldInputType == FieldInputType.TEXTAREA
        || fieldInputType == FieldInputType.EMAIL || fieldInputType == FieldInputType.PHONE_NUMBER;
      boolean isChoice = fieldInputType == FieldInputType.RADIO || fieldInputType == FieldInputType.CHECKBOX
        || fieldInputType == FieldInputType.LIST;
      Optional<Integer> minLength = hasLength ? readInteger(sourceNode, path, MIN_LENGTH) : Optional.empty();
      Optional<Integer> maxLength = hasLength ? readInteger(sourceNode, path, MAX_LENGTH) : Optional.empty();
      Optional<String> regex = isText ? readString(sourceNode, path, REGEX) : Optional.empty();
      List<LiteralValueConstraint> literals = isChoice ? readLiteralValueConstraints(sourceNode, path) : List.of();
      Optional<TextDefaultValue> textDefaultValue = readTextDefaultValue(sourceNode, path);
      return Optional.of(TextValueConstraints.create(minLength, maxLength, textDefaultValue, literals, requiredValue,
        recommendedValue, multipleChoice, regex));
    }
  }


  private String readRequiredString(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey,
    boolean allowEmpty)
  {
    if (!sourceNode.containsKey(fieldKey))
      throw new ArtifactParseException("No field present", fieldKey, path);

    Object rawValue = sourceNode.get(fieldKey);

    if (rawValue == null)
      throw new ArtifactParseException("No value", fieldKey, path);

    if (!(rawValue instanceof String))
      throw new ArtifactParseException("Expecting string value, got " + rawValue.getClass(), fieldKey, path);

    String value = (String)rawValue;

    if (value.isEmpty() && !allowEmpty)
      throw new ArtifactParseException("Expecting non-empty string value", fieldKey, path);

    return value;
  }

  private String readString(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey, String defaultValue)
  {
    Optional<String> optionalString = readString(sourceNode, path, fieldKey, true);

    return optionalString.orElse(defaultValue);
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
      throw new ArtifactParseException("Expecting string value, got " + rawValue.getClass(), fieldKey, path);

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
      return defaultValue;
    }

    if (!(rawValue instanceof Boolean))
      throw new ArtifactParseException("Expecting Boolean value, got " + rawValue.getClass(), fieldKey, path);

    return (Boolean)rawValue;
  }

  private Optional<Boolean> readOptionalBoolean(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    Object rawValue = sourceNode.get(fieldKey);

    if (rawValue == null)
      return Optional.empty();

    if (!(rawValue instanceof Boolean))
      throw new ArtifactParseException("Expecting Boolean value, got " + rawValue.getClass(), fieldKey, path);

    return Optional.of((Boolean)rawValue);
  }

  private List<String> readStringArray(LinkedHashMap<String, Object> sourceNode, String path, String fieldKey)
  {
    Object rawValue = sourceNode.get(fieldKey);
    List<String> stringValues = new ArrayList<>();

    if (rawValue != null) {
      if (rawValue instanceof List<?>) {
        List<?> rawListValues = (List<?>)rawValue;
        Iterator<?> rawListValueIterator = rawListValues.iterator();
        int arrayIndex = 0;
        while (rawListValueIterator.hasNext()) {
          Object rawListValue = rawListValueIterator.next();
          if (rawListValue instanceof String) {
            String stringValue = (String)rawListValue;
            if (!stringValue.isEmpty()) {
              stringValues.add(stringValue);
            } else
              throw new ArtifactParseException("Value in array at index " + arrayIndex + " must be a string", fieldKey,
                path);
            arrayIndex++;
          }
        }
      }
    }
    return stringValues;
  }

  private TemporalGranularity readTemporalGranularity(LinkedHashMap<String, Object> sourceNode, String path,
    String fieldKey)
  {
    String granularityString = readEnumOrString(sourceNode, path, fieldKey)
      .orElseThrow(() -> new ArtifactParseException("No field present", fieldKey, path));

    // A granularity takes exactly the spellings the renderer writes.
    if (!TEMPORAL_GRANULARITIES.contains(granularityString)) {
      List<String> spellings = Arrays.stream(TemporalGranularity.values()).map(TemporalGranularity::getText).toList();
      throw new ArtifactParseException("Invalid granularity \"" + granularityString + "\"; should be "
        + JsonNodeReaders.alternatives(spellings), fieldKey, path);
    }

    return TemporalGranularity.fromString(granularityString);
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
      throw new ArtifactParseException("Invalid field input type " + inputTypeString + " in field " + fieldKey, TYPE,
        path);

    if (inputTypeString.equals(TEXT_FIELD)) return FieldInputType.TEXTFIELD;
    if (inputTypeString.equals(CONTROLLED_TERM_FIELD)) return FieldInputType.TEXTFIELD;
    if (inputTypeString.equals(TEXT_AREA_FIELD)) return FieldInputType.TEXTAREA;
    if (inputTypeString.equals(NUMERIC_FIELD)) return FieldInputType.NUMERIC;
    if (inputTypeString.equals(BOOLEAN_FIELD)) return FieldInputType.BOOLEAN;
    if (inputTypeString.equals("duration-field")) return FieldInputType.DURATION;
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
        throw new ArtifactParseException("Invalid version \"\" in field " + fieldKey, fieldKey, path);
      return Optional.empty();
    }

    if (Version.isValidVersion(versionString.get()))
      return Optional.of(Version.fromString(versionString.get()));
    else
      throw new ArtifactParseException("Invalid version " + versionString.get() + " in field " + fieldKey, fieldKey,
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
          throw new ArtifactParseException("Expecting string or enum value, got " + raw.getClass(), fieldKey, path);
    };
  }

  // A number type and a temporal type match ignoring case, as each enum's fromString does.
  private Optional<XsdNumericDatatype> readNumberType(LinkedHashMap<String, Object> sourceNode, String path,
    String fieldKey)
  {
    Optional<String> numberType = readEnumOrString(sourceNode, path, fieldKey);

    try {
      return numberType.map(XsdNumericDatatype::fromString);
    } catch (IllegalArgumentException e) {
      List<String> spellings = Arrays.stream(XsdNumericDatatype.values()).map(XsdNumericDatatype::getText).toList();
      throw new ArtifactParseException("Invalid number type \"" + numberType.get() + "\"; should be "
        + JsonNodeReaders.alternatives(spellings), fieldKey, path);
    }
  }

  private Optional<XsdTemporalDatatype> readTemporalType(LinkedHashMap<String, Object> sourceNode, String path,
    String fieldKey)
  {
    Optional<String> temporalType = readEnumOrString(sourceNode, path, fieldKey);

    try {
      return temporalType.map(XsdTemporalDatatype::fromString);
    } catch (IllegalArgumentException e) {
      List<String> spellings = Arrays.stream(XsdTemporalDatatype.values()).map(XsdTemporalDatatype::getText).toList();
      throw new ArtifactParseException("Invalid temporal type \"" + temporalType.get() + "\"; should be "
        + JsonNodeReaders.alternatives(spellings), fieldKey, path);
    }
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
      throw new ArtifactParseException("Expecting URI field", fieldKey, path);

    Object rawValue = sourceNode.get(fieldKey);

    if (rawValue == null)
      throw new ArtifactParseException("Expecting URI field", fieldKey, path);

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
          throw new ArtifactParseException("Expecting URI or string value, got " + rawValue.getClass(), fieldKey, path);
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
          throw new ArtifactParseException("Expecting URI or string value, got " + rawValue.getClass(), fieldKey, path);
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
      throw new ArtifactParseException("Invalid offset datetime value " + dateTimeValue + ": " + e.getMessage(),
        fieldKey, path);
    }
  }

  // The type spellings the renderer writes on a values: entry, which are the only ones read.
  private static final Set<String> VALUE_CONSTRAINT_TYPES = Set.of(ONTOLOGY, CLASS, BRANCH, VALUE_SET);

  /**
   * Read each entry of the {@code values:} list at {@code sourceNode}, dispatching to the supplied
   * mapper for entries whose {@code type} discriminator matches {@code typeDiscriminator}. Entries of
   * another kind are skipped: a literal entry carries no {@code type}, and an ontology, class, branch or
   * value-set entry is read by the call for its own kind. A {@code type} other than those four is
   * refused rather than skipped, because skipping it drops the constraint.
   */
  @SuppressWarnings("unchecked")
  private <T> List<T> readValuesEntriesOfType(LinkedHashMap<String, Object> sourceNode, String path,
    String typeDiscriminator, java.util.function.Function<LinkedHashMap<String, Object>, T> mapper)
  {
    Object raw = sourceNode.get(VALUES);
    if (!(raw instanceof List<?>))
      return Collections.emptyList();
    List<T> result = new ArrayList<>();
    for (Object rawEntry : (List<?>) raw) {
      if (!(rawEntry instanceof LinkedHashMap<?, ?>)) continue;
      LinkedHashMap<String, Object> entry = (LinkedHashMap<String, Object>) rawEntry;
      Object t = entry.get(TYPE);
      if (entry.containsKey(TYPE) && !(t instanceof String type && VALUE_CONSTRAINT_TYPES.contains(type)))
        throw new ArtifactParseException("Invalid value constraint type \"" + t + "\"; should be " + ONTOLOGY + ", "
          + CLASS + ", " + BRANCH + " or " + VALUE_SET, TYPE, path);
      if (typeDiscriminator.equals(t))
        result.add(mapper.apply(entry));
    }
    return result;
  }

  private Optional<org.metadatacenter.artifacts.model.core.fields.constraints.ConstraintLinks> readLinks(LinkedHashMap<String, Object> entry, String path) {
    if (!entry.containsKey("links")) return Optional.empty();
    Object links = entry.get("links");
    // Both keys are part of the links vocabulary whether or not this entry states them, as the TypeScript
    // reader reads them; the whole mapping is still validated, so another key is refused.
    if (links instanceof Map<?, ?> stated) {
      stated.get("landingPage");
      stated.get("icon");
    }
    try {
      return Optional.of(org.metadatacenter.artifacts.model.core.fields.constraints.ConstraintLinks.read(
          new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(links)));
    } catch (IllegalArgumentException e) { throw new ArtifactParseException(String.valueOf(e.getMessage()), "links", path); }
  }

  private List<OntologyValueConstraint> readOntologyValueConstraints(LinkedHashMap<String, Object> sourceNode,
    String path)
  {
    return readValuesEntriesOfType(sourceNode, path, ONTOLOGY, entry -> {
      String acronym = readRequiredString(entry, path, SOURCE_ACRONYM, false);
      String name = readRequiredString(entry, path, SOURCE_NAME, false);
      Optional<Integer> numTerms = readInteger(entry, path, TERM_COUNT);
      Optional<URI> uri = readAbsoluteUri(entry, path, SOURCE_URI);
      return new OntologyValueConstraint(uri, acronym, name, numTerms,
        readUri(entry, path, SOURCE_IRI), readString(entry, path, SOURCE_SYSTEM), readVersion(entry, path), readLinks(entry, path),
        readExclusions(entry, path));
    });
  }

  /**
   * Read the per-source exclusion list of an ontology or value-set entry: distinct absolute term IRIs in document
   * order. The key is looked up without tracking, so an entry that omits it asks for the same keys as before.
   */
  private List<URI> readExclusions(LinkedHashMap<String, Object> entry, String path)
  {
    if (!YamlKeyTracking.untracked(() -> entry.containsKey(EXCLUSIONS)))
      return List.of();
    Object value = entry.get(EXCLUSIONS);
    if (!(value instanceof List<?> items) || items.isEmpty())
      throw new ArtifactParseException("Exclusions must be a non-empty list of IRIs", EXCLUSIONS, path);
    List<URI> exclusions = new ArrayList<>();
    for (int i = 0; i < items.size(); i++) {
      if (!(items.get(i) instanceof String text))
        throw new ArtifactParseException("Exclusion at index " + i + " must be an IRI string", EXCLUSIONS, path);
      URI exclusion;
      try {
        exclusion = IriSyntax.absolute(text);
      } catch (URISyntaxException e) {
        throw new ArtifactParseException("Exclusion at index " + i + " must be an absolute IRI", EXCLUSIONS, path);
      }
      if (exclusions.contains(exclusion))
        throw new ArtifactParseException("Exclusion " + exclusion + " is repeated", EXCLUSIONS, path);
      exclusions.add(exclusion);
    }
    return List.copyOf(exclusions);
  }

  private List<ClassValueConstraint> readClassValueConstraints(LinkedHashMap<String, Object> sourceNode, String path)
  {
    return readValuesEntriesOfType(sourceNode, path, CLASS, entry -> {
      String acronym = readRequiredString(entry, path, SOURCE_ACRONYM, false);
      ValueType valueType = readTermType(entry, path, TERM_TYPE);
      String termLabel = readRequiredString(entry, path, TERM_LABEL, false);
      URI uri = readRequiredAbsoluteUri(entry, path, TERM_IRI);
      // A display label of the template's own where the author set one, and the ontology's preferred
      // label otherwise. The model and the JSON Schema carry both either way.
      String displayLabel = readString(entry, path, TERM_DISPLAY_LABEL).orElse(termLabel);
      return new ClassValueConstraint(uri, acronym, displayLabel, termLabel, valueType,
        readUri(entry, path, SOURCE_IRI), readString(entry, path, SOURCE_SYSTEM), readVersion(entry, path), readLinks(entry, path));
    });
  }

  private List<ValueSetValueConstraint> readValueSetValueConstraints(LinkedHashMap<String, Object> sourceNode,
    String path)
  {
    return readValuesEntriesOfType(sourceNode, path, VALUE_SET, entry -> {
      String acronym = readRequiredString(entry, path, SOURCE_ACRONYM, false);
      String name = readRequiredString(entry, path, TERM_BASE_LABEL, false);
      URI uri = readRequiredAbsoluteUri(entry, path, TERM_BASE_IRI);
      Optional<Integer> numTerms = readInteger(entry, path, TERM_COUNT);
      return new ValueSetValueConstraint(uri, acronym, name, numTerms,
        readUri(entry, path, SOURCE_IRI), readString(entry, path, SOURCE_SYSTEM), readVersion(entry, path), readLinks(entry, path),
        readExclusions(entry, path));
    });
  }

  private List<BranchValueConstraint> readBranchValueConstraints(LinkedHashMap<String, Object> sourceNode, String path)
  {
    return readValuesEntriesOfType(sourceNode, path, BRANCH, entry -> {
      String ontologyName = readRequiredString(entry, path, SOURCE_NAME, false);
      String acronym = readRequiredString(entry, path, SOURCE_ACRONYM, false);
      String termLabel = readRequiredString(entry, path, TERM_BASE_LABEL, false);
      URI uri = readRequiredAbsoluteUri(entry, path, TERM_BASE_IRI);
      Optional<Integer> maxDepth = readInteger(entry, path, TERM_MAX_DEPTH);
      return new BranchValueConstraint(uri, ontologyName, acronym, termLabel, maxDepth.orElse(0),
        readUri(entry, path, SOURCE_IRI), readString(entry, path, SOURCE_SYSTEM), readVersion(entry, path), readLinks(entry, path),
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

  /** Reads the version triple: absent or a plain string ({@code latest}) ⇒ latest (empty); a map ⇒ a
   *  pinned {@link VersionSpec} (its {@code id} required, and neither empty nor blank). Mirrors the JSON
   *  reader. */
  private Optional<VersionSpec> readVersion(LinkedHashMap<String, Object> entry, String path)
  {
    Object v = entry.get(VERSION);
    if (!(v instanceof LinkedHashMap)) {
      return Optional.empty(); // absent, or the "latest" string
    }
    @SuppressWarnings("unchecked")
    LinkedHashMap<String, Object> versionMap = (LinkedHashMap<String, Object>) v;
    String versionPath = below(path, VERSION);
    String id = readRequiredString(versionMap, versionPath, VERSION_ID, false);
    if (TextPolicy.isBlank(id))
      throw new ArtifactParseException("A version id must not be blank", VERSION_ID, versionPath);
    Optional<String> effectiveDate = readString(versionMap, versionPath, VERSION_EFFECTIVE_DATE);
    Optional<String> declaredVersion = readString(versionMap, versionPath, VERSION_DECLARED_VERSION);
    return Optional.of(new VersionSpec(id, effectiveDate, declaredVersion));
  }

  /**
   * Literal entries don't have a {@code type:} discriminator; they're distinguished by carrying
   * a {@code literal:} key.
   */
  @SuppressWarnings("unchecked")
  private List<LiteralValueConstraint> readLiteralValueConstraints(LinkedHashMap<String, Object> sourceNode,
    String path)
  {
    Object raw = sourceNode.get(VALUES);
    if (!(raw instanceof List<?>))
      return Collections.emptyList();
    List<LiteralValueConstraint> result = new ArrayList<>();
    for (Object rawEntry : (List<?>) raw) {
      if (!(rawEntry instanceof LinkedHashMap<?, ?>)) continue;
      LinkedHashMap<String, Object> entry = (LinkedHashMap<String, Object>) rawEntry;
      if (entry.containsKey(LITERAL)) {
        String label = readRequiredString(entry, path, LITERAL, false);
        result.add(entry.containsKey(SELECTED_BY_DEFAULT)
          ? new LiteralValueConstraint(label, readBoolean(entry, path, SELECTED_BY_DEFAULT, false))
          : new LiteralValueConstraint(label));
      }
    }
    return result;
  }

  @SuppressWarnings("unchecked")
  private List<ControlledTermValueConstraintsAction> readValueConstraintsActions(
    LinkedHashMap<String, Object> sourceNode, String path)
  {
    Object raw = sourceNode.get(ACTIONS);
    if (!(raw instanceof List<?>))
      return Collections.emptyList();
    List<ControlledTermValueConstraintsAction> result = new ArrayList<>();
    for (Object rawEntry : (List<?>) raw) {
      if (!(rawEntry instanceof LinkedHashMap<?, ?>)) continue;
      LinkedHashMap<String, Object> entry = (LinkedHashMap<String, Object>) rawEntry;

      ValueConstraintsActionType actionType = readActionType(entry, path);
      Optional<Integer> to = readInteger(entry, path, ACTION_TO);
      URI termIri = readRequiredAbsoluteUri(entry, path, TERM_IRI);
      // Not an identifier: the legacy editor writes "template" here for one of the template's own classes.
      // The meta-schema requires it, so an action that leaves it out is refused, as the TypeScript reader
      // refuses it, rather than read into a field the validator rejects.
      Optional<URI> sourceIri = Optional.of(readRequiredUri(entry, path, SOURCE_IRI));
      String sourceAcronym = readRequiredString(entry, path, SOURCE_ACRONYM, false);
      ValueType valueType = readTermType(entry, path, TYPE);

      result.add(new ControlledTermValueConstraintsAction(termIri, sourceAcronym, valueType, actionType, sourceIri, to));
    }
    return result;
  }

  // A term's type and an action take exactly the spellings the renderer writes. A case variant is
  // refused too, as the TypeScript YAML reader refuses it.
  private ValueType readTermType(LinkedHashMap<String, Object> entry, String path, String fieldKey)
  {
    String termType = readRequiredString(entry, path, fieldKey, false);

    if (termType.equals(CLASS))
      return ValueType.ONTOLOGY_CLASS;
    else if (termType.equals(VALUE))
      return ValueType.VALUE;
    else
      throw new ArtifactParseException(
        "Invalid term type \"" + termType + "\"; should be " + CLASS + " or " + VALUE, fieldKey, path);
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
    return raw.map(TextDefaultValue::new);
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
          "default for numeric field is not a valid number: '" + text + "'", DEFAULT, path);
      }
      return Optional.of(new NumericDefaultValue(parsed));
    }
    throw new ArtifactParseException(
      "default for numeric field must be a number or numeric string, got " + raw.getClass().getSimpleName(),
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
    return raw.map(TemporalDefaultValue::new);
  }

  /**
   * The controlled-term default is a map with {@code value:} (an IRI) and {@code label:} keys.
   */
  private Optional<ControlledTermDefaultValue> readControlledTermDefaultValue(
    LinkedHashMap<String, Object> sourceNode, String path)
  {
    LinkedHashMap<String, Object> defaultNode = readChildNode(sourceNode, path, DEFAULT);
    if (defaultNode == null)
      return Optional.empty();
    URI uri = readRequiredAbsoluteUri(defaultNode, path, DEFAULT_VALUE);
    String label = readRequiredString(defaultNode, path, DEFAULT_LABEL, false);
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
      throw new ArtifactParseException("Expected map value, got " + raw.getClass(), fieldKey, path);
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
      throw new ArtifactParseException("Expected list value for children", CHILDREN, path);

    for (Object rawChild : (List<?>) raw) {
      if (!(rawChild instanceof LinkedHashMap<?, ?>))
        throw new ArtifactParseException("Expected map value in children list", CHILDREN, path);
      LinkedHashMap<String, Object> childNode = (LinkedHashMap<String, Object>) rawChild;

      String childKey = readRequiredString(childNode, path, KEY, false);
      if (TEMPLATE_INSTANCE_ARTIFACT_KEYWORDS.contains(childKey)
          || FIELD_INSTANCE_ARTIFACT_KEYWORDS.contains(childKey)
          || ELEMENT_INSTANCE_ARTIFACT_KEYWORDS.contains(childKey)) {
        throw new ArtifactParseException("Child schema uses a reserved instance property name", childKey,
            path + "/children/" + childKey);
      }
      String childType = readRequiredString(childNode, path, TYPE, false);
      String childPath = below(path, childKey);

      // Read override-label / override-description from the child's configuration block if present;
      // otherwise default to the child's own name / description.
      LinkedHashMap<String, Object> childConfig = readChildNode(childNode, childPath, CONFIGURATION);
      String overrideLabel = childConfig != null
        ? readString(childConfig, childPath, OVERRIDE_LABEL).orElse(null)
        : null;
      String overrideDescription = childConfig != null
        ? readString(childConfig, childPath, OVERRIDE_DESCRIPTION).orElse(null)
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
