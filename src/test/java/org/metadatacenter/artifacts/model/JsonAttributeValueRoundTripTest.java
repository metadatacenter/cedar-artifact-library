package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.AttributeValueField;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.artifacts.model.tools.InstanceInflater;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Focused JSON round-trip tests for attribute-value field groups. Pins the
 * {@link TemplateInstanceArtifact#attributeValueFieldInstanceGroups()} contract against
 * regressions in the JSON shape (array of names + sibling single instances).
 */
public class JsonAttributeValueRoundTripTest
{
  private JsonArtifactReader reader;
  private JsonArtifactRenderer renderer;

  @BeforeEach public void setup()
  {
    reader = new JsonArtifactReader();
    renderer = new JsonArtifactRenderer();
  }

  private static FieldInstanceArtifact literal(String value)
  {
    return FieldInstanceArtifact.create(java.util.Collections.emptyList(), Optional.empty(),
      Optional.of(value), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
  }

  @Test public void testJsonRoundTripPreservesAttributeValueGroupNameAndEntries()
  {
    LinkedHashMap<String, FieldInstanceArtifact> group = new LinkedHashMap<>();
    group.put("attr1", literal("foo"));
    group.put("attr2", literal("bar"));

    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("Inst")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withAttributeValueFieldGroup("custom-attrs", group)
      .build();

    ObjectNode json = renderer.renderTemplateInstanceArtifact(original);
    TemplateInstanceArtifact roundTripped = reader.readTemplateInstanceArtifact(json);

    Map<String, Map<String, FieldInstanceArtifact>> groups = roundTripped.attributeValueFieldInstanceGroups();
    assertTrue(groups.containsKey("custom-attrs"),
      "Group name lost; got keys " + groups.keySet());
    assertEquals(2, groups.get("custom-attrs").size());
    assertEquals("foo", groups.get("custom-attrs").get("attr1").jsonLdValue().get());
    assertEquals("bar", groups.get("custom-attrs").get("attr2").jsonLdValue().get());
  }

  @Test public void testJsonRoundTripPreservesAttributeValueEntryOrder()
  {
    // UI consumers display attribute-value fields in builder order.
    LinkedHashMap<String, FieldInstanceArtifact> group = new LinkedHashMap<>();
    group.put("z-attr", literal("3"));
    group.put("a-attr", literal("1"));
    group.put("m-attr", literal("2"));

    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("Inst")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withAttributeValueFieldGroup("custom", group).build();

    ObjectNode json = renderer.renderTemplateInstanceArtifact(original);
    TemplateInstanceArtifact roundTripped = reader.readTemplateInstanceArtifact(json);

    List<String> keys = new ArrayList<>(
      roundTripped.attributeValueFieldInstanceGroups().get("custom").keySet());
    assertEquals(List.of("z-attr", "a-attr", "m-attr"), keys);
  }

  @Test public void testJsonRoundTripWithEmptyAttributeValueGroupRendersWithoutError()
  {
    // The empty-group case isn't required to survive (renderer may drop it), but the
    // round-trip must not throw.
    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("Inst")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withAttributeValueFieldGroup("empty", new LinkedHashMap<>())
      .build();

    ObjectNode json = renderer.renderTemplateInstanceArtifact(original);
    TemplateInstanceArtifact roundTripped = reader.readTemplateInstanceArtifact(json);

    assertEquals("Inst", roundTripped.name().get());
  }

  /**
   * What the test above leaves open: the empty group does not survive a round trip on its own,
   * because the array it renders as carries nothing to classify it by, and the reader has only
   * the instance. Inflating against the template is what settles it, so the group comes back and
   * renders as the same empty array it started as.
   */
  @Test public void testEmptyAttributeValueGroupSurvivesARoundTripThroughItsTemplate()
  {
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("Study")
      .withFieldSchema(AttributeValueField.builder().withName("Attributes").build()).build();
    String key = template.getUi().order().get(0);
    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("Inst")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withAttributeValueFieldGroup(key, new LinkedHashMap<>())
      .build();

    ObjectNode json = renderer.renderTemplateInstanceArtifact(original);
    assertTrue(json.get(key).isArray(), "an attribute-value field naming nothing is an empty array");
    assertTrue(json.get(key).isEmpty());

    TemplateInstanceArtifact inflated =
      InstanceInflater.inflate(template, reader.readTemplateInstanceArtifact(json));

    assertTrue(inflated.attributeValueFieldInstanceGroups().containsKey(key));
    assertTrue(inflated.attributeValueFieldInstanceGroups().get(key).isEmpty());
    assertTrue(renderer.renderTemplateInstanceArtifact(inflated).get(key).isArray());
  }

  /**
   * Both writers state a lower bound of zero for an attribute-value field built without one, as
   * the meta-schema requires. The model holds that zero from the start, so the template, the
   * element and the field read back from YAML equal to what was built. The JSON reader also reads
   * the bound back as built. It takes isMultiple from the array that wraps every attribute-value
   * field, so a field read from JSON is compared with that flag set as the builder set it.
   */
  @Test public void testAttributeValueFieldBuiltWithoutMinItemsReadsBackEqual()
  {
    AttributeValueField field = AttributeValueField.builder().withName("Extra").build();
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("Study")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/study"))
      .withFieldSchema(field).build();
    ElementSchemaArtifact element = ElementSchemaArtifact.builder().withName("Address")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/address"))
      .withFieldSchema(field).build();
    YamlArtifactRenderer yamlRenderer = new YamlArtifactRenderer(false);
    YamlArtifactReader yamlReader = new YamlArtifactReader();

    assertEquals(Optional.of(0), field.minItems());
    ObjectNode templateJson = renderer.renderTemplateSchemaArtifact(template);
    ObjectNode elementJson = renderer.renderElementSchemaArtifact(element);
    assertEquals(0, templateJson.get("properties").get("Extra").get("minItems").asInt());
    LinkedHashMap<String, Object> templateYaml = yamlRenderer.renderTemplateSchemaArtifact(template);
    assertEquals(Map.of("minItems", 0),
      ((Map<?, ?>) ((List<?>) templateYaml.get("children")).get(0)).get("configuration"));

    assertEquals(template, yamlReader.readTemplateSchemaArtifact(templateYaml));
    assertEquals(element, yamlReader.readElementSchemaArtifact(yamlRenderer.renderElementSchemaArtifact(element)));
    assertEquals(field, yamlReader.readFieldSchemaArtifact(yamlRenderer.renderFieldSchemaArtifact(field)));

    assertEquals(field, asBuilt(reader.readTemplateSchemaArtifact(templateJson).getFieldSchemaArtifact("Extra")));
    assertEquals(field, asBuilt(reader.readElementSchemaArtifact(elementJson).getFieldSchemaArtifact("Extra")));
    assertEquals(field, reader.readFieldSchemaArtifact(renderer.renderFieldSchemaArtifact(field)));
  }

  private static AttributeValueField asBuilt(FieldSchemaArtifact read)
  {
    AttributeValueField attributeValueField = assertInstanceOf(AttributeValueField.class, read);
    return AttributeValueField.builder(attributeValueField).withIsMultiple(false).build();
  }
}
