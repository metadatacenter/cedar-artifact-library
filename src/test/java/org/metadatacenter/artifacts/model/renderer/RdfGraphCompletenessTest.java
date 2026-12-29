package org.metadatacenter.artifacts.model.renderer;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.Annotations;
import org.metadatacenter.artifacts.model.core.AttributeValueField;
import org.metadatacenter.artifacts.model.core.BooleanField;
import org.metadatacenter.artifacts.model.core.BooleanFieldInstance;
import org.metadatacenter.artifacts.model.core.CheckboxField;
import org.metadatacenter.artifacts.model.core.CheckboxFieldInstance;
import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.core.ControlledTermFieldInstance;
import org.metadatacenter.artifacts.model.core.DoiField;
import org.metadatacenter.artifacts.model.core.DoiFieldInstance;
import org.metadatacenter.artifacts.model.core.DurationField;
import org.metadatacenter.artifacts.model.core.DurationFieldInstance;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ImageField;
import org.metadatacenter.artifacts.model.core.LinkField;
import org.metadatacenter.artifacts.model.core.LinkFieldInstance;
import org.metadatacenter.artifacts.model.core.ListField;
import org.metadatacenter.artifacts.model.core.ListFieldInstance;
import org.metadatacenter.artifacts.model.core.NihGrantIdField;
import org.metadatacenter.artifacts.model.core.NihGrantIdFieldInstance;
import org.metadatacenter.artifacts.model.core.NumericField;
import org.metadatacenter.artifacts.model.core.NumericFieldInstance;
import org.metadatacenter.artifacts.model.core.OrcidField;
import org.metadatacenter.artifacts.model.core.OrcidFieldInstance;
import org.metadatacenter.artifacts.model.core.PageBreakField;
import org.metadatacenter.artifacts.model.core.PfasField;
import org.metadatacenter.artifacts.model.core.PfasFieldInstance;
import org.metadatacenter.artifacts.model.core.PubMedField;
import org.metadatacenter.artifacts.model.core.PubMedFieldInstance;
import org.metadatacenter.artifacts.model.core.RadioField;
import org.metadatacenter.artifacts.model.core.RadioFieldInstance;
import org.metadatacenter.artifacts.model.core.RichTextField;
import org.metadatacenter.artifacts.model.core.RorField;
import org.metadatacenter.artifacts.model.core.RorFieldInstance;
import org.metadatacenter.artifacts.model.core.RridField;
import org.metadatacenter.artifacts.model.core.RridFieldInstance;
import org.metadatacenter.artifacts.model.core.SectionBreakField;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemporalField;
import org.metadatacenter.artifacts.model.core.TemporalFieldInstance;
import org.metadatacenter.artifacts.model.core.TermProvenance;
import org.metadatacenter.artifacts.model.core.TextAreaField;
import org.metadatacenter.artifacts.model.core.TextAreaFieldInstance;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.TextFieldInstance;
import org.metadatacenter.artifacts.model.core.YouTubeField;
import org.metadatacenter.artifacts.model.core.fields.InputTimeFormat;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.model.rdf.RdfConverter;
import org.metadatacenter.model.validation.CedarValidator;
import org.metadatacenter.model.validation.ValidationFinding;
import org.metadatacenter.model.validation.report.ValidationReport;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Renders a template that holds every field type, and an instance of it, then converts the instance to
 * RDF and compares the result with the complete graph the instance states, quad for quad. Blank nodes are
 * matched by isomorphism. Static fields, unfilled fields, attribute name lists and term provenance must
 * contribute no statement, and every populated value, element, repeated item, attribute and annotation
 * must contribute exactly the statements listed.
 */
class RdfGraphCompletenessTest
{
  private static final String EX = "https://example.org/p/";
  private static final String XSD = "http://www.w3.org/2001/XMLSchema#";
  private static final String RDF_TYPE = "<http://www.w3.org/1999/02/22-rdf-syntax-ns#type>";
  private static final String RDFS_LABEL = "<http://www.w3.org/2000/01/rdf-schema#label>";
  private static final String RDFS_COMMENT = "http://www.w3.org/2000/01/rdf-schema#comment";
  private static final String SKOS_NOTATION = "<http://www.w3.org/2004/02/skos/core#notation>";
  private static final String SKOS_PREF_LABEL = "<http://www.w3.org/2004/02/skos/core#prefLabel>";
  private static final String DATACITE_DOI = "https://datacite.com/doi";

  private static final URI TEMPLATE_ID = URI.create("https://repo.metadatacenter.org/templates/rdf-complete");
  private static final URI INSTANCE_ID = URI.create("https://repo.metadatacenter.org/template-instances/rdf-complete");
  private static final URI STUDY_ID = URI.create("https://repo.metadatacenter.org/element-instances/study-1");
  private static final URI SITE_ID = URI.create("https://repo.metadatacenter.org/element-instances/site-1");
  private static final URI CONTRIBUTOR_1 = URI.create("https://repo.metadatacenter.org/element-instances/contributor-1");
  private static final URI CONTRIBUTOR_2 = URI.create("https://repo.metadatacenter.org/element-instances/contributor-2");
  private static final URI DOID = URI.create("http://purl.obolibrary.org/obo/DOID_9351");

