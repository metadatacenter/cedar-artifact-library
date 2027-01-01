package org.metadatacenter.artifacts.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.Annotations;
import org.metadatacenter.artifacts.model.core.CheckboxField;
import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.EmailField;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.LinkField;
import org.metadatacenter.artifacts.model.core.ListField;
import org.metadatacenter.artifacts.model.core.NumericField;
import org.metadatacenter.artifacts.model.core.PhoneNumberField;
import org.metadatacenter.artifacts.model.core.RadioField;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemporalField;
import org.metadatacenter.artifacts.model.core.TextAreaField;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.fields.InputTimeFormat;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.ArtifactSourceParser;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;

import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class YamlArtifactRoundTripTest
{
  private YamlArtifactReader yamlArtifactReader = new YamlArtifactReader();
  private YamlArtifactRenderer yamlArtifactRenderer;

  @BeforeEach public void setUp()
  {
    yamlArtifactReader = new YamlArtifactReader();
    yamlArtifactRenderer = new YamlArtifactRenderer(false);
  }

  // -------- Simple schema artifacts --------

  @Test public void testRoundTripSimpleTemplate()
  {
    TemplateSchemaArtifact original = TemplateSchemaArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/123")).withName("Study").build();
    roundTripTemplate(original);
  }

  @Test public void testRoundTripSimpleElementSchemaArtifact()
  {
    ElementSchemaArtifact original = ElementSchemaArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template_elements/123")).withName("Study").build();
    roundTripElement(original);
  }

  @Test public void testRoundTripElementSchemaArtifactWithPreferredAndAlternateLabels()
  {
    ElementSchemaArtifact original = ElementSchemaArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template_elements/456")).withName("Data File Language")
      .withPreferredLabel("Data File Language").withAlternateLabels(java.util.List.of("File Language", "Language"))
      .build();
    roundTripElement(original);

    ElementSchemaArtifact roundTripped = yamlArtifactReader.readElementSchemaArtifact(
      yamlArtifactRenderer.renderElementSchemaArtifact(original));
    assertEquals("Data File Language", roundTripped.preferredLabel().get());
    assertEquals(java.util.List.of("File Language", "Language"), roundTripped.alternateLabels());
  }

  // -------- Per-field-type round trips --------

  @Test public void testRoundTripTextField()
  {
    TextField original = TextField.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template_fields/123")).withName("Study")
      .withDefaultValue("A default value").withRegex(".*").build();
    roundTripField(original);
  }

  @Test public void testRoundTripTextFieldWithLengthBounds()
  {
    TextField original = TextField.builder().withName("ZIP").withMinLength(5).withMaxLength(5).build();
    roundTripField(original);
  }

  @Test public void testAFieldWrittenOnItsOwnStatesNoMultiplicity() throws IOException
  {
    // Whether a field repeats, and how often, is a parent's to say, so a field on its own states
    // neither, and a document stating them is refused.
    TextField repeated = TextField.builder().withName("Keyword").withIsMultiple(true).withMinItems(1)
      .withMaxItems(4).build();
    String yaml = YamlSerializer.getYAML(repeated, false, true);
    assertFalse(yaml.contains("multiple") || yaml.contains("minItems") || yaml.contains("maxItems"), yaml);

    FieldSchemaArtifact read = yamlArtifactReader.readFieldSchemaArtifact(ArtifactSourceParser.yaml(yaml));
    assertFalse(read.isMultiple());
    assertEquals(Optional.empty(), read.minItems());
    assertEquals(Optional.empty(), read.maxItems());

    for (String bound : List.of("multiple: true", "minItems: 1", "maxItems: 4")) {
      String stated = yaml + "configuration:\n  " + bound + "\n";
      ArtifactParseException refused = assertThrows(ArtifactParseException.class,
        () -> yamlArtifactReader.readFieldSchemaArtifact(ArtifactSourceParser.yaml(stated)), stated);
      assertTrue(refused.getParseErrorMessage().startsWith("unknown key"), refused.getMessage());
    }
  }


  @Test public void testRoundTripTextAreaField()
  {
    TextAreaField original = TextAreaField.builder().withName("Description").withMinLength(20).withMaxLength(1000)
      .build();
    roundTripField(original);
  }

  @Test public void testRoundTripNumericField()
  {
    NumericField original = NumericField.builder().withName("Percent").withNumericType(XsdNumericDatatype.DOUBLE)
      .withMinValue(0).withMaxValue(100).withDefaultValue(0).build();
    roundTripField(original);
  }

  @Test public void testRoundTripTemporalField()
  {
    TemporalField original = TemporalField.builder().withName("Visit time")
      .withTemporalRules(new org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.TemporalRules(
        XsdTemporalDatatype.DATETIME, Optional.of(TemporalGranularity.MINUTE), Optional.of(true)))
      .withInputTimeFormat(InputTimeFormat.TWENTY_FOUR_HOUR).build();
    roundTripField(original);
  }

  @Test public void testRoundTripEmailField()
  {
    EmailField original = EmailField.builder().withName("Email").build();
    roundTripField(original);
  }

  @Test public void testRoundTripPhoneNumberField()
  {
    PhoneNumberField original = PhoneNumberField.builder().withName("Phone").build();
    roundTripField(original);
  }



  @Test public void testRoundTripRadioFieldWithOptions()
  {
    RadioField original = RadioField.builder().withName("Covid-19 Status").withOption("Yes").withOption("No")
      .withOption("Maybe", true).build();
    roundTripField(original);
  }

  @Test public void testRoundTripCheckboxFieldWithOptions()
  {
    CheckboxField original = CheckboxField.builder().withName("DTAP Status").withOption("Yes").withOption("No")
      .withOption("Don't Know", true).build();
    roundTripField(original);
  }

  @Test public void testRoundTripListFieldWithOptions()
  {
    ListField original = ListField.builder().withName("Vaccine").withOption("Moderna").withOption("Pfizer")
      .withOption("None", true).build();
    roundTripField(original);
  }

  @Test public void testRoundTripLinkField()
  {
    LinkField original = LinkField.builder().withName("Institution Home Page").build();
    roundTripField(original);
  }

  @Test public void testRoundTripControlledTermFieldWithOntologyAndClass()
  {
    ControlledTermField original = ControlledTermField.builder().withName("Disease")
      .withOntologyValueConstraint(new OntologyValueConstraint(Optional.empty(), "DOID", "Human Disease Ontology",
          Optional.empty(), Optional.empty(), Optional.of("bioportal"), Optional.empty()))
       .withClassValueConstraint(new ClassValueConstraint(URI.create("http://purl.bioontology.org/ontology/LNC/LA19711-3"), "LOINC", "Human",
        "Human",
        org.metadatacenter.artifacts.model.core.fields.constraints.ValueType.ONTOLOGY_CLASS,
        Optional.empty(), Optional.of("bioportal"), Optional.empty()))
      .build();
    roundTripField(original);
  }

  @Test public void testLinksRoundTripForEveryConstraintType() {
    var links = java.util.Optional.of(new org.metadatacenter.artifacts.model.core.fields.constraints.ConstraintLinks(
        "https://example.org/page", "https://example.org/icon.svg"));
    var pin = java.util.Optional.of(new org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec(
        "snapshot", java.util.Optional.of("2026-10-28"), java.util.Optional.empty()));
    var source = java.util.Optional.of(URI.create("urn:source:one"));
    var system = java.util.Optional.of("future");
    var field = ControlledTermField.builder().withName("Linked constraints")
      .withOntologyValueConstraint(new org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint(
          java.util.Optional.of(URI.create("https://example.org/api")), "TEST", "Test", java.util.Optional.of(2), source, system, pin, links))
      .withBranchValueConstraint(new org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint(
          URI.create("urn:root"), "Test", "TEST", "Root", 2, source, system, pin, links))
      .withClassValueConstraint(new org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint(
          URI.create("urn:term"), "TEST", "Term", "Term", org.metadatacenter.artifacts.model.core.fields.constraints.ValueType.ONTOLOGY_CLASS,
          source, system, pin, links)).build();
    roundTripField(field);
    var json = new JsonArtifactRenderer().renderFieldSchemaArtifact(field);
    var reread = new JsonArtifactReader().readFieldSchemaArtifact(json);
    assertEquals(json, new JsonArtifactRenderer().renderFieldSchemaArtifact(reread));
    for (String kind : java.util.List.of("ontologies", "classes", "branches")) {
      assertEquals("https://example.org/page", json.path("_valueConstraints").path(kind).get(0).path("links").path("landingPage").asText());
      assertEquals("snapshot", json.path("_valueConstraints").path(kind).get(0).path("version").path("id").asText());
    }
  }

  @Test public void testRoundTripFrozenOntologyConstraint()
  {
    // A frozen constraint carries the additive spec fields (sourceIri / sourceSystem / version); they
    // must survive a YAML render -> read unchanged. The version triple exercises id + effectiveDate +
    // declaredVersion; the reader's readVersion/readUri(SOURCE_IRI)/readString(SOURCE_SYSTEM) are shared
    // by all four constraint kinds, so ontology coverage proves the mechanism for every kind.
    var pinned = new org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec(
      "63ef56dff672b6a1d3f9f23201aae788bacac7f073b858e705b9a6624525dd8b",
      java.util.Optional.of("2026-07-01"), java.util.Optional.of("2026-06-30"));
    var frozen = new org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint(
      java.util.Optional.empty(), "DOID", "Human Disease Ontology",
      java.util.Optional.of(19578),
      java.util.Optional.of(URI.create("http://purl.obolibrary.org/obo/doid")),
      java.util.Optional.of("bioportal"), java.util.Optional.of(pinned));
    ControlledTermField original = ControlledTermField.builder().withName("Disease")
      .withOntologyValueConstraint(frozen)
      .build();
    roundTripField(original);
  }

  @Test public void testRoundTripKeepsAStatedOntologyAddress()
  {
    // The reader derives no address, so YAML states whatever address an entry has, in whatever form it
    // was stored: a BioPortal address, or an OBO PURL as some stored templates hold.
    for (String address : List.of("https://data.bioontology.org/ontologies/DOID",
      "http://data.bioontology.org/ontologies/DOID", "https://bioportal.bioontology.org/ontologies/DOID",
      "http://purl.obolibrary.org/obo/doid.owl", "https://data.bioontology.org/ontologies/DOID-OLD")) {
      ControlledTermField original = ControlledTermField.builder().withName("Disease")
        .withOntologyValueConstraint(new OntologyValueConstraint(Optional.of(URI.create(address)), "DOID", "Disease",
          Optional.empty(), Optional.empty(), Optional.of("bioportal"), Optional.empty())).build();

      assertEquals(address, ontologyEntry(original).get("serviceUri"));
      roundTripField(original);
    }
  }

  @Test public void testRoundTripKeepsAnOntologyWithoutAnAddress()
  {
    ControlledTermField original = ControlledTermField.builder().withName("Disease")
      .withOntologyValueConstraint(new OntologyValueConstraint(Optional.empty(), "DOID", "Disease",
          Optional.of(11000), Optional.empty(), Optional.of("bioportal"), Optional.empty())).build();

    assertFalse(ontologyEntry(original).containsKey("serviceUri"));
    roundTripField(original);
  }

  @SuppressWarnings("unchecked")
  private java.util.Map<String, Object> ontologyEntry(FieldSchemaArtifact field)
  {
    LinkedHashMap<String, Object> rendering = yamlArtifactRenderer.renderFieldSchemaArtifact(field);
    var entry = (java.util.Map<String, Object>)((List<?>)requireNonNull(rendering.get("values"))).get(0);
    return (java.util.Map<String, Object>)entry.get("vocabulary");
  }

  // -------- Schemas with child schemas --------

  @Test public void testRoundTripTemplateWithSingleField()
  {
    TextField studyId = TextField.builder().withName("Study ID").withMinLength(2).withMaxLength(10)
      .withPropertyUri(URI.create("https://example.org/properties/studyId")).build();
    TemplateSchemaArtifact original = TemplateSchemaArtifact.builder().withName("Study").withFieldSchema(studyId)
      .build();
    roundTripTemplate(original);
  }

  @Test public void testRoundTripTemplateWithTwoFields()
  {
    TextField studyId = TextField.builder().withName("Study ID").withMinLength(2).withMaxLength(10)
      .withPropertyUri(URI.create("https://example.org/properties/studyId")).build();
    NumericField pct = NumericField.builder().withName("Percent").withNumericType(XsdNumericDatatype.DOUBLE)
      .withMinValue(0).withMaxValue(100)
      .withPropertyUri(URI.create("https://example.org/properties/percent")).build();
    TemplateSchemaArtifact original = TemplateSchemaArtifact.builder().withName("Study").withFieldSchema(studyId)
      .withFieldSchema(pct).build();
    roundTripTemplate(original);
  }

  @Test public void testRoundTripElementWithChildField()
  {
    TextField zip = TextField.builder().withName("ZIP").withMinLength(5).withMaxLength(5)
      .withPropertyUri(URI.create("https://example.org/properties/zip")).build();
    ElementSchemaArtifact original = ElementSchemaArtifact.builder().withName("Address").withFieldSchema(zip).build();
    roundTripElement(original);
  }

  @Test public void testRoundTripTemplateWithNestedElement()
  {
    TextField street = TextField.builder().withName("Street")
      .withPropertyUri(URI.create("https://example.org/properties/street")).build();
    TextField zip = TextField.builder().withName("ZIP").withMinLength(5).withMaxLength(5)
      .withPropertyUri(URI.create("https://example.org/properties/zip")).build();
    ElementSchemaArtifact address = ElementSchemaArtifact.builder().withName("Address")
      .withPropertyUri(URI.create("https://example.org/properties/address")).withFieldSchema(street)
      .withFieldSchema(zip).build();
    TextField studyId = TextField.builder().withName("Study ID")
      .withPropertyUri(URI.create("https://example.org/properties/studyId")).build();
    TemplateSchemaArtifact original = TemplateSchemaArtifact.builder().withName("Study").withFieldSchema(studyId)
      .withElementSchema(address).build();
    roundTripTemplate(original);
  }

  @Test public void testNestedElementMetadataSurvivesStoredJsonAndYaml() throws IOException
  {
    // Reading a template as YAML renders its stored JSON through the model, and a YAML write is read
    // back into it. A nested element is rendered by its own method, separate from a top-level one's.
    ElementSchemaArtifact address = ElementSchemaArtifact.builder().withName("Address")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/address"))
      .withPropertyUri(URI.create("https://example.org/properties/address"))
      .withIdentifier("ADDR-1").withHeader("Postal address").withFooter("End of address")
      .withPreferredLabel("Address").withAlternateLabels(List.of("Mailing address", "Location"))
      .withAnnotations(Annotations.builder().withLiteralAnnotation("http://www.w3.org/2000/01/rdf-schema#comment", "a postal address").build())
      .withFieldSchema(TextField.builder().withName("Street")
        .withPropertyUri(URI.create("https://example.org/properties/street")).build()).build();
    TemplateSchemaArtifact original = TemplateSchemaArtifact.builder().withName("Study")
      .withElementSchema(address).build();

    TemplateSchemaArtifact stored = new JsonArtifactReader().readTemplateSchemaArtifact(
      new JsonArtifactRenderer().renderTemplateSchemaArtifact(original));
    TemplateSchemaArtifact read = yamlArtifactReader.readTemplateSchemaArtifact(
      ArtifactSourceParser.yaml(YamlSerializer.getYAML(stored, false, true)));

    assertEquals(original, stored);
    assertEquals(original, read);
  }

  // -------- Instance JSON-LD type --------

  @Test public void testRoundTripTemplateWithInstanceJsonLdType()
  {
    URI instanceType = URI.create("https://schema.metadatacenter.org/types/Study");
    TemplateSchemaArtifact original = TemplateSchemaArtifact.builder().withName("Study")
      .withInstanceJsonLdType(instanceType).build();
    roundTripTemplate(original);
  }

  @Test public void testRoundTripElementWithInstanceJsonLdType()
  {
    URI instanceType = URI.create("https://schema.metadatacenter.org/types/Address");
    ElementSchemaArtifact original = ElementSchemaArtifact.builder().withName("Address")
      .withInstanceJsonLdType(instanceType).build();
    roundTripElement(original);
  }

  // -------- Annotations --------

  @Test public void testRoundTripTemplateWithAnnotations()
  {
    Annotations annotations = Annotations.builder()
      .withLiteralAnnotation("https://example.org/preferred-ontology", "DOID")
      .withIriAnnotation("https://datacite.com/doi", URI.create("https://doi.org/10.82658/8vc1-abcd"))
      .build();
    TemplateSchemaArtifact original = TemplateSchemaArtifact.builder().withName("Study")
      .withAnnotations(annotations).build();
    roundTripTemplate(original);
  }

  @Test public void testRoundTripFieldWithAnnotations()
  {
    Annotations annotations =
      Annotations.builder().withLiteralAnnotation("https://example.org/source", "manual").build();
    TextField original = TextField.builder().withName("Study ID").withAnnotations(annotations).build();
    roundTripField(original);
  }

  @Test public void testRoundTripElementWithAnnotations()
  {
    Annotations annotations = Annotations.builder()
      .withLiteralAnnotation("http://www.w3.org/2000/01/rdf-schema#comment", "a postal address")
      .withIriAnnotation("http://www.w3.org/2004/02/skos/core#exactMatch", URI.create("https://example.org/term/1"))
      .build();
    ElementSchemaArtifact original = ElementSchemaArtifact.builder().withName("Address")
      .withAnnotations(annotations).build();
    roundTripElement(original);
  }

  // -------- Template instance artifacts --------

  @Test public void testRoundTripSimpleTemplateInstance()
  {
    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("SDY232")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/ec3f500f-ddca-4ec1-9196-29932f9304fd"))
      .build();
    roundTripTemplateInstance(original);
  }

  @Test public void testRoundTripTemplateInstanceWithFieldInstances()
  {
    FieldInstanceArtifact studyId = FieldInstanceArtifact.create(
      java.util.Collections.emptyList(), java.util.Optional.empty(),
      java.util.Optional.of("STD-12345"), java.util.Optional.empty(), java.util.Optional.empty(),
      java.util.Optional.empty(), java.util.Optional.empty());
    FieldInstanceArtifact pi = FieldInstanceArtifact.create(
      java.util.Collections.emptyList(), java.util.Optional.empty(),
      java.util.Optional.of("Dr. P.I."), java.util.Optional.empty(), java.util.Optional.empty(),
      java.util.Optional.empty(), java.util.Optional.empty());

    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("SDY232")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withSingleInstanceFieldInstance("Study ID", studyId)
      .withSingleInstanceFieldInstance("PI", pi)
      .build();
    roundTripTemplateInstance(original);
  }

  @Test public void testValuelessFieldSlotIsOmittedFromYaml()
  {
    // An unset field slot is omitted from YAML entirely — no `value: null`, no `{}`. The
    // instance carries only fields that hold a value; the unset slot's presence is
    // reconstructable from the template at the JSON boundary. A field that *does* carry a
    // value is still rendered, so the two are distinguishable.
    FieldInstanceArtifact empty = FieldInstanceArtifact.create(
      java.util.Collections.emptyList(), java.util.Optional.empty(), java.util.Optional.empty(),
      java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty(),
      java.util.Optional.empty());

    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("SDY232")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withSingleInstanceFieldInstance("Patient Name", empty)
      .withSingleInstanceFieldInstance("Age", simpleLiteralField("42"))
      .build();

    LinkedHashMap<String, Object> rendering = yamlArtifactRenderer.renderTemplateInstanceArtifact(original);

    @SuppressWarnings("unchecked")
    LinkedHashMap<String, Object> children = (LinkedHashMap<String, Object>) rendering.get("children");
    assertTrue(children == null || !children.containsKey("Patient Name"),
      "an unset slot must be omitted entirely (no `{}`, no `value: null`), got: " + children);
    assertTrue(children != null && children.containsKey("Age"),
      "a field that carries a value must still be rendered, got: " + children);
  }

  @Test public void testNumericInstanceValueRemainsAStringInYaml()
  {
    FieldInstanceArtifact age = FieldInstanceArtifact.create(
      java.util.List.of(URI.create("http://www.w3.org/2001/XMLSchema#int")),
      java.util.Optional.empty(), java.util.Optional.of("42"), java.util.Optional.empty(),
      java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty());
    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("Numeric instance")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withSingleInstanceFieldInstance("Age", age)
      .build();

    LinkedHashMap<String, Object> rendering = yamlArtifactRenderer.renderTemplateInstanceArtifact(original);
    @SuppressWarnings("unchecked")
    LinkedHashMap<String, Object> children = (LinkedHashMap<String, Object>) requireNonNull(rendering.get("children"));
    @SuppressWarnings("unchecked")
    LinkedHashMap<String, Object> renderedAge = (LinkedHashMap<String, Object>) requireNonNull(children.get("Age"));

    assertEquals("42", renderedAge.get("value"));
    assertTrue(renderedAge.get("value") instanceof String,
      "YAML and JSON must expose the same string-valued instance literal");
    roundTripTemplateInstance(original);
  }

  @Test public void testReaderRejectsExplicitNullValue()
  {
    // YAML contract: null is never a valid value. A `value: null` (or any null, anywhere) is
    // rejected on read — an unknown value must be omitted, not nulled.
    LinkedHashMap<String, Object> child = new LinkedHashMap<>();
    child.put("value", null);
    LinkedHashMap<String, Object> children = new LinkedHashMap<>();
    children.put("Patient Name", child);
    LinkedHashMap<String, Object> instance = new LinkedHashMap<>();
    instance.put("type", "instance");
    instance.put("name", "SDY232");
    instance.put("isBasedOn", "https://repo.metadatacenter.org/templates/abc");
    instance.put("children", children);

    assertThrows(ArtifactParseException.class,
      () -> yamlArtifactReader.readTemplateInstanceArtifact(instance));
  }

  @Test public void testReaderRejectsEmptyMapValue()
  {
    // YAML contract: an empty mapping ({}) is never a valid value, just like null — an unset
    // value must be omitted, not represented as an empty placeholder.
    LinkedHashMap<String, Object> child = new LinkedHashMap<>();  // {}
    LinkedHashMap<String, Object> children = new LinkedHashMap<>();
    children.put("Patient Name", child);
    LinkedHashMap<String, Object> instance = new LinkedHashMap<>();
    instance.put("type", "instance");
    instance.put("name", "SDY232");
    instance.put("isBasedOn", "https://repo.metadatacenter.org/templates/abc");
    instance.put("children", children);

    assertThrows(ArtifactParseException.class,
      () -> yamlArtifactReader.readTemplateInstanceArtifact(instance));
  }

  @Test public void testReaderRejectsEmptyListValue()
  {
    // YAML contract: an empty list ([]) is never a valid value, like null and {} — an unset
    // multi-instance slot must be omitted, not represented as an empty placeholder.
    LinkedHashMap<String, Object> children = new LinkedHashMap<>();
    children.put("tags", new java.util.ArrayList<>());  // []
    LinkedHashMap<String, Object> instance = new LinkedHashMap<>();
    instance.put("type", "instance");
    instance.put("name", "SDY232");
    instance.put("isBasedOn", "https://repo.metadatacenter.org/templates/abc");
    instance.put("children", children);

    assertThrows(ArtifactParseException.class,
      () -> yamlArtifactReader.readTemplateInstanceArtifact(instance));
  }

  @Test public void testReaderRejectsNullListElement()
  {
    // The rule extends to list elements, not just map values.
    java.util.List<Object> keywords = new java.util.ArrayList<>();
    keywords.add(null);
    LinkedHashMap<String, Object> children = new LinkedHashMap<>();
    children.put("keywords", keywords);
    LinkedHashMap<String, Object> instance = new LinkedHashMap<>();
    instance.put("type", "instance");
    instance.put("name", "SDY232");
    instance.put("isBasedOn", "https://repo.metadatacenter.org/templates/abc");
    instance.put("children", children);

    assertThrows(ArtifactParseException.class,
      () -> yamlArtifactReader.readTemplateInstanceArtifact(instance));
  }

  @Test public void testRoundTripTemplateInstanceWithAnnotations()
  {
    Annotations annotations =
      Annotations.builder().withLiteralAnnotation("https://example.org/source", "import").build();
    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("SDY232")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withAnnotations(annotations).build();
    roundTripTemplateInstance(original);
  }

  @Test public void testRoundTripTemplateInstanceWithMultiInstanceFields()
  {
    FieldInstanceArtifact keyword1 = simpleLiteralField("immunology");
    FieldInstanceArtifact keyword2 = simpleLiteralField("oncology");

    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("SDY232")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withMultiInstanceFieldInstances("keywords", java.util.List.of(keyword1, keyword2))
      .build();
    roundTripTemplateInstance(original);
  }

  @Test public void testRoundTripTemplateInstanceWithNestedElement()
  {
    FieldInstanceArtifact street = simpleLiteralField("123 Main St");
    FieldInstanceArtifact city = simpleLiteralField("Palo Alto");
    ElementInstanceArtifact address = ElementInstanceArtifact.builder()
      .withSingleInstanceFieldInstance("Street", street)
      .withSingleInstanceFieldInstance("City", city)
      .build();

    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("SDY232")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withSingleInstanceElementInstance("Address", address)
      .build();
    roundTripTemplateInstance(original);
  }

  @Test public void testRoundTripTemplateInstanceWithMultiInstanceElements()
  {
    FieldInstanceArtifact street1 = simpleLiteralField("123 Main St");
    ElementInstanceArtifact address1 = ElementInstanceArtifact.builder()
      .withSingleInstanceFieldInstance("Street", street1).build();
    FieldInstanceArtifact street2 = simpleLiteralField("742 Evergreen Tce");
    ElementInstanceArtifact address2 = ElementInstanceArtifact.builder()
      .withSingleInstanceFieldInstance("Street", street2).build();

    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("SDY232")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withMultiInstanceElementInstances("Addresses", java.util.List.of(address1, address2))
      .build();
    roundTripTemplateInstance(original);
  }

  @Test public void testRoundTripRepeatedChildrenInsideAnElementInstance() throws IOException
  {
    // Repeated children of a nested element instance are read by a different path from those at the
    // top of the instance, and the resource server reads every YAML instance write through it.
    ElementInstanceArtifact line1 = ElementInstanceArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-element-instances/line-1"))
      .withSingleInstanceFieldInstance("Text", simpleLiteralField("Building 5")).build();
    ElementInstanceArtifact line2 = ElementInstanceArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-element-instances/line-2"))
      .withSingleInstanceFieldInstance("Text", simpleLiteralField("Room 210")).build();
    ElementInstanceArtifact address = ElementInstanceArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-element-instances/address"))
      .withSingleInstanceFieldInstance("City", simpleLiteralField("Palo Alto"))
      .withMultiInstanceFieldInstances("Phone", List.of(simpleLiteralField("555-0100"), simpleLiteralField("555-0199")))
      .withMultiInstanceElementInstances("Line", List.of(line1, line2))
      .build();
    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("SDY232")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withSingleInstanceElementInstance("Address", address)
      .build();

    TemplateInstanceArtifact read = yamlArtifactReader.readTemplateInstanceArtifact(
      ArtifactSourceParser.yaml(YamlSerializer.getYAML(original, false, true)));

    assertEquals(original, read);
  }

  @Test public void testRoundTripTemplateInstanceWithAttributeValueFieldGroup()
  {
    FieldInstanceArtifact attr1 = simpleLiteralField("foo");
    FieldInstanceArtifact attr2 = simpleLiteralField("bar");
    LinkedHashMap<String, FieldInstanceArtifact> group = new LinkedHashMap<>();
    // "value" is a legal JSON-LD property name even though it is also the
    // YAML field-literal key; the nested group shape must keep it unambiguous.
    group.put("value", attr1);
    group.put("attr2", attr2);

    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("SDY232")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withAttributeValueFieldGroup("custom-attrs", group)
      .build();
    roundTripTemplateInstance(original);
  }

  @Test public void testValuelessAttributeIsOmittedFromYaml()
  {
    FieldInstanceArtifact empty = FieldInstanceArtifact.create(
      java.util.Collections.emptyList(), java.util.Optional.empty(), java.util.Optional.empty(),
      java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty(),
      java.util.Optional.empty());
    LinkedHashMap<String, FieldInstanceArtifact> group = new LinkedHashMap<>();
    group.put("empty", empty);
    group.put("filled", simpleLiteralField("value"));

    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("Attributes")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withAttributeValueFieldGroup("custom-attrs", group)
      .build();

    LinkedHashMap<String, Object> rendering = yamlArtifactRenderer.renderTemplateInstanceArtifact(original);
    @SuppressWarnings("unchecked")
    LinkedHashMap<String, Object> groups = (LinkedHashMap<String, Object>) requireNonNull(rendering.get("attributeGroups"));
    @SuppressWarnings("unchecked")
    LinkedHashMap<String, Object> attributes = (LinkedHashMap<String, Object>) requireNonNull(groups.get("custom-attrs"));

    assertFalse(attributes.containsKey("empty"), "an unset attribute must be omitted, not rendered as {}");
    assertTrue(attributes.containsKey("filled"));
    yamlArtifactReader.readTemplateInstanceArtifact(rendering);
  }

  @Test public void testYamlReaderRejectsAttributeNameThatWouldCollideInJson()
  {
    LinkedHashMap<String, Object> ordinaryValue = new LinkedHashMap<>();
    ordinaryValue.put("value", "ordinary");
    LinkedHashMap<String, Object> children = new LinkedHashMap<>();
    children.put("title", ordinaryValue);

    LinkedHashMap<String, Object> attributeValue = new LinkedHashMap<>();
    attributeValue.put("value", "attribute");
    LinkedHashMap<String, Object> attributes = new LinkedHashMap<>();
    attributes.put("title", attributeValue);

    LinkedHashMap<String, Object> instance = new LinkedHashMap<>();
    instance.put("type", "instance");
    instance.put("name", "Collision");
    instance.put("isBasedOn", "https://repo.metadatacenter.org/templates/abc");
    instance.put("children", children);
    instance.put("attributeGroups", new LinkedHashMap<>(Map.of("attributes", attributes)));

    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
      () -> yamlArtifactReader.readTemplateInstanceArtifact(instance));
    assertTrue(requireNonNull(ex.getMessage()).contains("already present"));
  }

  @Test public void testRoundTripElementInstanceWithAttributeValueFieldGroup()
  {
    FieldInstanceArtifact attr = simpleLiteralField("foo");
    LinkedHashMap<String, FieldInstanceArtifact> group = new LinkedHashMap<>();
    group.put("attr1", attr);

    ElementInstanceArtifact address = ElementInstanceArtifact.builder()
      .withSingleInstanceFieldInstance("Street", simpleLiteralField("Main"))
      .withAttributeValueFieldGroup("ext-attrs", group)
      .build();

    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("SDY232")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withSingleInstanceElementInstance("Address", address)
      .build();
    roundTripTemplateInstance(original);
  }

  // -------- Round-trip helpers --------

  private static FieldInstanceArtifact simpleLiteralField(String value)
  {
    return FieldInstanceArtifact.create(
      java.util.Collections.emptyList(), java.util.Optional.empty(),
      java.util.Optional.of(value), java.util.Optional.empty(), java.util.Optional.empty(),
      java.util.Optional.empty(), java.util.Optional.empty());
  }


  private void roundTripTemplateInstance(TemplateInstanceArtifact original)
  {
    LinkedHashMap<String, Object> rendering = yamlArtifactRenderer.renderTemplateInstanceArtifact(original);
    TemplateInstanceArtifact roundTripped = yamlArtifactReader.readTemplateInstanceArtifact(rendering);
    assertEquals(original, roundTripped);
  }


  private void roundTripTemplate(TemplateSchemaArtifact original)
  {
    LinkedHashMap<String, Object> rendering = yamlArtifactRenderer.renderTemplateSchemaArtifact(original);
    TemplateSchemaArtifact roundTripped = yamlArtifactReader.readTemplateSchemaArtifact(rendering);
    assertEquals(original, roundTripped);
  }

  private void roundTripElement(ElementSchemaArtifact original)
  {
    LinkedHashMap<String, Object> rendering = yamlArtifactRenderer.renderElementSchemaArtifact(original);
    ElementSchemaArtifact roundTripped = yamlArtifactReader.readElementSchemaArtifact(rendering);
    assertEquals(original, roundTripped);
  }

  private void roundTripField(FieldSchemaArtifact original)
  {
    LinkedHashMap<String, Object> rendering = yamlArtifactRenderer.renderFieldSchemaArtifact(original);
    FieldSchemaArtifact roundTripped = yamlArtifactReader.readFieldSchemaArtifact(rendering);
    assertEquals(original, roundTripped);
  }
}
