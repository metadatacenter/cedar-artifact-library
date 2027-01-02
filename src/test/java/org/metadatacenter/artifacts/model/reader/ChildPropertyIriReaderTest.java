package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.AttributeValueField;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.SectionBreakField;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Child property IRI enforcement across the JSON and YAML readers.
 *
 * <p>Ordinary child fields and child elements must declare a valid absolute property IRI in stored
 * JSON and in full YAML. Static fields and attribute-value groups do not require one, though an
 * explicitly stated IRI on an attribute-value group is still validated and preserved. Compact YAML
 * omits {@code propertyIri} as a read-only display form and pre-minting authoring paths use
 * {@link JsonArtifactReader#forAuthoring()}.
 */
public class ChildPropertyIriReaderTest
{
  private static final URI FIELD_PROP = URI.create("https://schema.metadatacenter.org/properties/title");
  private static final URI ELEMENT_PROP = URI.create("https://schema.metadatacenter.org/properties/address");
  private static final URI STREET_PROP = URI.create("https://schema.metadatacenter.org/properties/street");
  private static final URI AV_PROP = URI.create("https://schema.metadatacenter.org/properties/extra");

  private final JsonArtifactRenderer jsonRenderer = new JsonArtifactRenderer();
  private final JsonArtifactReader strictJsonReader = new JsonArtifactReader();
  private final JsonArtifactReader authoringJsonReader = JsonArtifactReader.forAuthoring();
  private final YamlArtifactRenderer fullYamlRenderer = new YamlArtifactRenderer(false);
  private final YamlArtifactRenderer compactYamlRenderer = new YamlArtifactRenderer(true);
  private final YamlArtifactReader fullYamlReader = new YamlArtifactReader(false);
  private final YamlArtifactReader compactYamlReader = new YamlArtifactReader(true);

  private static TemplateSchemaArtifact templateWithUnmappedField()
  {
    return TemplateSchemaArtifact.builder().withName("Study")
      .withFieldSchema(TextField.builder().withName("Title").build())
      .build();
  }

  private static TemplateSchemaArtifact templateWithUnmappedElement()
  {
    return TemplateSchemaArtifact.builder().withName("Study")
      .withElementSchema(ElementSchemaArtifact.builder().withName("Address")
        .withFieldSchema(TextField.builder().withName("Street").withPropertyUri(STREET_PROP).build())
        .build())
      .build();
  }

  @Test public void strictJsonRefusesMissingChildFieldAndElementPropertyIris()
  {
    ObjectNode missingField = jsonRenderer.renderTemplateSchemaArtifact(templateWithUnmappedField());
    ArtifactParseException fieldEx = assertThrows(ArtifactParseException.class,
      () -> strictJsonReader.readTemplateSchemaArtifact(missingField));
    assertEquals("Title", fieldEx.getFieldKey());
    assertEquals("/properties/@context/properties", fieldEx.getPath());

    ObjectNode missingElement = jsonRenderer.renderTemplateSchemaArtifact(templateWithUnmappedElement());
    ArtifactParseException elementEx = assertThrows(ArtifactParseException.class,
      () -> strictJsonReader.readTemplateSchemaArtifact(missingElement));
    assertEquals("Address", elementEx.getFieldKey());
    assertEquals("/properties/@context/properties", elementEx.getPath());

    ElementSchemaArtifact standaloneWithUnmappedField = ElementSchemaArtifact.builder().withName("Address")
      .withFieldSchema(TextField.builder().withName("Street").build()).build();
    ObjectNode elementJson = jsonRenderer.renderElementSchemaArtifact(standaloneWithUnmappedField);
    ArtifactParseException standaloneEx = assertThrows(ArtifactParseException.class,
      () -> strictJsonReader.readElementSchemaArtifact(elementJson));
    assertEquals("Street", standaloneEx.getFieldKey());
    assertEquals("/properties/@context/properties", standaloneEx.getPath());
  }

  @Test public void authoringJsonToleratesAbsentPropertyIrisWhileStillRefusingMalformedOnes()
  {
    ObjectNode missingField = jsonRenderer.renderTemplateSchemaArtifact(templateWithUnmappedField());
    TemplateSchemaArtifact read = assertDoesNotThrow(
      () -> authoringJsonReader.readTemplateSchemaArtifact(missingField.deepCopy()));
    assertTrue(read.getFieldSchemaArtifact("Title").propertyUri().isEmpty());

    ObjectNode missingElement = jsonRenderer.renderTemplateSchemaArtifact(templateWithUnmappedElement());
    TemplateSchemaArtifact readElement = assertDoesNotThrow(
      () -> authoringJsonReader.readTemplateSchemaArtifact(missingElement.deepCopy()));
    assertTrue(readElement.getElementSchemaArtifact("Address").propertyUri().isEmpty());

    ObjectNode malformed = jsonRenderer.renderTemplateSchemaArtifact(TemplateSchemaArtifact.builder().withName("Study")
      .withFieldSchema(TextField.builder().withName("Title").withPropertyUri(FIELD_PROP).build()).build());
    ((ObjectNode) malformed.at("/properties/@context/properties/Title")).putArray("enum").add("not-an-absolute-iri");
    assertThrows(ArtifactParseException.class, () -> authoringJsonReader.readTemplateSchemaArtifact(malformed));
  }

  @Test public void fullYamlRefusesMissingChildPropertyIrisWhileCompactYamlAcceptsOmission()
  {
    LinkedHashMap<String, Object> fullFieldYaml = fullYamlRenderer.renderTemplateSchemaArtifact(templateWithUnmappedField());
    ArtifactParseException fieldEx = assertThrows(ArtifactParseException.class,
      () -> fullYamlReader.readTemplateSchemaArtifact(fullFieldYaml));
    assertEquals("propertyIri", fieldEx.getFieldKey());
    assertEquals("/children/Title/configuration", fieldEx.getPath());

    LinkedHashMap<String, Object> fullElementYaml = fullYamlRenderer.renderTemplateSchemaArtifact(templateWithUnmappedElement());
    ArtifactParseException elementEx = assertThrows(ArtifactParseException.class,
      () -> fullYamlReader.readTemplateSchemaArtifact(fullElementYaml));
    assertEquals("propertyIri", elementEx.getFieldKey());
    assertEquals("/children/Address/configuration", elementEx.getPath());

    TemplateSchemaArtifact valid = TemplateSchemaArtifact.builder().withName("Study")
      .withFieldSchema(TextField.builder().withName("Title").withPropertyUri(FIELD_PROP).build())
      .withElementSchema(ElementSchemaArtifact.builder().withName("Address").withPropertyUri(ELEMENT_PROP)
        .withFieldSchema(TextField.builder().withName("Street").withPropertyUri(STREET_PROP).build()).build())
      .build();
    LinkedHashMap<String, Object> compactYaml = compactYamlRenderer.renderTemplateSchemaArtifact(valid);
    TemplateSchemaArtifact fromCompact = assertDoesNotThrow(() -> compactYamlReader.readTemplateSchemaArtifact(compactYaml));
    assertTrue(fromCompact.getFieldSchemaArtifact("Title").propertyUri().isEmpty());
    assertTrue(fromCompact.getElementSchemaArtifact("Address").propertyUri().isEmpty());
  }

  @Test @SuppressWarnings("unchecked")
  public void staticFieldsAndAttributeValueGroupsRemainExemptAndExplicitAvIriIsValidated()
  {
    TemplateSchemaArtifact exempt = TemplateSchemaArtifact.builder().withName("Study")
      .withFieldSchema(SectionBreakField.builder().withName("Section").withContent("Part 1").build())
      .withFieldSchema(AttributeValueField.builder().withName("Extra").build())
      .withFieldSchema(AttributeValueField.builder().withName("MappedExtra").withPropertyUri(AV_PROP).build())
      .build();

    ObjectNode json = jsonRenderer.renderTemplateSchemaArtifact(exempt);
    TemplateSchemaArtifact fromJson = assertDoesNotThrow(() -> strictJsonReader.readTemplateSchemaArtifact(json.deepCopy()));
    assertTrue(fromJson.getFieldSchemaArtifact("Extra").propertyUri().isEmpty());
    assertEquals(Optional.of(AV_PROP), fromJson.getFieldSchemaArtifact("MappedExtra").propertyUri());

    LinkedHashMap<String, Object> fullYaml = fullYamlRenderer.renderTemplateSchemaArtifact(exempt);
    TemplateSchemaArtifact fromYaml = assertDoesNotThrow(() -> fullYamlReader.readTemplateSchemaArtifact(fullYaml));
    assertTrue(fromYaml.getFieldSchemaArtifact("Extra").propertyUri().isEmpty());
    assertEquals(Optional.of(AV_PROP), fromYaml.getFieldSchemaArtifact("MappedExtra").propertyUri());

    // Malformed explicit IRI on an attribute-value group is still refused by both readers.
    ((ObjectNode) json.at("/properties/@context/properties/MappedExtra")).putArray("enum").add("relative/iri");
    assertThrows(ArtifactParseException.class, () -> strictJsonReader.readTemplateSchemaArtifact(json));

    LinkedHashMap<String, Object> badYaml = fullYamlRenderer.renderTemplateSchemaArtifact(exempt);
    List<Map<String, Object>> children = (List<Map<String, Object>>) badYaml.get("children");
    Map<String, Object> config = (Map<String, Object>) children.get(2).get("configuration");
    config.put("propertyIri", "relative/iri");
    assertThrows(ArtifactParseException.class, () -> fullYamlReader.readTemplateSchemaArtifact(badYaml));
  }
}
