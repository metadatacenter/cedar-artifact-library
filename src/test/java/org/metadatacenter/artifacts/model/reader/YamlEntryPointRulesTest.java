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
      .withFieldSchema(TextField.builder().withName("Title").withAlternateLabels(List.of("Name"))
        .withPropertyUri(URI.create("https://example.org/properties/title")).build())
      .withFieldSchema(AttributeValueField.builder().withName("Extra").build())
      .withFieldSchema(SectionBreakField.builder().withName("Break").withContent("Part two").build())
      .build();
  }

  private static ElementSchemaArtifact element()
  {
    return ElementSchemaArtifact.builder().withName("Address")
      .withFieldSchema(TextField.builder().withName("Street")
        .withPropertyUri(URI.create("https://example.org/properties/street")).build()).build();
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

    assertEquals("description at /children/0: " + NULL,
      refusal(() -> new YamlArtifactReader().readTemplateSchemaArtifact(yaml)));
  }

  @Test public void aNullEntryInAListIsRefusedByItsIndex()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateSchemaArtifact(template());
    child(yaml, 0).put("altLabels", new ArrayList<>(Arrays.asList("Name", null)));

    assertEquals("1 at /children/0/altLabels: " + NULL,
      refusal(() -> new YamlArtifactReader().readTemplateSchemaArtifact(yaml)));
  }

  @Test public void anEmptyMappingIsRefused()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateSchemaArtifact(template());
    child(yaml, 0).put("configuration", new LinkedHashMap<>());

    assertEquals("configuration at /children/0: an empty mapping ({}) is not a valid value; omit the key if the "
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

    assertEquals("descripton at /: Unknown key \"descripton\"; it is not part of this artifact's YAML form",
      refusal(() -> new YamlArtifactReader().readElementSchemaArtifact(yaml)));
  }

  @Test public void anElementInstanceWithAKeyTheReaderDoesNotReadIsRefused()
  {
    LinkedHashMap<String, Object> yaml = RENDERER.renderElementInstanceArtifact(
      ElementInstanceArtifact.builder().withName("Address").build());
    yaml.put("descripton", "A misspelt key");

    assertEquals("descripton at /: Unknown key \"descripton\"; it is not part of this artifact's YAML form",
      refusal(() -> new YamlArtifactReader().readElementInstanceArtifact(yaml)));
  }

  // A nested field places its presentation and requirement settings under configuration:, never at top level.
  @Test public void aNestedFieldStatingSettingsOutsideConfigurationIsRefused()
  {
    for (String setting : List.of("required", "recommended", "hidden", "continuePreviousLine", "valueRecommendation")) {
      LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateSchemaArtifact(template());
      child(yaml, 0).put(setting, true);

      assertEquals(setting + " at /children/Title: Unknown key \"" + setting + "\"; it is not part of this artifact's YAML form",
        refusal(() -> new YamlArtifactReader().readTemplateSchemaArtifact(yaml)));
    }
  }

  // An attribute-value field and a static field record no requirement; stating one is refused.
  @SuppressWarnings("unchecked")
  @Test public void aRequirementOnAnAttributeValueOrStaticFieldIsRefused()
  {
    for (String setting : List.of("required", "recommended")) {
      LinkedHashMap<String, Object> yaml = RENDERER.renderTemplateSchemaArtifact(template());
      LinkedHashMap<String, Object> extra = child(yaml, 1);
      LinkedHashMap<String, Object> configuration = new LinkedHashMap<>();
      configuration.put(setting, true);
      extra.put("configuration", configuration);
      assertEquals(setting + " at /children/Extra/configuration: Unknown key \"" + setting + "\"; it is not part of this artifact's YAML form",
        refusal(() -> new YamlArtifactReader().readTemplateSchemaArtifact(yaml)));

      LinkedHashMap<String, Object> staticYaml = RENDERER.renderTemplateSchemaArtifact(template());
      LinkedHashMap<String, Object> brk = child(staticYaml, 2);
      LinkedHashMap<String, Object> staticConfig = new LinkedHashMap<>();
      staticConfig.put(setting, true);
      brk.put("configuration", staticConfig);
      assertEquals(setting + " at /children/Break/configuration: Unknown key \"" + setting + "\"; it is not part of this artifact's YAML form",
        refusal(() -> new YamlArtifactReader().readTemplateSchemaArtifact(staticYaml)));
    }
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

  @SuppressWarnings("unchecked")
  @Test public void instanceTypeAndDatatypeCannotBeSwappedOnFieldValues()
  {
    LinkedHashMap<String, Object> literalWithInstanceType = new LinkedHashMap<>();
    literalWithInstanceType.put("value", "42");
    literalWithInstanceType.put("instanceType", "https://example.org/Thing");
    LinkedHashMap<String, Object> yamlLiteral = RENDERER.renderTemplateInstanceArtifact(instance());
    ((Map<String, Object>) Objects.requireNonNull(yamlLiteral.get("children"))).put("Title", literalWithInstanceType);
    assertEquals("instanceType at /children/Title: A literal value uses datatype, not instanceType",
      refusal(() -> new YamlArtifactReader().readTemplateInstanceArtifact(yamlLiteral)));

    LinkedHashMap<String, Object> resourceWithDatatype = new LinkedHashMap<>();
    resourceWithDatatype.put("id", "https://example.org/item/1");
    resourceWithDatatype.put("datatype", "https://example.org/Thing");
    LinkedHashMap<String, Object> yamlResource = RENDERER.renderTemplateInstanceArtifact(instance());
    ((Map<String, Object>) Objects.requireNonNull(yamlResource.get("children"))).put("Title", resourceWithDatatype);
    assertEquals("datatype at /children/Title: A resource value uses instanceType, not datatype",
      refusal(() -> new YamlArtifactReader().readTemplateInstanceArtifact(yamlResource)));

    LinkedHashMap<String, Object> resourceWithBoolean = new LinkedHashMap<>();
    resourceWithBoolean.put("id", "https://example.org/item/1");
    resourceWithBoolean.put("instanceType", "http://www.w3.org/2001/XMLSchema#boolean");
    LinkedHashMap<String, Object> yamlBoolResource = RENDERER.renderTemplateInstanceArtifact(instance());
    ((Map<String, Object>) Objects.requireNonNull(yamlBoolResource.get("children"))).put("Title", resourceWithBoolean);
    assertEquals("value at /children/Title: A Boolean answer states only datatype: xsd:boolean and a value of true, false or null",
      refusal(() -> new YamlArtifactReader().readTemplateInstanceArtifact(yamlBoolResource)));
    resourceWithBoolean.put("instanceType", "xsd:boolean");
    assertEquals("instanceType at /children/Title: Invalid instanceType \"xsd:boolean\"; a class must be an IRI written in full, "
      + "not a prefixed name such as schema:name",
      refusal(() -> new YamlArtifactReader().readTemplateInstanceArtifact(yamlBoolResource)));
  }
}
