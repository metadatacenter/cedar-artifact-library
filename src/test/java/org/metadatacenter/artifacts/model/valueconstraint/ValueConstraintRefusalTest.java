package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.Refusals;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlValueConstraintReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.JsonValueConstraintRenderer;
import org.metadatacenter.model.validation.CedarValidator;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.*;

/**
 * Every refusal a value constraint or a binding can meet, at the stage that meets it: reading a document, checking
 * its rules, resolving its references, comparing a stored snapshot and updating a bound schema.
 */
class ValueConstraintRefusalTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static ValueConstraintDiagnostic refused(ValueConstraintFailure expected, Executable work)
  {
    try {
      work.execute();
    } catch (Throwable thrown) {
      if (thrown instanceof ValueConstraintDiagnostic diagnostic) {
        assertEquals(expected, diagnostic.failure(), thrown.getMessage());
        assertTrue(requireNonNull(thrown.getMessage()).startsWith(expected.code() + ": "), thrown.getMessage());
        return diagnostic;
      }
      fail("expected " + expected.code() + " but got " + thrown);
    }
    return fail("expected " + expected.code() + " but nothing was refused");
  }

  private static ObjectNode definitionJson(String source)
  {
    return new JsonValueConstraintRenderer().renderValueConstraintArtifact(definition(source));
  }

  private static ObjectNode rules(ObjectNode definition)
  {
    return (ObjectNode)definition.get("_valueConstraints");
  }

  private static ObjectNode resolvedJson(String boundSource)
  {
    return new JsonArtifactRenderer().renderFieldSchemaArtifact(
      ValueConstraintProjection.resolve(field(boundSource), resolver()));
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> constraintOf(LinkedHashMap<String, Object> field)
  {
    return (Map<String, Object>)requireNonNull(field.get("constraint"));
  }

  private static FieldSchemaArtifact readField(LinkedHashMap<String, Object> source)
  {
    return new YamlArtifactReader().readFieldSchemaArtifact(source);
  }

  // Schema stage: standalone definitions

  @Test
  void definitionRefusesFieldFlagsAndDefaults()
  {
    ObjectNode flag = definitionJson(TEXT_DEFINITION);
    rules(flag).put("requiredValue", true);
    ValueConstraintDiagnostic diagnostic = refused(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY,
      () -> jsonDefinition(flag));
    assertEquals("/_valueConstraints/requiredValue", diagnostic.path());

    ObjectNode defaulted = definitionJson(TEXT_DEFINITION);
    rules(defaulted).put("defaultValue", "SP-A12");
    refused(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY, () -> jsonDefinition(defaulted));

    LinkedHashMap<String, Object> yamlDefault = yaml(TEXT_DEFINITION);
    yamlDefault.put("default", "SP-A12");
    refused(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY,
      () -> new YamlValueConstraintReader().readValueConstraintArtifact(yamlDefault));

    ObjectNode withUi = definitionJson(TEXT_DEFINITION);
    withUi.putObject("_ui").put("inputType", "textfield");
    refused(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY, () -> jsonDefinition(withUi));
  }

  @Test
  void definitionRefusesALanguageThatIsNoLanguageTag() throws Exception
  {
    for (String language : List.of("\"en\"", "\"pt-BR\"")) {
      ObjectNode tagged = definitionJson(TEXT_DEFINITION);
      ((ObjectNode)tagged.get("@context")).set("@language", MAPPER.readTree(language));
      assertTrue(new CedarValidator().validateValueConstraint(tagged).canSave(), language);
      assertEquals(tagged, new JsonValueConstraintRenderer().renderValueConstraintArtifact(jsonDefinition(tagged)));
    }
    for (String language : List.of("\"\"", "\"not a tag\"", "\"en_US\"", "\"en-\"", "\"12\"", "null", "7")) {
      ObjectNode malformed = definitionJson(TEXT_DEFINITION);
      ((ObjectNode)malformed.get("@context")).set("@language", MAPPER.readTree(language));
      assertFalse(new CedarValidator().validateValueConstraint(malformed).canSave(), language);
      assertTrue(Refusals.keyAndPath(() -> jsonDefinition(malformed)).startsWith("@language at "), language);
    }
  }

  @Test
  void definitionRefusesMissingOrUnsupportedDatatype()
  {
    ObjectNode missing = definitionJson(TEXT_DEFINITION);
    rules(missing).remove("datatype");
    refused(ValueConstraintFailure.MISSING_DATATYPE, () -> jsonDefinition(missing));

    ObjectNode anyUri = definitionJson(TEXT_DEFINITION);
    rules(anyUri).put("datatype", "xsd:anyURI");
    refused(ValueConstraintFailure.UNSUPPORTED_DATATYPE, () -> jsonDefinition(anyUri));

    ObjectNode wrongFamily = definitionJson(TEXT_DEFINITION);
    rules(wrongFamily).put("unit", "mm");
    refused(ValueConstraintFailure.INVALID_RULE, () -> jsonDefinition(wrongFamily));

    ObjectNode unknown = definitionJson(TEXT_DEFINITION);
    rules(unknown).put("minLenght", 2);
    refused(ValueConstraintFailure.UNKNOWN_KEY, () -> jsonDefinition(unknown));
  }

  @Test
  void definitionRefusesTheLongStandingModelVersion()
  {
    ObjectNode old = definitionJson(TEXT_DEFINITION);
    old.put("schema:schemaVersion", "1.6.0");
    refused(ValueConstraintFailure.MODEL_VERSION_CONFLICT, () -> jsonDefinition(old));

    LinkedHashMap<String, Object> oldYaml = yaml(TEXT_DEFINITION);
    oldYaml.put("modelVersion", "1.6.0");
    refused(ValueConstraintFailure.MODEL_VERSION_CONFLICT,
      () -> new YamlValueConstraintReader().readValueConstraintArtifact(oldYaml));
  }

  @Test
  void definitionRefusesAFieldIriAndRejectedAliases()
  {
    LinkedHashMap<String, Object> fieldIri = yaml(TEXT_DEFINITION);
    fieldIri.put("id", "https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000001");
    refused(ValueConstraintFailure.WRONG_REFERENCE_KIND,
      () -> new YamlValueConstraintReader().readValueConstraintArtifact(fieldIri));

    for (String alias : List.of("value-domain", "valueDomain")) {
      LinkedHashMap<String, Object> aliased = yaml(TEXT_DEFINITION);
      aliased.put("type", alias);
      refused(ValueConstraintFailure.REJECTED_ALIAS,
        () -> new YamlValueConstraintReader().readValueConstraintArtifact(aliased));
    }
  }

  @Test
  void definitionRefusesNegativeLengthAndEmptyOperands()
  {
    ObjectNode negative = definitionJson(TEXT_DEFINITION);
    rules(negative).put("minLength", -1);
    refused(ValueConstraintFailure.INVALID_RULE, () -> jsonDefinition(negative));

    ObjectNode empty = definitionJson(BRANCH_DEFINITION);
    rules(empty).putArray("values");
    refused(ValueConstraintFailure.INVALID_RULE, () -> jsonDefinition(empty));
  }

  @Test
  void definitionRefusesAPinWithoutAnId()
  {
    ObjectNode unpinned = definitionJson(BRANCH_DEFINITION);
    ((ObjectNode)rules(unpinned).get("values").get(0).get("version")).remove("id");
    ValueConstraintDiagnostic diagnostic = refused(ValueConstraintFailure.INVALID_RULE,
      () -> jsonDefinition(unpinned));
    assertTrue(diagnostic.path().startsWith("/_valueConstraints/values/0"), diagnostic.path());
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> firstVocabulary(LinkedHashMap<String, Object> definition)
  {
    return (Map<String, Object>)((List<Map<String, Object>>)requireNonNull(definition.get("values"))).get(0).get("vocabulary");
  }

  /** The JSON value a test states for an entry's version. */
  private static JsonNode versionNode(String literal)
  {
    return json("{\"x\": " + literal + "}").get("x");
  }

  /** The same value as a parsed YAML document holds it. */
  private static Object versionValue(String literal)
  {
    return new ObjectMapper().convertValue(versionNode(literal), Object.class);
  }

  private static Optional<VersionSpec> firstEntryVersion(ValueConstraintArtifact definition)
  {
    ValueConstraintRules.CodedRules coded = (ValueConstraintRules.CodedRules)definition.rules();
    return ((ValueConstraintRules.CodedOperand.BranchOperand)coded.values().get(0)).constraint().version();
  }

  @Test
  void definitionKeepsAPinAndReadsAnAbsentOrLatestVersionAsLatest()
  {
    VersionSpec pin = new VersionSpec("a".repeat(64), Optional.of("2026-07-01"), Optional.of("2026-07-01"));
    assertEquals(Optional.of(pin), firstEntryVersion(definition(BRANCH_DEFINITION)));
    assertEquals(Optional.of(pin), firstEntryVersion(jsonDefinition(definitionJson(BRANCH_DEFINITION))));

    LinkedHashMap<String, Object> absentYaml = yaml(BRANCH_DEFINITION);
    firstVocabulary(absentYaml).remove("version");
    assertEquals(Optional.empty(),
      firstEntryVersion(new YamlValueConstraintReader().readValueConstraintArtifact(absentYaml)));
    LinkedHashMap<String, Object> latestYaml = yaml(BRANCH_DEFINITION);
    firstVocabulary(latestYaml).put("version", "latest");
    assertEquals(Optional.empty(),
      firstEntryVersion(new YamlValueConstraintReader().readValueConstraintArtifact(latestYaml)));

    ObjectNode absentJson = definitionJson(BRANCH_DEFINITION);
    ((ObjectNode)rules(absentJson).get("values").get(0)).remove("version");
    assertEquals(Optional.empty(), firstEntryVersion(jsonDefinition(absentJson)));
    ObjectNode latestJson = definitionJson(BRANCH_DEFINITION);
    ((ObjectNode)rules(latestJson).get("values").get(0)).put("version", "latest");
    assertEquals(Optional.empty(), firstEntryVersion(jsonDefinition(latestJson)));
  }

  @Test
  void definitionRefusesAVersionThatIsNeitherAPinNorLatest()
  {
    // A scalar other than "latest", or a list, would otherwise read as an unpinned entry.
    for (String bad : List.of("\"not-an-object\"", "\"\"", "\"Latest\"", "1", "true", "[\"latest\"]")) {
      ObjectNode jsonSource = definitionJson(BRANCH_DEFINITION);
      ((ObjectNode)rules(jsonSource).get("values").get(0)).set("version", versionNode(bad));
      ValueConstraintDiagnostic diagnostic = refused(ValueConstraintFailure.INVALID_RULE,
        () -> jsonDefinition(jsonSource));
      assertEquals("/_valueConstraints/values/0/version", diagnostic.path(), bad);

      LinkedHashMap<String, Object> yamlSource = yaml(BRANCH_DEFINITION);
      firstVocabulary(yamlSource).put("version", versionValue(bad));
      diagnostic = refused(ValueConstraintFailure.INVALID_RULE,
        () -> new YamlValueConstraintReader().readValueConstraintArtifact(yamlSource));
      assertEquals("/values/0/vocabulary/version", diagnostic.path(), bad);
    }
  }

  @Test
  void definitionRefusesAMalformedPin()
  {
    String id = "\"" + "a".repeat(64) + "\"";
    for (String bad : List.of("null", "{}", "{\"id\": 1}", "{\"id\": \" \"}", "{\"effectiveDate\": \"2026-07-01\"}",
      "{\"id\": " + id + ", \"effectiveDate\": 20260701}", "{\"id\": " + id + ", \"declaredVersion\": [\"1\"]}",
      "{\"id\": " + id + ", \"unknown\": \"x\"}")) {
      ObjectNode jsonSource = definitionJson(BRANCH_DEFINITION);
      ((ObjectNode)rules(jsonSource).get("values").get(0)).set("version", versionNode(bad));
      ValueConstraintDiagnostic diagnostic = refused(ValueConstraintFailure.INVALID_RULE,
        () -> jsonDefinition(jsonSource));
      assertTrue(diagnostic.path().startsWith("/_valueConstraints/values/0"), bad + " " + diagnostic.path());

      LinkedHashMap<String, Object> yamlSource = yaml(BRANCH_DEFINITION);
      firstVocabulary(yamlSource).put("version", versionValue(bad));
      diagnostic = refused(ValueConstraintFailure.INVALID_RULE,
        () -> new YamlValueConstraintReader().readValueConstraintArtifact(yamlSource));
      assertTrue(diagnostic.path().startsWith("/values/0"), bad + " " + diagnostic.path());
    }
  }

  @Test
  void definitionRefusesUnsupportedOperators()
  {
    for (String operator : List.of("future", "union", "valueSet", "resolvedReference")) {
      ObjectNode unknown = definitionJson(BRANCH_DEFINITION);
      ((ObjectNode)rules(unknown).get("values").get(0)).put("type", operator);
      refused(ValueConstraintFailure.UNSUPPORTED_OPERATOR, () -> jsonDefinition(unknown));
    }

    // A supported operator with another operator's keys is malformed rather than unsupported.
    for (String operator : List.of("intersection", "reference")) {
      ObjectNode misshapen = definitionJson(BRANCH_DEFINITION);
      ((ObjectNode)rules(misshapen).get("values").get(0)).put("type", operator);
      refused(ValueConstraintFailure.INVALID_RULE, () -> jsonDefinition(misshapen));
    }

    ObjectNode emptyExclusion = definitionJson(BRANCH_DEFINITION);
    rules(emptyExclusion).putArray("exclude");
    refused(ValueConstraintFailure.INVALID_RULE, () -> jsonDefinition(emptyExclusion));
  }

  // Rules stage

  @Test
  void rulesRefuseInconsistentBounds()
  {
    ObjectNode inverted = definitionJson(TEXT_DEFINITION);
    rules(inverted).put("minLength", 17);
    refused(ValueConstraintFailure.INVALID_RULE, () -> jsonDefinition(inverted));

    ObjectNode badRegex = definitionJson(TEXT_DEFINITION);
    rules(badRegex).put("regex", "[");
    refused(ValueConstraintFailure.INVALID_RULE, () -> jsonDefinition(badRegex));

    ObjectNode invertedRange = definitionJson(NUMERIC_DEFINITION);
    rules(invertedRange).put("minValue", 101);
    refused(ValueConstraintFailure.INVALID_RULE, () -> jsonDefinition(invertedRange));

    ObjectNode negativePrecision = definitionJson(NUMERIC_DEFINITION);
    rules(negativePrecision).put("decimalPlaces", -1);
    refused(ValueConstraintFailure.INVALID_RULE, () -> jsonDefinition(negativePrecision));

    ObjectNode negativeDepth = definitionJson(BRANCH_DEFINITION);
    ((ObjectNode)rules(negativeDepth).get("values").get(0)).put("termMaxDepth", -1);
    ValueConstraintDiagnostic diagnostic = refused(ValueConstraintFailure.INVALID_RULE,
      () -> jsonDefinition(negativeDepth));
    assertEquals("/_valueConstraints/values/0/termMaxDepth", diagnostic.path());
  }

  @Test
  void modelRefusesInconsistentRulesWithoutAReader()
  {
    refused(ValueConstraintFailure.INVALID_RULE, () -> new ValueConstraintRules.StringRules(
      java.util.Optional.of(17), java.util.Optional.of(16), java.util.Optional.empty()));
    refused(ValueConstraintFailure.INVALID_RULE, () -> new ValueConstraintRules.CodedRules(List.of()));
  }

  // Schema stage: bindings

  @Test
  void bindingRefusesMalformedReferences()
  {
    LinkedHashMap<String, Object> missingId = yaml(BOUND_TEXT);
    constraintOf(missingId).remove("id");
    refused(ValueConstraintFailure.MALFORMED_REFERENCE, () -> readField(missingId));

    LinkedHashMap<String, Object> missingVersion = yaml(BOUND_TEXT);
    constraintOf(missingVersion).remove("version");
    refused(ValueConstraintFailure.MALFORMED_REFERENCE, () -> readField(missingVersion));

    LinkedHashMap<String, Object> versionMap = yaml(BOUND_TEXT);
    constraintOf(versionMap).put("version", new LinkedHashMap<>(Map.of("id", "1.2.2")));
    refused(ValueConstraintFailure.MALFORMED_REFERENCE, () -> readField(versionMap));

    LinkedHashMap<String, Object> latest = yaml(BOUND_TEXT);
    constraintOf(latest).put("version", "latest");
    refused(ValueConstraintFailure.MALFORMED_REFERENCE, () -> readField(latest));

    LinkedHashMap<String, Object> numericVersion = yaml(BOUND_TEXT);
    constraintOf(numericVersion).put("version", 1.2);
    refused(ValueConstraintFailure.MALFORMED_REFERENCE, () -> readField(numericVersion));

    LinkedHashMap<String, Object> extraKey = yaml(BOUND_TEXT);
    constraintOf(extraKey).put("revision", "1");
    refused(ValueConstraintFailure.MALFORMED_REFERENCE, () -> readField(extraKey));

    LinkedHashMap<String, Object> fieldIri = yaml(BOUND_TEXT);
    constraintOf(fieldIri).put("id",
      "https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000001");
    refused(ValueConstraintFailure.WRONG_REFERENCE_KIND, () -> readField(fieldIri));
  }

  @Test
  void bindingRefusesInlineRulesBesideTheReference()
  {
    for (Map.Entry<String, Object> rule : Map.<String, Object>of("minLength", 6, "regex", "^SP", "datatype",
      "xsd:string").entrySet()) {
      LinkedHashMap<String, Object> both = yaml(BOUND_TEXT);
      both.put(rule.getKey(), rule.getValue());
      refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, () -> readField(both));
    }

    LinkedHashMap<String, Object> branchValues = yaml(BOUND_BRANCH);
    branchValues.put("values", List.of(Map.of("type", "ontology", "sourceAcronym", "CL", "sourceName", "Cell")));
    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, () -> readField(branchValues));

    LinkedHashMap<String, Object> numericUnit = yaml(BOUND_NUMERIC);
    numericUnit.put("unit", "mm");
    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, () -> readField(numericUnit));
  }

  @Test
  void bindingRefusesUnbindableFieldTypesAndAliases()
  {
    LinkedHashMap<String, Object> email = yaml(BOUND_TEXT);
    email.put("type", "email-field");
    refused(ValueConstraintFailure.UNSUPPORTED_FIELD_TYPE, () -> readField(email));

    for (String alias : List.of("valueDomain", "value-domain", "constraintIri")) {
      LinkedHashMap<String, Object> aliased = yaml(BOUND_TEXT);
      aliased.remove("constraint");
      aliased.put(alias, TEXT_ID);
      refused(ValueConstraintFailure.REJECTED_ALIAS, () -> readField(aliased));
    }

    LinkedHashMap<String, Object> valueAlias = yaml(BOUND_TEXT);
    valueAlias.remove("constraint");
    valueAlias.put("value", new LinkedHashMap<>(Map.of("constraintId", TEXT_ID)));
    refused(ValueConstraintFailure.REJECTED_ALIAS, () -> readField(valueAlias));
  }

  @Test
  void bindingRefusesTheLongStandingModelVersion()
  {
    ObjectNode jsonOld = resolvedJson(BOUND_TEXT);
    jsonOld.put("schema:schemaVersion", "1.6.0");
    refused(ValueConstraintFailure.MODEL_VERSION_CONFLICT, () -> new JsonArtifactReader().readFieldSchemaArtifact(
      jsonOld));

    LinkedHashMap<String, Object> yamlOld = yaml(BOUND_TEXT);
    yamlOld.put("modelVersion", "1.6.0");
    refused(ValueConstraintFailure.MODEL_VERSION_CONFLICT, () -> readField(yamlOld));

    LinkedHashMap<String, Object> ordinaryNew = yaml(BOUND_TEXT);
    ordinaryNew.remove("constraint");
    refused(ValueConstraintFailure.MODEL_VERSION_CONFLICT, () -> readField(ordinaryNew));

    LinkedHashMap<String, Object> nestedOld = yaml(NESTED_TEMPLATE);
    nestedOld.put("modelVersion", "1.6.0");
    refused(ValueConstraintFailure.MODEL_VERSION_CONFLICT,
      () -> new YamlArtifactReader().readTemplateSchemaArtifact(nestedOld));
  }

  @Test
  void jsonBindingRefusesAMalformedReference()
  {
    ObjectNode notObject = resolvedJson(BOUND_TEXT);
    notObject.put("_valueConstraintRef", TEXT_ID);
    refused(ValueConstraintFailure.MALFORMED_REFERENCE,
      () -> new JsonArtifactReader().readFieldSchemaArtifact(notObject));

    ObjectNode latest = resolvedJson(BOUND_TEXT);
    ((ObjectNode)latest.get("_valueConstraintRef")).put("version", "latest");
    refused(ValueConstraintFailure.MALFORMED_REFERENCE,
      () -> new JsonArtifactReader().readFieldSchemaArtifact(latest));

    ObjectNode withActions = resolvedJson(BOUND_BRANCH);
    ArrayNode actions = ((ObjectNode)withActions.get("_valueConstraints")).putArray("actions");
    actions.addObject().put("action", "move").put("to", 0).put("termUri", "http://purl.obolibrary.org/obo/CL_1")
      .put("source", "CL").put("type", "OntologyClass").put("sourceUri", "https://data.bioontology.org/ontologies/CL");
    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND,
      () -> new JsonArtifactReader().readFieldSchemaArtifact(withActions));
  }

  // Resolve stage

  @Test
  void resolutionRefusesAWrongVersionFamilyOrUnknownRevision()
  {
    LinkedHashMap<String, Object> wrongVersion = yaml(BOUND_TEXT);
    constraintOf(wrongVersion).put("version", "1.2.3");
    refused(ValueConstraintFailure.VERSION_MISMATCH,
      () -> ValueConstraintProjection.resolve(readField(wrongVersion), resolver()));

    LinkedHashMap<String, Object> wrongFamily = yaml(BOUND_NUMERIC);
    constraintOf(wrongFamily).put("id", TEXT_ID);
    constraintOf(wrongFamily).put("version", "1.2.2");
    refused(ValueConstraintFailure.INCOMPATIBLE_DATATYPE,
      () -> ValueConstraintProjection.resolve(readField(wrongFamily), resolver()));

    LinkedHashMap<String, Object> unknown = yaml(BOUND_TEXT);
    constraintOf(unknown).put("id",
      "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000099");
    refused(ValueConstraintFailure.DEPENDENCY_UNAVAILABLE,
      () -> ValueConstraintProjection.resolve(readField(unknown), resolver()));

    refused(ValueConstraintFailure.DEPENDENCY_UNAVAILABLE,
      () -> ValueConstraintProjection.resolve(field(BOUND_TEXT), ValueConstraintResolver.none()));
  }

  @Test
  void resolutionRefusesADraftRevision()
  {
    ValueConstraintArtifact draft = ValueConstraintArtifact.builder(definition(TEXT_DEFINITION))
      .withStatus(org.metadatacenter.artifacts.model.core.Status.DRAFT).build();

    refused(ValueConstraintFailure.NOT_PUBLISHED,
      () -> ValueConstraintProjection.resolve(field(BOUND_TEXT), MapValueConstraintResolver.of(draft)));
  }

  @Test
  void resolutionRespectsDependencyLimits()
  {
    TemplateSchemaArtifact template = template(NESTED_TEMPLATE);

    refused(ValueConstraintFailure.DEPENDENCY_LIMIT,
      () -> ValueConstraintProjection.resolve(template, resolver(), new ValueConstraintProjection.Limits(1, 32)));
    refused(ValueConstraintFailure.DEPENDENCY_LIMIT,
      () -> ValueConstraintProjection.resolve(template, resolver(), new ValueConstraintProjection.Limits(256, 0)));
    refused(ValueConstraintFailure.DEPENDENCY_LIMIT,
      () -> MapValueConstraintResolver.of(List.of(definition(TEXT_DEFINITION), definition(NUMERIC_DEFINITION)), 1));
  }

  @Test
  void resolutionLooksUpEachRevisionOnceAndNeverImplicitly()
  {
    TemplateSchemaArtifact template = template(NESTED_TEMPLATE);
    MapValueConstraintResolver map = resolver();
    List<URI> lookups = new java.util.ArrayList<>();
    ValueConstraintResolver counting = id -> {
      lookups.add(id);
      return map.lookup(id);
    };

    ValueConstraintProjection.resolve(template, counting);

    assertEquals(2, lookups.size());
    assertEquals(lookups.size(), new java.util.HashSet<>(lookups).size());
  }

  // Compare stage

  @Test
  void resolutionRefusesAnAlteredSnapshot()
  {
    ObjectNode altered = resolvedJson(BOUND_TEXT);
    ((ObjectNode)altered.get("_valueConstraints")).put("minLength", 5);
    FieldSchemaArtifact alteredField = new JsonArtifactReader().readFieldSchemaArtifact(altered);
    refused(ValueConstraintFailure.SNAPSHOT_MISMATCH,
      () -> ValueConstraintProjection.resolve(alteredField, resolver()));

    ObjectNode lostPin = resolvedJson(BOUND_BRANCH);
    ((ObjectNode)lostPin.get("_valueConstraints").get("branches").get(0)).remove("version");
    FieldSchemaArtifact lostPinField = new JsonArtifactReader().readFieldSchemaArtifact(lostPin);
    refused(ValueConstraintFailure.SNAPSHOT_MISMATCH,
      () -> ValueConstraintProjection.resolve(lostPinField, resolver()));

    ObjectNode unit = resolvedJson(BOUND_NUMERIC);
    ((ObjectNode)unit.get("_valueConstraints")).put("unitOfMeasure", "mm");
    FieldSchemaArtifact unitField = new JsonArtifactReader().readFieldSchemaArtifact(unit);
    refused(ValueConstraintFailure.SNAPSHOT_MISMATCH, () -> ValueConstraintProjection.resolve(unitField, resolver()));
  }

  // Update stage

  @Test
  void aRetainedOccurrenceUsesItsOwnVerifiedRulesWithoutAnyLookup()
  {
    for (String source : List.of(BOUND_TEXT, BOUND_NUMERIC, BOUND_BRANCH)) {
      FieldSchemaArtifact prior = ValueConstraintProjection.resolve(field(source), resolver());
      FieldSchemaArtifact updated = ValueConstraintProjection.resolveForUpdate(field(source), prior,
        id -> fail("a retained binding should not request source access"));
      assertEquals(prior.valueConstraints(), updated.valueConstraints());
      assertEquals(prior.valueConstraintBinding(), updated.valueConstraintBinding());
    }
  }

  @Test
  void copiedAndTamperedFieldsCannotUseTheRetainedSnapshot()
  {
    FieldSchemaArtifact prior = ValueConstraintProjection.resolve(field(BOUND_TEXT), resolver());
    refused(ValueConstraintFailure.DEPENDENCY_UNAVAILABLE,
      () -> ValueConstraintProjection.resolveForUpdate(field(BOUND_RECEIPT), prior, ValueConstraintResolver.none()));
    ObjectNode altered = resolvedJson(BOUND_TEXT);
    ((ObjectNode)altered.get("_valueConstraints")).put("maxLength", 123);
    var tampered = new JsonArtifactReader().readFieldSchemaArtifact(altered);
    refused(ValueConstraintFailure.SNAPSHOT_MISMATCH,
      () -> ValueConstraintProjection.resolveForUpdate(tampered, prior, ValueConstraintResolver.none()));
  }

  @Test
  void aRetainedReferenceDoesNotAuthorizeAnAdditionalOccurrenceInTheSameDocument()
  {
    var changed = yaml(NESTED_TEMPLATE);
    childAt(changed, "specimen", "specimen-id").put("id",
      "https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000001");
    var prior = ValueConstraintProjection.resolve(new YamlArtifactReader().readTemplateSchemaArtifact(changed), resolver());
    Map<String, Object> extra = new LinkedHashMap<>(childAt(changed, "specimen", "specimen-id"));
    extra.put("key", "pasted-field");
    extra.put("name", "Pasted field");
    childrenOf(childAt(changed, "specimen")).add(extra);
    TemplateSchemaArtifact pasted = new YamlArtifactReader().readTemplateSchemaArtifact(changed);
    refused(ValueConstraintFailure.DEPENDENCY_UNAVAILABLE, () ->
      ValueConstraintProjection.resolveForUpdate(pasted, prior,
          id -> TEXT_ID.equals(id.toString()) ? java.util.Optional.empty() : resolver().lookup(id)));
  }

  @Test
  void updateRefusesADroppedReference()
  {
    ObjectNode dropped = resolvedJson(BOUND_TEXT);
    dropped.remove("_valueConstraintRef");
    refused(ValueConstraintFailure.MODEL_VERSION_CONFLICT,
      () -> new JsonArtifactReader().readFieldSchemaArtifact(dropped));

    FieldSchemaArtifact prior = ValueConstraintProjection.resolve(field(BOUND_TEXT), resolver());
    dropped.put("schema:schemaVersion", "1.6.0");
    FieldSchemaArtifact detached = new JsonArtifactReader().readFieldSchemaArtifact(dropped);
    refused(ValueConstraintFailure.DETACHED_BINDING,
      () -> ValueConstraintProjection.requireRetainedBindings(prior, detached));
  }

  @Test
  void updateRefusesADroppedNestedReferenceButAllowsRemovalAndReplacement()
  {
    TemplateSchemaArtifact prior = ValueConstraintProjection.resolve(template(NESTED_TEMPLATE), resolver());

    LinkedHashMap<String, Object> detachedSource = yaml(NESTED_TEMPLATE);
    Map<String, Object> specimenId = childAt(detachedSource, "specimen", "specimen-id");
    specimenId.remove("constraint");
    specimenId.put("modelVersion", "1.6.0");
    TemplateSchemaArtifact detached = new YamlArtifactReader().readTemplateSchemaArtifact(detachedSource);
    ValueConstraintDiagnostic diagnostic = refused(ValueConstraintFailure.DETACHED_BINDING,
      () -> ValueConstraintProjection.requireRetainedBindings(prior, detached));
    assertTrue(diagnostic.path().contains("specimen-id"), diagnostic.path());

    LinkedHashMap<String, Object> removedSource = yaml(NESTED_TEMPLATE);
    childrenOf(childAt(removedSource, "specimen")).removeIf(child -> "specimen-id".equals(child.get("key")));
    TemplateSchemaArtifact removed = new YamlArtifactReader().readTemplateSchemaArtifact(removedSource);
    ValueConstraintProjection.requireRetainedBindings(prior, removed);

    TemplateSchemaArtifact unchanged = ValueConstraintProjection.resolve(template(NESTED_TEMPLATE), resolver());
    assertTrue(ValueConstraintProjection.requireRetainedBindings(prior, unchanged).isEmpty());
  }

  private static TemplateSchemaArtifact withOccurrence(String key, String suffix, boolean bound, boolean duplicate)
  {
    var source = yaml(NESTED_TEMPLATE);
    var specimen = childAt(source, "specimen");
    var field = childAt(source, "specimen", "specimen-id");
    field.put("key", key);
    field.put("id", "https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-00000000000" + suffix);
    if (!bound) {
      field.remove("constraint");
      field.put("modelVersion", "1.6.0");
    }
    if (duplicate) {
      var copy = new LinkedHashMap<>(field);
      copy.put("key", "another");
      childrenOf(specimen).add(copy);
    }
    return new YamlArtifactReader().readTemplateSchemaArtifact(source);
  }

  @Test
  void renamedAndReplacedFieldsKeepDistinctBindingChecks()
  {
    var prior = withOccurrence("original", "1", true, false);
    var detached = withOccurrence("renamed", "1", false, false);
    var error = refused(ValueConstraintFailure.DETACHED_BINDING,
      () -> ValueConstraintProjection.requireRetainedBindings(prior, detached));
    assertTrue(error.path().contains("renamed"));
    var replacement = withOccurrence("original", "2", true, false);
    assertEquals(List.of("/children/specimen/children/original/"),
      ValueConstraintProjection.requireRetainedBindings(prior, replacement));
    var inline = withOccurrence("original", "2", false, false);
    assertTrue(ValueConstraintProjection.requireRetainedBindings(prior, inline).isEmpty());
    assertEquals(1, ValueConstraintProjection.requireRetainedBindings(inline, replacement).size());
  }

  @Test
  void repeatedIdentifiersReserveStableOccurrencesBeforeMatchingRenames()
  {
    var prior = withOccurrence("original", "1", true, true);
    var renamed = withOccurrence("renamed", "1", true, true);
    assertEquals(1, ValueConstraintProjection.requireRetainedBindings(prior, renamed).size());
    var ambiguous = withOccurrence("renamed", "1", false, false);
    refused(ValueConstraintFailure.AMBIGUOUS_BINDING,
      () -> ValueConstraintProjection.requireRetainedBindings(prior, ambiguous));
  }

  @Test
  void modelRefusesAFieldMixingRulesWithAnUnresolvedBinding()
  {
    ValueConstraintReference reference = new ValueConstraintReference(URI.create(TEXT_ID), new Version(1, 2, 2));

    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, () -> TextField.builder()
      .withName("Specimen ID").withMinLength(6).withValueConstraintBinding(reference).build());
    refused(ValueConstraintFailure.WRONG_REFERENCE_KIND, () -> new ValueConstraintReference(
      URI.create("https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000001"),
      new Version(1, 0, 0)));
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> childrenOf(Map<String, Object> parent)
  {
    return (List<Map<String, Object>>)requireNonNull(parent.get("children"));
  }

  private static Map<String, Object> childAt(Map<String, Object> root, String... keys)
  {
    Map<String, Object> node = root;
    for (String key : keys)
      node = childrenOf(node).stream().filter(child -> key.equals(child.get("key"))).findFirst().orElseThrow();
    return node;
  }
}
