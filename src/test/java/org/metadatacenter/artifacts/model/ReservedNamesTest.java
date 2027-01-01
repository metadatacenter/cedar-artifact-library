package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.AttributeValueField;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.ReservedNames;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;

import java.util.List;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservedNamesTest
{
  @Test void reservesInstancePropertiesKeywordsAndObjectInternals()
  {
    for (String name : List.of("@id", "@anything", "schema:name", "schema:isBasedOn", "pav:derivedFrom",
        "oslc:modifiedBy", "rdfs:label", "skos:altLabel", "_annotations", "__proto__", "constructor", "prototype"))
      assertTrue(ReservedNames.isReservedName(name), name);
    for (String name : List.of("type", "name", "children", "Channel type", "label"))
      assertFalse(ReservedNames.isReservedName(name), name);
  }

  @Test void reservesTheKeysOfAnAnswerOrAnElementForAnAttributeAlone()
  {
    for (String name : ReservedNames.CHILD_INSTANCE_YAML_KEYS) {
      assertTrue(ReservedNames.isReservedAttributeName(name), name);
      assertFalse(ReservedNames.isReservedName(name), name);
    }
    assertTrue(ReservedNames.isReservedAttributeName("schema:name"));
    for (String name : List.of("name", "Language", "Channel type"))
      assertFalse(ReservedNames.isReservedAttributeName(name), name);
  }

  private static AttributeValueField attributeValueField(String name)
  {
    return AttributeValueField.builder().withName(name).build();
  }

  @Test void anyFieldMayTakeAYamlKeyName()
  {
    for (String name : List.of("type", "name", "children", "value", "isBasedOn", "annotations")) {
      assertDoesNotThrow(() -> TemplateSchemaArtifact.builder().withName("T")
        .withFieldSchema(TextField.builder().withName(name).build()).build(), name);
      assertDoesNotThrow(() -> TemplateSchemaArtifact.builder().withName("T")
        .withFieldSchema(attributeValueField(name)).build(), name);
      assertDoesNotThrow(() -> ElementSchemaArtifact.builder().withName("E")
        .withFieldSchema(attributeValueField(name)).build(), name);
    }
  }

  @Test void noChildMayTakeAReservedName()
  {
    assertThrows(IllegalStateException.class, () -> TemplateSchemaArtifact.builder()
        .withName("T").withFieldSchema(TextField.builder().withName("constructor").build()).build());
  }

  @Test void theJsonReaderTakesAGroupNamedTypeAndRefusesAnAttributeNamedType() throws Exception
  {
    String source = "{\"schema:name\":\"Example\",\"schema:isBasedOn\":\"https://example.org/t\","
        + "\"%1$s\":[\"%2$s\"],\"%2$s\":{\"@value\":\"x\"}}";
    ObjectNode group = (ObjectNode)new ObjectMapper().readTree(source.formatted("type", "Colour"));
    ObjectNode attribute = (ObjectNode)new ObjectMapper().readTree(source.formatted("Extra", "type"));

    assertDoesNotThrow(() -> new JsonArtifactReader().readTemplateInstanceArtifact(group));
    Exception e = assertThrows(RuntimeException.class,
        () -> new JsonArtifactReader().readTemplateInstanceArtifact(attribute));
    assertTrue(requireNonNull(e.getMessage()).contains("reserved for instance metadata"), e.getMessage());
  }
}
