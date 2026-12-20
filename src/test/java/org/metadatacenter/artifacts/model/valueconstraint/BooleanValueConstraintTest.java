package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.*;
import org.metadatacenter.artifacts.model.reader.*;
import org.metadatacenter.artifacts.model.renderer.*;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.*;

class BooleanValueConstraintTest
{
  private static final String DEFINITION = """
    type: value-constraint
    name: Frozen
    id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000042
    version: 1.2.2
    modelVersion: 1.7.0
    status: published
    datatype: xsd:boolean
    """;
  private static final String BOUND = """
    type: boolean-field
    name: Frozen
    modelVersion: 1.7.0
    constraint:
      id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000042
      version: 1.2.2
    """;
  private final JsonArtifactRenderer jsonWriter = new JsonArtifactRenderer();
  private final JsonArtifactReader jsonReader = new JsonArtifactReader();

  private static final String INLINE = "type: boolean-field\nname: Frozen\nmodelVersion: 1.6.0\ndatatype: xsd:boolean\n";
  private static final String INSTANCE = "type: instance\nname: Record\nisBasedOn: https://example.org/t\nchildren:\n"
    + "  Frozen:\n    datatype: xsd:boolean\n    value: ";

  @ParameterizedTest @ValueSource(booleans = {false, true})
  void roundTrip(boolean value) throws Exception {
    var answer = BooleanFieldInstance.builder().withValue(value).build();
    assertEquals(answer, BooleanFieldInstance.builder(answer).build());
    List<FieldInstanceArtifact> values = List.of(answer, BooleanFieldInstance.builder().build(), answer);
    var record = TemplateInstanceArtifact.builder().withName("Record").withIsBasedOn(URI.create("https://example.org/t"))
      .withMultiInstanceFieldInstances("Frozen", values)
      .withSingleInstanceFieldInstance("Text", TextFieldInstance.builder().withValue("false").build()).build();
    var json = jsonWriter.renderTemplateInstanceArtifact(record);
    assertTrue(json.at("/Frozen/0/@value").isBoolean());
    assertEquals(value, json.at("/Frozen/0/@value").booleanValue());
    assertTrue(json.at("/Frozen/1/@value").isNull());
    assertEquals(values, jsonReader.readTemplateInstanceArtifact(json).multiInstanceFieldInstances().get("Frozen"));
    for (boolean compact : List.of(false, true)) {
      var yaml = YamlSerializer.getYAML(record, compact, false);
      var read = new YamlArtifactReader(compact).readTemplateInstanceArtifact(ArtifactSourceParser.yaml(yaml));
      assertEquals(values, read.multiInstanceFieldInstances().get("Frozen"), yaml);
      assertEquals("false", jsonWriter.renderTemplateInstanceArtifact(read).at("/Text/@value").textValue());
    }
  }

  @ParameterizedTest @ValueSource(strings = {"true", "false", "True", "FALSE"})
  void defaultAndBinding(String token) {
    boolean expected = token.equalsIgnoreCase("true");
    var revision = definition(DEFINITION);
    assertEquals(revision, jsonDefinition(new JsonValueConstraintRenderer().renderValueConstraintArtifact(revision)));
    for (String source : List.of(INLINE, BOUND)) {
      var pending = field(source + "default: " + token);
      var resolved = (BooleanField)(source.equals(BOUND) ? ValueConstraintProjection.project(pending, revision) : pending);
      var json = jsonWriter.renderFieldSchemaArtifact(resolved);
      assertEquals(source.equals(BOUND) ? "1.7.0" : "1.6.0", json.path("schema:schemaVersion").asText());
      assertEquals("xsd:boolean", json.at("/_valueConstraints/booleanType").asText());
      assertEquals("boolean", json.at("/properties/@value/type/0").asText());
      assertEquals("null", json.at("/properties/@value/type/1").asText());
      assertTrue(json.at("/_valueConstraints/defaultValue").isBoolean());
      assertEquals(expected, json.at("/_valueConstraints/defaultValue").booleanValue());
      assertEquals(resolved, BooleanField.builder(resolved).build());
      var read = jsonReader.readFieldSchemaArtifact(json);
      assertEquals(resolved, source.equals(BOUND) ? ValueConstraintProjection.project(read, revision) : read);
      for (boolean compact : List.of(true, false)) {
        var yaml = new YamlArtifactRenderer(compact).renderFieldSchemaArtifact(resolved);
        assertEquals(expected, yaml.get("default"));
        assertEquals(source.equals(INLINE), yaml.containsKey("datatype"));
        assertEquals(pending, new YamlArtifactReader(compact).readFieldSchemaArtifact(yaml));
      }
    }
  }

