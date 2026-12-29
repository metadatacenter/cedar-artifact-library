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
import static org.metadatacenter.artifacts.model.core.ReservedNames.AttributeValueFieldParent.ELEMENT;
import static org.metadatacenter.artifacts.model.core.ReservedNames.AttributeValueFieldParent.TEMPLATE;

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

  @Test void reservesAParentsYamlKeysForAnAttributeValueField()
  {
    for (String name : ReservedNames.TEMPLATE_INSTANCE_YAML_KEYS)
      assertTrue(ReservedNames.isReservedAttributeValueFieldName(name, TEMPLATE), name);
    for (String name : ReservedNames.STANDALONE_ELEMENT_INSTANCE_YAML_KEYS)
      assertTrue(ReservedNames.isReservedAttributeValueFieldName(name, ELEMENT), name);
    // Template-only metadata remains available to element groups.
    for (String name : List.of("derivedFrom", "isBasedOn"))
      assertFalse(ReservedNames.isReservedAttributeValueFieldName(name, ELEMENT), name);
    assertTrue(ReservedNames.isReservedAttributeValueFieldName("annotations", ELEMENT));
    assertFalse(ReservedNames.isReservedAttributeValueFieldName("Channel type", TEMPLATE));
    assertTrue(ReservedNames.isReservedAttributeValueFieldName("schema:name", ELEMENT));
  }

  private static AttributeValueField attributeValueField(String name)
  {
    return AttributeValueField.builder().withName(name).build();
  }

  @Test void aTemplateRefusesAnAttributeValueFieldNamedAfterItsYamlKeys()
  {
    Exception e = assertThrows(IllegalStateException.class, () -> TemplateSchemaArtifact.builder()
        .withName("T").withFieldSchema(attributeValueField("type")).build());
    assertTrue(requireNonNull(e.getMessage()).contains("reserved for CEDAR instance metadata"), e.getMessage());
    assertThrows(IllegalStateException.class, () -> TemplateSchemaArtifact.builder()
        .withName("T").withFieldSchema(attributeValueField("name")).build());
  }

  @Test void anOrdinaryFieldMayTakeAYamlKeyName()
  {
    assertDoesNotThrow(() -> TemplateSchemaArtifact.builder()
        .withName("T").withFieldSchema(TextField.builder().withName("type").build()).build());
  }

  @Test void anElementReservesBothNestedAndStandaloneYamlKeys()
  {
    assertThrows(IllegalStateException.class, () -> ElementSchemaArtifact.builder()
        .withName("E").withFieldSchema(attributeValueField("type")).build());
    assertThrows(IllegalStateException.class, () -> ElementSchemaArtifact.builder()
        .withName("E").withFieldSchema(attributeValueField("annotations")).build());
    assertDoesNotThrow(() -> ElementSchemaArtifact.builder()
        .withName("E").withFieldSchema(attributeValueField("isBasedOn")).build());
    assertThrows(IllegalStateException.class, () -> ElementSchemaArtifact.builder()
        .withName("E").withFieldSchema(attributeValueField("name")).build());
  }

  @Test void noChildMayTakeAReservedName()
  {
    assertThrows(IllegalStateException.class, () -> TemplateSchemaArtifact.builder()
        .withName("T").withFieldSchema(TextField.builder().withName("constructor").build()).build());
  }

  @Test void theJsonReaderRefusesAnInstanceWhoseAttributeValueGroupIsNamedType() throws Exception
  {
    ObjectNode source = (ObjectNode)new ObjectMapper().readTree("{\"schema:name\":\"Example\","
        + "\"schema:isBasedOn\":\"https://example.org/t\",\"type\":[\"qeeq\"],\"qeeq\":{\"@value\":\"x\"}}");

    Exception e = assertThrows(RuntimeException.class,
        () -> new JsonArtifactReader().readTemplateInstanceArtifact(source));
    assertTrue(requireNonNull(e.getMessage()).contains("reserved for CEDAR instance metadata"), e.getMessage());
  }
}
