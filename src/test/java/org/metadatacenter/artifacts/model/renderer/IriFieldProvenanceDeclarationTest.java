package org.metadatacenter.artifacts.model.renderer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** A newly rendered IRI-valued field declares where a filled term came from; a literal field does not. */
public class IriFieldProvenanceDeclarationTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();

  @Test public void anIriFieldDeclaresProvenanceAfterItsNotation() throws Exception
  {
    ObjectNode properties = JsonSchemaSpecRenderers.renderIRIFieldArtifactPropertiesJsonSchemaSpecification();
    List<String> names = new ArrayList<>();
    properties.fieldNames().forEachRemaining(names::add);
    assertEquals(List.of("@type", "@id", "rdfs:label", "skos:notation", "sourceSystem", "sourceIri", "version"), names);
    assertEquals("{\"type\":\"string\",\"minLength\":1}", properties.get("sourceSystem").toString());
    assertEquals("{\"type\":\"string\",\"format\":\"uri\",\"minLength\":1}", properties.get("sourceIri").toString());
    JsonNode version = properties.get("version");
    assertEquals("{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"minLength\":1},"
        + "\"effectiveDate\":{\"type\":\"string\"},\"declaredVersion\":{\"type\":\"string\"}},"
        + "\"required\":[\"id\"],\"additionalProperties\":false}", version.toString());
    assertFalse(JsonSchemaSpecRenderers.renderLiteralFieldArtifactPropertiesJsonSchemaSpecification().has("sourceSystem"));
  }
}