  private static final String SLASH_KEY = "Date (month/year)";
  private static final String COLON_KEY = "Time: start";

  private final JsonArtifactRenderer json = new JsonArtifactRenderer();
  private final CedarValidator validator = new CedarValidator();

  private static URI ex(String local)
  {
    return URI.create(EX + local);
  }

  // ---------------------------------------------------------------------------------------------
  // The template

  private static ElementSchemaArtifact contactElement()
  {
    return ElementSchemaArtifact.builder().withName("Contact")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/contact"))
      .withPropertyUri(ex("contact"))
      .withFieldSchema(TextField.builder().withName("Name").withPropertyUri(ex("name")).build()).build();
  }

  private static ElementSchemaArtifact siteElement()
  {
    return ElementSchemaArtifact.builder().withName("Site")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/site"))
      .withPropertyUri(ex("site")).withInstanceJsonLdType(ex("Site")).withIsMultiple(true).withMinItems(0)
      .withFieldSchema(TextField.builder().withName("City").withPropertyUri(ex("city")).build())
      .withFieldSchema(AttributeValueField.builder().withName("Site attributes").build())
      .withElementSchema(contactElement()).build();
  }

  private static ElementSchemaArtifact studyElement()
  {
    return ElementSchemaArtifact.builder().withName("Study")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/study"))
      .withPropertyUri(ex("study")).withInstanceJsonLdType(ex("Study"))
      .withFieldSchema(TextField.builder().withName("Acronym").withPropertyUri(ex("acronym")).build())
      .withElementSchema(siteElement()).build();
  }

  private static ElementSchemaArtifact contributorElement()
  {
    return ElementSchemaArtifact.builder().withName("Contributor")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/contributor"))
      .withPropertyUri(ex("contributor")).withIsMultiple(true).withMinItems(0)
      .withFieldSchema(TextField.builder().withName("Name").withPropertyUri(ex("contributor-name")).build()).build();
  }

  private static TemporalField temporal(String name, String property, XsdTemporalDatatype type,
    TemporalGranularity granularity, boolean timeZone)
  {
    TemporalField.TemporalFieldBuilder builder = TemporalField.builder().withName(name).withPropertyUri(ex(property))
      .withTemporalType(type).withTemporalGranularity(granularity);
    if (type != XsdTemporalDatatype.DATE)
      builder.withInputTimeFormat(InputTimeFormat.TWENTY_FOUR_HOUR).withTimeZoneEnabled(timeZone);
    return builder.build();
  }

  private static TemplateSchemaArtifact template()
  {
    return TemplateSchemaArtifact.builder().withName("RDF completeness").withJsonLdId(TEMPLATE_ID)
      .withInstanceJsonLdTypes(List.of(ex("Record"), ex("Dataset")))
      .withFieldSchema(TextField.builder().withName("Title").withPropertyUri(ex("title")).build())
      .withFieldSchema(TextAreaField.builder().withName("Summary").withPropertyUri(ex("summary")).build())
      .withFieldSchema(NumericField.builder().withName("Count").withPropertyUri(ex("count"))
        .withNumericType(XsdNumericDatatype.INT).build())
      .withFieldSchema(NumericField.builder().withName("Ratio").withPropertyUri(ex("ratio"))
        .withNumericType(XsdNumericDatatype.DECIMAL).build())
      .withFieldSchema(NumericField.builder().withName("Weight").withPropertyUri(ex("weight"))
        .withNumericType(XsdNumericDatatype.DOUBLE).build())
      .withFieldSchema(temporal("Visit date", "visit-date", XsdTemporalDatatype.DATE, TemporalGranularity.DAY, false))
      .withFieldSchema(temporal("Visit time", "visit-time", XsdTemporalDatatype.TIME, TemporalGranularity.SECOND, false))
      .withFieldSchema(temporal("Recorded at", "recorded-at", XsdTemporalDatatype.DATETIME,
        TemporalGranularity.SECOND, true))
      .withFieldSchema(temporal("Local time", "local-time", XsdTemporalDatatype.DATETIME,
        TemporalGranularity.SECOND, false))
      .withFieldSchema(DurationField.builder().withName("Elapsed").withPropertyUri(ex("elapsed")).build())
      .withFieldSchema(BooleanField.builder().withName("Consented").withPropertyUri(ex("consented")).build())
      .withFieldSchema(BooleanField.builder().withName("Withdrawn").withPropertyUri(ex("withdrawn")).build())
      .withFieldSchema(RadioField.builder().withName("Answer").withPropertyUri(ex("answer"))
        .withOption("Yes").withOption("No").build())
      .withFieldSchema(CheckboxField.builder().withName("Boxes").withPropertyUri(ex("boxes"))
        .withOption("A").withOption("B").withOption("C").build())
      .withFieldSchema(ListField.builder().withName("Pick one").withPropertyUri(ex("pick-one"))
        .withOption("Red").withOption("Blue").build())
      .withFieldSchema(ListField.builder().withName("Pick many").withPropertyUri(ex("pick-many"))
        .withMultipleChoice(true).withOption("Red").withOption("Blue").withOption("Green").build())
      .withFieldSchema(ControlledTermField.builder().withName("Disease").withPropertyUri(ex("disease"))
        .withOntologyValueConstraint(URI.create("https://data.bioontology.org/ontologies/DOID"), "DOID",
          "Human Disease Ontology").build())
      .withFieldSchema(LinkField.builder().withName("Homepage").withPropertyUri(ex("homepage")).build())
      .withFieldSchema(RorField.builder().withName("Institution").withPropertyUri(ex("ror")).build())
      .withFieldSchema(OrcidField.builder().withName("Researcher").withPropertyUri(ex("orcid")).build())
      .withFieldSchema(PfasField.builder().withName("Compound").withPropertyUri(ex("pfas")).build())
      .withFieldSchema(PubMedField.builder().withName("Publication").withPropertyUri(ex("pubmed")).build())
      .withFieldSchema(RridField.builder().withName("Resource").withPropertyUri(ex("rrid")).build())
      .withFieldSchema(NihGrantIdField.builder().withName("Grant").withPropertyUri(ex("grant")).build())
      .withFieldSchema(DoiField.builder().withName("Dataset DOI").withPropertyUri(ex("doi")).build())
      .withFieldSchema(TextField.builder().withName(SLASH_KEY).withPropertyUri(ex("date-month-year")).build())
      .withFieldSchema(TextField.builder().withName(COLON_KEY).withPropertyUri(ex("time-start")).build())
      .withFieldSchema(TextField.builder().withName("Notes").withPropertyUri(ex("notes")).build())
      .withFieldSchema(LinkField.builder().withName("Website").withPropertyUri(ex("website")).build())
      .withFieldSchema(ImageField.builder().withName("Logo").withContent("https://example.org/logo.png").build())
      .withFieldSchema(YouTubeField.builder().withName("Video").withContent("dQw4w9WgXcQ").build())
      .withFieldSchema(RichTextField.builder().withName("Guidance").withContent("<p>Fill in every field.</p>").build())
      .withFieldSchema(SectionBreakField.builder().withName("Part two").withContent("Part two").build())
      .withFieldSchema(PageBreakField.builder().withName("Page break").build())
      .withFieldSchema(AttributeValueField.builder().withName("Extra").build())
      .withElementSchema(studyElement())
      .withElementSchema(contributorElement())
      .build();
  }

