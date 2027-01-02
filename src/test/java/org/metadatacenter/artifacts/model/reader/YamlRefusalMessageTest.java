package org.metadatacenter.artifacts.model.reader;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.metadatacenter.artifacts.model.core.ReservedNames;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/** What the YAML reader says when it refuses a document: the rule, in the keys of the document, and where it is broken. */
class YamlRefusalMessageTest
{
  private static final String INSTANCE = "type: instance\nname: I\nisBasedOn: 'https://example.org/t'\n";
  private static final String CONSTRAINT = "type: value-constraint\nname: C\n"
    + "id: 'https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001'\n"
    + "status: draft\nversion: 0.0.1\nmodelVersion: 1.7.0\n";
  private static final String TERM_FIELD = "type: controlled-term-field\nname: F\ndatatype: iri\n";
  private static final String ONTOLOGY = "type: ontology, vocabulary: {acronym: CL, system: bioportal, name: CL}";
  private static final String ACTION =
    "{action: delete, termIri: 'https://e.org/t', vocabulary: {acronym: CL, system: bioportal, serviceUri: 'https://e.org/s'}}";

  private static String child(String type, String keys)
  {
    return "type: template\nname: T\nchildren:\n- {key: F, type: " + type + ", name: F, " + keys + "}\n";
  }

  private static Stream<Arguments> refusals()
  {
    List<Arguments> cases = new ArrayList<>(List.of(
      arguments("a list for a string", "type: text-field\nname: [F]\n", "Expected a string, not a list at /name"),
      arguments("a mapping for a string", "type: text-field\nname: F\ndescription: {a: b}\n",
        "Expected a string, not a mapping at /description"),
      arguments("a missing key", "type: text-field\n", "Missing required key at /name"),
      arguments("a date that is not one", INSTANCE + "createdOn: yesterday\n",
        "Expected a date and time with a UTC offset, such as 2026-05-01T09:30:00-07:00, not \"yesterday\" at /createdOn"),
      arguments("an unknown key inside a child", child("text-field", "colour: red"),
        "Unknown key \"colour\"; it is not part of this artifact's YAML form at /children/F/colour"),
      arguments("bounds the wrong way round", child("checkbox-field", "values: [{label: a}], configuration: {minItems: 3, maxItems: 2}"),
        "minItems must be less than or equal to maxItems in checkbox field F at /children/F"),
      arguments("bounds on a child that does not repeat", child("text-field", "configuration: {minItems: 1}"),
        "Only a child that repeats takes minItems; a repeating child states multiple: true at /children/F/configuration/minItems"),
      arguments("a term's preferred label in an answer", INSTANCE + "children:\n  F: {id: 'https://e.org/t', prefLabel: t}\n",
        "An answer takes no prefLabel; a field definition states a term's preferred label under termLabel"
          + " at /children/F/prefLabel"),
      arguments("a system that is not a token", INSTANCE
          + "children:\n  F: {id: 'https://e.org/t', vocabulary: {system: BioPortal}}\n",
        "A vocabulary system is a lowercase letter followed by lowercase letters, digits or hyphens, such as bioportal"
          + " at /children/F/vocabulary/system"),
      arguments("an attribute that holds an IRI", INSTANCE + "children:\n  G:\n    a: {id: 'https://e.org/t'}\n",
        "An attribute takes a value, not an IRI at /children/G/a/id"),
      arguments("an attribute named as the instance's own metadata", INSTANCE + "children:\n  G:\n    '@id': {value: x}\n",
        "attribute-value field name @id is reserved for instance metadata at /children/G"),
      arguments("an attribute named as a sibling", INSTANCE + "children:\n  b: {value: x}\n  G:\n    b: {value: y}\n",
        "at least one of field instance names [b] of attribute-value field G already present in parent instance at /children/G"),
      arguments("a repeated instance type", INSTANCE + "instanceType: ['https://e.org/T', 'https://e.org/T']\n",
        "Instance type https://e.org/T occurs more than once at /instanceType"),
      arguments("an entry with no type", TERM_FIELD + "values:\n- {termIri: 'https://e.org/t', termLabel: t}\n",
        "An entry states its type: ontology, term or branch at /values/0/type"),
      arguments("a term with no label", TERM_FIELD + "values:\n- {type: term, termIri: 'https://e.org/t'}\n",
        "Missing required key at /values/0/termLabel"),
      arguments("a prefixed name among exclusions", TERM_FIELD + "values:\n- {" + ONTOLOGY + ", exclusions: ['obo:CL_1']}\n",
        "Excluded term \"obo:CL_1\" must be an IRI written in full, not a prefixed name such as schema:name"
          + " at /values/0/exclusions/0"),
      arguments("a repeated action", TERM_FIELD + "values:\n- {" + ONTOLOGY + "}\nactions:\n- " + ACTION + "\n- " + ACTION + "\n",
        "This action repeats an earlier one at /actions/1"),
      arguments("a duration minimum above its maximum", CONSTRAINT + "datatype: xsd:duration\nminValue: PT2H\nmaxValue: PT1H\n",
        "Duration minimum exceeds maximum at /minValue"),
      arguments("decimal places on an integer", CONSTRAINT + "datatype: xsd:int\nminValue: 1\ndecimalPlaces: 2\n",
        "An integer datatype cannot have decimal places at /decimalPlaces"),
      arguments("negative decimal places", "type: numeric-field\nname: N\ndatatype: xsd:decimal\ndecimalPlaces: -1\n",
        "decimalPlaces must be a nonnegative integer at /"),
      arguments("a repeated alternate label", "type: text-field\nname: F\naltLabels: [a, b, a]\n",
        "\"a\" occurs more than once at /altLabels/2")));
    for (String type : List.of("radio-field", "single-select-list-field"))
      cases.add(arguments("a default other than the selected option of a " + type,
        "type: " + type + "\nname: F\nvalues: [{label: a, selected: true}, {label: b}]\ndefault: b\n",
        "The default of a single-choice field must be its selected option at /default"));
    for (String name : ReservedNames.CHILD_INSTANCE_YAML_KEYS)
      cases.add(arguments("an attribute named " + name, INSTANCE + "children:\n  G:\n    " + name + ": {value: x}\n",
        "\"" + name + "\" is a reserved name (annotations, children, datatype, id, instanceType, label, language, "
          + "notation, type, value, vocabulary) and cannot name an attribute at /children/G/" + name));
    return cases.stream();
  }

