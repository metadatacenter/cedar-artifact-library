package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.ArtifactSourceParser;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlValueConstraintReader;
import org.metadatacenter.artifacts.model.renderer.ArtifactRenderException;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.JsonValueConstraintRenderer;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class YamlTermConventionTest
{
  private static final String FIELD = """
    type: controlled-term-field
    name: Colour
    datatype: iri
    values:
    - type: term
      source: LOCAL
      termIri: urn:colour:red
      termLabel: Red
    actions:
    - action: delete
      source: LOCAL
      sourceServiceUri: https://example.org/colours
      termIri: urn:colour:blue
    """;

  @Test
  void termAndBranchIdentityPrecedeTheVocabulary() throws Exception
  {
    String document = """
      type: controlled-term-field
      name: Colour
      datatype: iri
      values:
      - type: term
        vocabulary: {acronym: COL, system: bioportal}
        termIri: urn:colour:red
        termLabel: Red
      - type: branch
        vocabulary: {acronym: COL, system: bioportal, name: Colours}
        termBaseIri: urn:colour
        termBaseLabel: Colour
      """;
    var field = new YamlArtifactReader(true).readFieldSchemaArtifact(ArtifactSourceParser.yaml(document));
    var rule = new YamlValueConstraintReader(true).readValueConstraintArtifact(
      ArtifactSourceParser.yaml(document.replace("controlled-term-field", "value-constraint")));
    for (boolean compact : new boolean[]{false, true}) {
      for (String text : List.of(YamlSerializer.getYAML(field, compact, true),
        YamlSerializer.getYAML(rule, compact, true))) {
        var values = (List<?>) ArtifactSourceParser.yaml(text).get("values");
        assertEquals(2, values.size());
        for (Object value : values) {
          var item = (Map<?, ?>) value;
          var keys = item.keySet().stream().limit(4).toList();
          assertEquals("term".equals(item.get("type"))
            ? List.of("type", "termIri", "termLabel", "vocabulary")
            : List.of("type", "termBaseIri", "termBaseLabel", "vocabulary"), keys);
        }
      }
    }
  }

  @Test
  void inlineExclusionsStayWithTheirOntology() throws Exception
  {
    String yaml = """
      type: controlled-term-field
      name: Colour
      datatype: iri
      values:
      - type: ontology
        vocabulary: {acronym: COL, system: bioportal, name: Colours}
        exclusions: [urn:colour:red, urn:colour:blue]
      """;
    var field = new YamlArtifactReader(true).readFieldSchemaArtifact(ArtifactSourceParser.yaml(yaml));
    for (boolean compact : new boolean[]{false, true}) {
      var result = new YamlArtifactReader(compact).readFieldSchemaArtifact(
        ArtifactSourceParser.yaml(YamlSerializer.getYAML(field, compact, true)));
      var json = new JsonArtifactRenderer().renderFieldSchemaArtifact(result);
      assertEquals("[\"urn:colour:red\",\"urn:colour:blue\"]", json.at("/_valueConstraints/ontologies/0/exclusions").toString());
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"LOCAL", "caDSR", "CEDAR", "Study protocol", "OBI"})
  void structureDeterminesTheJsonType(String source) throws Exception
  {
    for (boolean listed : new boolean[]{false, true}) {
      String text = FIELD.replace("LOCAL", source);
      if (!listed) text = text.replace("source: ", "vocabulary:\n    system: bioportal\n    acronym: ")
        .replace("  sourceServiceUri:", "    serviceUri:");
      var field = new YamlArtifactReader(true).readFieldSchemaArtifact(ArtifactSourceParser.yaml(text));
      var renderer = new JsonArtifactRenderer();
      var json = renderer.renderFieldSchemaArtifact(field);
      for (String group : new String[]{"classes", "actions"}) {
        var entry = json.at("/_valueConstraints/" + group + "/0");
        assertEquals(listed ? "Value" : "OntologyClass", entry.path("type").textValue());
        assertEquals(source, entry.path("source").textValue());
      }
      assertEquals("https://example.org/colours", json.at("/_valueConstraints/actions/0/sourceUri").textValue());
      var restored = new JsonArtifactReader().readFieldSchemaArtifact(json);
      for (boolean compact : new boolean[]{false, true}) {
        String yaml = YamlSerializer.getYAML(restored, compact, true);
        assertFalse(yaml.contains("termType:"));
        assertEquals(!listed, yaml.contains("vocabulary:"));
        assertEquals(listed && !source.equals("CEDAR"), yaml.contains("source:"));
        var back = new YamlArtifactReader(compact).readFieldSchemaArtifact(ArtifactSourceParser.yaml(yaml));
        assertEquals(json.get("_valueConstraints"), renderer.renderFieldSchemaArtifact(back).get("_valueConstraints"));
      }
      String definition = text.substring(0, text.indexOf("actions:")).replace("controlled-term-field", "value-constraint");
      var rules = new YamlValueConstraintReader(true).readValueConstraintArtifact(ArtifactSourceParser.yaml(definition));
      var entry = new JsonValueConstraintRenderer().renderValueConstraintArtifact(rules).at("/_valueConstraints/values/0");
      assertEquals("class", entry.get("type").textValue());
      assertEquals(listed ? "value" : "class", entry.get("termType").textValue());
      assertEquals(source, entry.get("sourceAcronym").textValue());
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"version", "iri", "sourceSystem"})
  void contradictoryValueKeepsItsJsonAndCannotSilentlyLoseMetadata(String key) throws Exception
  {
    var field = new YamlArtifactReader(true).readFieldSchemaArtifact(ArtifactSourceParser.yaml(FIELD));
    var renderer = new JsonArtifactRenderer();
    var json = renderer.renderFieldSchemaArtifact(field);
    ObjectNode entry = (ObjectNode)json.at("/_valueConstraints/classes/0");
    switch (key) {
      case "iri" -> entry.put(key, "urn:colours");
      case "sourceSystem" -> entry.put(key, "bioportal");
      default -> entry.putObject(key).put("id", "release");
    }
    var restored = new JsonArtifactReader().readFieldSchemaArtifact(json);
    assertEquals(json.get("_valueConstraints"), renderer.renderFieldSchemaArtifact(restored).get("_valueConstraints"));
    for (boolean compact : new boolean[]{false, true}) {
      var error = assertThrows(ArtifactRenderException.class, () -> YamlSerializer.getYAML(restored, compact, true));
      assertTrue(error.getMessage().contains("urn:colour:red"));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"", ", system: null", ", system: ''", ", system: '  '", ", system: 7",
    ", system: true", ", system: []", ", system: {}"})
  void everyVocabularyRequiresANonblankSystem(String invalid)
  {
    var reader = new YamlArtifactReader(true);
    String header = "type: controlled-term-field\nname: Colour\ndatatype: iri\nvalues:\n";
    String binding = "  vocabulary: {acronym: COL" + invalid;
    for (String item : new String[] {
      "- type: term\n" + binding + "}\n  termIri: urn:red\n  termLabel: Red\n",
      "- type: ontology\n" + binding + ", name: Colours}\n",
      "- type: branch\n" + binding + ", name: Colours}\n  termBaseIri: urn:red\n  termBaseLabel: Red\n"
    }) {
      var error = assertThrows(ArtifactParseException.class, () ->
        reader.readFieldSchemaArtifact(ArtifactSourceParser.yaml(header + item)));
      assertTrue(error.getMessage().contains("system"), error::getMessage);
      String rules = header.replace("controlled-term-field", "value-constraint") + item;
      assertThrows(RuntimeException.class, () ->
        new YamlValueConstraintReader(true).readValueConstraintArtifact(ArtifactSourceParser.yaml(rules)));
    }
    String action = FIELD.replace("source: LOCAL\n  sourceServiceUri: https://example.org/colours",
      "vocabulary: {acronym: COL, serviceUri: template" + invalid + "}");
    assertThrows(ArtifactParseException.class, () -> reader.readFieldSchemaArtifact(ArtifactSourceParser.yaml(action)));
  }

  @Test void actionsRecoverTheirSystemWithoutAddingAJsonKey() throws Exception
  {
    String text = FIELD.replace("source: LOCAL", "vocabulary:\n    acronym: COL\n    system: agroportal")
      .replace("  sourceServiceUri:", "    serviceUri:");
    var reader = new YamlArtifactReader(true);
    var field = reader.readFieldSchemaArtifact(ArtifactSourceParser.yaml(text));
    var json = new JsonArtifactRenderer().renderFieldSchemaArtifact(field);
    assertEquals("agroportal", json.at("/_valueConstraints/classes/0/sourceSystem").textValue());
    assertFalse(json.at("/_valueConstraints/actions/0").has("sourceSystem"));
    for (boolean compact : new boolean[]{true, false}) {
      var restored = new JsonArtifactReader().readFieldSchemaArtifact(json);
      String yaml = YamlSerializer.getYAML(restored, compact, true);
      assertEquals(2, yaml.lines().filter(line -> line.contains("system:") && line.contains("agroportal")).count());
      new YamlArtifactReader(compact).readFieldSchemaArtifact(ArtifactSourceParser.yaml(yaml));
    }
    assertThrows(ArtifactParseException.class, () ->
      reader.readFieldSchemaArtifact(ArtifactSourceParser.yaml(text.replaceFirst("agroportal", "bioportal"))));
  }

  @Test void implicitJsonSystemIsExplicitOnlyAfterYamlConversion() throws Exception
  {
    var renderer = new JsonArtifactRenderer();
    var field = new YamlArtifactReader(true).readFieldSchemaArtifact(ArtifactSourceParser.yaml(
      FIELD.replaceFirst("source: LOCAL", "vocabulary: {acronym: COL, system: bioportal}")));
    var json = renderer.renderFieldSchemaArtifact(field);
    ((ObjectNode)json.at("/_valueConstraints/classes/0")).remove("sourceSystem");
    var restored = new JsonArtifactReader().readFieldSchemaArtifact(json);
    assertFalse(renderer.renderFieldSchemaArtifact(restored).at("/_valueConstraints/classes/0").has("sourceSystem"));
    for (boolean compact : new boolean[]{true, false}) {
      String yaml = YamlSerializer.getYAML(restored, compact, true);
      var back = new YamlArtifactReader(compact).readFieldSchemaArtifact(ArtifactSourceParser.yaml(yaml));
      assertEquals("bioportal", renderer.renderFieldSchemaArtifact(back).at("/_valueConstraints/classes/0/sourceSystem").textValue());
    }
  }

  @Test void retiredSpellingsAndInvalidPinsAreRefused()
  {
    for (String yaml : new String[]{FIELD.replace("type: term", "type: class"),
      FIELD.replace("type: term", "type: valueSet"), FIELD.replace("type: term", "type: value-set"),
      FIELD.replace("termLabel:", "termType: value\n  termLabel:"), FIELD.replace("source: LOCAL", "sourceAcronym: LOCAL"),
      FIELD.replace("source: LOCAL", "source: {name: OBI}"), FIELD.replace("source: LOCAL", "source: null"), FIELD.replace("source: LOCAL", "source: '   '"),
      FIELD.replace("source: LOCAL", "vocabulary: {}"), FIELD.replace("source: LOCAL", "vocabulary: null"),
      FIELD.replace("termLabel:", "vocabulary: {acronym: OBI, system: bioportal}\n  termLabel:"),
      FIELD.replace("termLabel:", "sourceVersion: {id: lost}\n  termLabel:"),
      FIELD.replace("sourceServiceUri:", "sourceUri:")})
      assertThrows(ArtifactParseException.class,
        () -> new YamlArtifactReader(true).readFieldSchemaArtifact(ArtifactSourceParser.yaml(yaml)), yaml);
  }
}