  // ---------------------------------------------------------------------------------------------
  // The instance

  private static ElementInstanceArtifact contact(String name)
  {
    return ElementInstanceArtifact.builder()
      .withSingleInstanceFieldInstance("Name", TextFieldInstance.builder().withValue(name).build()).build();
  }

  private static FieldInstanceArtifact literal(String value)
  {
    return FieldInstanceArtifact.create(List.of(), Optional.empty(), Optional.of(value), Optional.empty(),
      Optional.empty(), Optional.empty(), Optional.empty());
  }

  /** Each user-named attribute carries a property IRI in its parent's {@code @context}, as a saved instance does. */
  private static TemplateInstanceArtifact.Builder instanceBuilder(boolean saved)
  {
    LinkedHashMap<String, FieldInstanceArtifact> altitude = new LinkedHashMap<>();
    altitude.put("Altitude", literal("30"));
    ElementInstanceArtifact.Builder firstSite = ElementInstanceArtifact.builder().withJsonLdId(SITE_ID)
      .withJsonLdType(ex("Site"))
      .withSingleInstanceFieldInstance("City", TextFieldInstance.builder().withValue("Palo Alto").build())
      .withAttributeValueFieldGroup("Site attributes", altitude)
      .withSingleInstanceElementInstance("Contact", contact("Ada"));
    if (saved)
      firstSite.withJsonLdContextEntry("Altitude", ex("altitude"));
    ElementInstanceArtifact secondSite = ElementInstanceArtifact.builder().withJsonLdType(ex("Site"))
      .withSingleInstanceFieldInstance("City", TextFieldInstance.builder().withValue("Boston").build())
      .withSingleInstanceElementInstance("Contact", contact("Grace")).build();
    ElementInstanceArtifact study = ElementInstanceArtifact.builder().withJsonLdId(STUDY_ID)
      .withJsonLdType(ex("Study"))
      .withSingleInstanceFieldInstance("Acronym", TextFieldInstance.builder().withValue("HS").build())
      .withMultiInstanceElementInstances("Site", List.of(firstSite.build(), secondSite)).build();

    LinkedHashMap<String, FieldInstanceArtifact> extra = new LinkedHashMap<>();
    extra.put("Colour", literal("blue"));
    extra.put("Size", literal("large"));

    TemplateInstanceArtifact.Builder builder = TemplateInstanceArtifact.builder().withJsonLdId(INSTANCE_ID)
      .withJsonLdType(ex("Record")).withJsonLdType(ex("Dataset"))
      .withName("Record 1").withDescription("A test record").withIsBasedOn(TEMPLATE_ID)
      .withAnnotations(Annotations.builder()
        .withIriAnnotation(DATACITE_DOI, URI.create("https://doi.org/10.82658/8vc1-abcd"))
        .withLiteralAnnotation(RDFS_COMMENT, "Reviewed by the data steward").build())
      .withSingleInstanceFieldInstance("Title", TextFieldInstance.builder().withValue("Heart study").build())
      .withSingleInstanceFieldInstance("Summary",
        TextAreaFieldInstance.builder().withValue("A long summary").withLanguage("en").build())
      .withSingleInstanceFieldInstance("Count",
        NumericFieldInstance.builder().withValue(42).withType(XsdNumericDatatype.INT).build())
      .withSingleInstanceFieldInstance("Ratio",
        NumericFieldInstance.builder().withValue(new java.math.BigDecimal("3.25")).withType(XsdNumericDatatype.DECIMAL)
          .build())
      .withSingleInstanceFieldInstance("Weight",
        NumericFieldInstance.builder().withValue(1.5).withType(XsdNumericDatatype.DOUBLE).build())
      .withSingleInstanceFieldInstance("Visit date",
        TemporalFieldInstance.builder().withValue("2024-03-15").withType(XsdTemporalDatatype.DATE).build())
      .withSingleInstanceFieldInstance("Visit time",
        TemporalFieldInstance.builder().withValue("13:45:00").withType(XsdTemporalDatatype.TIME).build())
      .withSingleInstanceFieldInstance("Recorded at",
        TemporalFieldInstance.builder().withValue("2024-03-15T13:45:00Z").withType(XsdTemporalDatatype.DATETIME).build())
      .withSingleInstanceFieldInstance("Local time",
        TemporalFieldInstance.builder().withValue("2024-03-15T13:45:00").withType(XsdTemporalDatatype.DATETIME).build())
      .withSingleInstanceFieldInstance("Elapsed", DurationFieldInstance.builder().withValue("P1DT2H").build())
      .withSingleInstanceFieldInstance("Consented", BooleanFieldInstance.builder().withValue(true).build())
      .withSingleInstanceFieldInstance("Withdrawn", BooleanFieldInstance.builder().withValue(false).build())
      .withSingleInstanceFieldInstance("Answer", RadioFieldInstance.builder().withValue("Yes").build())
      .withMultiInstanceFieldInstances("Boxes", List.of(CheckboxFieldInstance.builder().withValue("A").build(),
        CheckboxFieldInstance.builder().withValue("C").build()))
      .withSingleInstanceFieldInstance("Pick one", ListFieldInstance.builder().withValue("Red").build())
      .withMultiInstanceFieldInstances("Pick many", List.of(ListFieldInstance.builder().withValue("Red").build(),
        ListFieldInstance.builder().withValue("Green").build()))
      .withSingleInstanceFieldInstance("Disease", ControlledTermFieldInstance.builder().withValue(DOID)
        .withLabel("diabetes mellitus").withNotation("DOID:9351").withPreferredLabel("Diabetes")
        .withProvenance(TermProvenance.of("BioPortal", "https://data.bioontology.org/ontologies/DOID",
          new VersionSpec("sha256:0123456789abcdef", Optional.of("2024-01-01"), Optional.of("2024-01-01"))))
        .build())
      .withSingleInstanceFieldInstance("Homepage",
        LinkFieldInstance.builder().withValue(URI.create("https://example.org/home")).build())
      .withSingleInstanceFieldInstance("Institution",
        RorFieldInstance.builder().withValue(URI.create("https://ror.org/00f54p054")).build())
      .withSingleInstanceFieldInstance("Researcher",
        OrcidFieldInstance.builder().withValue(URI.create("https://orcid.org/0000-0002-1825-0097")).build())
      .withSingleInstanceFieldInstance("Compound",
        PfasFieldInstance.builder().withValue(URI.create("https://comptox.epa.gov/dashboard/chemical/details/DTXSID3031864"))
          .build())
      .withSingleInstanceFieldInstance("Publication",
        PubMedFieldInstance.builder().withValue(URI.create("https://pubmed.ncbi.nlm.nih.gov/31452104")).build())
      .withSingleInstanceFieldInstance("Resource",
        RridFieldInstance.builder().withValue(URI.create("https://identifiers.org/RRID:AB_2298772")).build())
      .withSingleInstanceFieldInstance("Grant",
        NihGrantIdFieldInstance.builder().withValue(URI.create("https://reporter.nih.gov/project-details/10000000"))
          .build())
      .withSingleInstanceFieldInstance("Dataset DOI",
        DoiFieldInstance.builder().withValue(URI.create("https://doi.org/10.5061/dryad.1234")).build())
      .withSingleInstanceFieldInstance(SLASH_KEY, TextFieldInstance.builder().withValue("03/2024").build())
      .withSingleInstanceFieldInstance(COLON_KEY, TextFieldInstance.builder().withValue("09:00").build())
      .withAttributeValueFieldGroup("Extra", extra)
      .withSingleInstanceElementInstance("Study", study)
      .withMultiInstanceElementInstances("Contributor", List.of(
        ElementInstanceArtifact.builder().withJsonLdId(CONTRIBUTOR_1)
          .withSingleInstanceFieldInstance("Name", TextFieldInstance.builder().withValue("Alice").build()).build(),
        ElementInstanceArtifact.builder().withJsonLdId(CONTRIBUTOR_2)
          .withSingleInstanceFieldInstance("Name", TextFieldInstance.builder().withValue("Bob").build()).build()));
    if (saved)
      builder.withJsonLdContextEntry("Colour", ex("colour")).withJsonLdContextEntry("Size", ex("size"));
    return builder;
  }

