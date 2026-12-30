package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.*;
import org.metadatacenter.artifacts.model.core.fields.InputTimeFormat;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReaderTest;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.model.validation.CedarValidator;
import org.metadatacenter.model.validation.ModelValidator;
import org.metadatacenter.model.validation.report.ValidationReport;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType.DELETE;

public class JsonArtifactRoundTripTest
{
  private JsonArtifactReader artifactReader = new JsonArtifactReader();
  private JsonArtifactRenderer jsonArtifactRenderer;
  private ObjectMapper mapper;
  private ModelValidator cedarModelValidator;

  @BeforeEach public void setUp()
  {
    artifactReader = new JsonArtifactReader();
    jsonArtifactRenderer = new JsonArtifactRenderer();
    mapper = new ObjectMapper();
    cedarModelValidator = new CedarValidator();
  }

  @Test public void testRoundTripSimpleTemplate()
  {
    TemplateSchemaArtifact originalTemplateSchemaArtifact = TemplateSchemaArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/123")).withName("Study").build();

    testRoundTripTemplateSchemaArtifact(originalTemplateSchemaArtifact);
  }

  @Test public void testRoundTripSimpleElementSchemaArtifact()
  {
    ElementSchemaArtifact originalElementSchemaArtifact = ElementSchemaArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template_elements/123")).withName("Study").build();

    testRoundTripElementSchemaArtifact(originalElementSchemaArtifact);
  }

