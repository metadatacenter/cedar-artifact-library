package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchOperator;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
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
import org.metadatacenter.model.validation.CedarValidator;
import org.metadatacenter.model.validation.report.ValidationReport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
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
 * A branch entry's hierarchy operator and a coded constraint's inactive-term flag, on an inline controlled-term
 * field and on a standalone value constraint, in every wire form, through projection onto a bound field and
 * through version freezing. An absent operator means is-a and an absent flag means false, and the writers leave
 * both out, so a document that predates them writes unchanged. Every vector is synthetic and stated here.
 */
class HierarchyOperatorAndInactiveTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final CedarValidator VALIDATOR = new CedarValidator();
  private static final List<String> REFUSED_OPERATORS = List.of("child-of", "descendent-of", "descendent-leaf",
    "IS-A", "is_a", "");
  private static final String DEFINITION_ID =
    "https://repo.metadatacenter.org/value-constraints/20000000-0000-4000-8000-000000000011";

  // ---- Model ----

  @Test
  void eachOperatorHasItsTokenAndNoOtherSpellingIsRead()
  {
    assertEquals(List.of("is-a", "descendant-of", "descendant-leaf"),
      List.of(BranchOperator.IS_A.getText(), BranchOperator.DESCENDANT_OF.getText(),
        BranchOperator.DESCENDANT_LEAF.getText()));
    for (BranchOperator operator : BranchOperator.values())
      assertEquals(Optional.of(operator), BranchOperator.fromText(operator.getText()));
    for (String refused : REFUSED_OPERATORS)
      assertEquals(Optional.empty(), BranchOperator.fromText(refused), refused);
    assertEquals("\"descendant-leaf\"", MAPPER.valueToTree(BranchOperator.DESCENDANT_LEAF).toString());
  }

  @Test
  void aBranchWithoutAnOperatorAppliesIsA()
  {
    BranchValueConstraint legacy = branch(Optional.empty());
    assertEquals(Optional.empty(), legacy.operator());
    assertEquals(BranchOperator.IS_A, legacy.effectiveOperator());
    assertEquals(legacy, new BranchValueConstraint(legacy.uri(), legacy.source(), legacy.acronym(), legacy.name(),
      legacy.maxDepth(), legacy.iri(), legacy.sourceSystem(), legacy.version(), legacy.links()));

    for (BranchOperator operator : BranchOperator.values()) {
      BranchValueConstraint stated = legacy.withOperator(Optional.of(operator));
      assertEquals(operator, stated.effectiveOperator());
      assertEquals(Optional.of(operator), stated.operator());
    }
    // An explicit is-a means what an absent operator means, but the model keeps what the document stated.
    assertFalse(legacy.equals(legacy.withOperator(Optional.of(BranchOperator.IS_A))));
  }

  @Test
  void theInactiveFlagDefaultsToFalseAndBuildersCarryIt()
  {
    ControlledTermValueConstraints plain = ControlledTermValueConstraints.builder()
      .withBranchValueConstraint(branch(Optional.empty())).build();
    assertFalse(plain.includeInactive());

    ControlledTermValueConstraints inactive = ControlledTermValueConstraints.builder(plain).withIncludeInactive(true)
      .build();
    assertTrue(inactive.includeInactive());
    assertTrue(ControlledTermValueConstraints.builder(inactive).build().includeInactive());
    assertFalse(plain.equals(inactive));

    ControlledTermValueConstraints created = (ControlledTermValueConstraints)ControlledTermValueConstraints.create(
      List.of(), List.of(), List.of(), plain.branches(), Optional.empty(), List.of(), false, false, false);
    assertEquals(plain, created);

    assertFalse(new ValueConstraintRules.CodedRules(List.of(
      new ValueConstraintRules.CodedOperand.BranchOperand(branch(Optional.empty())))).includeInactive());
  }

  // ---- Inline fields ----

  @ParameterizedTest
  @ValueSource(strings = { "is-a", "descendant-of", "descendant-leaf" })
  void anInlineOperatorSurvivesEveryWireForm(String operator) throws Exception
  {
    String source = fieldYaml(branchYaml("    operator: " + operator + "\n"), "");
    FieldSchemaArtifact field = readYamlField(source);
    BranchValueConstraint branch = constraints(field).branches().get(0);
    assertEquals(BranchOperator.fromText(operator), branch.operator());

    ObjectNode asJson = jsonOf(field);
    assertEquals(operator, asJson.at("/_valueConstraints/branches/0/operator").asText());
    assertValid(VALIDATOR.validateTemplateField(asJson));
    assertEquals(field, readJsonField(asJson));

    assertEquals(tree(yaml(source)), tree(yamlOf(field, false)));
    assertEquals(operator, branchEntry(yamlOf(field, true)).get("operator"));
    assertEquals(field, new YamlArtifactReader(true).readFieldSchemaArtifact(yamlOf(field, true)));
  }

  @Test
  void anAbsentOperatorAndAFalseFlagAreLeftOut() throws Exception
  {
    String source = fieldYaml(branchYaml(""), "");
    FieldSchemaArtifact field = readYamlField(source);
    assertEquals(BranchOperator.IS_A, constraints(field).branches().get(0).effectiveOperator());
    assertFalse(constraints(field).includeInactive());

    ObjectNode asJson = jsonOf(field);
    assertFalse(asJson.at("/_valueConstraints/branches/0").has("operator"));
    assertFalse(asJson.get("_valueConstraints").has("includeInactive"));
    assertEquals("1.6.0", asJson.get("schema:schemaVersion").asText());
    assertValid(VALIDATOR.validateTemplateField(asJson));
    assertEquals(tree(yaml(source)), tree(yamlOf(field, false)));
    assertFalse(branchEntry(yamlOf(field, false)).containsKey("operator"));
  }

  @Test
  void anExplicitFalseFlagReadsAsTheDefaultAndWritesAsAbsent() throws Exception
  {
    FieldSchemaArtifact fromYaml = readYamlField(fieldYaml(branchYaml(""), "includeInactive: false\n"));
    FieldSchemaArtifact plain = readYamlField(fieldYaml(branchYaml(""), ""));
    assertEquals(plain, fromYaml);
    assertFalse(yamlOf(fromYaml, false).containsKey("includeInactive"));

    ObjectNode json = jsonOf(plain);
    ((ObjectNode)json.get("_valueConstraints")).put("includeInactive", false);
    assertValid(VALIDATOR.validateTemplateField(json));
    FieldSchemaArtifact fromJson = readJsonField(json);
    assertEquals(plain, fromJson);
    assertFalse(jsonOf(fromJson).get("_valueConstraints").has("includeInactive"));
  }

  @Test
  void aTrueFlagSurvivesEveryWireForm() throws Exception
  {
    String source = fieldYaml(branchYaml("    operator: descendant-of\n"), "includeInactive: true\n");
    FieldSchemaArtifact field = readYamlField(source);
    assertTrue(constraints(field).includeInactive());

    ObjectNode asJson = jsonOf(field);
    assertTrue(asJson.at("/_valueConstraints/includeInactive").booleanValue());
    assertValid(VALIDATOR.validateTemplateField(asJson));
    assertEquals(field, readJsonField(asJson));

    assertEquals(tree(yaml(source)), tree(yamlOf(field, false)));
    LinkedHashMap<String, Object> compact = yamlOf(field, true);
    assertEquals(true, compact.get("includeInactive"));
    assertEquals(field, new YamlArtifactReader(true).readFieldSchemaArtifact(compact));

    FieldSchemaArtifact built = ControlledTermField.builder((ControlledTermField)field).build();
    assertTrue(constraints(built).includeInactive());
  }

  @Test
  void anInlineFieldRefusesAnUnknownOrNonStringOperator()
  {
    for (String refused : REFUSED_OPERATORS) {
      String source = fieldYaml(branchYaml("    operator: \"" + refused + "\"\n"), "");
      assertThrows(ArtifactParseException.class, () -> readYamlField(source), refused);

      ObjectNode json = jsonOf(readYamlField(fieldYaml(branchYaml(""), "")));
      ((ObjectNode)json.at("/_valueConstraints/branches/0")).put("operator", refused);
      assertThrows(ArtifactParseException.class, () -> readJsonField(json), refused);
    }
    for (String nonString : List.of("1", "true", "null", "[is-a]", "{}")) {
      String source = fieldYaml(branchYaml("    operator: " + nonString + "\n"), "");
      assertThrows(ArtifactParseException.class, () -> readYamlField(source), nonString);

      ObjectNode json = jsonOf(readYamlField(fieldYaml(branchYaml(""), "")));
      ((ObjectNode)json.at("/_valueConstraints/branches/0")).set("operator", json(
        "{\"x\": " + (nonString.equals("[is-a]") ? "[\"is-a\"]" : nonString) + "}").get("x"));
      assertThrows(ArtifactParseException.class, () -> readJsonField(json), nonString);
    }
  }

  @Test
  void anInlineFieldRefusesANonBooleanFlag()
  {
    for (String bad : List.of("\"true\"", "\"false\"", "1", "0", "null", "[]")) {
      String source = fieldYaml(branchYaml(""), "includeInactive: " + bad + "\n");
      assertThrows(ArtifactParseException.class, () -> readYamlField(source), bad);

      ObjectNode json = jsonOf(readYamlField(fieldYaml(branchYaml(""), "")));
      ((ObjectNode)json.get("_valueConstraints")).set("includeInactive", json("{\"x\": " + bad + "}").get("x"));
      assertThrows(ArtifactParseException.class, () -> readJsonField(json), bad);
    }
  }

  @Test
  void aFieldWithoutACodedValueSpaceRefusesTheFlag()
  {
    String text = """
      type: text-field
      name: Free text
      id: https://repo.metadatacenter.org/template-fields/50000000-0000-4000-8000-000000000021
      status: draft
      version: 0.0.1
      modelVersion: 1.6.0
      includeInactive: true
      """;
    assertThrows(ArtifactParseException.class, () -> readYamlField(text));

    for (String type : List.of("text-field", "numeric-field", "temporal-field", "link-field")) {
      String yaml = text.replace("type: text-field", "type: " + type).replace("includeInactive: true\n", "")
        + (type.equals("numeric-field") ? "datatype: xsd:decimal\n" : "")
        + (type.equals("temporal-field") ? "datatype: xsd:date\ngranularity: day\n" : "");
      ObjectNode json = jsonOf(readYamlField(yaml));
      ((ObjectNode)json.get("_valueConstraints")).put("includeInactive", false);
      ArtifactParseException thrown = assertThrows(ArtifactParseException.class, () -> readJsonField(json), type);
      assertEquals("includeInactive", thrown.getFieldKey(), type);
    }
  }

  // ---- Standalone definitions ----

  @Test
  void aStandaloneDefinitionKeepsTheOperatorAndTheFlagInEveryForm() throws Exception
  {
    String source = definitionYaml(branchYaml("    operator: descendant-leaf\n"), "includeInactive: true\n");
    ValueConstraintArtifact definition = new YamlValueConstraintReader().readValueConstraintArtifact(yaml(source));
    ValueConstraintRules.CodedRules rules = (ValueConstraintRules.CodedRules)definition.rules();
    assertTrue(rules.includeInactive());
    assertEquals(Optional.of(BranchOperator.DESCENDANT_LEAF),
      ((ValueConstraintRules.CodedOperand.BranchOperand)rules.values().get(0)).constraint().operator());

    LinkedHashMap<String, Object> full = new YamlValueConstraintRenderer(false).renderValueConstraintArtifact(
      definition);
    assertEquals(tree(yaml(source)), tree(full));
    assertEquals(definition, new YamlValueConstraintReader().readValueConstraintArtifact(full));

    LinkedHashMap<String, Object> compact = new YamlValueConstraintRenderer(true).renderValueConstraintArtifact(
      definition);
    LinkedHashMap<String, Object> minimal = YamlValueConstraintRenderer.renderMinimal(definition);
    for (LinkedHashMap<String, Object> form : List.of(compact, minimal)) {
      assertEquals(true, form.get("includeInactive"));
      assertEquals(tree(full.get("values")), tree(form.get("values")));
    }
    // The compact form leaves out the lifecycle, so only its rules match the full form's.
    assertEquals(definition.rules(), new YamlValueConstraintReader(true).readValueConstraintArtifact(compact).rules());
    assertEquals(definition.rules(), new YamlValueConstraintReader(true).readValueConstraintArtifact(minimal).rules());

    ObjectNode asJson = new JsonValueConstraintRenderer().renderValueConstraintArtifact(definition);
    assertTrue(asJson.at("/_valueConstraints/includeInactive").booleanValue());
    assertEquals("descendant-leaf", asJson.at("/_valueConstraints/values/0/operator").asText());
    assertTrue(VALIDATOR.validateValueConstraint(asJson).canSave(), asJson::toString);
    ValueConstraintArtifact fromJson = new JsonValueConstraintReader().readValueConstraintArtifact(asJson);
    assertEquals(definition, fromJson);
    assertEquals(tree(full), tree(new YamlValueConstraintRenderer(false).renderValueConstraintArtifact(fromJson)));
  }

  @Test
  void aStandaloneDefinitionLeavesOutAnAbsentOperatorAndAFalseFlag()
  {
    ValueConstraintArtifact plain = new YamlValueConstraintReader().readValueConstraintArtifact(
      yaml(definitionYaml(branchYaml(""), "")));
    ValueConstraintArtifact explicitFalse = new YamlValueConstraintReader().readValueConstraintArtifact(
      yaml(definitionYaml(branchYaml(""), "includeInactive: false\n")));
    assertEquals(plain, explicitFalse);

    ObjectNode asJson = new JsonValueConstraintRenderer().renderValueConstraintArtifact(explicitFalse);
    assertFalse(asJson.get("_valueConstraints").has("includeInactive"));
    assertFalse(asJson.at("/_valueConstraints/values/0").has("operator"));
    assertFalse(new YamlValueConstraintRenderer(false).renderValueConstraintArtifact(explicitFalse)
      .containsKey("includeInactive"));

    ((ObjectNode)asJson.get("_valueConstraints")).put("includeInactive", false);
    assertEquals(plain, new JsonValueConstraintReader().readValueConstraintArtifact(asJson));
  }

  @Test
  void aStandaloneDefinitionRefusesAMalformedFlagOrOperator()
  {
    for (String bad : List.of("\"true\"", "1", "null", "[]")) {
      String source = definitionYaml(branchYaml(""), "includeInactive: " + bad + "\n");
      assertThrows(ValueConstraintParseException.class,
        () -> new YamlValueConstraintReader().readValueConstraintArtifact(yaml(source)), bad);
    }
    for (String refused : REFUSED_OPERATORS) {
      String source = definitionYaml(branchYaml("    operator: \"" + refused + "\"\n"), "");
      assertThrows(ValueConstraintParseException.class,
        () -> new YamlValueConstraintReader().readValueConstraintArtifact(yaml(source)), refused);
    }
    String onClass = definitionYaml("""
        - type: class
          sourceAcronym: SYN
          termIri: https://example.org/ontology/cell#Cell1
          termType: class
          termLabel: cell
          operator: is-a
      """, "");
    assertThrows(ValueConstraintParseException.class,
      () -> new YamlValueConstraintReader().readValueConstraintArtifact(yaml(onClass)));
  }

  @ParameterizedTest
  @ValueSource(strings = { "xsd:string", "xsd:decimal", "xsd:date", "xsd:duration", "xsd:boolean" })
  void aDefinitionWithoutACodedDatatypeRefusesTheFlag(String datatype)
  {
    String granularity = datatype.equals("xsd:date") ? "granularity: day\n" : "";
    for (boolean flag : List.of(true, false)) {
      String source = """
        type: value-constraint
        name: Not coded
        id: %s
        status: published
        version: 1.0.0
        modelVersion: 1.7.0
        datatype: %s
        %sincludeInactive: %s
        """.formatted(DEFINITION_ID, datatype, granularity, flag);
      ValueConstraintParseException thrown = assertThrows(ValueConstraintParseException.class,
        () -> new YamlValueConstraintReader().readValueConstraintArtifact(yaml(source)), datatype);
      assertEquals(ValueConstraintFailure.INVALID_RULE, thrown.failure(), datatype);
    }
  }

  // ---- Projection onto a bound field ----

  @Test
  void aBoundFieldsSnapshotCarriesTheOperatorAndTheFlagAndRoundTrips() throws Exception
  {
    MapValueConstraintResolver resolver = MapValueConstraintResolver.of(
      new YamlValueConstraintReader().readValueConstraintArtifact(
        yaml(definitionYaml(branchYaml("    operator: descendant-of\n"), "includeInactive: true\n"))));

    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(readYamlField(boundFieldYaml()), resolver);
    ControlledTermValueConstraints effective = constraints(resolved);
    assertTrue(effective.includeInactive());
    assertEquals(Optional.of(BranchOperator.DESCENDANT_OF), effective.branches().get(0).operator());

    ObjectNode asJson = jsonOf(resolved);
    assertTrue(asJson.at("/_valueConstraints/includeInactive").booleanValue());
    assertEquals("descendant-of", asJson.at("/_valueConstraints/branches/0/operator").asText());
    assertValid(VALIDATOR.validateTemplateField(asJson));

    FieldSchemaArtifact snapshot = readJsonField(asJson);
    assertEquals(resolved, snapshot);
    assertSame(snapshot, ValueConstraintProjection.resolve(snapshot, resolver));
    assertEquals(tree(yaml(boundFieldYaml())), tree(yamlOf(snapshot, false)));
  }

  @Test
  void aBoundFieldsSnapshotLeavesOutAnAbsentOperatorAndAFalseFlag()
  {
    MapValueConstraintResolver resolver = MapValueConstraintResolver.of(
      new YamlValueConstraintReader().readValueConstraintArtifact(yaml(definitionYaml(branchYaml(""), ""))));
    ObjectNode asJson = jsonOf(ValueConstraintProjection.resolve(readYamlField(boundFieldYaml()), resolver));
    assertFalse(asJson.get("_valueConstraints").has("includeInactive"));
    assertFalse(asJson.at("/_valueConstraints/branches/0").has("operator"));
  }

  @Test
  void aSnapshotWithAnAlteredOperatorOrFlagIsRefused()
  {
    MapValueConstraintResolver resolver = MapValueConstraintResolver.of(
      new YamlValueConstraintReader().readValueConstraintArtifact(
        yaml(definitionYaml(branchYaml("    operator: descendant-of\n"), "includeInactive: true\n"))));
    ObjectNode asJson = jsonOf(ValueConstraintProjection.resolve(readYamlField(boundFieldYaml()), resolver));

    ObjectNode droppedFlag = asJson.deepCopy();
    ((ObjectNode)droppedFlag.get("_valueConstraints")).remove("includeInactive");
    ObjectNode falseFlag = asJson.deepCopy();
    ((ObjectNode)falseFlag.get("_valueConstraints")).put("includeInactive", false);
    ObjectNode droppedOperator = asJson.deepCopy();
    ((ObjectNode)droppedOperator.at("/_valueConstraints/branches/0")).remove("operator");
    ObjectNode changedOperator = asJson.deepCopy();
    ((ObjectNode)changedOperator.at("/_valueConstraints/branches/0")).put("operator", "is-a");

    for (ObjectNode altered : List.of(droppedFlag, falseFlag, droppedOperator, changedOperator)) {
      FieldSchemaArtifact field = readJsonField(altered);
      ValueConstraintException thrown = assertThrows(ValueConstraintException.class,
        () -> ValueConstraintProjection.resolve(field, resolver), altered::toString);
      assertEquals(ValueConstraintFailure.SNAPSHOT_MISMATCH, thrown.failure());
    }
  }

  @Test
  void anUnresolvedBoundFieldCannotStateItsOwnFlag()
  {
    ValueConstraintParseException thrown = assertThrows(ValueConstraintParseException.class,
      () -> readYamlField(boundFieldYaml() + "includeInactive: true\n"));
    assertEquals(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, thrown.failure());
  }

  // ---- Version freezing ----

  @Test
  void freezingAVersionKeepsTheOperatorAndTheFlag()
  {
    FieldSchemaArtifact field = readYamlField(fieldYaml(branchYamlUnpinned("    operator: descendant-leaf\n"),
      "includeInactive: true\n"));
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

    ControlledTermValueConstraints frozen = ControlledTermVersionFreezer.freeze(constraints(field), resolver);

    assertEquals(Optional.of(pin), frozen.branches().get(0).version());
    assertEquals(Optional.of(BranchOperator.DESCENDANT_LEAF), frozen.branches().get(0).operator());
    assertTrue(frozen.includeInactive());
  }

  // ---- Fixtures ----

  private static BranchValueConstraint branch(Optional<BranchOperator> operator)
  {
    return new BranchValueConstraint(URI.create("https://example.org/ontology/cell#Cell1"), "Synthetic Cell Ontology",
      "SYN", "cell", 0, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), operator);
  }

  /** A pinned branch entry of a {@code values} list, with {@code extra} keys before its version. */
  private static String branchYaml(String extra)
  {
    return """
        - type: branch
          sourceAcronym: SYN
          sourceName: Synthetic Cell Ontology
          termBaseIri: https://example.org/ontology/cell#Cell1
          termBaseLabel: cell
          termMaxDepth: 0
      """ + extra + """
          version:
            id: aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
            effectiveDate: "2026-07-01"
            declaredVersion: "2026-07-01"
      """;
  }

  private static String branchYamlUnpinned(String extra)
  {
    return """
        - type: branch
          sourceAcronym: SYN
          sourceName: Synthetic Cell Ontology
          termBaseIri: https://example.org/ontology/cell#Cell1
          termBaseLabel: cell
          termMaxDepth: 0
      """ + extra;
  }

  private static String fieldYaml(String values, String extra)
  {
    return """
      type: controlled-term-field
      name: Cell type
      id: https://repo.metadatacenter.org/template-fields/50000000-0000-4000-8000-000000000011
      status: draft
      version: 0.0.1
      modelVersion: 1.6.0
      datatype: iri
      """ + extra + "values:\n" + values;
  }

  private static String definitionYaml(String values, String extra)
  {
    return """
      type: value-constraint
      name: Cell types
      id: %s
      status: published
      version: 1.0.0
      modelVersion: 1.7.0
      datatype: iri
      values:
      """.formatted(DEFINITION_ID) + values + extra;
  }

  private static String boundFieldYaml()
  {
    return """
      type: controlled-term-field
      name: Cell type
      constraint:
        id: %s
        version: 1.0.0
      id: https://repo.metadatacenter.org/template-fields/50000000-0000-4000-8000-000000000012
      status: draft
      version: 0.0.1
      modelVersion: 1.7.0
      """.formatted(DEFINITION_ID);
  }

  private static ControlledTermValueConstraints constraints(FieldSchemaArtifact field)
  {
    return field.valueConstraints().orElseThrow().asControlledTermValueConstraints();
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> branchEntry(LinkedHashMap<String, Object> rendering)
  {
    List<Map<String, Object>> values = (List<Map<String, Object>>)requireNonNull(rendering.get("values"));
    return values.get(0);
  }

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

  private static FieldSchemaArtifact readYamlField(String source)
  {
    return new YamlArtifactReader().readFieldSchemaArtifact(yaml(source));
  }

  private static FieldSchemaArtifact readJsonField(ObjectNode source)
  {
    return new JsonArtifactReader().readFieldSchemaArtifact(source);
  }

  private static ObjectNode jsonOf(FieldSchemaArtifact field)
  {
    return new JsonArtifactRenderer().renderFieldSchemaArtifact(field);
  }

  private static LinkedHashMap<String, Object> yamlOf(FieldSchemaArtifact field, boolean compact)
  {
    return new YamlArtifactRenderer(compact).renderFieldSchemaArtifact(field);
  }

  private static void assertValid(ValidationReport report)
  {
    assertEquals("true", report.getValidationStatus(), () -> report.getErrors().toString());
  }
}
