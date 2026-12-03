package org.metadatacenter.artifacts.model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.*;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import java.net.URI;
import java.util.HashSet;
import static org.metadatacenter.model.ModelNodeNames.INSTANCE_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.junit.jupiter.api.Assertions.*;

class PrefixNamedChildrenRoundTripTest {
  private final JsonArtifactRenderer json = new JsonArtifactRenderer();
  private final JsonArtifactReader reader = new JsonArtifactReader();

  @ParameterizedTest @ValueSource(strings={"instance", "schema", "schemaValue", "schema:custom", "xsd", "xsdValue", "pav", "pavilion", "oslc", "oslcValue", "rdfs", "rdfsValue", "skos", "skosValue", "bibo", "biboValue"})
  void childIdentityAndNamespaceSurviveBothFormats(String name) {
    for (boolean multiple : new boolean[]{false, true}) {
      URI iri = INSTANCE_ARTIFACT_CONTEXT_PREFIX_MAPPINGS.getOrDefault(name, URI.create("https://example.org/property/ordinary"));
      var field = TextField.builder().withName("Ordinary field").withPropertyUri(iri).withIsMultiple(multiple).build();
      var template = TemplateSchemaArtifact.builder().withName("Study").withFieldSchema(name,field).build();
      var element = ElementSchemaArtifact.builder().withName("Section").withFieldSchema(name,field).build();
      var templateJson = json.renderTemplateSchemaArtifact(template);
      var elementJson = json.renderElementSchemaArtifact(element);
      var rereadTemplate = reader.readTemplateSchemaArtifact(templateJson);
      var rereadElement = reader.readElementSchemaArtifact(elementJson);
      assertEquals(iri, rereadTemplate.getChildPropertyUris().get(name));
      assertEquals(iri, rereadElement.getChildPropertyUris().get(name));
      assertEquals(templateJson, json.renderTemplateSchemaArtifact(rereadTemplate));
      assertEquals(elementJson, json.renderElementSchemaArtifact(rereadElement));
      var required = templateJson.at("/properties/@context/required");
      var unique = new HashSet<String>(); required.forEach(value -> unique.add(value.asText()));
      assertEquals(required.size(),unique.size(),"A prefix-named child must not duplicate a required context entry");
      var yaml = new YamlArtifactRenderer(false);
      var yamlReader = new YamlArtifactReader();
      assertEquals(iri,yamlReader.readTemplateSchemaArtifact(yaml.renderTemplateSchemaArtifact(template)).getChildPropertyUris().get(name));
      assertEquals(iri,yamlReader.readElementSchemaArtifact(yaml.renderElementSchemaArtifact(element)).getChildPropertyUris().get(name));
    }
  }

  @ParameterizedTest @ValueSource(strings={"schema", "xsd", "pav", "oslc", "rdfs", "skos"})
  void writingAChildCannotRebindTheInstanceNamespace(String name) {
    var field = TextField.builder().withName(name).withPropertyUri(URI.create("https://example.org/rebound")).build();
    var template = TemplateSchemaArtifact.builder().withName("Study").withFieldSchema(field).build();
    var element = ElementSchemaArtifact.builder().withName("Section").withFieldSchema(field).build();
    assertThrows(IllegalArgumentException.class, () -> json.renderTemplateSchemaArtifact(template));
    // An element has its own context scope and retains the supplied local property mapping.
    assertEquals("https://example.org/rebound", json.renderElementSchemaArtifact(element)
        .path("properties").path("@context").path("properties").path(name).path("enum").get(0).asText());
  }
}
