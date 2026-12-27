package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.SchemaExtensions;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintArtifact;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFailure;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules;
import org.metadatacenter.artifacts.model.core.LiteralAnnotationValue;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;

/**
 * Reads a standalone value constraint from its JSON form.
 *
 * <p>The document carries a field's JSON-LD metadata, {@code schema:schemaVersion} {@code 1.7.0} and a
 * {@code _valueConstraints} object holding the datatype and rule keys, spelled as in the YAML form. It has none
 * of a field's JSON Schema keys, so {@code properties}, {@code required} and {@code _ui} are refused. Every other
 * key outside the metadata vocabulary is refused too.
 */
public final class JsonValueConstraintReader
{
  private static final ObjectMapper MAPPER = new ObjectMapper()
    .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
  private static final String VALUE_CONSTRAINTS = "_valueConstraints";

  /** Each JSON metadata key and the YAML key that states the same thing. */
  private static final Map<String, String> METADATA_KEYS = metadataKeys();
  private static final Set<String> FIELD_SCHEMA_KEYS = Set.of("_ui", "properties", "required", "type", "title",
    "description", "additionalProperties", "$schema", "items", "minItems", "maxItems",
    ValueConstraintModel.JSON_VALUE_CONSTRAINT_REF);

  private static Map<String, String> metadataKeys()
  {
    LinkedHashMap<String, String> keys = new LinkedHashMap<>();
    keys.put("schema:name", "name");
    keys.put("schema:description", "description");
    keys.put("schema:identifier", "identifier");
    keys.put("pav:version", "version");
    keys.put("bibo:status", "status");
    keys.put("pav:previousVersion", "previousVersion");
    keys.put("pav:derivedFrom", "derivedFrom");
    keys.put("pav:createdOn", "createdOn");
    keys.put("pav:createdBy", "createdBy");
    keys.put("pav:lastUpdatedOn", "modifiedOn");
    keys.put("oslc:modifiedBy", "modifiedBy");
    keys.put("skos:prefLabel", "prefLabel");
    keys.put("skos:altLabel", "altLabels");
    keys.put("_annotations", "annotations");
    return keys;
  }

  public ValueConstraintArtifact readValueConstraintArtifact(ObjectNode source)
  {
    Objects.requireNonNull(source, "source");
    String path = "/";
    checkType(source, path);
    checkModelVersion(source, path);

    LinkedHashMap<String, Object> metadata = new LinkedHashMap<>();
    metadata.put("type", "text-field");
    Iterator<Map.Entry<String, JsonNode>> entries = source.fields();
    while (entries.hasNext()) {
      Map.Entry<String, JsonNode> entry = entries.next();
      String key = entry.getKey();
      JsonNode value = entry.getValue();
      if (Set.of("@id", "@type", "@context", "schema:schemaVersion", VALUE_CONSTRAINTS).contains(key))
        continue;
      if (METADATA_KEYS.containsKey(key)) {
        // An empty JSON annotation map denotes absence. An explicit empty YAML mapping is invalid.
        if (key.equals("_annotations") && value.isObject() && value.isEmpty()) continue;
        if (!value.isNull() || key.equals("_annotations"))
          metadata.put(METADATA_KEYS.get(key), yamlValue(key, value, path));
      } else if (FIELD_SCHEMA_KEYS.contains(key))
        throw new ValueConstraintParseException(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY,
          "\"" + key + "\" belongs to a field; a value constraint has no JSON Schema of its own", key, path);
      else
        throw new ValueConstraintParseException(ValueConstraintFailure.UNKNOWN_KEY,
          "unknown key; it is not part of a value constraint", key, path);
    }
    Optional<String> language = readLanguage(source, path);
    language.ifPresent(tag -> metadata.put("language", tag));

    Optional<URI> jsonLdId = readId(source, path);
    JsonNode rulesNode = source.get(VALUE_CONSTRAINTS);
    if (rulesNode == null || !rulesNode.isObject())
      throw new ValueConstraintParseException(ValueConstraintFailure.MISSING_DATATYPE,
        "a value constraint states its rules in a " + VALUE_CONSTRAINTS + " object", VALUE_CONSTRAINTS, path);
    Map<String, Object> rules = MAPPER.convertValue(rulesNode, new TypeReference<LinkedHashMap<String, Object>>() {});
    ValueConstraintRules valueConstraintRules = ValueConstraintRulesReader.read(rules, "/" + VALUE_CONSTRAINTS + "/");

    FieldSchemaArtifact envelope;
    try {
      envelope = new YamlArtifactReader(true).readFieldSchemaArtifact(metadata);
    } catch (ArtifactParseException e) {
      throw new ArtifactParseException(e.getParseErrorMessage(), jsonKey(e.getFieldKey()), path);
    }
    return YamlValueConstraintReader.assemble(jsonLdId, envelope.withExtensions(readPrefixes(source, path)),
      valueConstraintRules, path);
  }