  // ---------------------------------------------------------------------------------------------
  // The expected graph

  private static String iri(URI value)
  {
    return "<" + value + ">";
  }

  private static String p(String local)
  {
    return "<" + EX + local + ">";
  }

  private static String plain(String value)
  {
    return "\"" + value + "\"";
  }

  private static String typed(String value, String xsdLocal)
  {
    return "\"" + value + "\"^^<" + XSD + xsdLocal + ">";
  }

  private static Set<Quad> expectedGraph()
  {
    String i = iri(INSTANCE_ID);
    String study = iri(STUDY_ID);
    String site = iri(SITE_ID);
    String c1 = iri(CONTRIBUTOR_1);
    String c2 = iri(CONTRIBUTOR_2);
    String doid = iri(DOID);
    Set<Quad> graph = new LinkedHashSet<>();
    Consumer<String[]> add = t -> graph.add(new Quad(t[0], t[1], t[2], ""));

    // Provenance the writer states for every instance, and the instance's own @type list.
    add.accept(new String[] { i, RDF_TYPE, p("Record") });
    add.accept(new String[] { i, RDF_TYPE, p("Dataset") });
    add.accept(new String[] { i, "<http://schema.org/isBasedOn>", iri(TEMPLATE_ID) });
    add.accept(new String[] { i, "<http://schema.org/name>", plain("Record 1") });
    add.accept(new String[] { i, "<http://schema.org/description>", plain("A test record") });

    // Root annotations, nested into the instance by "_annotations": "@nest".
    add.accept(new String[] { i, "<" + DATACITE_DOI + ">", "<https://doi.org/10.82658/8vc1-abcd>" });
    add.accept(new String[] { i, "<" + RDFS_COMMENT + ">", plain("Reviewed by the data steward") });

    // Every populated field type.
    add.accept(new String[] { i, p("title"), plain("Heart study") });
    add.accept(new String[] { i, p("summary"), "\"A long summary\"@en" });
    add.accept(new String[] { i, p("count"), typed("42", "int") });
    add.accept(new String[] { i, p("ratio"), typed("3.25", "decimal") });
    add.accept(new String[] { i, p("weight"), typed("1.5", "double") });
    add.accept(new String[] { i, p("visit-date"), typed("2024-03-15", "date") });
    add.accept(new String[] { i, p("visit-time"), typed("13:45:00", "time") });
    add.accept(new String[] { i, p("recorded-at"), typed("2024-03-15T13:45:00Z", "dateTime") });
    add.accept(new String[] { i, p("local-time"), typed("2024-03-15T13:45:00", "dateTime") });
    add.accept(new String[] { i, p("elapsed"), typed("P1DT2H", "duration") });
    add.accept(new String[] { i, p("consented"), typed("true", "boolean") });
    add.accept(new String[] { i, p("withdrawn"), typed("false", "boolean") });
    add.accept(new String[] { i, p("answer"), plain("Yes") });
    add.accept(new String[] { i, p("boxes"), plain("A") });
    add.accept(new String[] { i, p("boxes"), plain("C") });
    add.accept(new String[] { i, p("pick-one"), plain("Red") });
    add.accept(new String[] { i, p("pick-many"), plain("Red") });
    add.accept(new String[] { i, p("pick-many"), plain("Green") });
    add.accept(new String[] { i, p("disease"), doid });
    add.accept(new String[] { doid, RDFS_LABEL, plain("diabetes mellitus") });
    add.accept(new String[] { doid, SKOS_NOTATION, plain("DOID:9351") });
    add.accept(new String[] { doid, SKOS_PREF_LABEL, plain("Diabetes") });
    add.accept(new String[] { i, p("homepage"), "<https://example.org/home>" });
    add.accept(new String[] { i, p("ror"), "<https://ror.org/00f54p054>" });
    add.accept(new String[] { i, p("orcid"), "<https://orcid.org/0000-0002-1825-0097>" });
    add.accept(new String[] { i, p("pfas"), "<https://comptox.epa.gov/dashboard/chemical/details/DTXSID3031864>" });
    add.accept(new String[] { i, p("pubmed"), "<https://pubmed.ncbi.nlm.nih.gov/31452104>" });
    add.accept(new String[] { i, p("rrid"), "<https://identifiers.org/RRID:AB_2298772>" });
    add.accept(new String[] { i, p("grant"), "<https://reporter.nih.gov/project-details/10000000>" });
    add.accept(new String[] { i, p("doi"), "<https://doi.org/10.5061/dryad.1234>" });
    add.accept(new String[] { i, p("date-month-year"), plain("03/2024") });
    add.accept(new String[] { i, p("time-start"), plain("09:00") });

    // Attribute-value entries expand on their enclosing node; the name list contributes nothing.
    add.accept(new String[] { i, p("colour"), plain("blue") });
    add.accept(new String[] { i, p("size"), plain("large") });

    // A single element holding a repeated element, which holds a single element: three levels.
    add.accept(new String[] { i, p("study"), study });
    add.accept(new String[] { study, RDF_TYPE, p("Study") });
    add.accept(new String[] { study, p("acronym"), plain("HS") });
    add.accept(new String[] { study, p("site"), site });
    add.accept(new String[] { site, RDF_TYPE, p("Site") });
    add.accept(new String[] { site, p("city"), plain("Palo Alto") });
    add.accept(new String[] { site, p("altitude"), plain("30") });
    add.accept(new String[] { site, p("contact"), "_:contact1" });
    add.accept(new String[] { "_:contact1", p("name"), plain("Ada") });
    add.accept(new String[] { study, p("site"), "_:site2" });
    add.accept(new String[] { "_:site2", RDF_TYPE, p("Site") });
    add.accept(new String[] { "_:site2", p("city"), plain("Boston") });
    add.accept(new String[] { "_:site2", p("contact"), "_:contact2" });
    add.accept(new String[] { "_:contact2", p("name"), plain("Grace") });

    // A repeated top-level element.
    add.accept(new String[] { i, p("contributor"), c1 });
    add.accept(new String[] { c1, p("contributor-name"), plain("Alice") });
    add.accept(new String[] { i, p("contributor"), c2 });
    add.accept(new String[] { c2, p("contributor-name"), plain("Bob") });
    return graph;
  }