  @ParameterizedTest @ValueSource(strings = {"yes", "no", "on", "off", "'false'", "'true'", "0", "1", "{}", "''"})
  void rejectNonBooleans(String token) {
    assertThrows(ArtifactParseException.class, () -> field(INLINE + "default: " + token));
    assertThrows(ArtifactParseException.class, () -> field(BOUND + "default: " + token));
    assertThrows(ArtifactParseException.class, () -> new YamlArtifactReader().readTemplateInstanceArtifact(yaml(INSTANCE + token)));
  }

  @Test void malformedConstraints() {
    assertThrows(ArtifactParseException.class, () -> field(INLINE + "default: null"));
    assertThrows(ArtifactParseException.class, () -> field(INLINE.replace("xsd:boolean", "xsd:int")));
    assertThrows(ArtifactParseException.class, () -> field(INLINE + "regex: foo"));
    assertThrows(ValueConstraintParseException.class, () -> definition(DEFINITION + "minValue: 1"));
    assertThrows(ValueConstraintException.class, () -> ValueConstraintProjection.project(field(BOUND),
      definition(DEFINITION.replace("xsd:boolean", "xsd:string"))));
    var json = jsonWriter.renderFieldSchemaArtifact(field(INLINE));
    var rules = (ObjectNode)json.path("_valueConstraints");
    assertFalse(rules.has("defaultValue"));
    rules.put("defaultValue", "false");
    assertThrows(ArtifactParseException.class, () -> jsonReader.readFieldSchemaArtifact(json));
    rules.putNull("defaultValue");
    assertThrows(ArtifactParseException.class, () -> jsonReader.readFieldSchemaArtifact(json));
    rules.remove("defaultValue");
    rules.put("booleanType", "xsd:int");
    assertThrows(ArtifactParseException.class, () -> jsonReader.readFieldSchemaArtifact(json));
  }

  @Test void repeatedElementsKeepClearedPosition() throws Exception {
    var element = ElementSchemaArtifact.builder().withName("Specimens").withIsMultiple(true)
      .withFieldSchema(BooleanField.builder().withName("Frozen").withDefaultValue(true).build()).build();
    var template = TemplateSchemaArtifact.builder().withName("Study").withElementSchema(element).build();
    var no = ElementInstanceArtifact.builder().withSingleInstanceFieldInstance("Frozen",
      BooleanFieldInstance.builder().withValue(false).build()).build();
    var missing = ElementInstanceArtifact.builder().build();
    var record = TemplateInstanceArtifact.builder().withName("Record").withIsBasedOn(URI.create("https://example.org/t"))
      .withMultiInstanceElementInstances("Specimens", List.of(no, missing, no)).build();
    var completed = jsonReader.readTemplateInstanceArtifact(jsonWriter.renderTemplateInstanceArtifact(template, record));
    for (boolean compact : List.of(true, false)) {
      var yaml = YamlSerializer.getYAML(completed, compact, true);
      var read = new YamlArtifactReader(compact).readTemplateInstanceArtifact(ArtifactSourceParser.yaml(yaml));
      var json = jsonWriter.renderTemplateInstanceArtifact(template, read);
      assertEquals(3, json.path("Specimens").size());
      assertTrue(json.at("/Specimens/1/Frozen/@value").isNull());
      for (int index : List.of(0, 2)) {
        var value = json.at("/Specimens/" + index + "/Frozen/@value");
        assertTrue(value.isBoolean() && !value.booleanValue());
      }
    }
  }

