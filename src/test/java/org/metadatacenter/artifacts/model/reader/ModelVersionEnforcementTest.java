package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_CONTEXT;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_TYPE;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_ADDITIONAL_PROPERTIES;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_DESCRIPTION;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_OBJECT;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_PROPERTIES;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_SCHEMA;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_SCHEMA_IRI;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_TITLE;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_TYPE;
import static org.metadatacenter.model.ModelNodeNames.MODEL_VERSION;
import static org.metadatacenter.model.ModelNodeNames.PARENT_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_DESCRIPTION;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_NAME;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_SCHEMA_VERSION;
import static org.metadatacenter.model.ModelNodeNames.TEMPLATE_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeNames.UI;

/**
 * Verifies that both {@link JsonArtifactReader} and {@link YamlArtifactReader} enforce the model
 * version an artifact declares: stale, absent, and unparseable model versions are refused on both
 * paths.
 *
 * <p>Nothing else in the suites exercises this agreement directly. Other fixtures supply
 * {@code ModelNodeNames.MODEL_VERSION}, so the comparison always passes;
 * {@code YamlArtifactRenderer} writes {@code MODEL_VERSION} rather than the source artifact's
 * declared version, so a cross-format round trip replaces a stale version with the current one
 * before the reader sees it; and the in-memory model has no field to carry a model version.
 */
public class ModelVersionEnforcementTest
{
  /** Well-formed, and older than any model CEDAR has shipped. */
  private static final String STALE_VERSION = "0.1.0";

  /** The YAML spelling of the key. The JSON spelling is {@code schema:schemaVersion}. */
  private static final String YAML_MODEL_VERSION = "modelVersion";

  private JsonArtifactReader jsonReader;
  private YamlArtifactReader yamlReader;
  private ObjectMapper mapper;

  @BeforeEach public void setup()
  {
    jsonReader = new JsonArtifactReader();
    yamlReader = new YamlArtifactReader();
    mapper = new ObjectMapper();
  }

  // ---- JSON: stale, absent, and unparseable model versions ----

  @Test public void jsonRefusesAStaleModelVersion()
  {
    ObjectNode template = jsonTemplate();
    template.put(SCHEMA_ORG_SCHEMA_VERSION, STALE_VERSION);

    ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
      () -> jsonReader.readTemplateSchemaArtifact(template));

    assertTrue(Objects.requireNonNull(thrown.getMessage()).contains(STALE_VERSION), thrown.getMessage());
  }

  @Test public void jsonRefusesAnArtifactDeclaringNoModelVersionAtAll()
  {
    // Absence is not conformance: an artifact that never declared a version has not asserted that
    // it follows this model.
    ObjectNode template = jsonTemplate();
    template.remove(SCHEMA_ORG_SCHEMA_VERSION);

    ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
      () -> jsonReader.readTemplateSchemaArtifact(template));

    assertTrue(Objects.requireNonNull(thrown.getMessage()).toLowerCase().contains("model version"), thrown.getMessage());
  }

  @Test public void jsonRejectsAModelVersionItCannotParse()
  {
    ObjectNode template = jsonTemplate();
    template.put(SCHEMA_ORG_SCHEMA_VERSION, "not-a-version");

    ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
      () -> jsonReader.readTemplateSchemaArtifact(template));
    assertTrue(Objects.requireNonNull(thrown.getMessage()).contains("not-a-version"), thrown.getMessage());
  }

  // ---- YAML: the same two declarations, refused ----
  //
  // YamlArtifactReaderNegativePathsTest covers the YAML reader's own contract, including its compact
  // mode. These two pair with the two JSON refusals above so both readers' agreement is verified in
  // one place.

  @Test public void yamlRefusesTheStaleVersionJsonAccepts()
  {
    LinkedHashMap<String, Object> template = yamlTemplate();
    template.put(YAML_MODEL_VERSION, STALE_VERSION);

    ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
      () -> yamlReader.readTemplateSchemaArtifact(template));
    assertTrue(Objects.requireNonNull(thrown.getMessage()).toLowerCase().contains("model version"), thrown.getMessage());
  }

  @Test public void yamlRefusesTheAbsentVersionJsonAccepts()
  {
    LinkedHashMap<String, Object> template = yamlTemplate();
    template.remove(YAML_MODEL_VERSION);

    assertThrows(ArtifactParseException.class, () -> yamlReader.readTemplateSchemaArtifact(template));
  }

  // ---- Helpers ----

  /** A template the JSON reader accepts, declaring the current model version. */
  private ObjectNode jsonTemplate()
  {
    ObjectNode node = mapper.createObjectNode();

    node.put(SCHEMA_ORG_SCHEMA_VERSION, MODEL_VERSION);
    node.put(SCHEMA_ORG_NAME, "T");
    node.put(SCHEMA_ORG_DESCRIPTION, "d");
    node.put(JSON_SCHEMA_SCHEMA, JSON_SCHEMA_SCHEMA_IRI);
    node.put(JSON_SCHEMA_TYPE, JSON_SCHEMA_OBJECT);
    node.put(JSON_SCHEMA_TITLE, "title");
    node.put(JSON_SCHEMA_DESCRIPTION, "desc");
    node.put(JSON_SCHEMA_PROPERTIES, mapper.createObjectNode());
    node.put(JSON_SCHEMA_ADDITIONAL_PROPERTIES, false);
    node.put(UI, mapper.createObjectNode());
    node.put(JSON_LD_CONTEXT, contextMap(PARENT_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS));
    node.put(JSON_LD_TYPE, TEMPLATE_SCHEMA_ARTIFACT_TYPE_IRI);

    return node;
  }

  /** The same template in YAML, declaring the same current model version. */
  private LinkedHashMap<String, Object> yamlTemplate()
  {
    LinkedHashMap<String, Object> node = new LinkedHashMap<>();

    node.put("type", "template");
    node.put("name", "T");
    node.put(YAML_MODEL_VERSION, MODEL_VERSION);

    return node;
  }

  private ObjectNode contextMap(Map<String, java.net.URI> contextMap)
  {
    ObjectNode node = mapper.createObjectNode();
    for (var entry : contextMap.entrySet())
      node.put(entry.getKey(), entry.getValue().toString());
    return node;
  }
}
