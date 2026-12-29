package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueSetValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.ArtifactSourceParser;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.JsonValueConstraintReader;
import org.metadatacenter.artifacts.model.reader.ValueConstraintParseException;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlValueConstraintReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.JsonValueConstraintRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlValueConstraintRenderer;
import org.metadatacenter.artifacts.util.ControlledTermVersionFreezer;
import org.metadatacenter.artifacts.util.TerminologyServerClient;
import org.metadatacenter.artifacts.util.TerminologyValue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Per-source exclusions on an inline field's ontology and value-set entries, the projection of each coded operand
 * kind between YAML and JSON, and the refusal of per-source exclusions on a standalone definition, which removes
 * terms with {@code exclude} instead. Every vector is synthetic and stated here.
 */
class SourceExclusionsTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static final String VERSION_A = """
        version:
          id: aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
          effectiveDate: "2026-07-01"
          declaredVersion: "2026-07-01"
    """;

  /** Each operand's YAML entry, indented as an item of a {@code values} list. */
  private static final Map<String, String> OPERAND_YAML = Map.of(
    "cell", """
      - type: class
        sourceAcronym: SYN
        sourceIri: https://example.org/ontology/cell
        sourceSystem: bioportal
        termIri: https://example.org/ontology/cell#Cell1
        termType: class
        termLabel: cell
        termDisplayLabel: Cell of interest
        links:
          landingPage: https://example.org/catalog/cell
          icon: https://example.org/icons/cell.svg
    """ + VERSION_A,
    "other", """
      - type: class
        sourceAcronym: SYN
        sourceIri: https://example.org/ontology/other
        sourceSystem: ols
        termIri: https://example.org/ontology/cell#Cell1
        termType: class
        termLabel: cell
        version:
          id: cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc
          effectiveDate: "2026-09-29"
          declaredVersion: "2026-09-29"
    """,
    "ontology", """
      - type: ontology
        sourceAcronym: SYN
        sourceName: Synthetic Cell Ontology
        sourceUri: https://example.org/ontologies/SYN
        sourceIri: https://example.org/ontology/cell
        sourceSystem: bioportal
        termCount: 8
        version:
          id: bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb
          effectiveDate: "2025-04-01"
          declaredVersion: "2025-04-01"
    """,
    "external", """
      - type: valueSet
        sourceAcronym: VS
        termBaseIri: https://example.org/sets/colours
        termBaseLabel: Colours
        termCount: 3
        sourceSystem: bioportal
        version:
          id: cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc
          effectiveDate: "2026-09-29"
          declaredVersion: "2026-09-29"
    """,
    "depth1", """
      - type: branch
        sourceAcronym: SYN
        sourceName: Synthetic Cell Ontology
        sourceIri: https://example.org/ontology/cell
        sourceSystem: bioportal
        termBaseIri: https://example.org/ontology/cell#Cell1
        termBaseLabel: cell
        termMaxDepth: 1
    """ + VERSION_A,
    "depth2", """
      - type: branch
        sourceAcronym: SYN
        sourceName: Synthetic Cell Ontology
        sourceIri: https://example.org/ontology/cell
        sourceSystem: bioportal
        termBaseIri: https://example.org/ontology/cell#Cell1
        termBaseLabel: cell
        termMaxDepth: 2
    """ + VERSION_A);

  private static final String VERSION_A_JSON =
    "\"version\": {\"id\": \"" + "a".repeat(64) + "\", \"effectiveDate\": \"2026-07-01\", "
      + "\"declaredVersion\": \"2026-07-01\"}";

  /** Each operand's expected JSON group and entry. */
  private static final Map<String, String[]> OPERAND_JSON = Map.of(
    "cell", new String[] { "classes", """
      {"uri": "https://example.org/ontology/cell#Cell1", "source": "SYN", "label": "Cell of interest",
       "prefLabel": "cell", "type": "OntologyClass", "iri": "https://example.org/ontology/cell",
       "sourceSystem": "bioportal", %s,
       "links": {"landingPage": "https://example.org/catalog/cell", "icon": "https://example.org/icons/cell.svg"}}
      """.formatted(VERSION_A_JSON) },
    "other", new String[] { "classes", """
      {"uri": "https://example.org/ontology/cell#Cell1", "source": "SYN", "label": "cell", "prefLabel": "cell",
       "type": "OntologyClass", "iri": "https://example.org/ontology/other", "sourceSystem": "ols",
       "version": {"id": "%s", "effectiveDate": "2026-09-29", "declaredVersion": "2026-09-29"}}
      """.formatted("c".repeat(64)) },
    "ontology", new String[] { "ontologies", """
      {"uri": "https://example.org/ontologies/SYN", "acronym": "SYN", "name": "Synthetic Cell Ontology",
       "numTerms": 8, "iri": "https://example.org/ontology/cell", "sourceSystem": "bioportal",
       "version": {"id": "%s", "effectiveDate": "2025-04-01", "declaredVersion": "2025-04-01"}}
      """.formatted("b".repeat(64)) },
    "external", new String[] { "valueSets", """
      {"uri": "https://example.org/sets/colours", "vsCollection": "VS", "name": "Colours", "numTerms": 3,
       "sourceSystem": "bioportal",
       "version": {"id": "%s", "effectiveDate": "2026-09-29", "declaredVersion": "2026-09-29"}}
      """.formatted("c".repeat(64)) },
    "depth1", new String[] { "branches", """
      {"uri": "https://example.org/ontology/cell#Cell1", "source": "Synthetic Cell Ontology", "acronym": "SYN",
       "name": "cell", "maxDepth": 1, "iri": "https://example.org/ontology/cell", "sourceSystem": "bioportal", %s}
      """.formatted(VERSION_A_JSON) },
    "depth2", new String[] { "branches", """
      {"uri": "https://example.org/ontology/cell#Cell1", "source": "Synthetic Cell Ontology", "acronym": "SYN",
       "name": "cell", "maxDepth": 2, "iri": "https://example.org/ontology/cell", "sourceSystem": "bioportal", %s}
      """.formatted(VERSION_A_JSON) });

  private static final String CELL1 = "https://example.org/ontology/cell#Cell1";
  private static final String RED = "https://example.org/sets/colours#red";

  private static final String DEFINITION_ID =
    "https://repo.metadatacenter.org/value-constraints/20000000-0000-4000-8000-000000000001";

  // Helpers

  private static LinkedHashMap<String, Object> yaml(String source)
  {
    try {
      return ArtifactSourceParser.yaml(source);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static ObjectNode json(String source)
  {
    try {
      return ArtifactSourceParser.json(source);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static JsonNode tree(Object value)
  {
    return MAPPER.valueToTree(value);
  }

  /** A YAML exclusion list, indented as a key of a {@code values} item. */
  private static String exclusionsYaml(String... iris)
  {
    StringBuilder builder = new StringBuilder("    exclusions:\n");
    for (String iri : iris)
      builder.append("      - ").append(iri).append('\n');
    return builder.toString();
  }

  private static String operand(String name, String... exclusions)
  {
    String operand = requireNonNull(OPERAND_YAML.get(name), name);
    return exclusions.length == 0 ? operand : operand + exclusionsYaml(exclusions);
  }

  private static String fieldYaml(String... operands)
  {
    return """
      type: controlled-term-field
      name: Coded observation
      id: https://repo.metadatacenter.org/template-fields/50000000-0000-4000-8000-000000000001
      status: draft
      version: 0.0.1
      modelVersion: 1.6.0
      datatype: iri
      values:
      """ + String.join("", operands);
  }

  private static FieldSchemaArtifact readYamlField(String source)
  {
    return new YamlArtifactReader().readFieldSchemaArtifact(yaml(source));
  }

  private static ObjectNode jsonOf(FieldSchemaArtifact field)
  {
    return new JsonArtifactRenderer().renderFieldSchemaArtifact(field);
  }

  private static LinkedHashMap<String, Object> yamlOf(FieldSchemaArtifact field)
  {
    return new YamlArtifactRenderer(false).renderFieldSchemaArtifact(field);
  }

  private static FieldSchemaArtifact readJsonField(ObjectNode source)
  {
    return new JsonArtifactReader().readFieldSchemaArtifact(source);
  }

  private static ObjectNode expectedEntry(String name, String... exclusions)
  {
    ObjectNode entry = json(requireNonNull(OPERAND_JSON.get(name), name)[1]);
    if (exclusions.length > 0) {
      ArrayNode list = entry.putArray("exclusions");
      for (String iri : exclusions)
        list.add(iri);
    }
    return entry;
  }

  private static String groupOf(String name)
  {
    return requireNonNull(OPERAND_JSON.get(name), name)[0];
  }

  // Operand projections

  @ParameterizedTest
  @ValueSource(strings = { "cell", "other", "ontology", "external", "depth1", "depth2" })
  void eachOperandProjectsToItsLegacyGroupAndKeysAndBack(String name)
  {
    String source = fieldYaml(operand(name));
    FieldSchemaArtifact field = readYamlField(source);

    JsonNode constraints = jsonOf(field).get("_valueConstraints");
    for (String group : List.of("ontologies", "classes", "branches", "valueSets"))
      assertEquals(group.equals(groupOf(name)) ? 1 : 0, constraints.get(group).size(), group);
    assertEquals(expectedEntry(name), constraints.get(groupOf(name)).get(0));

    assertEquals(tree(yaml(source)), tree(yamlOf(field)));
    assertEquals(field, readJsonField(jsonOf(field)));
  }

  @Test
  void sameAcronymFromDistinctSourcesKeepsBothTermsInOrder()
  {
    String source = fieldYaml(operand("other"), operand("cell"));
    FieldSchemaArtifact field = readYamlField(source);

    ArrayNode classes = (ArrayNode)jsonOf(field).get("_valueConstraints").get("classes");
    assertEquals(2, classes.size());
    assertEquals(expectedEntry("other"), classes.get(0));
    assertEquals(expectedEntry("cell"), classes.get(1));
    assertEquals(classes.get(0).get("uri"), classes.get(1).get("uri"));
    assertEquals(classes.get(0).get("source"), classes.get(1).get("source"));

    FieldSchemaArtifact fromJson = readJsonField(jsonOf(field));
    assertEquals(field, fromJson);
    assertEquals(tree(yaml(source)), tree(yamlOf(fromJson)));
    assertEquals(field, new YamlArtifactReader().readFieldSchemaArtifact(yamlOf(fromJson)));
  }

  @Test
  void mixedControlGroupsEachOperandAndKeepsEveryEntry()
  {
    String source = fieldYaml(operand("cell"), operand("depth1"), operand("external"), operand("ontology"),
      operand("other"));
    FieldSchemaArtifact field = readYamlField(source);

    JsonNode constraints = jsonOf(field).get("_valueConstraints");
    assertEquals(List.of(expectedEntry("ontology")), elements(constraints.get("ontologies")));
    assertEquals(List.of(expectedEntry("cell"), expectedEntry("other")), elements(constraints.get("classes")));
    assertEquals(List.of(expectedEntry("depth1")), elements(constraints.get("branches")));
    assertEquals(List.of(expectedEntry("external")), elements(constraints.get("valueSets")));
    assertEquals(field, readJsonField(jsonOf(field)));
  }

  // Per-source exclusions in field documents (retired in YAML; legacy JSON still supported)

  @ParameterizedTest
  @ValueSource(strings = { "ontology", "external" })
  void yamlRefusesPerSourceExclusions(String name)
  {
    String excluded = name.equals("ontology") ? CELL1 : RED;
    String source = fieldYaml(operand(name, excluded));
    assertThrows(ArtifactParseException.class, () -> readYamlField(source));
  }

  @ParameterizedTest
  @ValueSource(strings = { "ontology", "external" })
  void legacyJsonExclusionsSurviveJsonRoundTripAndAreOmittedInYaml(String name)
  {
    String excluded = name.equals("ontology") ? CELL1 : RED;
    ObjectNode legacy = jsonOf(readYamlField(fieldYaml(operand(name))));
    ((ObjectNode)legacy.get("_valueConstraints").get(groupOf(name)).get(0)).putArray("exclusions").add(excluded);

    FieldSchemaArtifact fromJson = readJsonField(legacy);
    assertEquals(legacy, jsonOf(fromJson));
    LinkedHashMap<String, Object> asYaml = yamlOf(fromJson);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> values = (List<Map<String, Object>>)asYaml.get("values");
    requireNonNull(values).forEach(value -> assertFalse(value.containsKey("exclusions")));
  }

  @Test
  void jsonExclusionsKeepTheirOrderAndStayWithTheirOwnSource()
  {
    String blue = "https://example.org/sets/colours#blue";
    String green = "https://example.org/sets/colours#green";
    ObjectNode source = jsonOf(readYamlField(fieldYaml(operand("ontology"), operand("external"))));
    ((ObjectNode)source.get("_valueConstraints").get("ontologies").get(0)).putArray("exclusions").add(CELL1);
    var vsExclusions = ((ObjectNode)source.get("_valueConstraints").get("valueSets").get(0)).putArray("exclusions");
    vsExclusions.add(RED).add(blue).add(green);

    FieldSchemaArtifact field = readJsonField(source);
    ControlledTermValueConstraints model = field.valueConstraints().orElseThrow()
      .asControlledTermValueConstraints();
    assertEquals(List.of(URI.create(CELL1)), model.ontologies().get(0).exclusions());
    assertEquals(List.of(URI.create(RED), URI.create(blue), URI.create(green)),
      model.valueSets().get(0).exclusions());
    assertTrue(model.actions().isEmpty());

    JsonNode constraints = jsonOf(field).get("_valueConstraints");
    assertEquals(expectedEntry("ontology", CELL1), constraints.get("ontologies").get(0));
    assertEquals(expectedEntry("external", RED, blue, green), constraints.get("valueSets").get(0));
    assertFalse(constraints.has("exclusions"));
    assertFalse(constraints.has("exclude"));
    assertEquals(field, readJsonField(jsonOf(field)));
  }

  @Test
  void anEntryWithoutExclusionsStatesNone()
  {
    FieldSchemaArtifact field = readYamlField(fieldYaml(operand("ontology"), operand("external")));

    JsonNode constraints = jsonOf(field).get("_valueConstraints");
    assertFalse(constraints.get("ontologies").get(0).has("exclusions"));
    assertFalse(constraints.get("valueSets").get(0).has("exclusions"));
    assertEquals("1.6.0", jsonOf(field).get("schema:schemaVersion").asText());
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> values = (List<Map<String, Object>>)yamlOf(field).get("values");
    requireNonNull(values).forEach(value -> assertFalse(value.containsKey("exclusions")));
  }

  @Test
  void anEmptyJsonExclusionListReadsAsNone()
  {
    ObjectNode legacy = jsonOf(readYamlField(fieldYaml(operand("ontology"))));
    ((ObjectNode)legacy.get("_valueConstraints").get("ontologies").get(0)).putArray("exclusions");

    FieldSchemaArtifact field = readJsonField(legacy);

    assertEquals(List.of(), field.valueConstraints().orElseThrow().asControlledTermValueConstraints().ontologies()
      .get(0).exclusions());
  }

  @Test
  void malformedJsonExclusionsAreRefused()
  {
    for (String bad : List.of("\"" + CELL1 + "\"", "[1]", "[\"relative#term\"]",
      "[\"" + CELL1 + "\", \"" + CELL1 + "\"]")) {
      ObjectNode legacy = jsonOf(readYamlField(fieldYaml(operand("ontology"))));
      ((ObjectNode)legacy.get("_valueConstraints").get("ontologies").get(0)).set("exclusions", json(
        "{\"x\": " + bad + "}").get("x"));
      assertThrows(ArtifactParseException.class, () -> readJsonField(legacy), bad);
    }
  }

  @Test
  void malformedYamlExclusionsAreRefused()
  {
    String scalar = OPERAND_YAML.get("external") + "    exclusions: " + RED + "\n";
    String empty = OPERAND_YAML.get("external") + "    exclusions: []\n";
    String relative = operand("external", "relative#term");
    String repeated = operand("external", RED, RED);
    for (String bad : List.of(scalar, empty, relative, repeated))
      assertThrows(ArtifactParseException.class, () -> readYamlField(fieldYaml(bad)), bad);
  }

  @Test
  void entryRecordsRefuseRepeatedOrRelativeExclusions()
  {
    assertThrows(IllegalStateException.class, () -> new OntologyValueConstraint(Optional.of(URI.create(
      "https://example.org/ontologies/SYN")), "SYN", "Synthetic Cell Ontology", Optional.empty(), Optional.empty(),
      Optional.empty(), Optional.empty(), Optional.empty(), List.of(URI.create(CELL1), URI.create(CELL1))));
    assertThrows(IllegalStateException.class, () -> new ValueSetValueConstraint(URI.create(
      "https://example.org/sets/colours"), "VS", "Colours", Optional.empty(), Optional.empty(), Optional.empty(),
      Optional.empty(), Optional.empty(), List.of(URI.create("relative"))));
    List<URI> mutable = new ArrayList<>(List.of(URI.create(RED)));
    ValueSetValueConstraint entry = new ValueSetValueConstraint(URI.create("https://example.org/sets/colours"), "VS",
      "Colours", Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), mutable);
    mutable.clear();
    assertEquals(List.of(URI.create(RED)), entry.exclusions());
  }

  @Test
  void freezingAVersionKeepsTheExclusions()
  {
    ObjectNode source = jsonOf(readYamlField(fieldYaml(
      """
        - type: ontology
          sourceAcronym: SYN
          sourceName: Synthetic Cell Ontology
          sourceUri: https://example.org/ontologies/SYN
      """,
      """
        - type: valueSet
          sourceAcronym: VS
          termBaseIri: https://example.org/sets/colours
          termBaseLabel: Colours
      """)));
    ((ObjectNode)source.get("_valueConstraints").get("ontologies").get(0)).putArray("exclusions").add(CELL1);
    ((ObjectNode)source.get("_valueConstraints").get("valueSets").get(0)).putArray("exclusions").add(RED);
    FieldSchemaArtifact field = readJsonField(source);
    VersionSpec pin = new VersionSpec("d".repeat(64), Optional.empty(), Optional.empty());
    ControlledTermVersionFreezer.VersionResolver resolver = new ControlledTermVersionFreezer.VersionResolver()
    {
      public Optional<VersionSpec> currentVersionByAcronym(String acronym) { return Optional.of(pin); }

      public Optional<VersionSpec> currentVersionByClassUri(URI classUri) { return Optional.of(pin); }

      public Optional<VersionSpec> currentVersionByValueSetCollection(String vsCollection)
      {
        return Optional.of(pin);
      }
    };

    ControlledTermValueConstraints frozen = ControlledTermVersionFreezer.freeze(
      field.valueConstraints().orElseThrow().asControlledTermValueConstraints(), resolver);

    assertEquals(Optional.of(pin), frozen.ontologies().get(0).version());
    assertEquals(List.of(URI.create(CELL1)), frozen.ontologies().get(0).exclusions());
    assertEquals(Optional.of(pin), frozen.valueSets().get(0).version());
    assertEquals(List.of(URI.create(RED)), frozen.valueSets().get(0).exclusions());
  }

  @Test
  void inlinedExpansionLeavesOutExcludedTermsOfTheirOwnSourceOnly()
  {
    String cell2 = "https://example.org/ontology/cell#Cell2";
    String blue = "https://example.org/sets/colours#blue";
    // Answers every request with the same members, without any network access.
    TerminologyServerClient stub = new TerminologyServerClient("https://terminology.invalid", "unused")
    {
      @Override
      public List<TerminologyValue> getValuesFromTerminologyServer(ControlledTermValueConstraints constraints)
      {
        return List.of(new TerminologyValue(URI.create(CELL1), "cell"), new TerminologyValue(URI.create(cell2),
          "cell 2"), new TerminologyValue(URI.create(RED), "red"), new TerminologyValue(URI.create(blue), "blue"));
      }
    };
    ObjectNode source = jsonOf(readYamlField(fieldYaml(operand("ontology"), operand("external"))));
    ((ObjectNode)source.get("_valueConstraints").get("ontologies").get(0)).putArray("exclusions").add(CELL1);
    ((ObjectNode)source.get("_valueConstraints").get("valueSets").get(0)).putArray("exclusions").add(RED);
    FieldSchemaArtifact field = readJsonField(source);

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> values = (List<Map<String, Object>>)new YamlArtifactRenderer(false, stub)
      .renderFieldSchemaArtifact(field).get("values");

    List<Object> terms = requireNonNull(values).stream().map(value -> value.get("termIri")).toList();
    assertEquals(List.of(cell2, RED, blue, CELL1, cell2, blue), terms);
  }

  // Standalone definitions and bound projections

  /** A definition that removes one term from an ontology by excluding it from the whole selection. */
  private static String definitionYaml()
  {
    return definitionHeader() + operand("ontology") + "exclude:\n" + operand("cell");
  }

  private static String definitionHeader()
  {
    return """
      type: value-constraint
      name: Cells and colours
      id: %s
      status: published
      version: 1.0.0
      modelVersion: 1.7.0
      datatype: iri
      values:
      """.formatted(DEFINITION_ID);
  }

  private static String boundFieldYaml()
  {
    return """
      type: controlled-term-field
      name: Cell or colour
      constraint:
        id: %s
        version: 1.0.0
      id: https://repo.metadatacenter.org/template-fields/50000000-0000-4000-8000-000000000002
      status: draft
      version: 0.0.1
      modelVersion: 1.7.0
      """.formatted(DEFINITION_ID);
  }

  @Test
  void aStandaloneDefinitionRefusesPerSourceExclusionsInEveryForm()
  {
    for (String source : List.of(definitionHeader() + operand("ontology", CELL1) + operand("cell"),
      definitionHeader() + operand("cell") + "exclude:\n" + operand("ontology", CELL1))) {
      ValueConstraintParseException thrown = assertThrows(ValueConstraintParseException.class,
        () -> new YamlValueConstraintReader().readValueConstraintArtifact(yaml(source)));
      assertEquals(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY, thrown.failure());
      assertEquals("exclusions", thrown.getFieldKey());
    }

    ObjectNode asJson = new JsonValueConstraintRenderer().renderValueConstraintArtifact(
      new YamlValueConstraintReader().readValueConstraintArtifact(yaml(definitionYaml())));
    ((ObjectNode)asJson.at("/_valueConstraints/values/0")).putArray("exclusions").add(CELL1);
    ValueConstraintParseException thrown = assertThrows(ValueConstraintParseException.class,
      () -> new JsonValueConstraintReader().readValueConstraintArtifact(asJson));
    assertEquals(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY, thrown.failure());
    assertEquals("/_valueConstraints/values/0", thrown.getPath());

    // The model refuses the same rule however it is built.
    OntologyValueConstraint scoped = new OntologyValueConstraint(URI.create("https://example.org/ontologies/SYN"),
      "SYN", "Synthetic Cell Ontology", Optional.empty()).withExclusions(List.of(URI.create(CELL1)));
    ValueConstraintException refused = assertThrows(ValueConstraintException.class,
      () -> new ValueConstraintRules.CodedRules(List.of(new ValueConstraintRules.CodedOperand.OntologyOperand(scoped))));
    assertEquals(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY, refused.failure());
    assertEquals("/values/0/exclusions", refused.path());
  }

  @Test
  void aStandaloneDefinitionStatesTheRemovalWithExcludeInEveryForm()
  {
    ValueConstraintArtifact definition = new YamlValueConstraintReader().readValueConstraintArtifact(
      yaml(definitionYaml()));
    ValueConstraintRules.CodedRules rules = (ValueConstraintRules.CodedRules)definition.rules();
    assertTrue(rules.isComposed());
    assertTrue(rules.exclude().get(0) instanceof ValueConstraintRules.CodedOperand.ClassOperand);

    LinkedHashMap<String, Object> full = new YamlValueConstraintRenderer(false).renderValueConstraintArtifact(
      definition);
    assertEquals(tree(yaml(definitionYaml())), tree(full));
    assertEquals(definition, new YamlValueConstraintReader().readValueConstraintArtifact(full));

    LinkedHashMap<String, Object> compact = new YamlValueConstraintRenderer(true).renderValueConstraintArtifact(
      definition);
    LinkedHashMap<String, Object> minimal = YamlValueConstraintRenderer.renderMinimal(definition);
    for (String key : List.of("values", "exclude")) {
      JsonNode expected = tree(requireNonNull(full.get(key)));
      assertEquals(expected, tree(requireNonNull(compact.get(key))), key);
      assertEquals(expected, tree(requireNonNull(minimal.get(key))), key);
    }

    // A standalone definition's JSON form spells its rules as the YAML form does.
    ObjectNode asJson = new JsonValueConstraintRenderer().renderValueConstraintArtifact(definition);
    assertEquals(tree(full.get("exclude")), asJson.at("/_valueConstraints/exclude"));
    ValueConstraintArtifact fromJson = new JsonValueConstraintReader().readValueConstraintArtifact(asJson);
    assertEquals(definition, fromJson);
    assertEquals(tree(full), tree(new YamlValueConstraintRenderer(false).renderValueConstraintArtifact(fromJson)));
  }

  @Test
  void aBoundProjectionOfAnExclusionIsAComposedSnapshotThatRoundTrips()
  {
    ValueConstraintArtifact definition = new YamlValueConstraintReader().readValueConstraintArtifact(
      yaml(definitionYaml()));
    MapValueConstraintResolver resolver = MapValueConstraintResolver.of(definition);

    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(readYamlField(boundFieldYaml()), resolver);
    ObjectNode asJson = jsonOf(resolved);
    JsonNode constraints = asJson.get("_valueConstraints");
    for (String grouped : List.of("ontologies", "classes", "branches", "valueSets"))
      assertTrue(constraints.get(grouped).isArray() && constraints.get(grouped).isEmpty(), grouped);
    ObjectNode definitionJson = new JsonValueConstraintRenderer().renderValueConstraintArtifact(definition);
    assertEquals(definitionJson.at("/_valueConstraints/values"), constraints.get("values"));
    assertEquals(definitionJson.at("/_valueConstraints/exclude"), constraints.get("exclude"));

    FieldSchemaArtifact snapshot = readJsonField(asJson);
    assertEquals(resolved, snapshot);
    assertSame(snapshot, ValueConstraintProjection.resolve(snapshot, resolver));
    assertEquals(tree(yaml(boundFieldYaml())), tree(yamlOf(snapshot)));
  }

  @Test
  void aSnapshotWithAnAlteredExclusionIsRefused()
  {
    ValueConstraintArtifact definition = new YamlValueConstraintReader().readValueConstraintArtifact(
      yaml(definitionYaml()));
    MapValueConstraintResolver resolver = MapValueConstraintResolver.of(definition);
    ObjectNode asJson = jsonOf(ValueConstraintProjection.resolve(readYamlField(boundFieldYaml()), resolver));

    ObjectNode dropped = asJson.deepCopy();
    ((ObjectNode)dropped.get("_valueConstraints")).remove("exclude");
    ObjectNode added = asJson.deepCopy();
    ((ArrayNode)added.at("/_valueConstraints/exclude")).add(asJson.at("/_valueConstraints/values/0").deepCopy());

    for (ObjectNode altered : List.of(dropped, added)) {
      FieldSchemaArtifact field = readJsonField(altered);
      ValueConstraintException thrown = assertThrows(ValueConstraintException.class,
        () -> ValueConstraintProjection.resolve(field, resolver));
      assertEquals(ValueConstraintFailure.SNAPSHOT_MISMATCH, thrown.failure());
    }
  }

  private static List<JsonNode> elements(JsonNode array)
  {
    List<JsonNode> result = new ArrayList<>();
    array.forEach(result::add);
    return result;
  }
}
