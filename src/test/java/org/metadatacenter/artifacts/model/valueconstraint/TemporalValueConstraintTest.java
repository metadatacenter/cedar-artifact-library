package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemporalField;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.tools.EmptyFieldInstances;
import org.metadatacenter.artifacts.model.core.fields.constraints.TemporalValueConstraints;
import org.metadatacenter.artifacts.model.core.ui.TemporalFieldUi;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlValueConstraintReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.JsonValueConstraintRenderer;
import org.metadatacenter.artifacts.model.renderer.ValueConstraintRenderException;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlValueConstraintRenderer;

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
import static org.junit.jupiter.api.Assertions.fail;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.*;

/**
 * Temporal value constraints: standalone {@code xsd:date}, {@code xsd:time} and {@code xsd:dateTime} definitions,
 * temporal fields bound to them, and the refusals that keep the family's rule to its datatype alone.
 */
class TemporalValueConstraintTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();

  static final String DATE_ID = "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000011";
  static final String TIME_ID = "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000012";
  static final String DATETIME_ID =
    "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000013";

  static final String DATE_DEFINITION = """
    type: value-constraint
    name: Calendar date
    description: A calendar date without a time of day.
    id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000011
    status: published
    version: 1.0.0
    modelVersion: 1.7.0
    datatype: xsd:date
    """;

  static final String TIME_DEFINITION = """
    type: value-constraint
    name: Time of day
    description: A time of day without a date.
    id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000012
    status: published
    version: 1.0.0
    modelVersion: 1.7.0
    datatype: xsd:time
    """;

  static final String DATETIME_DEFINITION = """
    type: value-constraint
    name: Instant
    description: A date with a time of day.
    id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000013
    status: published
    version: 2.1.0
    modelVersion: 1.7.0
    datatype: xsd:dateTime
    """;

  static final String BOUND_DATE = """
    type: temporal-field
    name: Collection date
    description: The day the specimen was collected.
    constraint:
      id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000011
      version: 1.0.0
    id: https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000011
    status: draft
    version: 0.0.1
    modelVersion: 1.7.0
    default: "2024-02-29"
    granularity: day
    """;

  static final String BOUND_TIME = """
    type: temporal-field
    name: Collection time
    description: The time of day the specimen was collected.
    constraint:
      id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000012
      version: 1.0.0
    id: https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000012
    status: draft
    version: 0.0.1
    modelVersion: 1.7.0
    default: "12:30Z"
    granularity: minute
    inputTimeFormat: 24h
    timezoneEnabled: true
    """;

  static final String BOUND_DATETIME = """
    type: temporal-field
    name: Received at
    description: When the receiving laboratory logged the specimen.
    constraint:
      id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000013
      version: 2.1.0
    id: https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000013
    status: draft
    version: 0.0.1
    modelVersion: 1.7.0
    granularity: second
    inputTimeFormat: 12h
    timezoneEnabled: false
    """;

  /** A template with a bound temporal field and an ordinary inline temporal sibling. */
  static final String TEMPORAL_TEMPLATE = """
    type: template
    name: Specimen collection
    id: https://repo.metadatacenter.org/templates/40000000-0000-4000-8000-000000000011
    status: draft
    version: 0.0.1
    modelVersion: 1.7.0
    children:
      - key: collected-on
        type: temporal-field
        name: Collected on
        constraint:
          id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000011
          version: 1.0.0
        modelVersion: 1.7.0
        granularity: day
        configuration:
          propertyIri: https://example.org/properties/collected-on
          required: true
      - key: logged-at
        type: temporal-field
        name: Logged at
        modelVersion: 1.6.0
        datatype: xsd:dateTime
        granularity: minute
        inputTimeFormat: 24h
        configuration:
          propertyIri: https://example.org/properties/logged-at
    """;

  private static JsonNode tree(Object value)
  {
    return MAPPER.valueToTree(value);
  }

  private static LinkedHashMap<String, Object> without(Map<String, Object> source, String... keys)
  {
    LinkedHashMap<String, Object> copy = new LinkedHashMap<>(source);
    for (String key : keys)
      copy.remove(key);
    return copy;
  }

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

  @SuppressWarnings("unchecked")
  private static Map<String, Object> constraintOf(Map<String, Object> field)
  {
    return (Map<String, Object>)requireNonNull(field.get("constraint"));
  }

  private static MapValueConstraintResolver temporalResolver()
  {
    return MapValueConstraintResolver.of(definition(DATE_DEFINITION), definition(TIME_DEFINITION),
      definition(DATETIME_DEFINITION), definition(TEXT_DEFINITION), definition(NUMERIC_DEFINITION));
  }

  private static String definitionSource(String datatype)
  {
    return switch (datatype) {
      case "date" -> DATE_DEFINITION;
      case "time" -> TIME_DEFINITION;
      case "dateTime" -> DATETIME_DEFINITION;
      default -> throw new IllegalArgumentException(datatype);
    };
  }

  private static String boundSource(String datatype)
  {
    return switch (datatype) {
      case "date" -> BOUND_DATE;
      case "time" -> BOUND_TIME;
      case "dateTime" -> BOUND_DATETIME;
      default -> throw new IllegalArgumentException(datatype);
    };
  }

  private static XsdTemporalDatatype temporalType(String datatype)
  {
    return switch (datatype) {
      case "date" -> XsdTemporalDatatype.DATE;
      case "time" -> XsdTemporalDatatype.TIME;
      case "dateTime" -> XsdTemporalDatatype.DATETIME;
      default -> throw new IllegalArgumentException(datatype);
    };
  }

  private static FieldSchemaArtifact resolved(String datatype)
  {
    return ValueConstraintProjection.resolve(field(boundSource(datatype)), temporalResolver());
  }

  private static ObjectNode resolvedJson(String datatype)
  {
    return new JsonArtifactRenderer().renderFieldSchemaArtifact(resolved(datatype));
  }

  /** The ordinary field stating the definition's datatype inline, with the bound field's own settings. */
  private static FieldSchemaArtifact inlineField(String datatype)
  {
    LinkedHashMap<String, Object> inline = without(yaml(boundSource(datatype)), "constraint");
    inline.put("modelVersion", "1.6.0");
    inline.put("datatype", temporalType(datatype).getText());
    return new YamlArtifactReader().readFieldSchemaArtifact(inline);
  }

  // Standalone definitions

  @ParameterizedTest
  @ValueSource(strings = { "date", "time", "dateTime" })
  void definitionHoldsTheTemporalTypeAsItsOnlyRule(String datatype)
  {
    ValueConstraintArtifact artifact = definition(definitionSource(datatype));

    assertEquals(new ValueConstraintRules.TemporalRules(temporalType(datatype)), artifact.rules());
    assertEquals(temporalType(datatype).getText(), artifact.datatype());
  }

  @ParameterizedTest
  @ValueSource(strings = { "date", "time", "dateTime" })
  void definitionRoundTripsThroughFullYamlAndJson(String datatype)
  {
    String source = definitionSource(datatype);
    ValueConstraintArtifact artifact = definition(source);

    LinkedHashMap<String, Object> full = new YamlValueConstraintRenderer(false).renderValueConstraintArtifact(artifact);
    assertEquals(tree(yaml(source)), tree(full));
    assertEquals(artifact, new YamlValueConstraintReader().readValueConstraintArtifact(full));

    ObjectNode json = new JsonValueConstraintRenderer().renderValueConstraintArtifact(artifact);
    ObjectNode expectedRules = MAPPER.createObjectNode().put("datatype", temporalType(datatype).getText());
    assertEquals(expectedRules, json.get("_valueConstraints"));
    assertEquals("1.7.0", json.get("schema:schemaVersion").asText());
    assertFalse(json.has("_ui"));
    assertFalse(json.has("properties"));
    assertEquals(artifact, jsonDefinition(json));
  }

  @ParameterizedTest
  @ValueSource(strings = { "date", "time", "dateTime" })
  void definitionCompactAndMinimalFormsKeepTheRule(String datatype)
  {
    String source = definitionSource(datatype);
    ValueConstraintArtifact artifact = definition(source);

    LinkedHashMap<String, Object> compact = new YamlValueConstraintRenderer(true).renderValueConstraintArtifact(
      artifact);
    LinkedHashMap<String, Object> minimal = YamlValueConstraintRenderer.renderMinimal(artifact);

    assertEquals(tree(without(yaml(source), "status", "version", "modelVersion")), tree(compact));
    assertEquals(tree(without(yaml(source), "id", "status", "version", "modelVersion")), tree(minimal));
    assertEquals(artifact.rules(), new YamlValueConstraintReader(true).readValueConstraintArtifact(compact).rules());
    ValueConstraintArtifact fromMinimal = new YamlValueConstraintReader(true).readValueConstraintArtifact(minimal);
    assertEquals(artifact.rules(), fromMinimal.rules());
    assertTrue(fromMinimal.jsonLdId().isEmpty());
    assertEquals(Optional.of(Status.DRAFT), fromMinimal.status());
  }

  @Test
  void definitionRefusesDatatypesNotSpelledExactly()
  {
    for (String spelling : List.of("xsd:Date", "XSD:DATE", "xsd:datetime", "xsd:DateTime", "xsd:TIME", "date",
      "xsd:gYear", "xsd:Duration")) {
      LinkedHashMap<String, Object> yamlSource = yaml(DATE_DEFINITION);
      yamlSource.put("datatype", spelling);
      refused(ValueConstraintFailure.UNSUPPORTED_DATATYPE,
        () -> new YamlValueConstraintReader().readValueConstraintArtifact(yamlSource));

      ObjectNode jsonSource = new JsonValueConstraintRenderer().renderValueConstraintArtifact(
        definition(DATE_DEFINITION));
      ((ObjectNode)jsonSource.get("_valueConstraints")).put("datatype", spelling);
      refused(ValueConstraintFailure.UNSUPPORTED_DATATYPE, () -> jsonDefinition(jsonSource));
    }
  }

  @Test
  void definitionRefusesRulesOfOtherFamilies()
  {
    Map<String, Object> otherRules = new LinkedHashMap<>();
    otherRules.put("minLength", 1);
    otherRules.put("maxLength", 10);
    otherRules.put("regex", "^2024");
    otherRules.put("unit", "d");
    otherRules.put("minValue", 0);
    otherRules.put("maxValue", 1);
    otherRules.put("decimalPlaces", 0);
    otherRules.put("values", List.of(Map.of("type", "ontology", "sourceAcronym", "CL", "sourceName", "Cell")));
    for (Map.Entry<String, Object> rule : otherRules.entrySet()) {
      for (String source : List.of(DATE_DEFINITION, TIME_DEFINITION, DATETIME_DEFINITION)) {
        LinkedHashMap<String, Object> extra = yaml(source);
        extra.put(rule.getKey(), rule.getValue());
        ValueConstraintDiagnostic diagnostic = refused(ValueConstraintFailure.INVALID_RULE,
          () -> new YamlValueConstraintReader().readValueConstraintArtifact(extra));
        assertEquals("/" + rule.getKey(), diagnostic.path());
      }
    }

    ObjectNode json = new JsonValueConstraintRenderer().renderValueConstraintArtifact(definition(TIME_DEFINITION));
    ((ObjectNode)json.get("_valueConstraints")).put("maxLength", 5);
    refused(ValueConstraintFailure.INVALID_RULE, () -> jsonDefinition(json));
  }

  @Test
  void definitionRefusesPresentationDefaultsAndUnknownKeys()
  {
    Map<String, Object> fieldLocal = new LinkedHashMap<>();
    fieldLocal.put("durationType", "xsd:duration");
    fieldLocal.put("inputTimeFormat", "24h");
    fieldLocal.put("inputTimeZone", true);
    fieldLocal.put("temporalGranularity", "day");
    fieldLocal.put("recommendedValue", true);
    fieldLocal.put("temporalType", "xsd:date");
    fieldLocal.put("default", "2024-02-29");
    fieldLocal.put("defaultValue", "2024-02-29");
    fieldLocal.put("requiredValue", true);
    for (Map.Entry<String, Object> key : fieldLocal.entrySet()) {
      LinkedHashMap<String, Object> yamlSource = yaml(DATE_DEFINITION);
      yamlSource.put(key.getKey(), key.getValue());
      refused(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY,
        () -> new YamlValueConstraintReader().readValueConstraintArtifact(yamlSource));

      ObjectNode jsonSource = new JsonValueConstraintRenderer().renderValueConstraintArtifact(
        definition(DATE_DEFINITION));
      ((ObjectNode)jsonSource.get("_valueConstraints")).set(key.getKey(), MAPPER.valueToTree(key.getValue()));
      ValueConstraintDiagnostic diagnostic = refused(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY,
        () -> jsonDefinition(jsonSource));
      assertEquals("/_valueConstraints/" + key.getKey(), diagnostic.path());
    }

    LinkedHashMap<String, Object> unknown = yaml(DATETIME_DEFINITION);
    unknown.put("format", "yyyy-MM-dd");
    refused(ValueConstraintFailure.UNKNOWN_KEY,
      () -> new YamlValueConstraintReader().readValueConstraintArtifact(unknown));

    ObjectNode withUi = new JsonValueConstraintRenderer().renderValueConstraintArtifact(definition(DATE_DEFINITION));
    withUi.putObject("_ui").put("inputType", "temporal").put("temporalGranularity", "day");
    refused(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY, () -> jsonDefinition(withUi));
  }

  @Test
  void definitionRefusesTheLongStandingModelVersion()
  {
    LinkedHashMap<String, Object> old = yaml(TIME_DEFINITION);
    old.put("modelVersion", "1.6.0");
    refused(ValueConstraintFailure.MODEL_VERSION_CONFLICT,
      () -> new YamlValueConstraintReader().readValueConstraintArtifact(old));
  }

  @Test
  @SuppressWarnings("NullAway") // Intentionally supply null to exercise the constructor guard.
  void temporalRulesRequireATemporalType()
  {
    assertThrows(NullPointerException.class, () -> new ValueConstraintRules.TemporalRules(null));
  }

  // Bound fields in YAML

  @ParameterizedTest
  @ValueSource(strings = { "date", "time", "dateTime" })
  void boundFieldReadsAsUnresolvedAndRoundTripsThroughEveryYamlForm(String datatype)
  {
    String source = boundSource(datatype);
    FieldSchemaArtifact field = field(source);

    assertTrue(field instanceof TemporalField);
    ValueConstraintBinding binding = field.valueConstraintBinding().orElseThrow();
    assertEquals(ValueConstraintBinding.State.UNRESOLVED, binding.state());
    assertEquals(ValueConstraintModel.EXTENDED_MODEL_VERSION, ModelVersions.requiredFor(field));

    LinkedHashMap<String, Object> full = new YamlArtifactRenderer(false).renderFieldSchemaArtifact(field);
    LinkedHashMap<String, Object> compact = new YamlArtifactRenderer(true).renderFieldSchemaArtifact(field);
    assertEquals(tree(yaml(source)), tree(full));
    assertFalse(full.containsKey("datatype"));
    assertEquals(tree(without(yaml(source), "status", "version", "modelVersion")), tree(compact));
    assertEquals(field, new YamlArtifactReader().readFieldSchemaArtifact(full));

    LinkedHashMap<String, Object> minimal = without(compact, "id");
    FieldSchemaArtifact fromMinimal = new YamlArtifactReader(true).readFieldSchemaArtifact(minimal);
    assertEquals(binding, fromMinimal.valueConstraintBinding().orElseThrow());
    assertEquals(field.valueConstraints(), fromMinimal.valueConstraints());
    assertEquals(field.fieldUi(), fromMinimal.fieldUi());
  }

  @Test
  void unresolvedTemporalFieldIsNotWrittenAsJson()
  {
    FieldSchemaArtifact unresolved = field(BOUND_TIME);

    ValueConstraintRenderException refusal = assertThrows(ValueConstraintRenderException.class,
      () -> new JsonArtifactRenderer().renderFieldSchemaArtifact(unresolved));
    assertEquals(ValueConstraintFailure.UNRESOLVED_REFERENCE, refusal.failure());
    assertThrows(ValueConstraintException.class, () -> ValueConstraintProjection.requireResolved(unresolved));
    assertThrows(ValueConstraintException.class, () -> EmptyFieldInstances.emptyFor(unresolved));
    EmptyFieldInstances.emptyFor(resolved("time"));
  }

  // Resolution and the JSON projection

  @ParameterizedTest
  @ValueSource(strings = { "date", "time", "dateTime" })
  void projectionHasTheDefinitionsExactTypeAndKeepsTheFieldsOwnSettings(String datatype)
  {
    FieldSchemaArtifact unresolved = field(boundSource(datatype));
    FieldSchemaArtifact resolved = resolved(datatype);

    TemporalValueConstraints constraints = resolved.valueConstraints().orElseThrow().asTemporalValueConstraints();
    assertEquals(temporalType(datatype), constraints.temporalType());
    assertEquals(ValueConstraintBinding.State.SNAPSHOT, resolved.valueConstraintBinding().orElseThrow().state());
    assertEquals(unresolved.valueConstraintBinding().orElseThrow().reference(),
      resolved.valueConstraintBinding().orElseThrow().reference());
    assertEquals(unresolved.valueConstraints().orElseThrow().defaultValue(), constraints.defaultValue());
    assertEquals(unresolved.fieldUi(), resolved.fieldUi());
    assertEquals(unresolved.name(), resolved.name());
    assertEquals(unresolved.description(), resolved.description());

    JsonNode json = new JsonArtifactRenderer().renderFieldSchemaArtifact(resolved);
    assertEquals(temporalType(datatype).getText(), json.get("_valueConstraints").get("temporalType").asText());
    assertFalse(json.get("_valueConstraints").has("datatype"));
    TemporalFieldUi ui = unresolved.fieldUi().asTemporalFieldUi();
    assertEquals(ui.temporalGranularity().getText(), json.get("_ui").get("temporalGranularity").asText());
  }

  @ParameterizedTest
  @ValueSource(strings = { "date", "time", "dateTime" })
  void projectionEqualsTheInlineFieldStatingTheSameType(String datatype)
  {
    ObjectNode boundJson = resolvedJson(datatype);
    ObjectNode inlineJson = new JsonArtifactRenderer().renderFieldSchemaArtifact(inlineField(datatype));

    // Inline temporal YAML promotes granularity and timezoneEnabled into _valueConstraints, while
    // a legacy datatype-only binding keeps them locally in _ui.
    ObjectNode expectedUi = inlineJson.get("_ui").deepCopy();
    ObjectNode expectedVc = inlineJson.get("_valueConstraints").deepCopy();
    if (expectedVc.has("temporalGranularity")) {
      expectedUi.set("temporalGranularity", expectedVc.remove("temporalGranularity"));
    }
    if (expectedVc.has("timezoneEnabled")) {
      expectedUi.set("timezoneEnabled", expectedVc.remove("timezoneEnabled"));
    }
    assertEquals(expectedVc, boundJson.get("_valueConstraints"));
    assertEquals(expectedUi, boundJson.get("_ui"));
    assertEquals("1.7.0", boundJson.get("schema:schemaVersion").asText());
    assertEquals("1.6.0", inlineJson.get("schema:schemaVersion").asText());
    ObjectNode expectedWithoutReference = inlineJson.deepCopy();
    expectedWithoutReference.put("schema:schemaVersion", "1.7.0");
    expectedWithoutReference.set("_ui", expectedUi);
    expectedWithoutReference.set("_valueConstraints", expectedVc);
    ObjectNode boundWithoutReference = boundJson.deepCopy();
    boundWithoutReference.remove(ValueConstraintModel.JSON_VALUE_CONSTRAINT_REF);
    assertEquals(expectedWithoutReference, boundWithoutReference);
  }

  @ParameterizedTest
  @ValueSource(strings = { "date", "time", "dateTime" })
  void resolvedFieldRoundTripsThroughJsonAsASnapshot(String datatype)
  {
    FieldSchemaArtifact resolved = resolved(datatype);

    ObjectNode rendered = new JsonArtifactRenderer().renderFieldSchemaArtifact(resolved);
    FieldSchemaArtifact read = new JsonArtifactReader().readFieldSchemaArtifact(rendered);

    assertEquals(resolved, read);
    assertEquals(rendered, new JsonArtifactRenderer().renderFieldSchemaArtifact(read));
    assertEquals(ValueConstraintBinding.State.SNAPSHOT, read.valueConstraintBinding().orElseThrow().state());
    assertSame(read, ValueConstraintProjection.resolve(read, temporalResolver()));
    // YAML holds only the reference, so the snapshot writes as the source did, in full and compact form.
    assertEquals(tree(yaml(boundSource(datatype))),
      tree(new YamlArtifactRenderer(false).renderFieldSchemaArtifact(read)));
    assertEquals(tree(without(yaml(boundSource(datatype)), "status", "version", "modelVersion")),
      tree(new YamlArtifactRenderer(true).renderFieldSchemaArtifact(read)));
  }

  @Test
  void presentationNeverSelectsTheProjectedType()
  {
    // A time rule on a field presented by day, and a date-time rule on fields presented by day and by minute, keep
    // the definition's type. Presentation stays the field's own.
    LinkedHashMap<String, Object> timeByDay = without(yaml(BOUND_DATETIME), "inputTimeFormat", "timezoneEnabled");
    constraintOf(timeByDay).put("id", TIME_ID);
    constraintOf(timeByDay).put("version", "1.0.0");
    timeByDay.put("granularity", "day");
    FieldSchemaArtifact time = ValueConstraintProjection.resolve(new YamlArtifactReader().readFieldSchemaArtifact(
      timeByDay), temporalResolver());
    assertEquals(XsdTemporalDatatype.TIME, time.valueConstraints().orElseThrow().asTemporalValueConstraints()
      .temporalType());
    assertEquals(TemporalGranularity.DAY, time.fieldUi().asTemporalFieldUi().temporalGranularity());

    for (String granularity : List.of("day", "minute")) {
      LinkedHashMap<String, Object> source = without(yaml(BOUND_DATETIME), "inputTimeFormat", "timezoneEnabled");
      source.put("granularity", granularity);
      FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(
        new YamlArtifactReader().readFieldSchemaArtifact(source), temporalResolver());
      assertEquals(XsdTemporalDatatype.DATETIME, resolved.valueConstraints().orElseThrow()
        .asTemporalValueConstraints().temporalType());
      assertEquals(granularity, resolved.fieldUi().asTemporalFieldUi().temporalGranularity().getText());
    }
  }

  // Nested bindings and ordinary controls

  @Test
  void nestedTemporalBindingRaisesOnlyItsAncestorsToTheNewModelVersion()
  {
    TemplateSchemaArtifact template = template(TEMPORAL_TEMPLATE);

    assertEquals(tree(yaml(TEMPORAL_TEMPLATE)), tree(new YamlArtifactRenderer(false).renderTemplateSchemaArtifact(
      template)));
    assertEquals(1, ValueConstraintProjection.references(template).size());

    TemplateSchemaArtifact resolved = ValueConstraintProjection.resolve(template, temporalResolver());
    ObjectNode json = new JsonArtifactRenderer().renderTemplateSchemaArtifact(resolved);
    assertEquals("1.7.0", json.get("schema:schemaVersion").asText());
    JsonNode collectedOn = json.get("properties").get("collected-on");
    assertEquals("1.7.0", collectedOn.get("schema:schemaVersion").asText());
    assertEquals("xsd:date", collectedOn.get("_valueConstraints").get("temporalType").asText());
    assertTrue(collectedOn.get("_valueConstraints").get("requiredValue").asBoolean());
    assertTrue(collectedOn.has("_valueConstraintRef"));
    JsonNode loggedAt = json.get("properties").get("logged-at");
    assertEquals("1.6.0", loggedAt.get("schema:schemaVersion").asText());
    assertEquals("xsd:dateTime", loggedAt.get("_valueConstraints").get("temporalType").asText());
    assertFalse(loggedAt.has("_valueConstraintRef"));

    TemplateSchemaArtifact read = new JsonArtifactReader().readTemplateSchemaArtifact(json);
    assertEquals(json, new JsonArtifactRenderer().renderTemplateSchemaArtifact(read));
    assertSame(read, ValueConstraintProjection.resolve(read, temporalResolver()));
    assertEquals(tree(yaml(TEMPORAL_TEMPLATE)), tree(new YamlArtifactRenderer(false).renderTemplateSchemaArtifact(
      read)));
  }

  @Test
  void ordinaryInlineTemporalFieldsKeepTheirLongStandingBehavior()
  {
    for (String datatype : List.of("date", "time", "dateTime")) {
      FieldSchemaArtifact inline = inlineField(datatype);
      assertTrue(inline.valueConstraintBinding().isEmpty());
      assertEquals(ValueConstraintModel.LEGACY_MODEL_VERSION, ModelVersions.requiredFor(inline));
      ObjectNode json = new JsonArtifactRenderer().renderFieldSchemaArtifact(inline);
      assertFalse(json.has(ValueConstraintModel.JSON_VALUE_CONSTRAINT_REF));
      assertEquals(inline, new JsonArtifactReader().readFieldSchemaArtifact(json));
      assertSame(inline, ValueConstraintProjection.resolve(inline, ValueConstraintResolver.none()));
      assertEquals(temporalType(datatype).getText(),
        new YamlArtifactRenderer(false).renderFieldSchemaArtifact(inline).get("datatype"));
    }

    // An inline field spells its datatype as a definition does, and still defaults to xsd:dateTime.
    LinkedHashMap<String, Object> otherCase = without(yaml(BOUND_DATE), "constraint");
    otherCase.put("modelVersion", "1.6.0");
    otherCase.put("datatype", "XSD:DATE");
    assertThrows(ArtifactParseException.class, () -> new YamlArtifactReader().readFieldSchemaArtifact(otherCase));
    otherCase.put("datatype", "xsd:date");
    assertEquals(XsdTemporalDatatype.DATE, new YamlArtifactReader().readFieldSchemaArtifact(otherCase)
      .valueConstraints().orElseThrow().asTemporalValueConstraints().temporalType());
    LinkedHashMap<String, Object> untyped = without(yaml(BOUND_DATETIME), "constraint");
    untyped.put("modelVersion", "1.6.0");
    assertEquals(XsdTemporalDatatype.DATETIME, new YamlArtifactReader().readFieldSchemaArtifact(untyped)
      .valueConstraints().orElseThrow().asTemporalValueConstraints().temporalType());
  }

  // Refusals: bindings

  @Test
  void boundFieldRefusesAnInlineDatatypeEvenTheSameOne()
  {
    for (String datatype : List.of("date", "time", "dateTime")) {
      for (XsdTemporalDatatype stated : XsdTemporalDatatype.values()) {
        LinkedHashMap<String, Object> both = yaml(boundSource(datatype));
        both.put("datatype", stated.getText());
        refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, () -> new YamlArtifactReader().readFieldSchemaArtifact(
          both));
      }
    }
    LinkedHashMap<String, Object> rule = yaml(BOUND_DATE);
    rule.put("minLength", 1);
    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, () -> new YamlArtifactReader().readFieldSchemaArtifact(
      rule));
  }

  @Test
  void resolutionRefusesIncompatibleFieldFamilies()
  {
    LinkedHashMap<String, Object> temporalOnText = yaml(BOUND_DATETIME);
    constraintOf(temporalOnText).put("id", TEXT_ID);
    constraintOf(temporalOnText).put("version", "1.2.2");
    refused(ValueConstraintFailure.INCOMPATIBLE_DATATYPE, () -> ValueConstraintProjection.resolve(
      new YamlArtifactReader().readFieldSchemaArtifact(temporalOnText), temporalResolver()));

    LinkedHashMap<String, Object> temporalOnNumeric = yaml(BOUND_DATETIME);
    constraintOf(temporalOnNumeric).put("id", NUMERIC_ID);
    constraintOf(temporalOnNumeric).put("version", "1.3.3");
    refused(ValueConstraintFailure.INCOMPATIBLE_DATATYPE, () -> ValueConstraintProjection.resolve(
      new YamlArtifactReader().readFieldSchemaArtifact(temporalOnNumeric), temporalResolver()));

    LinkedHashMap<String, Object> textOnDate = yaml(BOUND_TEXT);
    constraintOf(textOnDate).put("id", DATE_ID);
    constraintOf(textOnDate).put("version", "1.0.0");
    refused(ValueConstraintFailure.INCOMPATIBLE_DATATYPE, () -> ValueConstraintProjection.resolve(
      new YamlArtifactReader().readFieldSchemaArtifact(textOnDate), temporalResolver()));

    LinkedHashMap<String, Object> numericOnTime = yaml(BOUND_NUMERIC);
    constraintOf(numericOnTime).put("id", TIME_ID);
    constraintOf(numericOnTime).put("version", "1.0.0");
    refused(ValueConstraintFailure.INCOMPATIBLE_DATATYPE, () -> ValueConstraintProjection.resolve(
      new YamlArtifactReader().readFieldSchemaArtifact(numericOnTime), temporalResolver()));
  }

  @Test
  void resolutionRefusesAWrongVersionADraftAndAnUnknownRevision()
  {
    LinkedHashMap<String, Object> wrongVersion = yaml(BOUND_DATE);
    constraintOf(wrongVersion).put("version", "1.0.1");
    refused(ValueConstraintFailure.VERSION_MISMATCH, () -> ValueConstraintProjection.resolve(
      new YamlArtifactReader().readFieldSchemaArtifact(wrongVersion), temporalResolver()));

    ValueConstraintArtifact draft = ValueConstraintArtifact.builder(definition(DATE_DEFINITION))
      .withStatus(Status.DRAFT).build();
    refused(ValueConstraintFailure.NOT_PUBLISHED,
      () -> ValueConstraintProjection.resolve(field(BOUND_DATE), MapValueConstraintResolver.of(draft)));

    // The version is compared before the status.
    refused(ValueConstraintFailure.VERSION_MISMATCH, () -> ValueConstraintProjection.resolve(
      new YamlArtifactReader().readFieldSchemaArtifact(wrongVersion), MapValueConstraintResolver.of(draft)));

    refused(ValueConstraintFailure.DEPENDENCY_UNAVAILABLE,
      () -> ValueConstraintProjection.resolve(field(BOUND_DATE), ValueConstraintResolver.none()));
  }

  @Test
  void projectionChecksTheFieldsDefaultAgainstTheDefinitionsType()
  {
    // A time-of-day default is valid for the field until it binds to a date rule.
    LinkedHashMap<String, Object> timeDefaultOnDate = yaml(BOUND_TIME);
    constraintOf(timeDefaultOnDate).put("id", DATE_ID);
    FieldSchemaArtifact unresolved = new YamlArtifactReader().readFieldSchemaArtifact(timeDefaultOnDate);
    assertThrows(IllegalStateException.class, () -> ValueConstraintProjection.resolve(unresolved, temporalResolver()));
  }

  @Test
  void jsonSnapshotRefusesAMissingOrMisspelledTemporalType()
  {
    ObjectNode missing = resolvedJson("dateTime");
    ((ObjectNode)missing.get("_valueConstraints")).remove("temporalType");
    refused(ValueConstraintFailure.MALFORMED_SNAPSHOT, () -> new JsonArtifactReader().readFieldSchemaArtifact(missing));

    for (String spelling : List.of("XSD:DATETIME", "xsd:datetime", "dateTime")) {
      ObjectNode misspelled = resolvedJson("dateTime");
      ((ObjectNode)misspelled.get("_valueConstraints")).put("temporalType", spelling);
      refused(ValueConstraintFailure.MALFORMED_SNAPSHOT,
        () -> new JsonArtifactReader().readFieldSchemaArtifact(misspelled));
    }
  }

  @Test
  void resolutionRefusesAnAlteredTemporalType()
  {
    ObjectNode altered = resolvedJson("dateTime");
    ((ObjectNode)altered.get("_valueConstraints")).put("temporalType", "xsd:date");
    FieldSchemaArtifact alteredField = new JsonArtifactReader().readFieldSchemaArtifact(altered);

    refused(ValueConstraintFailure.SNAPSHOT_MISMATCH,
      () -> ValueConstraintProjection.resolve(alteredField, temporalResolver()));
    FieldSchemaArtifact prior = resolved("dateTime");
    refused(ValueConstraintFailure.SNAPSHOT_MISMATCH,
      () -> ValueConstraintProjection.resolveForUpdate(alteredField, prior, ValueConstraintResolver.none()));
  }

  // Update paths

  @ParameterizedTest
  @ValueSource(strings = { "date", "time", "dateTime" })
  void aRetainedOccurrenceUsesItsOwnVerifiedRulesWithoutAnyLookup(String datatype)
  {
    FieldSchemaArtifact prior = resolved(datatype);
    FieldSchemaArtifact updated = ValueConstraintProjection.resolveForUpdate(field(boundSource(datatype)), prior,
      id -> fail("a retained binding should not request source access"));

    assertEquals(prior.valueConstraints(), updated.valueConstraints());
    assertEquals(prior.valueConstraintBinding(), updated.valueConstraintBinding());
  }

  @Test
  void updateRefusesADroppedTemporalReference()
  {
    FieldSchemaArtifact prior = resolved("dateTime");
    ObjectNode dropped = resolvedJson("dateTime");
    dropped.remove(ValueConstraintModel.JSON_VALUE_CONSTRAINT_REF);
    refused(ValueConstraintFailure.MODEL_VERSION_CONFLICT,
      () -> new JsonArtifactReader().readFieldSchemaArtifact(dropped));

    dropped.put("schema:schemaVersion", "1.6.0");
    FieldSchemaArtifact detached = new JsonArtifactReader().readFieldSchemaArtifact(dropped);
    refused(ValueConstraintFailure.DETACHED_BINDING,
      () -> ValueConstraintProjection.requireRetainedBindings(prior, detached));
  }

  // Builders

  @Test
  void builderBindsAKeepsTheDefaultAndCopiesPreserveTheBinding()
  {
    ValueConstraintReference reference = definition(DATE_DEFINITION).reference().orElseThrow();
    TemporalField built = TemporalField.builder()
      .withName("Collection date")
      .withTemporalGranularity(TemporalGranularity.DAY)
      .withDefaultValue("2024-02-29")
      .withValueConstraintBinding(reference)
      .build();

    assertEquals(ValueConstraintBinding.unresolved(reference), built.valueConstraintBinding().orElseThrow());
    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(built, temporalResolver());
    TemporalValueConstraints projected = resolved.valueConstraints().orElseThrow().asTemporalValueConstraints();
    assertEquals(XsdTemporalDatatype.DATE, projected.temporalType());
    assertEquals("2024-02-29", projected.defaultValue().orElseThrow().value());

    FieldSchemaArtifact edited = TemporalField.builder((TemporalField)resolved)
      .withDescription("Edited description")
      .build();
    assertEquals(resolved.valueConstraintBinding(), edited.valueConstraintBinding());
    assertEquals(resolved.valueConstraints(), edited.valueConstraints());
    assertTrue(ValueConstraintProjection.requireRetainedBindings(resolved, edited).isEmpty());
  }

  @Test
  void builderCopyOfAnUnresolvedFieldAcceptsANewDefaultOfAnyTemporalShape()
  {
    TemporalField unresolved = (TemporalField)field(BOUND_TIME);

    TemporalField edited = TemporalField.builder(unresolved).withDefaultValue("08:15Z").build();

    assertEquals(unresolved.valueConstraintBinding(), edited.valueConstraintBinding());
    assertEquals("08:15Z", edited.valueConstraints().orElseThrow().defaultValue().orElseThrow()
      .asTemporalDefaultValue().value());
    assertEquals(XsdTemporalDatatype.TIME, ValueConstraintProjection.resolve(edited, temporalResolver())
      .valueConstraints().orElseThrow().asTemporalValueConstraints().temporalType());
  }

  @Test
  void modelRefusesAStatedTemporalTypeBesideAnUnresolvedBinding()
  {
    ValueConstraintReference reference = definition(DATE_DEFINITION).reference().orElseThrow();

    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, () -> TemporalField.builder()
      .withName("Collection date").withTemporalGranularity(TemporalGranularity.DAY)
      .withTemporalType(XsdTemporalDatatype.DATE).withValueConstraintBinding(reference).build());
    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, () -> TemporalField.builder()
      .withName("Collection date").withTemporalGranularity(TemporalGranularity.DAY)
      .withValueConstraintBinding(reference).withTemporalType(XsdTemporalDatatype.DATE).build());

    // A field holding a type other than the placeholder its settings select is refused directly as well.
    TemporalField unresolved = (TemporalField)field(BOUND_DATETIME);
    TemporalValueConstraints stated = TemporalValueConstraints.create(XsdTemporalDatatype.TIME, Optional.empty(),
      false, false, false);
    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND,
      () -> unresolved.withValueConstraintBinding(unresolved.valueConstraintBinding(), Optional.of(stated)));
  }

  @Test
  void unbindableFieldTypesStillRefuseABinding()
  {
    for (String type : List.of("email-field", "link-field", "phone-number-field")) {
      LinkedHashMap<String, Object> source = yaml(BOUND_DATE);
      source.remove("granularity");
      source.remove("default");
      source.put("type", type);
      refused(ValueConstraintFailure.UNSUPPORTED_FIELD_TYPE,
        () -> new YamlArtifactReader().readFieldSchemaArtifact(source));
    }
  }
}
