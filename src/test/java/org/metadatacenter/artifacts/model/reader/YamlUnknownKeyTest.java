package org.metadatacenter.artifacts.model.reader;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextFieldInstance;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metadatacenter.model.ModelNodeNames.MODEL_VERSION;

/**
 * A key the YAML form does not have is refused with its path, where it used to be dropped.
 *
 * <p>The same mistake in JSON is refused by the validator, so a misspelled {@code descripton:}
 * was the one edit that could reach the repository without its value and without a word. The
 * keys a document chooses itself stay open: children, annotations, and the attribute names of an
 * attribute-value group.
 */
public class YamlUnknownKeyTest
{
  private final YamlArtifactReader reader = new YamlArtifactReader();

  private static final String TEMPLATE = """
    type: template
    name: "T"
    modelVersion: %s
    children:
      - key: "Title"
        type: text-field
        name: "Title"
        modelVersion: %s
        configuration:
          propertyIri: "https://example.org/properties/title"
          required: true
      - key: "Block"
        type: element
        name: "Block"
        modelVersion: %s
        configuration:
          propertyIri: "https://example.org/properties/block"
        children:
          - key: "Inner"
            type: text-field
            name: "Inner"
            modelVersion: %s
            configuration:
              propertyIri: "https://example.org/properties/inner"
    """.formatted(MODEL_VERSION, MODEL_VERSION, MODEL_VERSION, MODEL_VERSION);

  private static final String INSTANCE = """
    type: instance
    name: "Instance"
    isBasedOn: "https://repo.metadatacenter.org/templates/t1"
    children:
      Title:
        value: "A title"
      Block:
        id: "https://repo.metadatacenter.org/template-element-instances/e1"
        children:
          Inner:
            value: "x"
          More:
            Weight:
              value: "3"
      Extra:
        Colour:
          value: "red"
    """;

  private TemplateSchemaArtifact template(String yaml) throws IOException
  {
    return reader.readTemplateSchemaArtifact(ArtifactSourceParser.yaml(yaml));
  }

  private TemplateInstanceArtifact instance(String yaml) throws IOException
  {
    return reader.readTemplateInstanceArtifact(ArtifactSourceParser.yaml(yaml));
  }

  private static void assertRefused(String key, String path, Executable read)
  {
    ArtifactParseException refused = assertThrows(ArtifactParseException.class, read::run);
    assertTrue(refused.getParseErrorMessage().startsWith("Unknown key"), refused.getMessage());
    assertEquals(key, refused.getFieldKey(), refused.getMessage());
    assertEquals(path, refused.getPath(), refused.getMessage());
  }

  private interface Executable
  {
    void run() throws Exception;
  }

  @Test public void theDocumentsAsWrittenAreRead() throws Exception
  {
    TemplateSchemaArtifact template = template(TEMPLATE);
    assertTrue(template.getFieldSchemaArtifact("Title").requiredValue());

    TemplateInstanceArtifact instance = instance(INSTANCE);
    assertEquals("red",
      Objects.requireNonNull(Objects.requireNonNull(instance.attributeValueFieldInstanceGroups().get("Extra")).get("Colour"))
        .jsonLdValue().orElseThrow());
    ElementInstanceArtifact block = Objects.requireNonNull(instance.singleInstanceElementInstances().get("Block"));
    assertEquals("3",
      Objects.requireNonNull(Objects.requireNonNull(block.attributeValueFieldInstanceGroups().get("More")).get("Weight"))
        .jsonLdValue().orElseThrow());
  }

  @Test public void aMisspelledKeyOfATemplateIsRefusedWhereItIs() throws Exception
  {
    assertRefused("descripton", "/", () -> template(TEMPLATE.replace("name: \"T\"\n",
      "name: \"T\"\ndescripton: \"lost\"\n")));
  }

  @Test public void aMisspelledKeyOfAChildsConfigurationIsRefusedWhereItIs() throws Exception
  {
    assertRefused("requird", "/children/Title/configuration", () -> template(TEMPLATE.replace("required: true",
      "requird: true")));
  }

  @Test public void aMisspelledKeyOfAChildInsideAnElementIsRefusedWhereItIs() throws Exception
  {
    assertRefused("labl", "/children/Block/children/Inner", () -> template(TEMPLATE.replace("name: \"Inner\"\n",
      "name: \"Inner\"\n        labl: \"x\"\n")));
  }

  @Test public void aKeyOfAnotherFieldTypeIsRefusedWhereItIs() throws Exception
  {
    // A unit is a numeric field's. Read on a text field, it would be dropped.
    assertRefused("unit", "/children/Block/children/Inner", () -> template(TEMPLATE.replace("name: \"Inner\"\n",
      "name: \"Inner\"\n        unit: \"cm\"\n")));
  }

