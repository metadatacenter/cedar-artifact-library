package org.metadatacenter.artifacts.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.ArtifactSourceParser;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class YamlFieldValidationTest
{
  @ParameterizedTest
  @ValueSource(strings = {
    "type: template\nname: T\nchildren:\n  - key: F\n    type: radio-field\n    name: F\n    configuration: {multiple: true, maxItems: 3}\n    values: [{label: A}]",
    "type: template\nname: T\nchildren:\n  - key: F\n    type: static-section-break\n    name: F\n    configuration: {multiple: true, maxItems: 3}",
    "type: radio-field\nname: Choice\nvalues: [A, B]",
    "type: radio-field\nname: Choice\nvalues: [{label: A}, B]",
    "type: controlled-term-field\nname: Term\ndatatype: iri\nvalues: [CL]",
    "type: controlled-term-field\nname: Term\ndatatype: iri\nactions: [delete]",
    "type: text-field\nname: F\naltLabels: A",
    "type: template\nname: T\nchildren:\n  - key: F\n    type: text-field\n    name: F\n    configuration: {multiple: true, minItems: 2.0}",
    "type: temporal-field\nname: F\ndatatype: xsd:date\ngranularity: hour",
    "type: controlled-term-field\nname: F\nvalues: [{type: branch, vocabulary: {acronym: EX, system: bioportal, name: Test}, termBaseIri: urn:ex, termBaseLabel: Root, termMaxDepth: -1}]",
    "type: controlled-term-field\nname: F\nvalues: [{type: ontology, vocabulary: {acronym: EX, system: bioportal, name: Test}, termCount: -1}]",
    "type: radio-field\nname: Choice\nvalues: [{label: A}, {label: A}]",
    "type: text-field\nname: F\naltLabels: [A, 2]",
    "type: radio-field\nname: F\nvalues: {label: A}",
    "type: controlled-term-field\nname: Term\ndatatype: iri\nactions: [{}]",
    "type: template\nname: T\nchildren:\n  - key: F\n    type: text-field\n    name: F\n    configuration: {multiple: true, maxItems: 2.0}",
    "type: static-image\nname: F\nwidth: 2.0",
    "type: temporal-field\nname: F\ndatatype: xsd:date\ngranularity: hour\ntimezoneEnabled: false",
    "type: template\nname: T\nchildren:\n  - key: F\n    type: element\n    name: F\n    configuration: {multiple: true, minItems: 2.0}",
    "type: template\nname: T\nchildren:\n  - key: F\n    type: checkbox-field\n    name: F\n    configuration: {multiple: true, minItems: 2.0}",
    "type: template\nname: T\nchildren:\n  - key: F\n    type: single-select-list-field\n    name: F\n    configuration: {multiple: true, minItems: 2.0}"
  })
  void refusesInvalidSettingsBeforeWriting(String yaml) throws Exception
  {
    var reader = new YamlArtifactReader(true);
    var document = ArtifactSourceParser.yaml(yaml);
    if (yaml.startsWith("type: template"))
      assertThrows(RuntimeException.class, () -> reader.readTemplateSchemaArtifact(document));
    else
      assertThrows(RuntimeException.class, () -> reader.readFieldSchemaArtifact(document));
  }

  @ParameterizedTest
  @ValueSource(strings = {"radio-field", "single-select-list-field", "multi-select-list-field", "checkbox-field"})
  void refusesRepeatedLabelsRegardlessOfSelection(String type) throws Exception
  {
    var doc = ArtifactSourceParser.yaml("type: " + type + "\nname: Choice\nvalues: "
      + "[{label: A, selected: false}, {label: B}, {label: A}]");
    var error = assertThrows(ArtifactParseException.class, () -> new YamlArtifactReader(true).readFieldSchemaArtifact(doc));
    assertEquals("values", error.getFieldKey());
    assertEquals("Option labels must be unique", error.getParseErrorMessage());
  }

  @ParameterizedTest
  @ValueSource(strings = {"radio-field", "single-select-list-field"})
  void refusesTwoSelectionsOnSingleChoice(String type) throws Exception
  {
    var doc = ArtifactSourceParser.yaml("type: " + type + "\nname: Choice\nvalues: "
      + "[{label: A, selected: true}, {label: B, selected: true}]");
    var error = assertThrows(ArtifactParseException.class, () -> new YamlArtifactReader(true).readFieldSchemaArtifact(doc));
    assertEquals("A single-choice field can select only one option", error.getParseErrorMessage());
  }

  @Test
  void repeatingASingleChoiceDoesNotAllowTwoSelections() throws Exception
  {
    var doc = ArtifactSourceParser.yaml("""
      type: template
      name: Form
      children:
        - key: F
          type: single-select-list-field
          name: F
          configuration: {multiple: true, maxItems: 3}
          values: [{label: A, selected: true}, {label: B, selected: true}]
      """);
    var error = assertThrows(ArtifactParseException.class, () -> new YamlArtifactReader(true).readTemplateSchemaArtifact(doc));
    assertEquals("/F", error.getPath());
    assertEquals("A single-choice field can select only one option", error.getParseErrorMessage());
  }

  @ParameterizedTest
  @ValueSource(strings = {"multi-select-list-field", "checkbox-field"})
  void keepsMultipleDistinctSelections(String type) throws Exception
  {
    var doc = ArtifactSourceParser.yaml("type: " + type + "\nname: Choice\nvalues: "
      + "[{label: A, selected: true}, {label: B, selected: true}]");
    var field = new YamlArtifactReader(true).readFieldSchemaArtifact(doc);
    var options = field.valueConstraints().orElseThrow().asTextValueConstraints().literals();
    assertEquals(2, options.stream().filter(option -> option.isSelectedByDefault()).count());
  }
}
