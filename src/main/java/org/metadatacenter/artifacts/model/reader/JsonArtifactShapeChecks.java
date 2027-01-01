package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.Version;

import java.util.Optional;
import org.metadatacenter.model.ModelNodeNames;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.metadatacenter.artifacts.model.reader.JsonArtifactShapeChecks.*;
import static org.metadatacenter.artifacts.model.reader.JsonNodeReaders.*;
import static org.metadatacenter.artifacts.model.reader.JsonValueConstraintsReader.*;
import static org.metadatacenter.model.ModelNodeNames.*;
import static org.metadatacenter.model.ModelNodeValues.XSD_STRING;

final class JsonArtifactShapeChecks {
  private JsonArtifactShapeChecks() {}

  private static final Version MODEL_VERSION = Version.fromString(ModelNodeNames.MODEL_VERSION);
  private static final String JSON_SCHEMA_SCHEMA_URI = JSON_SCHEMA_SCHEMA_IRI;

  /** The entries the meta-schemas define for the {@code @context} of each kind of schema artifact. */
  private static final Map<String, JsonNode> PARENT_CONTEXT =
      contextEntries(PARENT_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS, metadataTerms());
  private static final Map<String, JsonNode> FIELD_CONTEXT =
      contextEntries(FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS, fieldMetadataTerms());
  private static final Map<String, JsonNode> STATIC_FIELD_CONTEXT =
      contextEntries(STATIC_FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS, Map.of());

  private static Map<String, String> metadataTerms() {
    Map<String, String> terms = new LinkedHashMap<>();
    terms.put(SCHEMA_ORG_NAME, XSD_STRING);
    terms.put(SCHEMA_ORG_DESCRIPTION, XSD_STRING);
    terms.put(PAV_CREATED_ON, XSD_DATETIME);
    terms.put(PAV_CREATED_BY, JSON_LD_ID);
    terms.put(PAV_LAST_UPDATED_ON, XSD_DATETIME);
    terms.put(OSLC_MODIFIED_BY, JSON_LD_ID);
    return terms;
  }

  private static Map<String, String> fieldMetadataTerms() {
    Map<String, String> terms = metadataTerms();
    terms.put(SKOS_PREFLABEL, XSD_STRING);
    terms.put(SKOS_ALTLABEL, XSD_STRING);
    return terms;
  }

  private static Map<String, JsonNode> contextEntries(Map<String, URI> prefixes, Map<String, String> terms) {
    JsonNodeFactory nodes = JsonNodeFactory.instance;
    Map<String, JsonNode> entries = new LinkedHashMap<>();
    prefixes.forEach((prefix, iri) -> entries.put(prefix, nodes.textNode(iri.toString())));
    terms.forEach((term, type) -> entries.put(term, nodes.objectNode().put(JSON_LD_TYPE, type)));
    return entries;
  }

  static void checkSchemaArtifactJsonLdType(List<URI> schemaArtifactJsonLdTypes, String path) {
    if (schemaArtifactJsonLdTypes.isEmpty()) {
      throw new ArtifactParseException("Unknown object - must be a JSON-LD type or array of types", JSON_LD_TYPE, path);
    }

    if (schemaArtifactJsonLdTypes.size() != 1) {
      throw new ArtifactParseException(
          "Expecting single JSON-LD @type field for schema artifact, got " + schemaArtifactJsonLdTypes.size(),
          JSON_LD_TYPE, path);
    }

    URI schemaArtifactJsonLdType = schemaArtifactJsonLdTypes.get(0);

    if (!SCHEMA_ARTIFACT_TYPE_IRIS.contains(schemaArtifactJsonLdType.toString())) {
      throw new ArtifactParseException("Unexpected schema artifact JSON-LD @type " + schemaArtifactJsonLdType,
          JSON_LD_TYPE, path);
    }
  }


  static void checkTemplateSchemaArtifactJsonLdType(List<URI> schemaArtifactJsonLdTypes, String path) {
    checkSchemaArtifactJsonLdType(schemaArtifactJsonLdTypes, path);

    URI schemaArtifactJsonLdType = schemaArtifactJsonLdTypes.get(0);

    if (!schemaArtifactJsonLdType.toString().equals(TEMPLATE_SCHEMA_ARTIFACT_TYPE_IRI)) {
      throw new ArtifactParseException("Unexpected template schema artifact JSON-LD @type " + schemaArtifactJsonLdType,
          JSON_LD_TYPE, path);
    }
  }


  static void checkElementSchemaArtifactJsonLdType(List<URI> schemaArtifactJsonLdTypes, String path) {
    checkSchemaArtifactJsonLdType(schemaArtifactJsonLdTypes, path);

    URI schemaArtifactJsonLdType = schemaArtifactJsonLdTypes.get(0);

    if (!schemaArtifactJsonLdType.toString().equals(ELEMENT_SCHEMA_ARTIFACT_TYPE_IRI)) {
      throw new ArtifactParseException("Unexpected element schema artifact JSON-LD @type " + schemaArtifactJsonLdType,
          JSON_LD_TYPE, path);
    }
  }