  @Test public void aSettingItsFieldTypeHasNoUseForIsRefusedWhereItIs() throws Exception
  {
    YamlArtifactReader compact = new YamlArtifactReader(true);
    String child = "type: template\nname: T\nchildren:\n  - key: F\n    name: F\n    type: ";
    String options = "\n    values: [{label: x}]";
    // These types always hold a list, so whether they repeat is not a setting.
    for (String type : List.of("checkbox-field" + options, "multi-select-list-field" + options, "attribute-value-field"))
      for (boolean multiple : List.of(true, false)) {
        String yaml = child + type + "\n    configuration: {minItems: 0, multiple: " + multiple + "}\n";
        assertRefused("multiple", "/children/F/configuration",
          () -> compact.readTemplateSchemaArtifact(ArtifactSourceParser.yaml(yaml)));
        compact.readTemplateSchemaArtifact(ArtifactSourceParser.yaml(yaml.replace(", multiple: " + multiple, "")));
      }
    // A static field holds no answer, so it maps to no property.
    assertRefused("propertyIri", "/children/F/configuration", () -> compact.readTemplateSchemaArtifact(ArtifactSourceParser.yaml(
      child + "static-section-break\n    configuration: {propertyIri: \"https://example.org/p\"}\n")));
  }

  @Test public void aTimeFormatIsRefusedWhereThePrecisionHasNoTime() throws Exception
  {
    YamlArtifactReader compact = new YamlArtifactReader(true);
    String field = "type: temporal-field\nname: F\ndatatype: xsd:%s\ngranularity: %s\ninputTimeFormat: 24h\n";
    for (String granularity : List.of("year", "month", "day"))
      assertRefused("inputTimeFormat", "/",
        () -> compact.readFieldSchemaArtifact(ArtifactSourceParser.yaml(field.formatted("date", granularity))));
    compact.readFieldSchemaArtifact(ArtifactSourceParser.yaml(field.formatted("time", "minute")));
  }

  @Test public void anElementOccurrenceMayStateItsTypeBesideItsChildren() throws Exception
  {
    String typed = INSTANCE.replace("  Block:\n", "  Block:\n    type: element-instance\n");
    assertEquals(instance(INSTANCE), instance(typed));
    ArtifactParseException refused = assertThrows(ArtifactParseException.class,
      () -> instance(typed.replace("element-instance", "instance")));
    assertEquals("type", refused.getFieldKey());
    assertEquals("/children/Block", refused.getPath());
  }

  @Test public void aChoiceOptionIsALabelAndASelection() throws Exception
  {
    String radio = TEMPLATE.replace("type: text-field\n    name: \"Title\"",
      "type: radio-field\n    name: \"Title\"\n    values:\n      - label: \"a\"");
    assertTrue(template(radio).getFieldSchemaArtifact("Title").valueConstraints().isPresent());
    assertRefused("type", "/children/Title/values/0", () -> template(radio.replace("- label: \"a\"", "- label: \"a\"\n        type: class")));
  }

  @Test public void aFieldsSettingsStatedForAnElementAreRefused() throws Exception
  {
    for (String setting : java.util.List.of("continuePreviousLine", "valueRecommendation", "hidden", "required",
      "recommended")) {
      String stated = TEMPLATE.replace("      propertyIri: \"https://example.org/properties/block\"\n",
        "      propertyIri: \"https://example.org/properties/block\"\n      " + setting + ": true\n");
      assertRefused(setting, "/children/Block/configuration", () -> template(stated));
    }
  }

  @Test public void anAnnotationIsALiteralOrAnIri() throws Exception
  {
    String annotated = TEMPLATE + "annotations:\n  \"https://example.org/note\":\n    value: \"A note\"\n";
    assertTrue(template(annotated).annotations().isPresent());
    assertRefused("id", "/annotations/https://example.org/note",
      () -> template(annotated + "    id: \"https://example.org/note\"\n"));
  }

  @Test public void aChildMayLeaveItsModelVersionToTheDocument() throws Exception
  {
    // A writer states every child's model version, and a hand-written document often states only its own.
    String unstated = TEMPLATE.replaceFirst("(key: \"Title\"[\\s\\S]*?)    modelVersion: \\S+\n", "$1");
    assertTrue(unstated.length() < TEMPLATE.length());
    assertEquals(template(TEMPLATE), template(unstated));
  }

  @Test public void aChildOfAnotherModelVersionIsRefused() throws Exception
  {
    ArtifactParseException refused = assertThrows(ArtifactParseException.class,
      () -> template(TEMPLATE.replaceFirst("(key: \"Title\"[\\s\\S]*?modelVersion: )\\S+", "$11.0.0")));
    assertEquals("/children/Title", refused.getPath(), refused.getMessage());
    assertTrue(refused.getParseErrorMessage().startsWith("Expecting model version"), refused.getMessage());
  }

  @Test public void aScalarBesideAnInstancesChildrenIsRefused() throws Exception
  {
    assertRefused("bogusKey", "/", () -> instance(INSTANCE + "bogusKey: 1\n"));
  }

  @Test public void aMisspelledKeyOfAFieldValueIsRefusedWhereItIs() throws Exception
  {
    assertRefused("labl", "/children/Title", () -> instance(INSTANCE.replace("value: \"A title\"\n",
      "value: \"A title\"\n    labl: \"x\"\n")));
  }

