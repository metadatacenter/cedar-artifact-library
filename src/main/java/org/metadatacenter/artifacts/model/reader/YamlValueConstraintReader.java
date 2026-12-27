package org.metadatacenter.artifacts.model.reader;

import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintArtifact;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintException;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFailure;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules;
import org.metadatacenter.model.validation.AnnotationPolicy;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ALT_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ANNOTATIONS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CREATED_BY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CREATED_ON;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DERIVED_FROM;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DESCRIPTION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ID;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.IDENTIFIER;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.INPUT_TIME_ZONE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.LANGUAGE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MODEL_VERSION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MODIFIED_BY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MODIFIED_ON;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.NAME;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PREF_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PREVIOUS_VERSION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.STATUS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TYPE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VERSION;

/**
 * Reads a standalone value constraint from its YAML form.
 *
 * <p>The document states {@code type: value-constraint}, the metadata a field states about itself, a
 * {@code datatype} and that datatype's rule keys. The metadata keys are read exactly as a field's are, so their
 * spelling, defaults and checks match. A top-level document with no version or status is a draft at
 * {@code 0.0.1}, as a field is.
 *
 * <p>A full document states {@code modelVersion: 1.7.0}. The compact and minimal forms leave it out, and a reader
 * constructed for compact forms accepts a document without it.
 */
public final class YamlValueConstraintReader
{
  /** The keys a value constraint shares with a field's own metadata. */
  private static final Set<String> METADATA_KEYS = Set.of(NAME, DESCRIPTION, IDENTIFIER, LANGUAGE, STATUS, VERSION,
    PREVIOUS_VERSION, DERIVED_FROM, CREATED_BY, CREATED_ON, MODIFIED_BY, MODIFIED_ON, PREF_LABEL, ALT_LABEL,
    ANNOTATIONS, "extensions");
  private static final Set<String> REJECTED_TYPE_ALIASES = Set.of("value-domain", "valueDomain");

  private final boolean isCompact;

  public YamlValueConstraintReader()
  {
    this(false);
  }

  /** @param isCompact when {@code true}, accept the compact and minimal forms, which omit {@code modelVersion} */
  public YamlValueConstraintReader(boolean isCompact)
  {
    this.isCompact = isCompact;
  }