  // ---------------------------------------------------------------------------------------------
  // Tests

  @Test void theRenderedTemplateAndInstanceAreValid() throws Exception
  {
    TemplateSchemaArtifact template = template();
    ObjectNode templateJson = json.renderTemplateSchemaArtifact(template);
    ObjectNode instanceJson = json.renderTemplateInstanceArtifact(template, instanceBuilder(true).build());

    assertSaveable(validator.validateTemplate(templateJson), "template");

    // A template's schema declares no skos:prefLabel on a term value, although the instance model
    // holds one and the writer emits it. That is the only error the instance carries.
    ValidationReport withPreferredLabel = validator.validateTemplateInstance(instanceJson, templateJson);
    assertEquals(List.of("/Disease/skos:prefLabel"),
      withPreferredLabel.getFindings().stream().filter(f -> f.category() == ValidationFinding.Category.STRUCTURAL)
        .map(ValidationFinding::path).toList(), withPreferredLabel.getFindings().toString());
    ((ObjectNode) instanceJson.get("Disease")).remove("skos:prefLabel");
    assertSaveable(validator.validateTemplateInstance(instanceJson, templateJson), "instance");
  }

  @Test void theWriterNestsTheInstanceAnnotationsAfterTheStandardTerms()
  {
    ObjectNode instanceJson = json.renderTemplateInstanceArtifact(template(), instanceBuilder(true).build());
    List<String> keys = new ArrayList<>();
    instanceJson.get("@context").fieldNames().forEachRemaining(keys::add);

    assertEquals("@nest", instanceJson.at("/@context/_annotations").asText());
    assertEquals(keys.indexOf("skos:notation") + 1, keys.indexOf("_annotations"), keys.toString());
    assertTrue(keys.indexOf("_annotations") < keys.indexOf("Title"), keys.toString());
    assertEquals(1, keys.stream().filter("_annotations"::equals).count());
  }