  /** Preserve user namespaces, never allowing an input prefix to replace a CEDAR vocabulary. */
  private static SchemaExtensions readPrefixes(ObjectNode source, String path)
  {
    String contextPath = path + "@context";
    source.path("@context").fields().forEachRemaining(entry -> {
      String key = entry.getKey();
      URI vocabulary = FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS.get(key);
      if (vocabulary != null) {
        if (!vocabulary.toString().equals(entry.getValue().textValue()))
          throw new ArtifactParseException("Cannot redefine a CEDAR prefix", key, contextPath);
      } else if (key.equals("_annotations")) {
        // The annotations container nests into the constraint; it maps to no IRI and to no other keyword.
        if (!"@nest".equals(entry.getValue().textValue()))
          throw new ArtifactParseException("_annotations must map to @nest", key, contextPath);
      } else if (!key.contains(":") && !key.equals("@language")
        && (!SchemaExtensions.isExtensionPrefix(key) || !entry.getValue().isTextual()))
        throw new ArtifactParseException("Invalid context prefix", key, contextPath);
    });
    try {
      return SchemaExtensionReader.json(source);
    } catch (IllegalArgumentException e) {
      throw new ArtifactParseException(String.valueOf(e.getMessage()), "@context", path);
    }
  }

  private static void checkType(ObjectNode source, String path)
  {
    JsonNode type = source.get("@type");
    boolean matches = type != null && (type.isTextual() && type.textValue().equals(ValueConstraintModel.JSON_LD_TYPE_IRI)
      || type.isArray() && type.size() == 1 && type.get(0).isTextual()
      && type.get(0).textValue().equals(ValueConstraintModel.JSON_LD_TYPE_IRI));
    if (!matches)
      throw new ArtifactParseException("A value constraint's @type is " + ValueConstraintModel.JSON_LD_TYPE_IRI, "@type",
        path);
  }

  private static void checkModelVersion(ObjectNode source, String path)
  {
    JsonNode raw = source.get("schema:schemaVersion");
    if (raw == null || !raw.isTextual() || !Version.isValidVersion(raw.textValue()))
      throw new ArtifactParseException("Expecting model version " + ValueConstraintModel.EXTENDED_MODEL_VERSION,
        "schema:schemaVersion", path);
    Version declared = Version.fromString(raw.textValue());
    if (!declared.equals(ValueConstraintModel.EXTENDED_MODEL_VERSION))
      throw new ValueConstraintParseException(ValueConstraintFailure.MODEL_VERSION_CONFLICT,
        "a value constraint is written against model version " + ValueConstraintModel.EXTENDED_MODEL_VERSION + ", not "
          + declared, "schema:schemaVersion", path);
  }

  private static Optional<String> readLanguage(ObjectNode source, String path)
  {
    JsonNode context = source.get("@context");
    if (context == null || !context.isObject())
      throw new ArtifactParseException("A value constraint has a JSON-LD @context object", "@context", path);
    JsonNode language = context.get("@language");
    if (language == null || language.isNull())
      return Optional.empty();
    if (!language.isTextual())
      throw new ArtifactParseException("@language is a language tag", "@language", path + "@context");
    return Optional.of(language.textValue());
  }

  private static Optional<URI> readId(ObjectNode source, String path)
  {
    JsonNode raw = source.get("@id");
    if (raw == null || raw.isNull())
      return Optional.empty();
    if (!raw.isTextual() || raw.textValue().isBlank())
      throw new ArtifactParseException("Expecting an IRI string", "@id", path);
    URI id;
    try {
      id = IriSyntax.absolute(raw.textValue());
    } catch (URISyntaxException e) {
      throw new ArtifactParseException("Invalid URI " + raw.textValue() + "; an identifier must be an absolute IRI",
        "@id", path);
    }
    if (!ValueConstraintReference.isValueConstraintIri(id))
      throw new ValueConstraintParseException(ValueConstraintFailure.WRONG_REFERENCE_KIND,
        "a value constraint's IRI identifies a value-constraint revision, not " + id, "@id", path);
    return Optional.of(id);
  }

  /** The YAML spelling of a JSON metadata value. */
  private static Object yamlValue(String key, JsonNode value, String path)
  {
    if (key.equals("bibo:status")) {
      if (!value.isTextual() || !value.textValue().startsWith("bibo:"))
        throw new ArtifactParseException("Invalid status " + value, key, path);
      return value.textValue().substring("bibo:".length());
    }
    if (key.equals("_annotations")) {
      if (!value.isObject())
        throw new ArtifactParseException("Annotations are an object", key, path);
      LinkedHashMap<String, Object> annotations = new LinkedHashMap<>();
      value.fields().forEachRemaining(annotation -> {
        var body = JsonNodeReaders.readAnnotationValue(annotation.getKey(), annotation.getValue(), path + key);
        LinkedHashMap<String, Object> yamlBody = new LinkedHashMap<>();
        yamlBody.put(body instanceof LiteralAnnotationValue ? "value" : "id", body.getValue().toString());
        annotations.put(annotation.getKey(), yamlBody);
      });
      return annotations;
    }
    return MAPPER.convertValue(value, Object.class);
  }

  private static String jsonKey(String yamlKey)
  {
    for (Map.Entry<String, String> entry : METADATA_KEYS.entrySet())
      if (entry.getValue().equals(yamlKey))
        return entry.getKey();
    return yamlKey;
  }
}
