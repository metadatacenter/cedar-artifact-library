package org.metadatacenter.artifacts.model.reader;

import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.AttributeValueField;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.SectionBreakField;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.TextFieldInstance;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.junit.jupiter.api.function.Executable;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rules the YAML reader applies to a whole document at each of its entry points: no null, empty
 * mapping or empty list as a value, no key it does not read, and the precedence between a child's
 * configuration and the child itself. Each test starts from a document the reader accepts, changes one
 * thing, and requires the reason the reader gives.
 */
public class YamlEntryPointRulesTest
{
  private static final YamlArtifactRenderer RENDERER = new YamlArtifactRenderer(false);
  private static final URI TEMPLATE_ID = URI.create("https://repo.metadatacenter.org/templates/entry-points");

  private static TemplateSchemaArtifact template()
  {
    return TemplateSchemaArtifact.builder().withName("Study").withJsonLdId(TEMPLATE_ID)
      .withFieldSchema(TextField.builder().withName("Title").withAlternateLabels(List.of("Name")).build())
      .withFieldSchema(AttributeValueField.builder().withName("Extra").build())
      .withFieldSchema(SectionBreakField.builder().withName("Break").withContent("Part two").build())
      .build();
  }

  private static ElementSchemaArtifact element()
  {
    return ElementSchemaArtifact.builder().withName("Address")
      .withFieldSchema(TextField.builder().withName("Street").build()).build();
  }

  private static TemplateInstanceArtifact instance()
  {
    return TemplateInstanceArtifact.builder().withName("Study 1").withIsBasedOn(TEMPLATE_ID)
      .withSingleInstanceFieldInstance("Title", TextFieldInstance.builder().withValue("Heart").build()).build();
  }

  @SuppressWarnings("unchecked")
  private static LinkedHashMap<String, Object> child(LinkedHashMap<String, Object> parent, int index)
  {
    return (LinkedHashMap<String, Object>) ((List<Object>) Objects.requireNonNull(parent.get("children"))).get(index);
  }

  /** The refusal as {@code key at path: message}. */
  private static String refusal(Executable read)
  {
    ArtifactParseException refusal = Refusals.parseRefusal(read);
    return refusal.getFieldKey() + " at " + refusal.getPath() + ": " + refusal.getParseErrorMessage();
  }

  private static final String NULL = "null is not a valid value; omit the key if the value is unknown";

  @Test public void aTemplateWithANullValueIsRefused()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateSchemaArtifact(template());
    yaml.put("description", null);