  @Test public void aMisspelledKeyInsideAnAttributeIsRefusedWhereItIs() throws Exception
  {
    assertRefused("valu", "/children/Extra/Colour", () -> instance(INSTANCE.replace("value: \"red\"",
      "valu: \"red\"")));
    assertRefused("valu", "/children/Block/children/More/Weight", () -> instance(INSTANCE.replace("value: \"3\"",
      "valu: \"3\"")));
  }

  @Test public void anAttributeNameIsTheDocumentsOwnChoice() throws Exception
  {
    TemplateInstanceArtifact instance = instance(INSTANCE.replace("Colour:", "descripton:"));
    assertTrue(Objects.requireNonNull(instance.attributeValueFieldInstanceGroups().get("Extra")).containsKey("descripton"));
  }

  @Test public void aScalarBesideAnElementsChildrenIsRefused() throws Exception
  {
    assertRefused("labl", "/children/Block", () -> instance(INSTANCE.replace("    children:\n",
      "    labl: \"x\"\n    children:\n")));
  }

  @Test public void aGroupBesideChildrenIsRefused() throws Exception
  {
    String group = "%sMore:\n%s  Weight:\n%s    value: \"3\"\n";
    assertRefused("More", "/", () -> instance(INSTANCE + group.formatted("", "", "")));
    assertRefused("More", "/children/Block", () -> instance(INSTANCE.replace("    children:\n",
      group.formatted("    ", "    ", "    ") + "    children:\n")));
    assertRefused("More", "/", () -> reader.readElementInstanceArtifact(
      ArtifactSourceParser.yaml("type: element-instance\n" + group.formatted("", "", ""))));
  }

  /** Each key an answer or an element occurrence can have makes its mapping one of those, and never a group. */
  @ParameterizedTest
  @ValueSource(strings = {"value", "id", "label", "notation", "language", "datatype", "instanceType",
    "vocabulary", "type", "children", "annotations"})
  public void anAttributeMayNotTakeAKeyOfAnAnswerOrAnElement(String name) throws Exception
  {
    ArtifactParseException refused = assertThrows(ArtifactParseException.class,
      () -> instance(INSTANCE.replace("Colour:", name + ":")));
    assertEquals("\"" + name + "\" is a reserved name (annotations, children, datatype, id, instanceType, label, "
      + "language, notation, type, value, vocabulary) and cannot name an attribute at /children/Extra/" + name,
      refused.getMessage());
    assertThrows(IllegalArgumentException.class, () -> TemplateInstanceArtifact.builder().withAttributeValueFieldGroup(
      "Extra", new LinkedHashMap<>(Map.of(name, TextFieldInstance.builder().withValue("red").build()))));
    String capitalized = name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
    assertEquals(Set.of(capitalized), Objects.requireNonNull(instance(INSTANCE.replace("Colour:", capitalized + ":"))
      .attributeValueFieldInstanceGroups().get("Extra")).keySet());
  }

  @Test public void theKeysOfAMappingSayWhatItIs() throws Exception
  {
    TemplateInstanceArtifact instance = instance("""
      type: instance
      name: "Kinds"
      isBasedOn: "https://repo.metadatacenter.org/templates/t1"
      children:
        children:
          Colour:
            value: "red"
        Stub:
          type: element-instance
        Term:
          id: "https://example.org/terms/1"
        type:
          Weight:
            value: "3"
      """);
    assertEquals(Set.of("children", "type"), instance.attributeValueFieldInstanceGroups().keySet());
    assertEquals(Set.of("Stub"), instance.singleInstanceElementInstances().keySet());
    assertEquals(Set.of("Term"), instance.singleInstanceFieldInstances().keySet());
  }

  @Test public void aMappingThatIsNoneOfTheThreeIsRefused()
  {
    String answer = "value: \"A title\"";
    String group = "  Extra:\n    Colour:\n      value: \"red\"\n";
    // A misspelled answer key leaves a group whose attribute is not a mapping.
    assertMalformed("valeu", "/children/Title", "Expected a mapping for the attribute valeu", answer, "valeu: \"A title\"");
    assertMalformed("type", "/children/Title", "Invalid type", answer, answer + "\n    type: \"text-field\"");
    // A list holds answers or element occurrences, and a group is neither.
    assertMalformed("0", "/children/Extra", "A list holds answers or element occurrences", group,
      "  Extra:\n  - Colour:\n      value: \"red\"\n");
    assertMalformed("1", "/children/Extra", "A list holds answers or element occurrences", group,
      "  Extra:\n  - value: \"red\"\n  - Colour:\n      value: \"red\"\n");
  }

  private void assertMalformed(String key, String path, String message, String from, String to)
  {
    assertTrue(INSTANCE.contains(from), from);
    ArtifactParseException refused = assertThrows(ArtifactParseException.class, () -> instance(INSTANCE.replace(from, to)));
    assertTrue(refused.getParseErrorMessage().startsWith(message), refused.getMessage());
    assertEquals(key, refused.getFieldKey(), refused.getMessage());
    assertEquals(path, refused.getPath(), refused.getMessage());
  }
}