  @Test public void testRoundTripTextField()
  {
    TextField originalFieldSchemaArtifact = TextField.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template_fields/123")).withName("Study")
      .withDefaultValue("A default value").withRegex(".*").build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripTemplateSchemaArtifactWithAnnotations()
  {
    Annotations annotations = Annotations.builder()
      .withLiteralAnnotation("http://www.w3.org/2000/01/rdf-schema#comment", "study template")
      .withIriAnnotation("http://www.w3.org/2004/02/skos/core#exactMatch", URI.create("https://example.org/term/1"))
      .build();
    TemplateSchemaArtifact original = TemplateSchemaArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/123")).withName("Study")
      .withAnnotations(annotations).build();

    testRoundTripTemplateSchemaArtifact(original);
  }

  @Test public void testRoundTripElementSchemaArtifactWithAnnotations()
  {
    Annotations annotations = Annotations.builder()
      .withLiteralAnnotation("http://www.w3.org/2000/01/rdf-schema#comment", "a postal address")
      .withIriAnnotation("http://www.w3.org/2004/02/skos/core#exactMatch", URI.create("https://example.org/term/2"))
      .build();
    ElementSchemaArtifact original = ElementSchemaArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template_elements/123")).withName("Address")
      .withAnnotations(annotations).build();

    testRoundTripElementSchemaArtifact(original);
  }

  @Test public void testRoundTripElementSchemaArtifactWithPreferredAndAlternateLabels()
  {
    ElementSchemaArtifact original = ElementSchemaArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template_elements/456")).withName("Data File Language")
      .withPreferredLabel("Data File Language").withAlternateLabels(java.util.List.of("File Language", "Language"))
      .build();

    testRoundTripElementSchemaArtifact(original);

    ElementSchemaArtifact roundTripped = artifactReader.readElementSchemaArtifact(
      jsonArtifactRenderer.renderElementSchemaArtifact(original));
    assertEquals("Data File Language", roundTripped.preferredLabel().get());
    assertEquals(java.util.List.of("File Language", "Language"), roundTripped.alternateLabels());
  }

  @Test public void testRoundTripElementSchemaArtifactWithHeaderAndFooter()
  {
    ElementSchemaArtifact original = ElementSchemaArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template_elements/789")).withName("Study details")
      .withHeader("Fill this section from the study protocol.")
      .withFooter("Contact the data steward with questions.").build();

    testRoundTripElementSchemaArtifact(original);

    ElementSchemaArtifact roundTripped = artifactReader.readElementSchemaArtifact(
      jsonArtifactRenderer.renderElementSchemaArtifact(original));
    assertEquals("Fill this section from the study protocol.", roundTripped.elementUi().header().get());
    assertEquals("Contact the data steward with questions.", roundTripped.elementUi().footer().get());
  }

  /** The artifact's language stands in {@code @context}, not as a term mapped to an IRI. */
  @Test public void testRoundTripSchemaArtifactsWithLanguage()
  {
    TextField field = TextField.builder().withName("Study ID").withLanguage("en").build();
    TextField childField = TextField.builder(field)
      .withPropertyUri(URI.create("https://example.org/properties/studyId")).build();
    ElementSchemaArtifact element = ElementSchemaArtifact.builder().withName("Subject").withLanguage("en")
      .withFieldSchema(childField).build();
    ElementSchemaArtifact childElement = ElementSchemaArtifact.builder(element)
      .withPropertyUri(URI.create("https://example.org/properties/subject")).build();

    testRoundTripFieldSchemaArtifact(field);
    testRoundTripElementSchemaArtifact(element);
    testRoundTripTemplateSchemaArtifact(TemplateSchemaArtifact.builder().withName("Study").withLanguage("en")
      .withElementSchema(childElement).build());
  }

  @Test public void testRoundTripFieldSchemaArtifactWithAnnotations()
  {
    Annotations annotations =
      Annotations.builder().withLiteralAnnotation("https://example.org/source", "manual").build();
    TextField original = TextField.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template_fields/123")).withName("Study ID")
      .withAnnotations(annotations).build();

    testRoundTripFieldSchemaArtifact(original);
  }

  @Test public void testRoundTripTemplateInstanceWithAnnotations()
  {
    // A template instance's annotations must survive a JSON render -> read, and the _annotations
    // block must not be mis-parsed as a child field instance. (A full equals against the built
    // instance would also trip on the canonical @context the JSON renderer supplies, which is
    // expected; this asserts the annotation-specific contract directly.)
    Annotations annotations = Annotations.builder()
      .withLiteralAnnotation("https://example.org/source", "import")
      .withIriAnnotation("http://www.w3.org/ns/prov#wasAttributedTo", URI.create("https://example.org/user/1"))
      .build();
    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("SDY232")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-instances/123"))
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/abc"))
      .withAnnotations(annotations).build();

    ObjectNode rendering = jsonArtifactRenderer.renderTemplateInstanceArtifact(original);
    TemplateInstanceArtifact roundTripped = artifactReader.readTemplateInstanceArtifact(rendering);

    assertEquals(original.annotations(), roundTripped.annotations(),
      "instance annotations must survive a JSON round-trip");
    assertTrue(roundTripped.childKeys().isEmpty(),
      "the _annotations block must not be read as a child field instance; got childKeys="
        + roundTripped.childKeys());
  }

  @Test public void testRoundTripNumericField()
  {
    String name = "Field name";
    String description = "Field description";
    XsdNumericDatatype numericType = XsdNumericDatatype.DOUBLE;
    Number minValue = 0.0;
    Number maxValue = 100.0;

    NumericField originalFieldSchemaArtifact = NumericField.builder().withName(name).withDescription(description)
      .withNumericType(numericType).withMinValue(minValue).withMaxValue(maxValue).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  /** The reader returns the first bound as an Integer and the second as 1.1. */
  @Test public void testRoundTripNumericFieldWithLongAndTrailingZeroBounds()
  {
    testRoundTripFieldSchemaArtifact(NumericField.builder().withName("Ratio").withNumericType(XsdNumericDatatype.DECIMAL)
      .withMinValue(0L).withMaxValue(new BigDecimal("1.10")).build());
  }

  @Test public void testRoundTripNumericFieldWithDoubleDefault()
  {
    // Exercises the string-encoded numeric defaultValue path through both the renderer
    // (which must produce a string for the CEDAR validator) and the reader (which must
    // re-hydrate a NumericDefaultValue when the enclosing field input type is NUMERIC).
    NumericField original = NumericField.builder().withName("Percent")
      .withNumericType(XsdNumericDatatype.DOUBLE)
      .withMinValue(0.0).withMaxValue(100.0)
      .withDefaultValue(42.5).build();

    testRoundTripFieldSchemaArtifact(original);
  }

  @Test public void testRoundTripNumericFieldWithIntegerDefault()
  {
    NumericField original = NumericField.builder().withName("Count")
      .withNumericType(XsdNumericDatatype.INT)
      .withDefaultValue(7).build();

    testRoundTripFieldSchemaArtifact(original);
  }

  @Test public void testRoundTripTemporalField()
  {
    String name = "Field name";
    String description = "Field description";
    XsdTemporalDatatype temporalType = XsdTemporalDatatype.TIME;
    TemporalGranularity temporalGranularity = TemporalGranularity.SECOND;
    InputTimeFormat inputTimeFormat = InputTimeFormat.TWENTY_FOUR_HOUR;
    boolean timeZoneEnabled = false;

    TemporalField originalFieldSchemaArtifact = TemporalField.builder().withName(name).withDescription(description)
      .withTemporalType(temporalType).withTemporalGranularity(temporalGranularity).withInputTimeFormat(inputTimeFormat)
      .withTimeZoneEnabled(timeZoneEnabled).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripOntologyConstraintWithoutServiceAddress()
  {
    ControlledTermField original = ControlledTermField.builder().withName("Disease")
      .withOntologyValueConstraint(new OntologyValueConstraint(Optional.empty(), "DOID", "Human Disease Ontology",
        Optional.of(11000), Optional.of(URI.create("http://purl.obolibrary.org/obo/doid")), Optional.of("bioportal"),
        Optional.empty()))
      .build();

    ObjectNode rendering = jsonArtifactRenderer.renderFieldSchemaArtifact(original);
    ObjectNode ontology = (ObjectNode) rendering.at("/_valueConstraints/ontologies/0");
    assertFalse(ontology.has("uri"), ontology.toString());
    assertEquals("DOID", ontology.path("acronym").asText());
    assertEquals("http://purl.obolibrary.org/obo/doid", ontology.path("iri").asText());
    assertTrue(validateFieldSchemaArtifact(rendering));
    assertEquals(original, artifactReader.readFieldSchemaArtifact(rendering));
  }

  @Test public void testRoundTripKeepsAStoredOntologyServiceAddress()
  {
    for (String address : java.util.List.of("https://data.bioontology.org/ontologies/DOID",
      "http://purl.obolibrary.org/obo/doid.owl")) {
      ControlledTermField original = ControlledTermField.builder().withName("Disease")
        .withOntologyValueConstraint(URI.create(address), "DOID", "Human Disease Ontology").build();

      ObjectNode rendering = jsonArtifactRenderer.renderFieldSchemaArtifact(original);
      assertEquals(address, rendering.at("/_valueConstraints/ontologies/0/uri").asText());
      assertTrue(validateFieldSchemaArtifact(rendering));
      FieldSchemaArtifact reread = artifactReader.readFieldSchemaArtifact(rendering);
      assertEquals(original, reread);
      assertEquals(rendering, jsonArtifactRenderer.renderFieldSchemaArtifact(reread));
    }
  }

  @Test public void testRoundTripControlledTermField()
  {
    String name = "Field name";
    String description = "Field description";
    URI ontologyUri = URI.create("https://data.bioontology.org/ontologies/DOID");
    String ontologyAcronym = "DOID";
    String ontologyName = "Human Disease Ontology";
    URI branchUri = URI.create("http://purl.bioontology.org/ontology/SNOMEDCT/64572001");
    String branchAcronym = "SNOMEDCT";
    String branchName = "Disease";
    String branchSource = "SNOMEDCT";
    Integer branchMaxDepth = 3;
    URI classUri = URI.create("http://purl.bioontology.org/ontology/LNC/LA19711-3");
    String classSource = "LOINC";
    String classLabel = "Human";
    String classPrefLabel = "Homo Spiens";
    ValueType classValueType = ValueType.ONTOLOGY_CLASS;
    URI actionTermUri = URI.create("http://purl.obolibrary.org/obo/NCBITaxon_51291");
    URI actionSourceUri = URI.create("https://data.bioontology.org/ontologies/DOID");
    String actionSource = "DOID";
    ValueType actionValueType = ValueType.ONTOLOGY_CLASS;
    Integer actionTo = 0;

    ControlledTermField originalFieldSchemaArtifact = ControlledTermField.builder().withName(name)
      .withDescription(description).withOntologyValueConstraint(ontologyUri, ontologyAcronym, ontologyName)
      .withBranchValueConstraint(branchUri, branchSource, branchAcronym, branchName, branchMaxDepth)
      .withClassValueConstraint(classUri, classSource, classLabel, classPrefLabel, classValueType)
      .withValueConstraintsAction(actionTermUri, actionSource, actionValueType, DELETE, actionSourceUri, actionTo)
      .build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripListField()
  {
    testFieldSchemaArtifactRoundTripFromFile("fields/ListField.json");
  }

  @Test public void testRoundTripRadioField()
  {
    String name = "Field name";
    String description = "Field description";

    RadioField originalFieldSchemaArtifact = RadioField.builder().withName(name).withDescription(description)
      .withOption("Choice 1").withOption("Choice 2").withOption("Choice 3", true).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testCreateListField()
  {
    String name = "Field name";
    String description = "Field description";

    ListField originalFieldSchemaArtifact = ListField.builder().withName(name).withDescription(description)
      .withOption("Choice 1").withOption("Choice 2").withOption("Choice 3", true).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripCheckboxField()
  {
    String name = "Field name";
    String description = "Field description";

    CheckboxField originalFieldSchemaArtifact = CheckboxField.builder().withName(name).withDescription(description)
      .withOption("Choice 1", false).withOption("Choice 2", false).withOption("Choice 3", true).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripPhoneNumberField()
  {
    String name = "Field name";
    String description = "Field description";
    Integer minLength = 0;
    Integer maxLength = 10;

    PhoneNumberField originalFieldSchemaArtifact = PhoneNumberField.builder().withName(name)
      .withDescription(description).withMinLength(minLength).withMaxLength(maxLength).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripEmailField()
  {
    String name = "Field name";
    String description = "Field description";
    Integer minLength = 0;
    Integer maxLength = 10;

    EmailField originalFieldSchemaArtifact = EmailField.builder().withName(name).withDescription(description)
      .withMinLength(minLength).withMaxLength(maxLength).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripLinkField()
  {
    String name = "Field name";
    String description = "Field description";
    URI defaultURI = URI.create("https://example.com/Study");

    LinkField originalFieldSchemaArtifact = LinkField.builder().withName(name).withDescription(description)
      .withDefaultValue(defaultURI).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripOrcidField()
  {
    String name = "Field name";
    String description = "Field description";
    URI defaultURI = URI.create("https://orcid.org/0000-0002-2256-2421");

    OrcidField originalFieldSchemaArtifact = OrcidField.builder().withName(name).withDescription(description)
        .withDefaultValue(defaultURI).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripRorField()
  {
    String name = "Field name";
    String description = "Field description";
    URI defaultURI = URI.create("https://ror.org/02twcfp32");

    RorField originalFieldSchemaArtifact = RorField.builder().withName(name).withDescription(description)
        .withDefaultValue(defaultURI).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripPfasField()
  {
    String name = "Field name";
    String description = "Field description";
    URI defaultURI = URI.create("https://api-ccte.epa.gov/chemical/detail/search/by-dtxsid/DTXSID7020182");

    PfasField originalFieldSchemaArtifact = PfasField.builder().withName(name).withDescription(description)
        .withDefaultValue(defaultURI).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripRridField()
  {
    String name = "Field name";
    String description = "Field description";
    URI defaultURI = URI.create("https://identifiers.org/RRID:SCR_008563");

    RridField originalFieldSchemaArtifact = RridField.builder().withName(name).withDescription(description)
        .withDefaultValue(defaultURI).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripPubMedField()
  {
    String name = "Field name";
    String description = "Field description";
    URI defaultURI = URI.create("https://pubmed.ncbi.nlm.nih.gov/40212885");

    PubMedField originalFieldSchemaArtifact = PubMedField.builder().withName(name).withDescription(description)
        .withDefaultValue(defaultURI).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripNihGrantIdField()
  {
    String name = "Field name";
    String description = "Field description";
    URI defaultURI = URI.create("https://reporter.nih.gov/project-details/R01-LM013498");

    NihGrantIdField originalFieldSchemaArtifact = NihGrantIdField.builder().withName(name).withDescription(description)
        .withDefaultValue(defaultURI).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripDoiField()
  {
    String name = "Field name";
    String description = "Field description";
    URI defaultURI = URI.create("https://doi.org/10.5281/zenodo.1000");

    DoiField originalFieldSchemaArtifact = DoiField.builder().withName(name).withDescription(description)
        .withDefaultValue(defaultURI).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripTextAreaField()
  {
    String name = "Field name";
    String description = "Field description";
    Integer minLength = 0;
    Integer maxLength = 10;

    TextAreaField originalFieldSchemaArtifact = TextAreaField.builder().withName(name).withDescription(description)
      .withMinLength(minLength).withMaxLength(maxLength).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

    @Test public void testRoundTripAttributeValueField()
  {
    String name = "Field name";
    String description = "Field description";

    // JSON always states an attribute-value field's lower bound, so a field that states none is written
    // as one stating the default, and reads back as that.
    AttributeValueField unstated = AttributeValueField.builder().withName(name)
      .withDescription(description).build();
    AttributeValueField originalFieldSchemaArtifact = AttributeValueField.builder().withName(name)
      .withDescription(description).withMinItems(0).build();

    // Both render with the default lower bound of 0, so the JSON renderings are identical.
    assertEquals(jsonArtifactRenderer.renderFieldSchemaArtifact(unstated),
      jsonArtifactRenderer.renderFieldSchemaArtifact(originalFieldSchemaArtifact));
    testRoundTripFieldSchemaArtifact(unstated);
  }

  @Test public void testRoundTripSectionBreakField()
  {
    String name = "Field name";
    String description = "Field description";
    String content = "Content";

    SectionBreakField originalFieldSchemaArtifact = SectionBreakField.builder().withName(name)
      .withDescription(description).withContent(content).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripImageField()
  {
    String name = "Field name";
    String description = "Field description";
    String content = "Content";

    ImageField originalFieldSchemaArtifact = ImageField.builder().withName(name).withDescription(description)
      .withContent(content).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripYouTubeField()
  {
    String name = "Field name";
    String description = "Field description";
    String content = "Content";

    YouTubeField originalFieldSchemaArtifact = YouTubeField.builder().withName(name).withDescription(description)
      .withContent(content).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripRichTextField()
  {
    String name = "Field name";
    String description = "Field description";
    String content = "Content";

    RichTextField originalFieldSchemaArtifact = RichTextField.builder().withName(name).withDescription(description)
      .withContent(content).build();

    testRoundTripFieldSchemaArtifact(originalFieldSchemaArtifact);
  }

  @Test public void testRoundTripTemplateWithAttributeValueField()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/SimpleTemplateWithAttributeValues.json");
  }

  @Test public void testRoundTripHuBMAPAntibodiesTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/AntibodiesV3.0.0.json");
  }

  @Test public void testRoundTripHuBMAPATACseqTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/ATACseqV3.0.0.json");
  }

  @Test public void testRoundTripHuBMAP10XMultiomeTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/10XMultiomeV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPAutoFlouresenceTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/Auto-flouresenceV2.1.0.json");
  }

  @Test public void testRoundTripHuBMAPCODEXTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/CODEXV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPCellDIVETemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/CellDIVEV2.1.0.json");
  }

  @Test public void testRoundTripHuBMAPConfocalTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/ConfocalV2.1.0.json");
  }

  @Test public void testRoundTripHuBMAPContributorTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/ContributorV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPCyCIFTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/CyCIFV2.1.0.json");
  }

  @Test public void testRoundTripHuBMAPDESITemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/DESIV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPEnhancedSRSTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/EnhancedSRSV2.1.0.json");
  }

  @Test public void testRoundTripHuBMAPGeoMxNGSTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/GeoMxNGSV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPGeoMxnCounterTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/GeoMxnCounterV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPHiFiSlideTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/HiFi-SlideV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPHistologyTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/HistologyV2.2.0.json");
  }

  @Test public void testRoundTripHuBMAPICMC2DTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/ICMC2DV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPLCMSTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/LC-MSV4.0.0.json");
  }

  @Test public void testRoundTripHuBMAPLightSheetTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/LightSheetV3.1.0.json");
  }

  @Test public void testRoundTripHuBMAPMALDITemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/MALDIV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPMIBITemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/MIBIV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPNanoSplitsTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/NanoSplitsV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPPhenoCyclerTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/PhenoCyclerV2.2.0.json");
  }

  @Test public void testRoundTripHuBMAPRNAseqTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/RNAseqV5.0.0.json");
  }

  @Test public void testRoundTripHuBMAPRNAseqWithProbesTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/RNAseqWithProbes5.0.0.json");
  }

  @Test public void testRoundTripHuBMAPSIMSTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/SIMSV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPSampleBlockTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/SampleBlockV2.1.0.json");
  }

  @Test public void testRoundTripHuBMAPSampleSectionTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/SampleSectionV2.1.0.json");
  }

  @Test public void testRoundTripHuBMAPSampleSuspensionTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/SampleSuspensionV2.1.0.json");
  }

  @Test public void testRoundTripHuBMAPSecondHarmonicGenerationTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/SecondHarmonicGenerationV2.1.0.json");
  }

  @Test public void testRoundTripHuBMAPSnareSeq2Template()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/SnareSeq2V2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPThickSectionMultiphotonMxIFTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/ThickSectionMultiphotonMxIFV2.1.0.json");
  }

  @Test public void testRoundTripHuBMAPVisiumNoProbesTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/VisiumNoProbesV3.0.0.json");
  }

  @Test public void testRoundTripHuBMAPVisiumTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/VisiumV2.0.0.json");
  }