  @Test void theGraphHoldsExactlyTheStatementsTheInstanceMakes()
  {
    TemplateSchemaArtifact template = template();
    TemplateInstanceArtifact instance = instanceBuilder(true).build();
    ObjectNode templateJson = json.renderTemplateSchemaArtifact(template);
    ObjectNode instanceJson = json.renderTemplateInstanceArtifact(template, instance);

    String nquads = RdfConverter.toNQuads(instanceJson, templateJson);
    assertIsomorphic(expectedGraph(), parse(nquads), nquads);

    // The template-aware renderer completes the same instance and emits the same graph, and a
    // default-graph document is the same text as Turtle.
    RdfArtifactRenderer rdf = new RdfArtifactRenderer();
    assertEquals(nquads, rdf.renderNQuads(template, instance));
    assertEquals(nquads, rdf.renderTurtle(template, instance));
    assertEquals(nquads, RdfConverter.toTurtle(instanceJson, templateJson));
  }

  @Test void staticFieldsDoNotEnterTheInstanceAndUnfilledFieldsAreEmpty()
  {
    ObjectNode instanceJson = json.renderTemplateInstanceArtifact(template(), instanceBuilder(true).build());
    for (String staticField : List.of("Logo", "Video", "Guidance", "Part two", "Page break")) {
      assertFalse(instanceJson.has(staticField), staticField);
      assertFalse(instanceJson.get("@context").has(staticField), staticField);
    }
    assertTrue(instanceJson.get("Notes").get("@value").isNull(), instanceJson.get("Notes").toString());
    assertTrue(instanceJson.get("Website").isEmpty(), instanceJson.get("Website").toString());
    assertEquals(List.of("Colour", "Size"),
      List.of(instanceJson.get("Extra").get(0).asText(), instanceJson.get("Extra").get(1).asText()));
    assertTrue(instanceJson.get("Disease").has("sourceSystem"));

    String nquads = RdfConverter.toNQuads(instanceJson, json.renderTemplateSchemaArtifact(template()));
    for (String absent : List.of(p("notes"), p("website"), "sourceSystem", "sourceIri", "BioPortal", "Colour",
      "Size", "Logo", "dQw4w9WgXcQ", "Fill in every field"))
      assertFalse(nquads.contains(absent), absent + " in\n" + nquads);
  }