  @Test void clearAndRemoveDefault() {
    var original = BooleanField.builder().withName("Frozen").withDefaultValue(false).build();
    var cleared = BooleanField.builder(original).withoutDefaultValue().build();
    assertFalse(jsonWriter.renderFieldSchemaArtifact(cleared).path("_valueConstraints").has("defaultValue"));
    assertTrue(jsonWriter.renderFieldSchemaArtifact(original).at("/_valueConstraints/defaultValue").isBoolean());
    var answer = BooleanFieldInstance.builder().withValue(false).build();
    assertEquals(BooleanFieldInstance.builder().build(), BooleanFieldInstance.builder(answer).withoutValue().build());
  }

  @Test void requiredAnswersAndIncompleteSave() throws Exception {
    var validator = new org.metadatacenter.model.validation.CedarValidator();
    var id = URI.create("https://repo.metadatacenter.org/templates/10000000-0000-4000-8000-000000000001");
    var template = TemplateSchemaArtifact.builder().withName("T").withJsonLdId(id)
      .withFieldSchema(BooleanField.builder().withName("Frozen").withPropertyUri(URI.create("https://example.org/frozen"))
        .withRequiredValue(true).withDefaultValue(false).build()).build();
    var schema = jsonWriter.renderTemplateSchemaArtifact(template);
    var checked = validator.validateTemplate(schema);
    assertTrue(checked.isValid(), () -> checked.getFindings().toString());
    var record = TemplateInstanceArtifact.builder().withName("Record").withIsBasedOn(id).build();
    var json = jsonWriter.renderTemplateInstanceArtifact(template, record);
    var blank = validator.validateTemplateInstance(json, schema);
    assertFalse(blank.isValid());
    assertTrue(blank.canSave(), () -> blank.getFindings().toString());
    var child = (ObjectNode)json.path("Frozen");
    for (boolean answer : List.of(false, true)) {
      child.put("@value", answer);
      var result = validator.validateTemplateInstance(json, schema);
      assertTrue(result.isValid(), () -> result.getFindings().toString());
    }
    child.put("@value", "false");
    assertFalse(validator.validateTemplateInstance(json, schema).canSave());
  }

  @Test void completion() throws Exception {
    var template = TemplateSchemaArtifact.builder().withName("T").withFieldSchema(
      BooleanField.builder().withName("Frozen").withRequiredValue(true).withDefaultValue(false).build()).build();
    var record = TemplateInstanceArtifact.builder().withName("Record").withIsBasedOn(URI.create("https://example.org/t")).build();
    assertFalse(jsonWriter.renderTemplateInstanceArtifact(record).has("Frozen"));
    var json = jsonWriter.renderTemplateInstanceArtifact(template, record);
    assertTrue(json.at("/Frozen/@value").isNull());
    assertEquals("xsd:boolean", json.at("/Frozen/@type").textValue());
    assertTrue(jsonWriter.renderTemplateInstanceArtifact(template, jsonReader.readTemplateInstanceArtifact(json))
      .at("/Frozen/@value").isNull());
    var child = (ObjectNode)json.path("Frozen");
    child.put("@value", false);
    child.put("@type", BooleanFieldInstance.TYPE.toString());
    assertEquals(Optional.of(false), java.util.Objects.requireNonNull(jsonReader.readTemplateInstanceArtifact(json)
      .singleInstanceFieldInstances().get("Frozen")).booleanValue());
    child.putArray("@type").add("xsd:boolean").add("xsd:int");
    assertThrows(ArtifactParseException.class, () -> jsonReader.readTemplateInstanceArtifact(json));
    child.put("@type", "xsd:int");
    assertThrows(ArtifactParseException.class, () -> jsonReader.readTemplateInstanceArtifact(json));
    child.removeAll();
    child.put("@value", "false");
    var text = jsonReader.readTemplateInstanceArtifact(json);
    assertThrows(IllegalArgumentException.class, () -> jsonWriter.renderTemplateInstanceArtifact(template, text));
    for (String bad : List.of("{\"@value\":\"false\"}", "{\"@value\":0}", "{}", "{\"@value\":false,\"@language\":\"en\"}",
      "{\"@id\":\"https://example.org\",\"@value\":true}")) {
      child.removeAll();
      child.setAll(ArtifactSourceParser.json(bad));
      child.put("@type", "xsd:boolean");
      assertThrows(ArtifactParseException.class, () -> jsonReader.readTemplateInstanceArtifact(json));
    }
  }
}
