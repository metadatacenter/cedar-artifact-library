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

import static org.junit.jupiter.api.Assertions.*;

class YamlTermConventionTest
{
  private static final String FIELD = """
    type: controlled-term-field
    name: Colour
    datatype: iri
    values:
    - type: term
      sourceAcronym: LOCAL
      termIri: urn:colour:red
      termLabel: Red
      sourceVersion:
        id: release
    actions:
    - action: delete
      sourceAcronym: LOCAL
      sourceServiceUri: https://example.org/colours
      termIri: urn:colour:blue
    """;

  @Test
  void inlineExclusionsStayWithTheirOntology() throws Exception
  {
    String yaml = """
      type: controlled-term-field
      name: Colour
      datatype: iri
      values:
      - type: ontology
        sourceAcronym: COL
        sourceName: Colours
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
  @ValueSource(strings = {"LOCAL", "local", "OBI"})
  void theExactAcronymDeterminesTheJsonType(String source) throws Exception
  {
    String text = FIELD.replace("LOCAL", source);
    var field = new YamlArtifactReader(true).readFieldSchemaArtifact(ArtifactSourceParser.yaml(text));
    String type = source.equals("LOCAL") ? "Value" : "OntologyClass";
    var json = new JsonArtifactRenderer().renderFieldSchemaArtifact(field);
    assertEquals(type, json.at("/_valueConstraints/classes/0/type").textValue());
    assertEquals(type, json.at("/_valueConstraints/actions/0/type").textValue());
    assertEquals("release", json.at("/_valueConstraints/classes/0/version/id").textValue());
    assertEquals("https://example.org/colours", json.at("/_valueConstraints/actions/0/sourceUri").textValue());
    var restored = new JsonArtifactReader().readFieldSchemaArtifact(json);
    for (boolean compact : new boolean[]{false, true}) {
      String yaml = YamlSerializer.getYAML(restored, compact, true);
      assertTrue(yaml.contains("type: term"));
      assertFalse(yaml.contains("termType:"));
      assertTrue(yaml.contains("sourceVersion:"));
      assertTrue(yaml.contains("sourceServiceUri:"));
    }

    String definition = text.substring(0, text.indexOf("actions:")).replace("controlled-term-field", "value-constraint");
    var rules = new YamlValueConstraintReader(true).readValueConstraintArtifact(ArtifactSourceParser.yaml(definition));
    var entry = new JsonValueConstraintRenderer().renderValueConstraintArtifact(rules).at("/_valueConstraints/values/0");
    assertEquals("class", entry.get("type").textValue());
    assertEquals(source.equals("LOCAL") ? "value" : "class", entry.get("termType").textValue());
    assertEquals("release", entry.at("/version/id").textValue());
  }

  @ParameterizedTest
  @ValueSource(strings = {"classes", "actions"})
  void incompatibleTypesRemainRepresentableOnlyInJson(String group) throws Exception
  {
    var field = new YamlArtifactReader(true).readFieldSchemaArtifact(ArtifactSourceParser.yaml(FIELD));
    var renderer = new JsonArtifactRenderer();
    var json = renderer.renderFieldSchemaArtifact(field);
    String pointer = "/_valueConstraints/" + group + "/0";
    ((ObjectNode) json.at(pointer)).put("type", "OntologyClass");
    var restored = new JsonArtifactReader().readFieldSchemaArtifact(json);
    assertEquals("OntologyClass", renderer.renderFieldSchemaArtifact(restored).at(pointer + "/type").textValue());
    assertThrows(ArtifactRenderException.class, () -> YamlSerializer.getYAML(restored, false, true));
  }

  @Test void retiredSpellingsAndInvalidPinsAreRefused()
  {
    for (String yaml : new String[]{FIELD.replace("type: term", "type: class"),
      FIELD.replace("type: term", "type: valueSet"), FIELD.replace("type: term", "type: value-set"),
      FIELD.replace("termLabel:", "termType: value\n  termLabel:"), FIELD.replace("sourceVersion:", "version:"),
      FIELD.replace("sourceVersion:\n    id: release", "sourceVersion: typo"),
      FIELD.replace("sourceServiceUri:", "sourceUri:")})
      assertThrows(ArtifactParseException.class,
        () -> new YamlArtifactReader(true).readFieldSchemaArtifact(ArtifactSourceParser.yaml(yaml)), yaml);
  }
}