  @Test void aChildWithoutAPropertyIriIsRefused()
  {
    ObjectNode instanceJson = json.renderTemplateInstanceArtifact(template(), instanceBuilder(true).build());
    ((ObjectNode) instanceJson.get("@context")).remove("Title");
    assertThrows(IllegalArgumentException.class, () -> RdfConverter.toNQuads(instanceJson));

    ObjectNode nested = json.renderTemplateInstanceArtifact(template(), instanceBuilder(true).build());
    ((ObjectNode) nested.at("/Study/Site/0/Contact/@context")).remove("Name");
    assertThrows(IllegalArgumentException.class, () -> RdfConverter.toNQuads(nested));
  }

  @Test void anUnsavedAttributeIsRefusedAtTopLevelAndInAnElement()
  {
    TemplateSchemaArtifact template = template();
    ObjectNode templateJson = json.renderTemplateSchemaArtifact(template);

    ObjectNode unsaved = json.renderTemplateInstanceArtifact(template, instanceBuilder(false).build());
    assertThrows(IllegalArgumentException.class, () -> RdfConverter.toNQuads(unsaved, templateJson));

    ObjectNode nestedUnsaved = json.renderTemplateInstanceArtifact(template, instanceBuilder(true).build());
    ((ObjectNode) nestedUnsaved.at("/Study/Site/0/@context")).remove("Altitude");
    assertThrows(IllegalArgumentException.class, () -> RdfConverter.toNQuads(nestedUnsaved, templateJson));

    ObjectNode topLevelUnsaved = json.renderTemplateInstanceArtifact(template, instanceBuilder(true).build());
    ((ObjectNode) topLevelUnsaved.get("@context")).remove("Colour");
    assertThrows(IllegalArgumentException.class, () -> RdfConverter.toNQuads(topLevelUnsaved, templateJson));
  }

  @Test void annotationsWithoutNestingAreRefusedByTheConverterAndTheValidator() throws Exception
  {
    TemplateSchemaArtifact template = template();
    ObjectNode templateJson = json.renderTemplateSchemaArtifact(template);
    ObjectNode instanceJson = json.renderTemplateInstanceArtifact(template, instanceBuilder(true).build());
    ((ObjectNode) instanceJson.get("@context")).remove("_annotations");

    IllegalArgumentException refusal =
      assertThrows(IllegalArgumentException.class, () -> RdfConverter.toNQuads(instanceJson, templateJson));
    assertEquals("@context must map _annotations to @nest when _annotations is present", refusal.getMessage());
    assertFinding(validator.validateTemplateInstance(instanceJson, templateJson), "/@context/_annotations");
  }

  @Test void anAnnotationKeyThatIsNoAbsoluteIriIsRefusedByTheConverterAndTheValidator() throws Exception
  {
    TemplateSchemaArtifact template = template();
    ObjectNode templateJson = json.renderTemplateSchemaArtifact(template);
    ObjectNode instanceJson = json.renderTemplateInstanceArtifact(template, instanceBuilder(true).build());
    ObjectNode annotations = (ObjectNode) instanceJson.get("_annotations");
    annotations.set("comment", annotations.remove(RDFS_COMMENT));

    IllegalArgumentException refusal =
      assertThrows(IllegalArgumentException.class, () -> RdfConverter.toNQuads(instanceJson, templateJson));
    assertEquals("An annotation key must be an absolute IRI: comment", refusal.getMessage());
    assertFinding(validator.validateTemplateInstance(instanceJson, templateJson), "/_annotations/comment");
  }

  @Test void aSingleInstanceTypeIsOneStatement()
  {
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("Typed").withJsonLdId(TEMPLATE_ID)
      .withInstanceJsonLdType(ex("Record"))
      .withFieldSchema(TextField.builder().withName("Title").withPropertyUri(ex("title")).build()).build();
    TemplateInstanceArtifact instance = TemplateInstanceArtifact.builder().withJsonLdId(INSTANCE_ID)
      .withJsonLdType(ex("Record")).withName("Typed record").withDescription("One type").withIsBasedOn(TEMPLATE_ID)
      .withSingleInstanceFieldInstance("Title", TextFieldInstance.builder().withValue("T").build()).build();
    ObjectNode instanceJson = json.renderTemplateInstanceArtifact(template, instance);
    assertTrue(instanceJson.get("@type").isTextual());
    assertFalse(instanceJson.get("@context").has("_annotations"), "no annotations, no nesting term");

    String i = iri(INSTANCE_ID);
    Set<Quad> expected = new LinkedHashSet<>(List.of(
      new Quad(i, RDF_TYPE, p("Record"), ""),
      new Quad(i, "<http://schema.org/isBasedOn>", iri(TEMPLATE_ID), ""),
      new Quad(i, "<http://schema.org/name>", plain("Typed record"), ""),
      new Quad(i, "<http://schema.org/description>", plain("One type"), ""),
      new Quad(i, p("title"), plain("T"), "")));
    String nquads = RdfConverter.toNQuads(instanceJson, json.renderTemplateSchemaArtifact(template));
    assertIsomorphic(expected, parse(nquads), nquads);
  }