    assertEquals("description at /: " + NULL, refusal(() -> new YamlArtifactReader().readTemplateSchemaArtifact(yaml)));
  }

  @Test public void anElementWithANullValueIsRefused()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderElementSchemaArtifact(element());
    yaml.put("description", null);

    assertEquals("description at /: " + NULL, refusal(() -> new YamlArtifactReader().readElementSchemaArtifact(yaml)));
  }

  @Test public void aFieldWithANullValueIsRefused()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderFieldSchemaArtifact(TextField.builder().withName("Street").build());
    yaml.put("description", null);

    assertEquals("description at /: " + NULL, refusal(() -> new YamlArtifactReader().readFieldSchemaArtifact(yaml)));
  }

  @Test public void anElementInstanceWithANullValueIsRefused()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderElementInstanceArtifact(
      ElementInstanceArtifact.builder().withName("Address").build());
    yaml.put("description", null);

    assertEquals("description at /: " + NULL,
      refusal(() -> new YamlArtifactReader().readElementInstanceArtifact(yaml)));
  }

  @Test public void aNullValueInsideAChildIsRefusedAtTheChild()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateSchemaArtifact(template());
    child(yaml, 0).put("description", null);

    assertEquals("description at /children[0]: " + NULL,
      refusal(() -> new YamlArtifactReader().readTemplateSchemaArtifact(yaml)));
  }

  @Test public void aNullEntryInAListIsRefusedByItsIndex()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateSchemaArtifact(template());
    child(yaml, 0).put("altLabels", new ArrayList<>(Arrays.asList("Name", null)));

    assertEquals("[1] at /children[0]/altLabels: " + NULL,
      refusal(() -> new YamlArtifactReader().readTemplateSchemaArtifact(yaml)));
  }

  @Test public void anEmptyMappingIsRefused()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateSchemaArtifact(template());
    child(yaml, 0).put("configuration", new LinkedHashMap<>());

    assertEquals("configuration at /children[0]: an empty mapping ({}) is not a valid value; omit the key if the "
      + "value is unknown", refusal(() -> new YamlArtifactReader().readTemplateSchemaArtifact(yaml)));
  }

  // A field value stated as null beside its label keeps the label and has no value.
  @Test public void aNullValueBesideALabelIsReadAsAFieldWithOnlyALabel()
  {
    LinkedHashMap<String, Object> field = new LinkedHashMap<>();
    field.put("value", null);
    field.put("label", "Unknown");
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateInstanceArtifact(instance());
    ((Map<String, Object>) Objects.requireNonNull(yaml.get("children"))).put("Title", field);

    FieldInstanceArtifact read = Objects.requireNonNull(new YamlArtifactReader().readTemplateInstanceArtifact(yaml)
      .singleInstanceFieldInstances().get("Title"));

    assertEquals(Optional.of("Unknown"), read.label());
    assertEquals(Optional.empty(), read.jsonLdValue());
  }

  @Test public void aNullValueWithoutALabelIsRefused()
  {
    LinkedHashMap<String, Object> field = new LinkedHashMap<>();
    field.put("value", null);
    field.put("language", "en");
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateInstanceArtifact(instance());
    ((Map<String, Object>) Objects.requireNonNull(yaml.get("children"))).put("Title", field);

    assertEquals("value at /children/Title: " + NULL,
      refusal(() -> new YamlArtifactReader().readTemplateInstanceArtifact(yaml)));
  }

  @Test public void anElementWithAKeyTheReaderDoesNotReadIsRefused()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderElementSchemaArtifact(element());
    yaml.put("descripton", "A misspelt key");

    assertEquals("descripton at /: unknown key; it is not part of this artifact's YAML form",
      refusal(() -> new YamlArtifactReader().readElementSchemaArtifact(yaml)));
  }

  @Test public void anElementInstanceWithAKeyTheReaderDoesNotReadIsRefused()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderElementInstanceArtifact(
      ElementInstanceArtifact.builder().withName("Address").build());
    yaml.put("descripton", "A misspelt key");

    assertEquals("descripton at /: unknown key; it is not part of this artifact's YAML form",
      refusal(() -> new YamlArtifactReader().readElementInstanceArtifact(yaml)));
  }

  // Both places are read; where both state the requirement, the configuration decides it.
  @Test public void aChildsConfigurationDecidesItsRequirementOverTheChildItself()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateSchemaArtifact(template());
    LinkedHashMap<String, Object> title = child(yaml, 0);
    title.put("required", true);
    title.put("recommended", true);
    LinkedHashMap<String, Object> configuration = new LinkedHashMap<>();
    configuration.put("required", false);
    configuration.put("recommended", false);
    title.put("configuration", configuration);

    FieldSchemaArtifact read = new YamlArtifactReader().readTemplateSchemaArtifact(yaml).getFieldSchemaArtifact("Title");

    assertFalse(read.valueConstraints().orElseThrow().requiredValue());
    assertFalse(read.valueConstraints().orElseThrow().recommendedValue());
  }

  @Test public void aChildStatingItsRequirementOnlyOnItselfIsRequired()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateSchemaArtifact(template());
    child(yaml, 0).put("required", true);

    assertTrue(new YamlArtifactReader().readTemplateSchemaArtifact(yaml).getFieldSchemaArtifact("Title")
      .valueConstraints().orElseThrow().requiredValue());
  }

  // An attribute-value field records no requirement. An older document stating one is read past.
  @SuppressWarnings("unchecked")
  @Test public void aRequirementOnAnAttributeValueFieldIsReadPast()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateSchemaArtifact(template());
    LinkedHashMap<String, Object> extra = child(yaml, 1);
    extra.put("required", true);
    extra.put("recommended", true);
    Map<String, Object> configuration = (Map<String, Object>) Objects.requireNonNull(extra.get("configuration"));
    configuration.put("required", true);
    configuration.put("recommended", true);

    FieldSchemaArtifact read = new YamlArtifactReader().readTemplateSchemaArtifact(yaml).getFieldSchemaArtifact("Extra");

    assertEquals(Optional.empty(), read.valueConstraints());
  }

  @Test public void anEmptyCreatorIsRefusedAsNoUri()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateInstanceArtifact(instance());
    yaml.put("createdBy", "");

    assertEquals("createdBy at /: An empty string is not a URI; omit the key if the value is unknown",
      refusal(() -> new YamlArtifactReader().readTemplateInstanceArtifact(yaml)));
  }

  // A static field takes the static field type and context, as the JSON reader and the builder give it.
  @Test public void aStaticFieldReadFromYamlHasTheStaticTypeAndContext()
  {
    TemplateSchemaArtifact original = template();
    FieldSchemaArtifact read = new YamlArtifactReader()
      .readTemplateSchemaArtifact(RENDERER.renderTemplateSchemaArtifact(original)).getFieldSchemaArtifact("Break");

    assertEquals(original.getFieldSchemaArtifact("Break").jsonLdTypes(), read.jsonLdTypes());
    assertEquals(original.getFieldSchemaArtifact("Break").jsonLdContext(), read.jsonLdContext());
  }
}