  @Test public void testRoundTripHuBMAPVisiumWithProbesTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/VisiumWithProbesV3.0.0.json");
  }

  @Test public void testRoundTripSimpleInstanceWithAttributeValues()
  {
    testTemplateInstanceArtifactRoundTripFromFile("instances/SimpleInstanceWithAttributeValues.json");
  }

  @Test public void testRADxInstanceAgainstTemplate() throws Exception
  {

    ObjectNode templateNode = getJSONFileContentAsObjectNode("templates/RADxCLIGeneratedTemplate.json");
    ObjectNode instanceNode = getJSONFileContentAsObjectNode("instances/RADxCLIGeneratedInstance.json");

    assertTrue(validateJsonSchema(templateNode, instanceNode));
    ValidationReport report = cedarModelValidator.validateTemplateInstance(instanceNode, templateNode);
    assertEquals("true", report.getValidationStatus(), report.getErrors().toString());
  }

  @Test public void testRADx2InstanceAgainstTemplate() throws Exception
  {

    ObjectNode templateNode = getJSONFileContentAsObjectNode("templates/RADx2.0CLIGeneratedTemplate.json");
    ObjectNode instanceNode = getJSONFileContentAsObjectNode("instances/RADx2.0CLIGeneratedInstance.json");

    assertTrue(validateJsonSchema(templateNode, instanceNode));
    ValidationReport report = cedarModelValidator.validateTemplateInstance(instanceNode, templateNode);
    assertEquals("true", report.getValidationStatus(), report.getErrors().toString());
  }

  @Test public void testRoundTripInstanceWithNestedAttributeValues()
  {
    testTemplateInstanceArtifactRoundTripFromFile("instances/InstanceWithNestedAttributeValues.json");
  }

  @Test public void testRoundTripTemplate001()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-001.json");
  }

  @Test public void testRoundTripTemplate002()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-002.json");
  }

  @Test public void testRoundTripTemplate004()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-004.json");
  }

  @Test public void testRoundTripTemplate005()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-005.json");
  }

  @Test public void testRoundTripTemplate006()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-006.json");
  }

  @Test public void testRoundTripTemplate007()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-007.json");
  }

  @Test public void testRejectTemplate008DefaultOutsideRegex() throws Exception
  {
    // The historic fixture's "Default Value" has two capitals; its regex allows only the first.
    ObjectNode original = getJSONFileContentAsObjectNode("templates/template-008.json");
    ValidationReport report = cedarModelValidator.validateTemplate(original);
    assertFalse(report.canSave());
    assertTrue(report.getFindings().stream().anyMatch(finding -> finding.code().equals("regex")
      && finding.path().equals("/properties/Text Field 1/_valueConstraints/defaultValue")));
    IllegalStateException refusal = assertThrows(IllegalStateException.class,
      () -> artifactReader.readTemplateSchemaArtifact(original));
    assertEquals("Does not match ^[A-Z][^A-Z]*$.", refusal.getMessage());
  }

  @Test public void testRoundTripTemplate009()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-009.json");
  }

  @Test public void testRoundTripTemplate010()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-010.json");
  }

  @Test public void testRoundTripTemplate011()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-011.json");
  }

  @Test public void testRoundTripTemplate012()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-012.json");
  }

  @Test public void testRoundTripTemplate013()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-013.json");
  }

  @Test public void testRoundTripTemplate014()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-014.json");
  }

  @Test public void testRoundTripTemplate015()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-015.json");
  }

  @Test public void testRoundTripTemplate016()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-016.json");
  }

  @Test public void testRoundTripTemplate017()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-017.json");
  }

  @Test public void testRoundTripTemplate018()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-018.json");
  }

  @Test public void testRoundTripTemplate019()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-019.json");
  }

  @Test public void testRoundTripTemplate020()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-020.json");
  }

  @Test public void testRoundTripTemplate021()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-021.json");
  }

  @Test public void testRoundTripTemplate022()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-022.json");
  }

  @Test public void testRoundTripTemplate023()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-023.json");
  }

  @Test public void testRoundTripTemplate24()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-024.json");
  }

  @Test public void testRoundTripTemplate025()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-025.json");
  }

  @Test public void testRoundTripTemplate026()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-026.json");
  }

  @Test public void testRoundTripTemplate027()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-027.json");
  }

  @Test public void testRoundTripTemplate028()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-028.json");
  }

  @Test public void testRoundTripTemplate030()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-030.json");
  }

  @Test public void testRoundTripTemplate037()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-037.json");
  }

  @Test public void testRoundTripTemplate101()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/template-101.json");
  }

  @Test public void testRoundTripNullPropertyLabelsTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/NullPropertyLabelsTemplate.json");
  }

  @Test public void testRoundTripRADxCLIGeneratedTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/RADxCLIGeneratedTemplate.json");
  }

  @Test public void testRoundTripRADx2CLIGeneratedTemplate()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/RADx2.0CLIGeneratedTemplate.json");
  }

  @Test public void testRoundTemplateWithCustomPropertyLabels()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/TemplateWithCustomPropertyLabels.json");
  }

  @Test public void testRoundTripSimpleInstance()
  {
    testTemplateInstanceArtifactRoundTripFromFile("instances/SimpleInstance.json");
  }

  @Test public void testRoundTripSimpleInstanceWithNesting()
  {
    testTemplateInstanceArtifactRoundTripFromFile("instances/SimpleInstanceWithNesting.json");
  }

  @Test public void testRoundTripRADxCLIGeneratedInstance()
  {
    testTemplateInstanceArtifactRoundTripFromFile("instances/RADxCLIGeneratedInstance.json");
  }

  @Test public void testRoundTripRADx2CLIGeneratedInstance()
  {
    testTemplateInstanceArtifactRoundTripFromFile("instances/RADx2.0CLIGeneratedInstance.json");
  }

  @Test public void testRoundTripElement001()
  {
    testElementSchemaArtifactRoundTripFromFile("elements/element-001.json");
  }

  @Test public void testRoundTripElement002()
  {
    testElementSchemaArtifactRoundTripFromFile("elements/element-002.json");
  }

  @Test public void testRoundTripElement003()
  {
    testElementSchemaArtifactRoundTripFromFile("elements/element-003.json");
  }

  @Test public void testRoundTripElement004()
  {
    testElementSchemaArtifactRoundTripFromFile("elements/element-004.json");
  }

  @Test public void testRejectField001DefaultOutsideRegex() throws Exception
  {
    // The historic fixture's default does not contain the literal regex text "regex".
    ObjectNode original = getJSONFileContentAsObjectNode("fields/field-001.json");
    ValidationReport report = cedarModelValidator.validateTemplateField(original);
    assertFalse(report.canSave());
    assertTrue(report.getFindings().stream().anyMatch(finding -> finding.code().equals("regex")
      && finding.path().equals("/_valueConstraints/defaultValue")));
    IllegalStateException refusal = assertThrows(IllegalStateException.class,
      () -> artifactReader.readFieldSchemaArtifact(original));
    assertEquals("Does not match regex.", refusal.getMessage());
  }

  @Test public void testRoundTripStandaloneField()
  {
    testFieldSchemaArtifactRoundTripFromFile("fields/StandaloneField.json");
  }

  @Test public void testRoundTripField002()
  {
    testFieldSchemaArtifactRoundTripFromFile("fields/field-002.json");
  }

  @Test public void testRoundTripField003()
  {
    testFieldSchemaArtifactRoundTripFromFile("fields/field-003.json");
  }

  @Test public void testRoundTripField004()
  {
    testFieldSchemaArtifactRoundTripFromFile("fields/field-004.json");
  }

  @Test public void testRoundTripSimpleTemplateWithInstanceJsonLdType()
  {
    testTemplateSchemaArtifactRoundTripFromFile("templates/SimpleTemplateWithType.json");
  }

  private void testTemplateSchemaArtifactRoundTripFromFile(String fileName)
  {
    ObjectNode originalRendering = getJSONFileContentAsObjectNode(fileName);

    assertTrue(validateJsonSchema(originalRendering));

    // Historic templates remain readable, including examples with stale UI keys. Check the exact
    // source diagnostics and require a valid canonical rendering for every example below.
    ObjectNode legacy = getJSONFileContentAsObjectNode("concordance/legacy-template-errors.json");
    try {
      var errors = cedarModelValidator.validateTemplate(originalRendering).getErrors().stream()
        .map(error -> error.getLocation() + " " + error.getMessage()).sorted().toList();
      assertEquals(legacy.has(fileName) ? legacy.get(fileName) : mapper.createArrayNode(), mapper.valueToTree(errors), fileName);
    } catch (Exception e) {
      throw new AssertionError(fileName, e);
    }

    TemplateSchemaArtifact originalTemplateSchemaArtifact = artifactReader.readTemplateSchemaArtifact(
      originalRendering);

    ObjectNode finalRendering = jsonArtifactRenderer.renderTemplateSchemaArtifact(originalTemplateSchemaArtifact);

    assertTrue(validateJsonSchema(finalRendering));

    assertTrue(validateTemplateSchemaArtifact(finalRendering));

    TemplateSchemaArtifact finalTemplateSchemaArtifact = artifactReader.readTemplateSchemaArtifact(finalRendering);

    assertEquals(originalTemplateSchemaArtifact, finalTemplateSchemaArtifact);
  }

  private void testElementSchemaArtifactRoundTripFromFile(String fileName)
  {
    ObjectNode originalRendering = getJSONFileContentAsObjectNode(fileName);

    assertTrue(validateJsonSchema(originalRendering));

    assertTrue(validateElementSchemaArtifact(originalRendering));

    ElementSchemaArtifact originalElementSchemaArtifact = artifactReader.readElementSchemaArtifact(originalRendering);

    ObjectNode finalRendering = jsonArtifactRenderer.renderElementSchemaArtifact(originalElementSchemaArtifact);

    assertTrue(validateJsonSchema(finalRendering));

    assertTrue(validateElementSchemaArtifact(finalRendering));

    ElementSchemaArtifact finalElementSchemaArtifact = artifactReader.readElementSchemaArtifact(finalRendering);

    assertEquals(originalElementSchemaArtifact, finalElementSchemaArtifact);
  }

  private void testFieldSchemaArtifactRoundTripFromFile(String fileName)
  {
    ObjectNode originalRendering = getJSONFileContentAsObjectNode(fileName);

    assertTrue(validateJsonSchema(originalRendering));

    ObjectNode legacy = getJSONFileContentAsObjectNode("concordance/legacy-template-errors.json");
    try {
      var errors = cedarModelValidator.validateTemplateField(originalRendering).getErrors().stream()
        .map(error -> error.getLocation() + " " + error.getMessage()).sorted().toList();
      assertEquals(legacy.has(fileName) ? legacy.get(fileName) : mapper.createArrayNode(), mapper.valueToTree(errors), fileName);
    } catch (Exception e) {
      throw new AssertionError(fileName, e);
    }

    FieldSchemaArtifact originalFieldSchemaArtifact = artifactReader.readFieldSchemaArtifact(originalRendering);

    ObjectNode finalRendering = jsonArtifactRenderer.renderFieldSchemaArtifact(originalFieldSchemaArtifact);

    assertTrue(validateJsonSchema(finalRendering));

    assertTrue(validateFieldSchemaArtifact(finalRendering));

    FieldSchemaArtifact finalFieldSchemaArtifact = artifactReader.readFieldSchemaArtifact(finalRendering);

    assertEquals(originalFieldSchemaArtifact, finalFieldSchemaArtifact);
  }

  private void testTemplateInstanceArtifactRoundTripFromFile(String fileName)
  {
    ObjectNode originalRendering = getJSONFileContentAsObjectNode(fileName);

    TemplateInstanceArtifact originalTemplateInstanceArtifact = artifactReader.readTemplateInstanceArtifact(
      originalRendering);

    ObjectNode finalRendering = jsonArtifactRenderer.renderTemplateInstanceArtifact(originalTemplateInstanceArtifact);

    TemplateInstanceArtifact finalTemplateInstanceArtifact = artifactReader.readTemplateInstanceArtifact(
      finalRendering);

    assertEquals(originalTemplateInstanceArtifact.jsonLdContext(), finalTemplateInstanceArtifact.jsonLdContext());
    assertEquals(originalTemplateInstanceArtifact.childKeys(), finalTemplateInstanceArtifact.childKeys());
    assertEquals(originalTemplateInstanceArtifact.singleInstanceFieldInstances(),
      finalTemplateInstanceArtifact.singleInstanceFieldInstances());
    assertEquals(originalTemplateInstanceArtifact.singleInstanceElementInstances(),
      finalTemplateInstanceArtifact.singleInstanceElementInstances());
    assertEquals(originalTemplateInstanceArtifact.multiInstanceFieldInstances(),
      finalTemplateInstanceArtifact.multiInstanceFieldInstances());
    assertEquals(originalTemplateInstanceArtifact.multiInstanceElementInstances(),
      finalTemplateInstanceArtifact.multiInstanceElementInstances());

    assertEquals(originalTemplateInstanceArtifact, finalTemplateInstanceArtifact);
  }

  private void testRoundTripTemplateSchemaArtifact(TemplateSchemaArtifact originalTemplateSchemaArtifact)
  {
    ObjectNode originalRendering = jsonArtifactRenderer.renderTemplateSchemaArtifact(originalTemplateSchemaArtifact);

    assertTrue(validateJsonSchema(originalRendering));

    assertTrue(validateTemplateSchemaArtifact(originalRendering));

    TemplateSchemaArtifact finalTemplateSchemaArtifact = artifactReader.readTemplateSchemaArtifact(originalRendering);

    ObjectNode finalRendering = jsonArtifactRenderer.renderTemplateSchemaArtifact(finalTemplateSchemaArtifact);

    assertTrue(validateJsonSchema(finalRendering));

    assertTrue(validateTemplateSchemaArtifact(finalRendering));

    assertEquals(originalTemplateSchemaArtifact, finalTemplateSchemaArtifact);
  }

  private void testRoundTripElementSchemaArtifact(ElementSchemaArtifact originalElementSchemaArtifact)
  {
    ObjectNode originalRendering = jsonArtifactRenderer.renderElementSchemaArtifact(originalElementSchemaArtifact);

    assertTrue(validateJsonSchema(originalRendering));

    assertTrue(validateElementSchemaArtifact(originalRendering));

    ElementSchemaArtifact finalElementSchemaArtifact = artifactReader.readElementSchemaArtifact(originalRendering);

    ObjectNode finalRendering = jsonArtifactRenderer.renderElementSchemaArtifact(finalElementSchemaArtifact);

    assertTrue(validateJsonSchema(finalRendering));

    assertTrue(validateElementSchemaArtifact(finalRendering));

    assertEquals(originalElementSchemaArtifact, finalElementSchemaArtifact);
  }

  private void testRoundTripFieldSchemaArtifact(FieldSchemaArtifact originalFieldSchemaArtifact)
  {
    ObjectNode originalRendering = jsonArtifactRenderer.renderFieldSchemaArtifact(originalFieldSchemaArtifact);

    assertTrue(validateJsonSchema(originalRendering));

    assertTrue(validateFieldSchemaArtifact(originalRendering));

    FieldSchemaArtifact finalFieldSchemaArtifact = artifactReader.readFieldSchemaArtifact(originalRendering);

    ObjectNode finalRendering = jsonArtifactRenderer.renderFieldSchemaArtifact(finalFieldSchemaArtifact);

    assertTrue(validateJsonSchema(finalRendering));

    assertTrue(validateFieldSchemaArtifact(finalRendering));

    assertEquals(originalFieldSchemaArtifact, finalFieldSchemaArtifact);
  }

  private ObjectNode getJSONFileContentAsObjectNode(String jsonFileName)
  {
    try {
      JsonNode jsonNode = mapper.readTree(
        new File(JsonArtifactReaderTest.class.getClassLoader().getResource(jsonFileName).getFile()));

      if (jsonNode.isObject())
        return (ObjectNode)jsonNode;
      else
        throw new RuntimeException("Error reading JSON file " + jsonFileName + ": root node is not an ObjectNode");
    } catch (IOException e) {
      throw new RuntimeException("Error reading JSON file " + jsonFileName + ": " + e.getMessage());
    }
  }

  /** Whether a rendering is a JSON Schema: valid against the draft-04 meta-schema, not merely compilable. */
  private boolean validateJsonSchema(ObjectNode schemaNode)
  {
    return JsonSchemaMetaSchema.violations(schemaNode).isEmpty();
  }

  private boolean validateJsonSchema(ObjectNode schemaNode, ObjectNode instanceNode)
  {
    try {
      return JsonSchemaMetaSchema.violations(schemaNode, instanceNode).isEmpty();
    } catch (RuntimeException e) {
      return false;
    }
  }

  private boolean validateTemplateSchemaArtifact(ObjectNode schemaNode)
  {
    try {
      ValidationReport validationReport = cedarModelValidator.validateTemplate(schemaNode);
      if (validationReport.getValidationStatus().equals("true"))
        return true;
      else
        return false;
    } catch (Exception e) {
      return false;
    }
  }

  private boolean validateElementSchemaArtifact(ObjectNode schemaNode)
  {
    try {
      ValidationReport validationReport = cedarModelValidator.validateTemplateElement(schemaNode);
      if (validationReport.getValidationStatus().equals("true"))
        return true;
      else
        return false;
    } catch (Exception e) {
      return false;
    }
  }

  private boolean validateFieldSchemaArtifact(ObjectNode schemaNode)
  {
    try {
      ValidationReport validationReport = cedarModelValidator.validateTemplateField(schemaNode);
      if (validationReport.getValidationStatus().equals("true"))
        return true;
      else
        return false;
    } catch (Exception e) {
      return false;
    }
  }

}