  private static void read(String yaml) throws Exception
  {
    var source = ArtifactSourceParser.yaml(yaml);
    YamlArtifactReader reader = new YamlArtifactReader(true);
    if (yaml.startsWith("type: instance"))
      reader.readTemplateInstanceArtifact(source);
    else if (yaml.startsWith("type: template"))
      reader.readTemplateSchemaArtifact(source);
    else if (yaml.startsWith("type: value-constraint"))
      new YamlValueConstraintReader().readValueConstraintArtifact(source);
    else
      reader.readFieldSchemaArtifact(source);
  }

  @ParameterizedTest(name = "{0}") @MethodSource("refusals")
  void aRefusalStatesTheRuleAndThePosition(String name, String yaml, String message)
  {
    String stated = Refusals.parseRefusal(() -> read(yaml)).getMessage();
    assertEquals(message, stated);
    assertFalse(stated.contains("org.metadatacenter") || stated.contains("java."), stated);
  }

  @ParameterizedTest @MethodSource("accepted")
  void aDocumentThatKeepsTheSameRulesIsRead(String yaml)
  {
    assertDoesNotThrow(() -> read(yaml));
  }

  private static Stream<String> accepted()
  {
    return Stream.of(
      "type: radio-field\nname: F\nvalues: [{label: a, selected: true}, {label: b}]\ndefault: a\n",
      "type: radio-field\nname: F\nvalues: [{label: a}, {label: b}]\ndefault: b\n",
      child("text-field", "configuration: {multiple: true, minItems: 1}"),
      TERM_FIELD + "values:\n- {" + ONTOLOGY + ", exclusions: ['http://purl.obolibrary.org/obo/CL_1']}\nactions:\n- " + ACTION + "\n",
      INSTANCE + "children:\n  F: {id: 'https://e.org/t', label: t, vocabulary: {system: bioportal}}\n  G:\n    Label: {value: x}\n");
  }
}