  public ValueConstraintArtifact readValueConstraintArtifact(Map<String, Object> source)
  {
    Objects.requireNonNull(source, "source");
    String path = "/";
    Object type = source.get(TYPE);
    if (!(type instanceof String typeName))
      throw new ArtifactParseException("No value constraint type; should be " + ValueConstraintModel.TYPE, TYPE, path);
    if (REJECTED_TYPE_ALIASES.contains(typeName))
      throw new ValueConstraintParseException(ValueConstraintFailure.REJECTED_ALIAS,
        "\"" + typeName + "\" is not part of the value-constraint grammar; should be " + ValueConstraintModel.TYPE,
        TYPE, path);
    if (!typeName.equals(ValueConstraintModel.TYPE))
      throw new ArtifactParseException("invalid artifact type " + typeName + "; should be " + ValueConstraintModel.TYPE,
        TYPE, path);
    checkModelVersion(source, path);

    LinkedHashMap<String, Object> metadata = new LinkedHashMap<>();
    metadata.put(TYPE, "text-field");
    LinkedHashMap<String, Object> rules = new LinkedHashMap<>();
    for (Map.Entry<String, Object> entry : source.entrySet()) {
      String key = entry.getKey();
      if (key.equals(TYPE) || key.equals(MODEL_VERSION) || key.equals(ID))
        continue;
      if (key.equals(ANNOTATIONS) && entry.getValue() instanceof Map<?, ?> annotations)
        for (Object annotationName : annotations.keySet())
          requireAnnotationIri(annotationName, path);
      if (METADATA_KEYS.contains(key))
        metadata.put(key, entry.getValue());
      else
        rules.put(key, entry.getValue());
    }

    // The legacy spelling is a YAML alias only for a clock-bearing temporal definition.
    if (rules.containsKey(INPUT_TIME_ZONE) && rules.containsKey("granularity")
      && ("xsd:time".equals(rules.get("datatype")) || "xsd:dateTime".equals(rules.get("datatype")))) {
      Object alias = rules.remove(INPUT_TIME_ZONE);
      if (rules.containsKey("timezoneEnabled") && !Objects.equals(alias, rules.get("timezoneEnabled")))
        throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
          "Conflicting /inputTimeZone and /timezoneEnabled", INPUT_TIME_ZONE, path);
      rules.put("timezoneEnabled", alias);
    }
    Optional<URI> jsonLdId = readId(source, path);
    ValueConstraintRules valueConstraintRules = ValueConstraintRulesReader.read(rules, path);
    try {
      FieldSchemaArtifact envelope = new YamlArtifactReader(true).readFieldSchemaArtifact(metadata);
      return assemble(jsonLdId, envelope, valueConstraintRules, path);
    } catch (IllegalArgumentException e) {
      throw new ArtifactParseException(String.valueOf(e.getMessage()), "extensions", path);
    }
  }

  private void checkModelVersion(Map<String, Object> source, String path)
  {
    if (!source.containsKey(MODEL_VERSION)) {
      if (isCompact)
        return;
      throw new ArtifactParseException("No model version; a value constraint states " + ValueConstraintModel.EXTENDED_MODEL_VERSION,
        MODEL_VERSION, path);
    }
    Object raw = source.get(MODEL_VERSION);
    if (!(raw instanceof String text) || !Version.isValidVersion(text))
      throw new ArtifactParseException("Invalid version " + raw, MODEL_VERSION, path);
    Version declared = Version.fromString(text);
    if (!declared.equals(ValueConstraintModel.EXTENDED_MODEL_VERSION))
      throw new ValueConstraintParseException(ValueConstraintFailure.MODEL_VERSION_CONFLICT,
        "a value constraint is written against model version " + ValueConstraintModel.EXTENDED_MODEL_VERSION + ", not "
          + declared, MODEL_VERSION, path);
  }

  /** An annotation is keyed by its predicate's absolute IRI, as on every other artifact. */
  private static void requireAnnotationIri(Object annotationName, String path)
  {
    if (!(annotationName instanceof String name) || !AnnotationPolicy.isValidKey(name)) {
      throw new ArtifactParseException("An annotation key must be an absolute IRI", String.valueOf(annotationName),
        path + ANNOTATIONS);
    }
  }

  private static Optional<URI> readId(Map<String, Object> source, String path)
  {
    if (!source.containsKey(ID))
      return Optional.empty();
    Object raw = source.get(ID);
    if (!(raw instanceof String text) || text.isBlank())
      throw new ArtifactParseException("Expecting an IRI string", ID, path);
    URI id;
    try {
      id = IriSyntax.absolute(text);
    } catch (URISyntaxException e) {
      throw new ArtifactParseException("Invalid URI " + text + "; an identifier must be an absolute IRI", ID, path);
    }
    if (!ValueConstraintReference.isValueConstraintIri(id))
      throw new ValueConstraintParseException(ValueConstraintFailure.WRONG_REFERENCE_KIND,
        "a value constraint's IRI identifies a value-constraint revision, not " + id, ID, path);
    return Optional.of(id);
  }

  /** The value constraint holding a field's metadata and the rules, with a model refusal reported as a parse one. */
  static ValueConstraintArtifact assemble(Optional<URI> jsonLdId, FieldSchemaArtifact envelope,
    ValueConstraintRules rules, String path)
  {
    try {
      return new ValueConstraintArtifact(jsonLdId, envelope.name(), envelope.description(), envelope.identifier(),
        envelope.language(), envelope.version(), envelope.status(), envelope.previousVersion(),
        envelope.derivedFrom(), envelope.createdBy(), envelope.modifiedBy(), envelope.createdOn(),
        envelope.lastUpdatedOn(), envelope.preferredLabel(), List.copyOf(envelope.alternateLabels()),
        envelope.annotations(), rules, envelope.extensions());
    } catch (ValueConstraintException e) {
      throw new ValueConstraintParseException(e.failure(), e.detail(), "", e.path());
    } catch (IllegalArgumentException e) {
      throw new ArtifactParseException(String.valueOf(e.getMessage()), "", path);
    }
  }
}