  static void checkFieldSchemaArtifactJsonLdType(List<URI> schemaArtifactJsonLdTypes, String path) {
    checkSchemaArtifactJsonLdType(schemaArtifactJsonLdTypes, path);

    URI schemaArtifactJsonLdType = schemaArtifactJsonLdTypes.get(0);

    if (!schemaArtifactJsonLdType.toString().equals(FIELD_SCHEMA_ARTIFACT_TYPE_IRI)
        && !schemaArtifactJsonLdType.toString().equals(STATIC_FIELD_SCHEMA_ARTIFACT_TYPE_IRI)) {
      throw new ArtifactParseException("Unexpected field schema artifact JSON-LD @type " + schemaArtifactJsonLdType,
          JSON_LD_TYPE, path);
    }
  }


  /** Refuses a template or an element whose {@code @context} leaves out, changes or adds an entry. */
  static void checkParentSchemaArtifactContext(ObjectNode sourceNode, String path) {
    checkContextEntries(sourceNode, path, PARENT_CONTEXT, false);
  }


  /**
   * Refuses a field whose {@code @context} leaves out, changes or adds an entry. The meta-schemas let a field leave out
   * {@code bibo}, and let a static field leave out the whole {@code @context}.
   */
  static void checkFieldSchemaArtifactContext(ObjectNode sourceNode, List<URI> jsonLdTypes, String path) {
    if (!jsonLdTypes.get(0).toString().equals(STATIC_FIELD_SCHEMA_ARTIFACT_TYPE_IRI))
      checkContextEntries(sourceNode, path, FIELD_CONTEXT, true);
    else if (sourceNode.has(JSON_LD_CONTEXT))
      checkContextEntries(sourceNode, path, STATIC_FIELD_CONTEXT, true);
  }


  /** Holds a value constraint's {@code @context} to the entries of a field's. */
  static void checkValueConstraintContext(ObjectNode sourceNode, String path) {
    checkContextEntries(sourceNode, path, FIELD_CONTEXT, true);
  }


  private static void checkContextEntries(ObjectNode sourceNode, String path, Map<String, JsonNode> entries,
                                          boolean biboOptional) {
    JsonNode context = sourceNode.path(JSON_LD_CONTEXT);
    String contextPath = (path.endsWith("/") ? path : path + "/") + JSON_LD_CONTEXT;
    entries.forEach((key, expected) -> {
      JsonNode stated = context.get(key);
      if (stated == null && biboOptional && key.equals(BIBO)) return;
      if (!expected.equals(stated))
        throw new ArtifactParseException("The @context must map " + key + " to " + expected + ", "
            + (stated == null ? "which it leaves out" : "not " + stated), key, contextPath);
    });
    context.fieldNames().forEachRemaining(key -> {
      if (!entries.containsKey(key) && !key.equals(JSON_LD_LANGUAGE) && !key.equals(ANNOTATIONS))
        throw new ArtifactParseException("The @context can state no further entry", key, contextPath);
    });
  }


  static void checkArtifactJsonSchemaSchemaUri(ObjectNode sourceNode, String path) {
    checkArtifactJsonSchemaSchemaUri(sourceNode, path, true);
  }


  static void checkArtifactJsonSchemaSchemaUri(ObjectNode sourceNode, String path, boolean required) {
    if (!required && !sourceNode.has(JSON_SCHEMA_SCHEMA)) {
      return;
    }

    String artifactJsonSchemaSchemaUri = readRequiredString(sourceNode, path, JSON_SCHEMA_SCHEMA);

    if (!artifactJsonSchemaSchemaUri.equals(JSON_SCHEMA_SCHEMA_URI)) {
      throw new ArtifactParseException("Expecting " + JSON_SCHEMA_SCHEMA_URI + ", got " + artifactJsonSchemaSchemaUri,
          JSON_SCHEMA_SCHEMA, path);
    }
  }


  static void checkArtifactJsonSchemaType(ObjectNode sourceNode, String path, String expectedJsonSchemaType) {
    String jsonSchemaType = readRequiredString(sourceNode, path, JSON_SCHEMA_TYPE);

    if (!jsonSchemaType.equals(expectedJsonSchemaType)) {
      throw new ArtifactParseException(
          "Expecting artifact JSON Schema type " + expectedJsonSchemaType + ", got " + jsonSchemaType, JSON_SCHEMA_TYPE,
          path);
    }
  }


  /**
   * Refuses an artifact that does not declare the model this library implements.
   *
   * <p>An artifact's {@code schema:schemaVersion} asserts which model it conforms to, so reading one
   * that names another model, or names none, is reading a document this library cannot speak for.
   * Absence is the harder half and refused on the same terms: an artifact that never declared a
   * version is not thereby conformant.
   *
   * <p>The comparison was disabled for years because enabling it would have refused stored
   * artifacts written against an earlier model. That is no longer so. A walk of every schema
   * artifact a deployment serves found {@code schema:schemaVersion} declared on all of them and
   * holding one value throughout, the current one, so nothing is taken out of reach by asking.
   */
  static Version checkSchemaArtifactModelVersion(ObjectNode sourceNode, String path) {
    Optional<Version> artifactModelVersion = readModelVersion(sourceNode, path);

    // A version the reader knows. Whether it is the one the artifact's content requires, 1.7.0 for an artifact
    // holding a value-constraint binding and the long-standing version otherwise, is checked once it is read.
    if (artifactModelVersion.isEmpty() || !ValueConstraintBindingReader.isKnownModelVersion(artifactModelVersion.get()))
      throw new ArtifactParseException(
        "Expecting model version " + MODEL_VERSION + ", got " + artifactModelVersion.map(Version::toString)
          .orElse("none"), SCHEMA_ORG_SCHEMA_VERSION, path);
    return artifactModelVersion.get();
  }

}
