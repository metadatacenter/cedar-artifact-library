package org.metadatacenter.artifacts.model.valueconstraint;

import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.metadatacenter.artifacts.ubkg.UbkgRendering;
import org.metadatacenter.artifacts.util.TerminologyServerClient;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Set;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.*;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.reader.*;
import org.metadatacenter.artifacts.model.renderer.*;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.metadatacenter.artifacts.model.core.fields.TemporalGranularity.*;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.*;

class DurationValueConstraintTest
{
  private static final String DEFINITION = """
    type: value-constraint
    name: Procedure duration
    id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000042
    version: 1.2.2
    modelVersion: 1.7.0
    status: published
    datatype: xsd:duration
    """;
  private static final String RANGE = "minValue: PT0S\ncoarsestGranularity: hour\nfinestGranularity: minute\n";
  private static final String BOUND = """
    type: duration-field
    name: Procedure duration
    modelVersion: 1.7.0
    constraint:
      id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000042
      version: 1.2.2
    """;
  private final JsonArtifactRenderer jsonWriter = new JsonArtifactRenderer();
  private final JsonArtifactReader jsonReader = new JsonArtifactReader();

  @ParameterizedTest
  @ValueSource(strings = {"PT90M", "PT1H30M", "PT0S", "-P2D", "P42D", "P1M", "PT1M", "P1DT2H",
    "PT0.25000000000000000001S", "P1Y2M3DT4H5M6.75S", "-PT0S"})
  void typedLiteralRetainsSpelling(String value)
  {
    var answer = DurationFieldInstance.builder().withValue(value).build();
    assertEquals(answer, DurationFieldInstance.builder(answer).build());
    var instance = TemplateInstanceArtifact.builder().withName("record").withIsBasedOn(URI.create("https://example.org/templates/1"))
      .withMultiInstanceFieldInstances("elapsed", List.of(answer, DurationFieldInstance.builder().build())).build();
    var json = jsonWriter.renderTemplateInstanceArtifact(instance);
    assertEquals("xsd:duration", json.at("/elapsed/0/@type").asText());
    assertEquals(value, json.at("/elapsed/0/@value").asText());
    assertTrue(json.at("/elapsed/1/@value").isNull());
    var restored = jsonReader.readTemplateInstanceArtifact(json);
    assertEquals(answer, java.util.Objects.requireNonNull(restored.multiInstanceFieldInstances().get("elapsed")).get(0));
    assertEquals(json, jsonWriter.renderTemplateInstanceArtifact(restored));
    for (boolean compact : List.of(false, true)) {
      var yaml = new YamlArtifactRenderer(compact).renderTemplateInstanceArtifact(instance);
      var result = new YamlArtifactReader(compact).readTemplateInstanceArtifact(yaml);
      assertEquals(answer, java.util.Objects.requireNonNull(result.multiInstanceFieldInstances().get("elapsed")).get(0));
      assertEquals(value, jsonWriter.renderTemplateInstanceArtifact(result).at("/elapsed/0/@value").asText());
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"P6W", "PT1.5H", "P2.5D", "P1.5Y", "P1.5M", "P", "PT", "P1DT", "P-1D", "PT1H2H", ""})
  void malformedAmountsAreRejected(String value)
  {
    assertThrows(IllegalArgumentException.class, () -> DurationFieldInstance.builder().withValue(value).build());
    assertThrows(IllegalArgumentException.class, () -> DurationField.builder().withName("d").withDefaultValue(value).build());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "minValue: PT0S", "maxValue: P2D", "minValue: PT1H\nmaxValue: PT2H",
    "coarsestGranularity: hour", "finestGranularity: minute", RANGE})
  void exactRevisionAndLocalDefault(String rules)
  {
    var revision = definition(DEFINITION + rules);
    assertEquals(revision, jsonDefinition(new JsonValueConstraintRenderer().renderValueConstraintArtifact(revision)));
    var pending = field(BOUND + "default: PT90M");
    assertThrows(ValueConstraintRenderException.class, () -> jsonWriter.renderFieldSchemaArtifact(pending));
    var resolved = (DurationField)ValueConstraintProjection.project(pending, revision);
    var json = jsonWriter.renderFieldSchemaArtifact(resolved);
    assertEquals("1.7.0", json.path("schema:schemaVersion").asText());
    assertEquals("PT90M", json.at("/_valueConstraints/defaultValue").asText());
    assertEquals(resolved, DurationField.builder(resolved).build());
    assertEquals(resolved, ValueConstraintProjection.project(jsonReader.readFieldSchemaArtifact(json), revision));
    for (boolean compact : List.of(false, true)) {
      var yaml = new YamlArtifactRenderer(compact).renderFieldSchemaArtifact(resolved);
      assertFalse(yaml.containsKey("datatype"));
      assertFalse(yaml.containsKey("minValue"));
      assertFalse(yaml.containsKey("finestGranularity"));
      assertEquals("PT90M", yaml.get("default"));
      var read = new YamlArtifactReader(compact).readFieldSchemaArtifact(yaml);
      assertEquals(revision.rules(), ValueConstraintProjection.project(read, revision).valueConstraints()
        .orElseThrow().asDurationValueConstraints().rules());
    }
    ((ObjectNode)json.path("_valueConstraints")).put("minValue", "PT1M");
    assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.project(jsonReader.readFieldSchemaArtifact(json), revision));
  }

  @Test void inclusiveBoundsAndExactUnits()
  {
    var minutes = DurationField.builder().withName("d").withMinValue("PT1H").withMaxValue("PT2H")
      .withCoarsestGranularity(MINUTE).withFinestGranularity(MINUTE);
    for (var value : List.of("PT60M", "PT120M", "PT5400S"))
      assertEquals(value, minutes.withDefaultValue(value).build().valueConstraints().orElseThrow()
        .asDurationValueConstraints().defaultValue().orElseThrow().value());
    for (var value : List.of("PT59M", "PT121M", "PT1H30S", "P1M"))
      assertThrows(IllegalStateException.class, () -> minutes.withDefaultValue(value).build());
    var calendar = DurationField.builder().withName("d").withMaxValue("P1M");
    calendar.withDefaultValue("P27D").build();
    assertThrows(IllegalStateException.class, () -> calendar.withDefaultValue("P30D").build());
    assertThrows(IllegalStateException.class, () -> calendar.withDefaultValue("P32D").build());
    assertThrows(ValueConstraintParseException.class, () -> definition(DEFINITION + "minValue: P30D\nmaxValue: P1M"));
    assertThrows(ValueConstraintParseException.class, () -> definition(DEFINITION + "coarsestGranularity: hour\nfinestGranularity: month"));
    var seconds = DurationField.builder().withName("d").withDefaultValue("PT0.25S");
    assertThrows(IllegalStateException.class, () -> seconds.withFinestGranularity(SECOND).build());
    seconds.withFinestGranularity(DECIMAL_SECOND).build();
  }

  @Test void bindingRechecksLocalRules()
  {
    var revision = definition(DEFINITION + RANGE);
    for (String value : List.of("-P2D", "PT30S", "P1M"))
      assertThrows(IllegalStateException.class,
        () -> ValueConstraintProjection.project(field(BOUND + "default: " + value), revision));
    assertThrows(ValueConstraintParseException.class, () -> field(BOUND + "minValue: PT0S"));
    assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.project(field(BOUND.replace("1.2.2", "1.2.3")), revision));
    assertThrows(ValueConstraintException.class, () -> ValueConstraintProjection.project(field(BOUND),
      definition(DEFINITION.replace("xsd:duration", "xsd:time"))));
  }

  @Test void expandedDatatypeAndFamilyChecks()
  {
    var duration = DurationField.builder().withName("Elapsed").withDefaultValue("-P2D").build();
    var json = jsonWriter.renderFieldSchemaArtifact(duration);
    assertEquals("1.6.0", json.path("schema:schemaVersion").asText());
    var vc = (ObjectNode)json.path("_valueConstraints");
    vc.put("durationType", "http://www.w3.org/2001/XMLSchema#duration");
    assertEquals("xsd:duration", jsonWriter.renderFieldSchemaArtifact(jsonReader.readFieldSchemaArtifact(json))
      .at("/_valueConstraints/durationType").asText());
    vc.put("multipleChoice", false);
    assertThrows(ArtifactParseException.class, () -> jsonReader.readFieldSchemaArtifact(json));
    vc.remove("multipleChoice");
    vc.put("timezoneEnabled", false);
    assertThrows(ArtifactParseException.class, () -> jsonReader.readFieldSchemaArtifact(json));
    vc.remove("timezoneEnabled");
    vc.put("durationType", "xsd:time");
    assertThrows(ArtifactParseException.class, () -> jsonReader.readFieldSchemaArtifact(json));
  }

  @Test void migratedRulesAndConflicts()
  {
    for (boolean zone : List.of(false, true)) {
      var rules = new ValueConstraintRules.TemporalRules(XsdTemporalDatatype.TIME, Optional.of(MINUTE), Optional.of(zone));
      var time = TemporalField.builder().withName("t").withTemporalRules(rules).build();
      var json = jsonWriter.renderFieldSchemaArtifact(time);
      assertEquals("1.6.0", json.path("schema:schemaVersion").asText());
      var ui = (ObjectNode)json.path("_ui");
      assertFalse(ui.has("temporalGranularity"));
      assertEquals(zone, json.at("/_valueConstraints/timezoneEnabled").booleanValue());
      ui.put("timezoneEnabled", zone);
      assertEquals(time, jsonReader.readFieldSchemaArtifact(json));
      ui.put("timezoneEnabled", !zone);
      assertThrows(ArtifactParseException.class, () -> jsonReader.readFieldSchemaArtifact(json));
      var yaml = new YamlArtifactRenderer(false).renderFieldSchemaArtifact(time);
      assertEquals(zone, yaml.get("timezoneEnabled"));
      assertFalse(yaml.containsKey("temporalRules"));
      yaml.put("inputTimeZone", zone);
      assertEquals(time, new YamlArtifactReader().readFieldSchemaArtifact(yaml));
      yaml.put("inputTimeZone", !zone);
      assertThrows(ArtifactParseException.class, () -> new YamlArtifactReader().readFieldSchemaArtifact(yaml));
    }
  }

  @ParameterizedTest
  @CsvSource({"DATE,YEAR", "DATE,MONTH", "DATE,DAY", "DATETIME,DAY"})
  void datePrecisionKeepsItsRuleLocationAcrossYaml(XsdTemporalDatatype type, TemporalGranularity precision)
  {
    var rules = new ValueConstraintRules.TemporalRules(type, Optional.of(precision), Optional.empty());
    var json = jsonWriter.renderFieldSchemaArtifact(TemporalField.builder().withName("Date").withTemporalRules(rules).build());
    var date = jsonReader.readFieldSchemaArtifact(json);
    for (boolean compact : List.of(false, true)) {
      var yaml = yaml(YamlSerializer.getYAML(date, compact, true));
      assertEquals(true, yaml.get("temporalRules"));
      assertEquals(precision.toString(), yaml.get("granularity"));
      assertFalse(yaml.containsKey("timezoneEnabled") || yaml.containsKey("inputTimeZone"));
      var reader = new YamlArtifactReader(compact);
      var restored = jsonWriter.renderFieldSchemaArtifact(reader.readFieldSchemaArtifact(yaml));
      assertEquals("1.6.0", restored.path("schema:schemaVersion").asText());
      assertEquals(json.path("_valueConstraints"), restored.path("_valueConstraints"));
      assertEquals(json.path("_ui"), restored.path("_ui"));

      yaml.remove("temporalRules");
      var legacy = reader.readFieldSchemaArtifact(yaml);
      assertFalse(new YamlArtifactRenderer(compact).renderFieldSchemaArtifact(legacy).containsKey("temporalRules"));
      assertEquals(precision.toString(), jsonWriter.renderFieldSchemaArtifact(legacy).at("/_ui/temporalGranularity").asText());
    }
  }

  @Test void temporalMarkerOnlyIdentifiesInlineRulesWithoutTimezone()
  {
    var inline = "type: temporal-field\nname: Date\nmodelVersion: 1.6.0\ndatatype: xsd:date\ngranularity: day\n";
    for (String extra : List.of("false", "\"true\"", "true\ninputTimeZone: false", "true\ntimezoneEnabled: false"))
      assertThrows(ArtifactParseException.class, () -> field(inline + "temporalRules: " + extra));
    assertThrows(ArtifactParseException.class, () ->
      field(BOUND.replace("duration-field", "temporal-field") + "granularity: day\ntemporalRules: true"));
  }

  @Test void sharedDateDefaultWaitsForResolution()
  {
    var pending = field(BOUND.replace("duration-field", "temporal-field") + "default: \"2024-02-29\"");
    var source = DEFINITION.replace("xsd:duration", "xsd:date");
    var date = ValueConstraintProjection.project(pending, definition(source + "granularity: day"));
    assertEquals(DAY, date.fieldUi().asTemporalFieldUi().temporalGranularity());
    assertFalse(new YamlArtifactRenderer(false).renderFieldSchemaArtifact(date).containsKey("granularity"));
    assertFalse(new YamlArtifactRenderer(false).renderFieldSchemaArtifact(date).containsKey("temporalRules"));
    assertThrows(IllegalStateException.class, () -> ValueConstraintProjection.project(pending,
      definition(source + "granularity: month")));
    assertThrows(ValueConstraintParseException.class, () -> definition(source + "granularity: hour"));
    assertThrows(ValueConstraintParseException.class, () -> definition(source + "granularity: day\ntimezoneEnabled: false"));
  }

  @Test void clockDefinitionAcceptsConsistentYamlAliasesAndWritesOneKey()
  {
    for (boolean zone : List.of(false, true)) {
      String source = DEFINITION.replace("xsd:duration", "xsd:time") + "granularity: minute\n";
      String legacy = source + "inputTimeZone: " + zone + "\n";
      var canonical = definition(source + "timezoneEnabled: " + zone);
      assertEquals(canonical, definition(legacy));
      assertEquals(canonical, definition(legacy + "timezoneEnabled: " + zone));
      var rendered = new YamlValueConstraintRenderer(false).renderValueConstraintArtifact(definition(legacy));
      assertEquals(zone, rendered.get("timezoneEnabled"));
      assertFalse(rendered.containsKey("inputTimeZone"));
      var conflict = assertThrows(ValueConstraintParseException.class, () ->
        definition(legacy + "timezoneEnabled: " + !zone));
      assertTrue(conflict.getMessage().contains("inputTimeZone"));
      assertTrue(conflict.getMessage().contains("timezoneEnabled"));
    }
  }

  @Test void explicitRebindChecksInheritedPrecisionEvenWithoutADefault()
  {
    var prior = definition(DEFINITION.replace("xsd:duration", "xsd:time")
      + "granularity: minute\ntimezoneEnabled: false");
    var before = ValueConstraintProjection.project(field(BOUND.replace("duration-field", "temporal-field")), prior);
    var date = definition(TemporalValueConstraintTest.DATE_DEFINITION);
    var dateRef = new ValueConstraintReference(date.jsonLdId().orElseThrow(), date.version().orElseThrow());
    assertThrows(ValueConstraintException.class, () -> ValueConstraintProjection.rebind(before, dateRef, date));
    var time = definition(TemporalValueConstraintTest.TIME_DEFINITION);
    var timeRef = new ValueConstraintReference(time.jsonLdId().orElseThrow(), time.version().orElseThrow());
    var after = ValueConstraintProjection.rebind(before, timeRef, time);
    assertEquals(MINUTE, after.fieldUi().asTemporalFieldUi().temporalGranularity());
    assertEquals(Optional.of(false), after.fieldUi().asTemporalFieldUi().timezoneEnabled());
    assertEquals(MINUTE, before.fieldUi().asTemporalFieldUi().temporalGranularity());
  }

  @Test void explicitRebindKeepsOriginalAndChecksPaddedClock()
  {
    var revision = definition(DEFINITION.replace("xsd:duration", "xsd:time")
      + "granularity: minute\ntimezoneEnabled: true");
    var ref = new ValueConstraintReference(revision.jsonLdId().orElseThrow(), revision.version().orElseThrow());
    var old = definition(TemporalValueConstraintTest.TIME_DEFINITION);
    for (String value : List.of("14:35:00", "14:35:12")) {
      var legacy = TemporalField.builder().withName("t").withTemporalGranularity(SECOND).withDefaultValue(value)
        .withValueConstraintBinding(new ValueConstraintReference(old.jsonLdId().orElseThrow(), old.version().orElseThrow()))
        .build();
      var before = ValueConstraintProjection.project(legacy, old);
      if (value.endsWith("00")) {
        var after = ValueConstraintProjection.rebind(before, ref, revision);
        assertEquals(MINUTE, after.fieldUi().asTemporalFieldUi().temporalGranularity());
        assertEquals(value, jsonWriter.renderFieldSchemaArtifact(after).at("/_valueConstraints/defaultValue").asText());
      } else {
        assertThrows(IllegalStateException.class, () -> ValueConstraintProjection.rebind(before, ref, revision));
      }
      assertEquals(SECOND, before.fieldUi().asTemporalFieldUi().temporalGranularity());
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"xsd:duration", "http://www.w3.org/2001/XMLSchema#duration"})
  void nestedTransport(String datatype)
  {
    var types = List.of(URI.create(datatype));
    var answer = DurationFieldInstance.create(types, Optional.of("PT90M"));
    assertThrows(IllegalArgumentException.class, () -> DurationFieldInstance.create(types, Optional.of("PT")));
    var group = ElementInstanceArtifact.builder().withMultiInstanceFieldInstances("elapsed", List.of(answer, answer)).build();
    var instance = TemplateInstanceArtifact.builder().withName("record").withIsBasedOn(URI.create("https://example.org/t"))
      .withMultiInstanceElementInstances("groups", List.of(group, group)).build();
    var json = jsonWriter.renderTemplateInstanceArtifact(instance);
    var item = (ObjectNode)json.at("/groups/1/elapsed/1");
    item.put("@type", datatype);
    var restored = jsonReader.readTemplateInstanceArtifact(json);
    assertEquals(answer, restored.multiInstanceElementInstances().get("groups").get(1)
      .multiInstanceFieldInstances().get("elapsed").get(1));
    assertEquals("PT90M", jsonWriter.renderTemplateInstanceArtifact(restored).at("/groups/1/elapsed/1/@value").asText());
    for (String invalid : List.of("", "P6W", "PT1.5H")) {
      item.put("@value", invalid);
      var error = assertThrows(ArtifactParseException.class, () -> jsonReader.readTemplateInstanceArtifact(json));
      assertEquals("/groups[1]/elapsed[1]", error.getPath());
      assertEquals("@value", error.getFieldKey());
    }
    item.put("@type", "xsd:string");
    assertEquals("PT1.5H", jsonWriter.renderTemplateInstanceArtifact(jsonReader.readTemplateInstanceArtifact(json))
      .at("/groups/1/elapsed/1/@value").asText());
    item.put("@type", datatype).putNull("@value");
    assertTrue(jsonWriter.renderTemplateInstanceArtifact(jsonReader.readTemplateInstanceArtifact(json))
      .at("/groups/1/elapsed/1/@value").isNull());
    item.remove("@value");
    assertTrue(jsonWriter.renderTemplateInstanceArtifact(jsonReader.readTemplateInstanceArtifact(json))
      .at("/groups/1/elapsed/1/@value").isMissingNode());
  }

  @ParameterizedTest
  @ValueSource(strings = {"xsd:duration", "http://www.w3.org/2001/XMLSchema#duration"})
  void plainDurationFactory(String datatype)
  {
    var types = List.of(URI.create(datatype));
    var empty = Optional.<String>empty();
    var answer = FieldInstanceArtifact.createWithIri(types, empty, Optional.of("P42D"), empty, empty, empty, empty, true);
    assertInstanceOf(DurationFieldInstance.class, answer);
    assertEquals(Optional.of("P42D"), answer.jsonLdValue());
    assertThrows(IllegalArgumentException.class, () ->
      FieldInstanceArtifact.createWithIri(types, empty, Optional.of("P6W"), empty, empty, empty, empty, true));
  }

  private static List<DurationField> exportFields()
  {
    var id = URI.create("https://example.org/d");
    var projected = (DurationField)ValueConstraintProjection.project(field(BOUND + "default: P42D"), definition(DEFINITION));
    return List.of(DurationField.builder().withName("Blank").withJsonLdId(id).build(),
      DurationField.builder().withName("Signed").withJsonLdId(id).withDefaultValue("-P1DT2H0.250S").build(),
      DurationField.builder(projected).withJsonLdId(id).build());
  }

  @Test
  void durationGraph()
  {
    for (var duration : exportFields()) {
      var id = duration.jsonLdId().orElseThrow();
      var graph = new UbkgArtifactRenderer(UbkgRendering.builder()).renderFieldSchemaArtifact(duration.name(), duration).build();
      assertEquals(Set.of(DurationFieldInstance.TYPE), graph.getEdge(id).get("has_datatype"));
      assertEquals("xsd:duration", graph.getNode(DurationFieldInstance.TYPE).get(UbkgRendering.NODE_LABEL));
    }
  }

  @Test
  void durationSpreadsheet() throws Exception
  {
    for (var duration : exportFields()) {
      var template = TemplateSchemaArtifact.builder().withName("Study").withJsonLdId(URI.create("https://example.org/t"))
        .withFieldSchema(duration).build();
      var bytes = new ByteArrayOutputStream();
      try (var book = new ExcelArtifactRenderer(new TerminologyServerClient("http://127.0.0.1:0", "unused"))
        .render(template, 0, 0)) {
        book.write(bytes);
      }
      try (var book = WorkbookFactory.create(new ByteArrayInputStream(bytes.toByteArray()))) {
        var sheet = book.getSheetAt(0);
        assertTrue(sheet.getDataValidations().isEmpty());
        assertEquals("@", sheet.getColumnStyle(0).getDataFormatString());
        assertTrue(sheet.getRow(0).getCell(0).getCellComment().getString().getString().contains("xsd:duration"));
        var cell = sheet.getRow(1).getCell(0);
        if (duration.name().equals("Blank")) assertNull(cell);
        else {
          assertEquals(CellType.STRING, cell.getCellType());
          assertEquals(duration.name().equals("Signed") ? "-P1DT2H0.250S" : "P42D", cell.getStringCellValue());
        }
      }
    }
  }
}