  // ---------------------------------------------------------------------------------------------
  // Assertions and N-Quads parsing

  private static void assertSaveable(ValidationReport report, String what)
  {
    List<String> errors = report.getErrors().stream().map(Object::toString).toList();
    assertTrue(report.canSave(), what + " is not valid: " + errors + " " + report.getFindings());
  }

  private static void assertFinding(ValidationReport report, String path)
  {
    assertFalse(report.canSave());
    Set<String> paths = new TreeSet<>();
    for (ValidationFinding finding : report.getFindings())
      paths.add(finding.path());
    assertTrue(paths.contains(path), path + " not among " + paths);
  }

  record Quad(String subject, String predicate, String object, String graph)
  {
    Quad map(Map<String, String> blanks)
    {
      return new Quad(blanks.getOrDefault(subject, subject), predicate, blanks.getOrDefault(object, object),
        blanks.getOrDefault(graph, graph));
    }

    List<String> terms()
    {
      return List.of(subject, object, graph);
    }

    @Override public String toString()
    {
      return subject + " " + predicate + " " + object + (graph.isEmpty() ? "" : " " + graph) + " .";
    }
  }

  private static final Pattern TERM =
    Pattern.compile("<[^>]*>|_:[A-Za-z0-9_][A-Za-z0-9_.-]*|\"(?:[^\"\\\\]|\\\\.)*\"(?:\\^\\^<[^>]*>|@[A-Za-z0-9-]+)?|\\.");

  private static Set<Quad> parse(String nquads)
  {
    Set<Quad> quads = new LinkedHashSet<>();
    for (String line : nquads.split("\n")) {
      if (line.isBlank())
        continue;
      List<String> terms = new ArrayList<>();
      Matcher matcher = TERM.matcher(line);
      int end = 0;
      while (matcher.find()) {
        if (!line.substring(end, matcher.start()).isBlank())
          fail("unparsed text in N-Quads line: " + line);
        terms.add(matcher.group());
        end = matcher.end();
      }
      if (terms.size() < 4 || terms.size() > 5 || !terms.get(terms.size() - 1).equals("."))
        fail("not an N-Quads statement: " + line);
      assertTrue(quads.add(new Quad(terms.get(0), terms.get(1), terms.get(2), terms.size() == 5 ? terms.get(3) : "")),
        "duplicate statement: " + line);
    }
    return quads;
  }

  private static List<String> blanks(Set<Quad> quads)
  {
    return quads.stream().flatMap(q -> q.terms().stream()).filter(t -> t.startsWith("_:")).distinct()
      .sorted().toList();
  }

  /** Asserts a bijection between the blank nodes of the two graphs under which they are equal. */
  private static void assertIsomorphic(Set<Quad> expected, Set<Quad> actual, String document)
  {
    List<String> expectedBlanks = blanks(expected);
    List<String> actualBlanks = blanks(actual);
    if (expectedBlanks.size() == actualBlanks.size() && expected.size() == actual.size()
      && match(expected, actual, expectedBlanks, actualBlanks, new HashMap<>(), new HashSet<>()))
      return;
    Set<String> ground = expected.stream().filter(q -> blanks(Set.of(q)).isEmpty()).map(Quad::toString)
      .collect(Collectors.toCollection(TreeSet::new));
    Set<String> actualGround = actual.stream().filter(q -> blanks(Set.of(q)).isEmpty()).map(Quad::toString)
      .collect(Collectors.toCollection(TreeSet::new));
    Set<String> missing = new TreeSet<>(ground);
    missing.removeAll(actualGround);
    Set<String> spurious = new TreeSet<>(actualGround);
    spurious.removeAll(ground);
    fail("graphs are not isomorphic\nmissing ground statements: " + missing + "\nspurious ground statements: "
      + spurious + "\nexpected " + expected.size() + " statements with " + expectedBlanks.size()
      + " blank nodes, got " + actual.size() + " with " + actualBlanks.size() + "\n" + document);
  }

  private static boolean match(Set<Quad> expected, Set<Quad> actual, List<String> expectedBlanks,
    List<String> actualBlanks, Map<String, String> mapping, Set<String> used)
  {
    if (mapping.size() == expectedBlanks.size()) {
      Set<Quad> mapped = expected.stream().map(q -> q.map(mapping)).collect(Collectors.toSet());
      return mapped.equals(actual);
    }
    String next = expectedBlanks.get(mapping.size());
    for (String candidate : actualBlanks) {
      if (used.contains(candidate))
        continue;
      mapping.put(next, candidate);
      used.add(candidate);
      if (match(expected, actual, expectedBlanks, actualBlanks, mapping, used))
        return true;
      mapping.remove(next);
      used.remove(candidate);
    }
    return false;
  }
}
