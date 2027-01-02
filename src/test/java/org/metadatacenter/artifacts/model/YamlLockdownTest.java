package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.NumericField;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.ArtifactSourceParser;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlValueConstraintReader;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBinding;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;
import org.metadatacenter.artifacts.model.core.Version;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** End-to-end verification of the YAML and model lockdown rules across both readers and writers. */
class YamlLockdownTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private final YamlArtifactReader yamlReader = new YamlArtifactReader(true);
  private final JsonArtifactReader jsonReader = new JsonArtifactReader();

  @Test
  void attributeValueGroupForbidsBooleanInYamlAndJson() throws Exception
  {
    String yaml = """
      type: instance
      name: I
      isBasedOn: https://example.org/t
      children:
        Extra:
          Flag:
            propertyIri: https://example.org/flag
            datatype: xsd:boolean
            value: true
      """;
    assertThrows(ArtifactParseException.class,
      () -> yamlReader.readTemplateInstanceArtifact(ArtifactSourceParser.yaml(yaml)));

    ObjectNode json = (ObjectNode) MAPPER.readTree("""
      {
        "@context": {"Extra": "https://example.org/extra", "Flag": "https://example.org/flag"},
        "schema:name": "I",
        "schema:isBasedOn": "https://example.org/t",
        "Extra": ["Flag"],
        "Flag": {"@value": true, "@type": "xsd:boolean"}
      }
      """);
    assertThrows(ArtifactParseException.class, () -> jsonReader.readTemplateInstanceArtifact(json));
  }

  @Test
  void duplicateInstanceTypeRefusedInJsonAndYaml() throws Exception
  {
    ObjectNode json = (ObjectNode) MAPPER.readTree("""
      {
        "@type": ["https://example.org/T", "https://example.org/T"],
        "schema:name": "I",
        "schema:isBasedOn": "https://example.org/t"
      }
      """);
    assertThrows(ArtifactParseException.class, () -> jsonReader.readTemplateInstanceArtifact(json));

    String yaml = """
      type: instance
      name: I
      isBasedOn: https://example.org/t
      instanceType:
        - https://example.org/T
        - https://example.org/T
      """;
    assertThrows(ArtifactParseException.class,
      () -> yamlReader.readTemplateInstanceArtifact(ArtifactSourceParser.yaml(yaml)));
  }

  @Test
  void emptyDefaultsAndBlankUnitOrRegexRefusedInYamlAndJson() throws Exception
  {
    for (String yaml : List.of(
      "type: text-field\nname: T\ndefault: \"\"\n",
      "type: numeric-field\nname: N\ndatatype: xsd:decimal\ndefault: \"\"\n",
      "type: link-field\nname: L\ndefault: \"\"\n",
      "type: duration-field\nname: D\ndatatype: xsd:duration\ndefault: \"\"\n",
      "type: numeric-field\nname: N\ndatatype: xsd:decimal\nunit: \"   \"\n",
      "type: text-field\nname: T\nregex: \"   \"\n")) {
      assertThrows(ArtifactParseException.class,
        () -> yamlReader.readFieldSchemaArtifact(ArtifactSourceParser.yaml(yaml)), yaml);
    }
  }

  @Test
  void standaloneIrisEnforcedInPreviouslyLenientPositions() throws Exception
  {
    for (String yaml : List.of(
      "type: text-field\nname: T\ncreatedBy: schema:alice\n",
      "type: text-field\nname: T\nmodifiedBy: users/1\n",
      "type: text-field\nname: T\npreviousVersion: schema:prev\n",
      "type: text-field\nname: T\nderivedFrom: schema:src\n",
      "type: link-field\nname: L\ndefault: schema:home\n",
      "type: static-image\nname: Img\ncontent: not-a-url\n",
      "type: static-image\nname: Img\ncontent: schema:img\n",
      "type: text-field\nname: T\nannotations:\n  https://example.org/ref:\n    id: schema:target\n",
      "type: instance\nname: I\nisBasedOn: schema:tmpl\n",
      "type: instance\nname: I\nisBasedOn: https://example.org/t\nchildren:\n  Term:\n    id: EPSG:4326\n")) {
      assertThrows(ArtifactParseException.class, () -> {
        var map = ArtifactSourceParser.yaml(yaml);
        if (yaml.startsWith("type: instance"))
          yamlReader.readTemplateInstanceArtifact(map);
        else
          yamlReader.readFieldSchemaArtifact(map);
      }, yaml);
    }
  }

  @Test
  void duplicateIntersectionOperandsRefused()
  {
    String yaml = """
      type: value-constraint
      name: Dup
      datatype: iri
      values:
        - type: intersection
          of:
            - type: ontology
              vocabulary: {acronym: CL, system: bioportal, name: Cell Ontology}
            - type: ontology
              vocabulary: {acronym: CL, system: bioportal, name: Cell Ontology, version: latest}
      """;
    assertThrows(RuntimeException.class,
      () -> new YamlValueConstraintReader(true).readValueConstraintArtifact(ArtifactSourceParser.yaml(yaml)));
  }

  @Test
  void canonicalKeyOrderingNormalized()
  {
    var renderer = new YamlArtifactRenderer(false);

    // 1. Bound field emits constraint after id/status/version/modelVersion.
    var ref = new ValueConstraintReference(
      URI.create("https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001"),
      Version.fromString("1.0.0"));
    var text = TextField.builder().withName("Code").withIdentifier("ID-1")
      .withJsonLdId(URI.create("https://example.org/fields/code")).withPreferredLabel("Code")
      .withMinLength(1).build();
    var bound = text.withValueConstraintBinding(Optional.of(ValueConstraintBinding.snapshot(ref)), text.valueConstraints());
    List<String> boundKeys = new ArrayList<>(renderer.renderFieldSchemaArtifact(bound).keySet());
    assertTrue(boundKeys.indexOf("modelVersion") < boundKeys.indexOf("constraint"), boundKeys.toString());
    assertTrue(boundKeys.indexOf("prefLabel") < boundKeys.indexOf("constraint"), boundKeys.toString());

    // 2. Element emits prefLabel/altLabels before provenance.
    var element = ElementSchemaArtifact.builder().withName("Sample")
      .withPreferredLabel("Sample").withAlternateLabels(List.of("Specimen"))
      .withCreatedOn(OffsetDateTime.parse("2026-01-01T00:00:00Z"))
      .withCreatedBy(URI.create("https://example.org/users/1")).build();
    List<String> elementKeys = new ArrayList<>(renderer.renderElementSchemaArtifact(element).keySet());
    assertTrue(elementKeys.indexOf("prefLabel") < elementKeys.indexOf("createdOn"), elementKeys.toString());
    assertTrue(elementKeys.indexOf("altLabels") < elementKeys.indexOf("createdOn"), elementKeys.toString());

    // 3. Numeric field emits unit immediately after datatype.
    var numeric = NumericField.builder().withName("Dose").withNumericType(XsdNumericDatatype.DECIMAL)
      .withMinValue(0).withMaxValue(100).withDecimalPlaces(2).withUnitOfMeasure("mg").build();
    List<String> numKeys = new ArrayList<>(renderer.renderFieldSchemaArtifact(numeric).keySet());
    assertEquals(numKeys.indexOf("datatype") + 1, numKeys.indexOf("unit"), numKeys.toString());
  }

  @Test
  void standaloneElementInstanceEmptyNameRefusedAndOmitted() throws Exception
  {
    String yaml = "type: element-instance\nname: \"\"\n";
    assertThrows(ArtifactParseException.class,
      () -> yamlReader.readElementInstanceArtifact(ArtifactSourceParser.yaml(yaml)));

    var elem = org.metadatacenter.artifacts.model.core.ElementInstanceArtifact.builder().withName("").build();
    LinkedHashMap<String, Object> rendered = new YamlArtifactRenderer(true).renderElementInstanceArtifact(elem);
    assertFalse(rendered.containsKey("name"));
  }

  @Test
  void fieldLevelInstanceTypeRoundTripsAndEnforcesEligibility() throws Exception
  {
    URI person = URI.create("https://schema.org/Person");
    URI orgClass = URI.create("https://schema.org/Organization");
    List<URI> both = List.of(person, orgClass);

    var jsonRenderer = new org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer();
    var validator = new org.metadatacenter.model.validation.CedarValidator();

    List<org.metadatacenter.artifacts.model.core.FieldSchemaArtifact> eligible = List.of(
      TextField.builder().withName("T").withInstanceJsonLdTypes(both).build(),
      org.metadatacenter.artifacts.model.core.ControlledTermField.builder().withName("CT")
        .withOntologyValueConstraint("DOID", "Human Disease Ontology").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.TextAreaField.builder().withName("TA").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.EmailField.builder().withName("E").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.PhoneNumberField.builder().withName("P").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.RadioField.builder().withName("R").withOption("A").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.CheckboxField.builder().withName("C").withOption("A").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.ListField.builder().withName("L").withOption("A").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.ListField.builder().withName("ML").withOption("A").withMultipleChoice(true).withInstanceJsonLdTypes(both).build(),
      org.metadatacenter.artifacts.model.core.LinkField.builder().withName("Link").withInstanceJsonLdTypes(both).build(),
      org.metadatacenter.artifacts.model.core.RorField.builder().withName("Ror").withInstanceJsonLdType(orgClass).build(),
      org.metadatacenter.artifacts.model.core.OrcidField.builder().withName("Orcid").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.PfasField.builder().withName("Pfas").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.RridField.builder().withName("Rrid").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.PubMedField.builder().withName("PubMed").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.NihGrantIdField.builder().withName("Grant").withInstanceJsonLdType(person).build(),
      org.metadatacenter.artifacts.model.core.DoiField.builder().withName("Doi").withInstanceJsonLdType(person).build()
    );

    for (var field : eligible) {
      assertTrue(field.takesInstanceJsonLdTypes(), field.name());
      // JSON round-trip + validation
      ObjectNode json = jsonRenderer.renderFieldSchemaArtifact(field);
      var report = validator.validateTemplateField(json);
      assertEquals("true", report.getValidationStatus(), field.name() + ": " + report.getErrors());
      var fromJson = jsonReader.readFieldSchemaArtifact(json);
      assertEquals(field.instanceJsonLdTypes(), fromJson.instanceJsonLdTypes(), field.name());
      assertEquals(json, jsonRenderer.renderFieldSchemaArtifact(fromJson), field.name());

      // Full & compact YAML round-trip + key position before prefLabel
      for (boolean compact : List.of(false, true)) {
        var writer = new YamlArtifactRenderer(compact);
        LinkedHashMap<String, Object> yaml = writer.renderFieldSchemaArtifact(field);
        var fromYaml = new YamlArtifactReader(compact).readFieldSchemaArtifact(yaml);
        assertEquals(field.instanceJsonLdTypes(), fromYaml.instanceJsonLdTypes(), field.name());
        assertEquals(yaml, writer.renderFieldSchemaArtifact(fromYaml), field.name());
      }

      // Copy builder preserves instanceJsonLdTypes
      var copied = org.metadatacenter.artifacts.model.core.FieldSchemaArtifactBuilder.builder(field).build();
      assertEquals(field.instanceJsonLdTypes(), copied.instanceJsonLdTypes(), field.name());
    }

    // Bound field preserves instanceType across binding
    var ref = new ValueConstraintReference(
      URI.create("https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001"),
      Version.fromString("1.0.0"));
    var boundText = TextField.builder().withName("Bound").withInstanceJsonLdType(person)
      .withValueConstraintBinding(ref).build();
    assertEquals(List.of(person), boundText.instanceJsonLdTypes());
    var boundYaml = new YamlArtifactRenderer(false).renderFieldSchemaArtifact(boundText);
    assertEquals(person.toString(), boundYaml.get("instanceType"));
    assertEquals(List.of(person), new YamlArtifactReader(false).readFieldSchemaArtifact(boundYaml).instanceJsonLdTypes());

    // Ineligible field types refuse instanceType in model, YAML, and JSON
    for (String yaml : List.of(
      "type: numeric-field\nname: N\ndatatype: xsd:decimal\ninstanceType: https://schema.org/Person\n",
      "type: temporal-field\nname: D\ndatatype: xsd:date\ngranularity: day\ninstanceType: https://schema.org/Person\n",
      "type: duration-field\nname: Dur\ndatatype: xsd:duration\ninstanceType: https://schema.org/Person\n",
      "type: boolean-field\nname: B\ndatatype: xsd:boolean\ninstanceType: https://schema.org/Person\n",
      "type: attribute-value-field\nname: AV\ninstanceType: https://schema.org/Person\n",
      "type: static-image\nname: Img\ncontent: https://example.org/a.png\ninstanceType: https://schema.org/Person\n")) {
      assertThrows(ArtifactParseException.class,
        () -> yamlReader.readFieldSchemaArtifact(ArtifactSourceParser.yaml(yaml)), yaml);
    }

    NumericField num = NumericField.builder().withName("N").withNumericType(XsdNumericDatatype.DECIMAL).build();
    assertFalse(num.takesInstanceJsonLdTypes());
    assertThrows(IllegalArgumentException.class, () -> num.withInstanceJsonLdTypes(List.of(person)));

    // JSON with properties.@type.oneOf enum on numeric field refused
    ObjectNode numJson = jsonRenderer.renderFieldSchemaArtifact(num);
    ObjectNode textJson = jsonRenderer.renderFieldSchemaArtifact(eligible.get(0));
    ((ObjectNode) numJson.get("properties")).set("@type", textJson.at("/properties/@type").deepCopy());
    assertThrows(ArtifactParseException.class, () -> jsonReader.readFieldSchemaArtifact(numJson));
  }
}
