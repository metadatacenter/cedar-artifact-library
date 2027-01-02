CEDAR Artifact Library
======================

[![CI](https://github.com/metadatacenter/cedar-artifact-library/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/metadatacenter/cedar-artifact-library/actions/workflows/ci.yml)

This library provides various tools to work with CEDAR model artifacts (templates, elements, fields, and template instances).

Primarily, the library provides a Java API to work with CEDAR artifacts.

The library uses this API to support the conversion of artifacts to and from various serializations.

Currently, it supports (1) the reading of artifacts from their JSON Schema and JSON-LD serializations, 
(2) the writing of JSON Schema and YAML serializations of templates, elements and fields, and 
(3) the writing of Excel, TSV, CSV, and YAML serializations of templates.

## Reading Schema Artifacts

The library provides a class to convert the [Jackson Library](https://github.com/FasterXML/jackson) `ObjectNode` class representation of a JSON object containing a JSON Schema serialization of CEDAR artifacts to a Java representation of those artifacts. 

A class called `JsonArtifactReader` provides methods to generate Java representations of templates, elements and fields from their JSON Schema representation.

For example, assuming we used the Jackson Library to read a JSON document containing a JSON Schema representation of a CEDAR template, we can generate a Java representation as follows:

```java
// Obtain an instance of a Jackson Library ObjectNode class
// containing a JSON Schema representation of a CEDAR template
ObjectNode objectNode = ...
// Generate an instance of the JsonArtifactReader class
JsonArtifactReader artifactReader = new JsonArtifactReader();
// Generate a Java representation of the CEDAR template 
TemplateSchemaArtifact templateSchemaArtifact 
  = artifactReader.readTemplateSchemaArtifact(objectNode);
```

The `TemplateSchemaArtifact` contains a full representation of a CEDAR template.

The `JsonArtifactReader` class also provides methods to read CEDAR element, field and instance artifacts.

## Serializing Schema Artifacts

Currently, the following serializations are supported: JSON Schema, YAML, Excel, CSV, and TSV.

The [UBKG adapter](https://github.com/metadatacenter/cedar-adapters/tree/main/ubkg) exports templates to the Unified Biomedical Knowledge Graph.

### Serializing to JSON Schema 

A class called `JsonArtifactRenderer` provides methods to serialize CEDAR schema artifacts to JSON Schema.

Again, the `ObjectNode` class from the Jackson Library is used to represent JSON documents.

For example, we can generate a JSON Schema serialization for a CEDAR template as follows:

```java
// Obtain instance of TemplateSchemaArtifact class
TemplateSchemaArtifact templateSchemaArtifact = ...
// Generate a Jackson Library ObjectNode instance containing a JSON Schema representation of the template
ObjectNode rendering 
  = jsonArtifactRenderer.renderTemplateSchemaArtifact(templateSchemaArtifact);
```

### Serializing to YAML

A class called `YamlSerializer` provides the canonical YAML serialization of every CEDAR artifact
type. It applies the same scalar-style policy used by the servers and by the TypeScript model
library.

For example, we can generate a YAML serialization of a CEDAR template as follows:

```java
// Set to false for a complete representation, true for a condensed representation.
boolean compact = false;
// Quote every open-ended string. CEDAR's closed structural vocabularies remain plain.
boolean fullQuotes = true;
String yaml = YamlSerializer.getYAML(templateSchemaArtifact, compact, fullQuotes);
```

The canonical form deliberately leaves values plain only for `type`, `modelVersion`, `status`,
`version`, `datatype`, `action`, `granularity`, `coarsestGranularity`, `finestGranularity`,
`operator` and `inputTimeFormat`, after checking that
the value belongs to that field's CEDAR-owned vocabulary. IRIs, timestamps, external vocabularies,
and user-authored strings remain quoted. Use `YamlArtifactRenderer` directly only when a
`LinkedHashMap<String, Object>` representation is needed; serializing that map with a generic YAML
writer bypasses this scalar-style policy.

The canonical string can be saved directly or through `YamlSerializer.saveYAML`:

```java
Path outputFile = Path.of("template.yaml");
YamlSerializer.saveYAML(templateSchemaArtifact, compact, fullQuotes, outputFile);
```

### Property IRIs in YAML Instances

A JSON instance maps each child to its property IRI in its `@context`. The YAML form of an instance
leaves those mappings out, because the template states them, and an instance read from YAML takes
them from its template when it is completed. An attribute of an attribute-value field is the
exception. Its name and its property IRI belong to the instance, and no template holds them. So each
attribute states its IRI beside its value under `propertyIri`, the key a template uses for a child's
property IRI, in the full and the compact form alike:

```yaml
children:
  Sample Attribute Value:
    Attribute name 1:
      value: "value 1"
      propertyIri: "https://schema.metadatacenter.org/properties/d6b2e884-9791-4aca-b412-5d7947fed203"
```

The reader puts the IRI back in the `@context` of the instance or element that holds the attribute.
An attribute may omit it, as a draft does before the server assigns one. Only an attribute takes the
key: on an ordinary field value it is refused. The TypeScript model library writes and reads the same
form.

### Unicode field identifiers

Field-instance JSON `@id` and YAML `id` preserve RFC 3987 IRI spelling, including Unicode
separators such as U+00A0. ASCII spaces, controls, invalid Unicode and malformed escapes remain
errors. RDF identity is the original string: a raw Unicode IRI and its percent-encoded spelling
remain distinct.

Use `FieldInstanceArtifact.jsonLdIdIri()` for RDF identity and serialization. The existing
`jsonLdId()` accessor remains a `java.net.URI` compatibility/transport view; it percent-encodes
characters that Java's URI class cannot represent. Do not use that view to rewrite an RDF term.
`ControlledTermFieldInstance.builder().withIriValue(value)` and
`FieldInstanceArtifact.createWithIri(...)` accept exact IRI strings. Builder copies preserve them.
Artifact, element-occurrence, schema and datatype URI APIs retain their existing contracts.

### Serializing Templates to Excel

A class called `ExcelArtifactRenderer` provides methods to serialize CEDAR templates to Excel.

Only top-level fields in templates will be serialized. All nested elements will be ignored.

The [Apache POI](https://poi.apache.org/) library `Workbook` class is used to store the generated Excel representation.

Using the `ExcelArtifactRenderer`, we can generate an Excel serialization of a CEDAR template as follows:

```java
// Pass a CEDAR terminology server endpoint (e.g., https://terminology.metadatacenter.org/bioportal/integrated-search/) with a CEDAR API key
ExcelArtifactRenderer renderer
  = new ExcelArtifactRenderer(terminologyServerIntegratedSearchEndpoint, terminologyServerAPIKey);

// Generate an Apache POI Workbook rendering, starting at column 0 and row 0
Workbook workbook = renderer.render(templateSchemaArtifact, 0, 0);
```

### Serializing Templates to TSV

A utility class is provided that can take the above Excel rendering and generate a TSV from it.

For example, to generate a TSV from the first sheet of the above workbook:

```java
StringBuffer tsvBuffer = SpreadSheetUtil.convertSheetToTsv(workbook.getSheetAt(0));
```

This string buffer can be written to a file as follows:

```java
try (BufferedWriter writer = Files.newBufferedWriter(Path.of("template.tsv"))) {
  writer.write(tsvBuffer.toString());
}
```

### Serializing Templates to CSV

Again, a utility class is provided that can take the above Excel rendering and generate a CSV from it.

For example, to generate a CSV from the first sheet of the above workbook:

```java
StringBuffer csvBuffer = SpreadSheetUtil.convertSheetToCsv(workbook.getSheetAt(0));
```
## Creating Templates

CEDAR templates are represented using the `TemplateSchemaArtifact` class. 
This class provides a complete specification of a CEDAR template. 

A companion builder class can be used to create a template. 

For example, to create a minimal template with a name and description, we can use the library as follows:

<!-- readme-test: compile -->
```java
TemplateSchemaArtifact templateSchemaArtifact = TemplateSchemaArtifact.builder()
  .withName("Study")
  .withDescription("A template describing a study")
  .build();
```

## Creating Elements

CEDAR elements are represented using the `ElementSchemaArtifact` class. 

Again, a companion builder class can be used to create an element. 

For example, to create a minimal element with a name and description, we can use the library as follows:

<!-- readme-test: compile -->
```java
ElementSchemaArtifact elementSchemaArtifact = ElementSchemaArtifact.builder()
  .withName("Address")
  .withDescription("An element describing an address")
  .build();
```

This element can be added as a child to a template as follows:

```java
TemplateSchemaArtifact templateSchemaArtifact = TemplateSchemaArtifact.builder()
  .withName("Study")
  .withDescription("A template describing a study")
  .withElementSchema(elementSchemaArtifact)
  .build();
```

## Creating Fields

The sealed `FieldSchemaArtifact` hierarchy currently contains these field types:

<!-- field-types:start -->
- General inputs: `TextField`, `TextAreaField`, `BooleanField`, `DurationField`, `TemporalField`, `NumericField`,
  `ControlledTermField`, `RadioField`, `CheckboxField`, `ListField`, `LinkField`, `PhoneNumberField`,
  `EmailField`, and `AttributeValueField`.
- Static content: `PageBreakField`, `SectionBreakField`, `ImageField`, `YouTubeField`, and `RichTextField`.
- Identifier-oriented inputs: `RorField`, `OrcidField`, `PfasField`, `RridField`, `PubMedField`,
  `NihGrantIdField`, and `DoiField`.
<!-- field-types:end -->

The sealed `FieldSchemaArtifact` interface represents all of these field types.

Since each field has specific characteristics, a custom builder is provided to construct each field type.

### Creating Text Fields

The `TextField` builder can be used to create a CEDAR text field.

With this class we can create a text field representing a study name with a minimum length of 2 and a maximum length of 10 as follows:

<!-- readme-test: compile -->
```java
TextField textField = TextField.builder().
      withName("Study ID").
      withDescription("Field representing the ID of a study").
      withMinLength(2).
      withMaxLength(10).
      build();
```

This field can be added as a child to a template as follows:

```java
TemplateSchemaArtifact templateSchemaArtifact = TemplateSchemaArtifact.builder()
  .withName("Study")
  .withDescription("A template describing a study")
  .withFieldSchema(textField)
  .build();
```

### Creating Numeric Fields

The `NumericField` builder can be used to create a CEDAR numeric field.

In CEDAR, numeric fields can be one of XML Schema Datatypes decimal, integer, long, byte, short, int, float and double. An enumeration called `XsdNumericDatatype` can be used to specify this type on field creation. Numeric fields also allow the optional specification of minimum and maximum values, and of a default value.

An example numeric field representing the percentage of a treatment completed and with a default of 0% could be created as follows:

<!-- readme-test: compile -->
```java
    NumericField numericField = NumericField.builder().
      withName("Treatment Completed %").
      withDescription("Please enter the percentage of the treatment that has been completed").
      withNumericType(XsdNumericDatatype.INT).
      withMinValue(0).
      withMaxValue(100).
      withDefaultValue(0).
      build();
```

### Creating Boolean Fields

A Boolean answer is a native `true` or `false`. Use `booleanValue()` to read it. A completed blank has
`@type` set to `xsd:boolean` and `@value` set to null. Completing an existing record leaves blanks unanswered
even when the field has a default. TSV exports write `false` for a negative default and leave an unset cell empty.

<!-- readme-test: compile -->
```java
    BooleanField frozen = BooleanField.builder().withName("Frozen").withDefaultValue(false).build();
    BooleanFieldInstance no = BooleanFieldInstance.builder().withValue(false).build();
    BooleanFieldInstance blank = BooleanFieldInstance.builder().build();
```

### Creating Duration Fields

A duration stores one `xsd:duration` literal. This example accepts nonnegative amounts expressible in whole hours and minutes. Both `PT90M` and `PT1H30M` qualify and retain their spelling.

<!-- readme-test: compile -->
```java
    DurationField duration = DurationField.builder()
      .withName("Procedure duration")
      .withMinValue("PT0S")
      .withCoarsestGranularity(TemporalGranularity.HOUR)
      .withFinestGranularity(TemporalGranularity.MINUTE)
      .withDefaultValue("PT90M")
      .build();
```

### Creating Temporal Fields

Use `withTemporalRules` for precision and time-zone rules stored with the constraints. The individual presentation setters below preserve the legacy field format. Clock format stays on the field.

The `TemporalField` builder can be used to create a CEDAR temporal field.

In CEDAR, temporal fields can represent a time value, a date value, and a datetime value. The `XsdTemporalDatatype` enumeration specifies this type when creating a temporal field. Similarly, the desired granularity and whether a 12- or 24-hour presentation is desired can optionally be specified; an enumeration called `TemporalGranularity` can be used to specify the format, and an enumeration called `InputTimeFormat` for the latter. Finally, a temporal field may optionally be configured to display time zone information.

An example temporal field representing the time of a patient visit recorded with the accuracy of minutes and presented in 24-hour format with time zone information displayed could be created as follows:

<!-- readme-test: compile -->
```java
    TemporalField temporalField = TemporalField.builder().
      withName("Patient Visit Time").
      withTemporalType(XsdTemporalDatatype.DATETIME).
      withTemporalGranularity(TemporalGranularity.MINUTE).
      withInputTimeFormat(InputTimeFormat.TWENTY_FOUR_HOUR).
      withTimeZoneEnabled(true).
      build();
```

### Creating Controlled Term Fields

The `ControlledTermField` builder can be used to create a CEDAR controlled-term field.

For YAML, use `withOntologyValueConstraint` for an ontology, `withBranchValueConstraint` for a
branch and `withClassValueConstraint` for an individual term. Use `ValueType.VALUE` for a listed
answer and `ValueType.ONTOLOGY_CLASS` for a vocabulary term. The source string
can be identical in both cases. The YAML writer uses `type: term` for both.
Only a vocabulary term has `vocabulary: {acronym: CL, system: bioportal}`. A list may provide `source`
as provenance. Its default is `CEDAR`. A stored Value with a vocabulary identity,
system or release needs review before YAML export. Keep `valueSets` absent or empty.

`vocabulary.iri` identifies the vocabulary, `vocabulary.serviceUri` is the ontology
service address and `vocabulary.version` selects a release. An answer in YAML states where its
term came from under the same keys, `system`, `iri` and `version`, which JSON writes as
`sourceSystem`, `sourceIri` and `sourceVersion`. An artifact keeps its own `version`.
Temporal and duration granularities use `fractional-second` in YAML and `decimalSecond` in JSON.

The following field combines ontology, branch and term constraints.

<!-- readme-test: compile -->
```java
    String name = "Disease";
    String description = "Please enter a disease";

    String ontologyAcronym = "DOID";
    String ontologyName = "Human Disease Ontology";
    URI branchUri = URI.create("http://purl.bioontology.org/ontology/SNOMEDCT/64572001");

    String branchAcronym = "SNOMEDCT";
    String branchName = "Disease";
    String branchSource = "SNOMEDCT";

    URI classUri = URI.create("http://purl.bioontology.org/ontology/LNC/LA19711-3");
    String classSource = "LOINC";
    String classLabel= "Human";
    String classPrefLabel = "Human";
    ValueType classValueType = ValueType.ONTOLOGY_CLASS;

    URI localTerm = URI.create("urn:example:disease:other");

    ControlledTermField controlledTermField = ControlledTermField.builder().
      withName("Disease").
      withOntologyValueConstraint(ontologyAcronym, ontologyName).
      withBranchValueConstraint(branchUri, branchSource, branchAcronym, branchName, 3).
      withClassValueConstraint(classUri, classSource, classLabel, classPrefLabel, classValueType).
      withClassValueConstraint(localTerm, "CEDAR", "Other", "Other", ValueType.VALUE).
      build();
```

### Creating Radio Fields

The `RadioField` builder can be used to create a CEDAR radio field.

A list of options can be supplied when creating a radio field. Whether an option is selected by default can also be indicated.

For example, we can create a radio field representing a question with options Yes/No/Maybe, with Maybe selected by default as follows:

<!-- readme-test: compile -->
```java
    RadioField radioField = RadioField.builder().
      withName("Covid-19 Status").
      withDescription("Have you had Covid-19?").
      withOption("Yes").
      withOption("No").
      withOption("Maybe", true).
      build();
```

### Creating List Fields

The `ListField` builder can be used to create a CEDAR list field.

A list of options can be supplied when creating a list field. Whether an option is selected by default can also be indicated.

Using this class, we can create a list field representing a question with options Moderna/Pfizer/None, with None selected by default as follows:

<!-- readme-test: compile -->
```java
    ListField listField = ListField.builder().
      withName("Covid-19 Vaccine").
      withDescription("Which vaccine provider did you use?").
      withOption("Moderna").
      withOption("Pfizer").
      withOption("None", true).
      build();
```

### Creating Checkbox Fields

The `CheckboxField` builder can be used to create a CEDAR checkbox field.

When creating a checkbox field, a list of options can be supplied. Whether an option is selected by default can also be indicated.

For example, we can create a checkbox field representing a question with options Yes/No/Don't Know, with Don't Know selected by default as follows:

<!-- readme-test: compile -->
```java
    CheckboxField checkboxField = CheckboxField.builder().
      withName("DTAP Status").
      withDescription("Are you up-to-date on your DTAP vaccination?").
      withOption("Yes").
      withOption("No").
      withOption("Don't Know", true).
      build();
```

### Creating Link Fields

The `LinkField` builder can be used to create a CEDAR link field.

Using this class, we can create a link field as follows:

<!-- readme-test: compile -->
```java
    LinkField linkField = LinkField.builder().
      withName("Institution Home Page").
      withDescription("Please enter your institution's home page").
      withDefaultValue(URI.create("https://stanford.edu")).
      build();
```

A default value can be specified using the `withDefaultValue` builder method. This method must be supplied with the URI of the default value.

### Creating Phone Number Fields

The `PhoneNumberField` builder can be used to create a CEDAR phone number field.

Using this class, we can create a phone number field as follows:

<!-- readme-test: compile -->
```java
    PhoneNumberField phoneNumberField = PhoneNumberField.builder().
      withName("Phone Number").
      withDescription("Please enter your phone number").
      build();
```

### Creating Email Fields

The `EmailField` builder can be used to create a CEDAR email field.

Using this class, we can create an email field as follows:

<!-- readme-test: compile -->
```java
    EmailField emailField = EmailField.builder().
      withName("Email Address").
      withDescription("Please enter your email address").
      build();
```

### Creating Text Area Fields

The `TextAreaField` builder can be used to create a CEDAR text-area field.

For example, to create a text area field representing a study description with a minimum length of 20 and a maximum length of 10000 we can do the following:

<!-- readme-test: compile -->
```java
TextAreaField textAreaField = TextAreaField.builder().
      withName("Study Description").
      withDescription("Field representing the description of a study").
      withMinLength(20).
      withMaxLength(1000).
      build();
```

### Creating Attribute-Value Fields

The `AttributeValueField` builder can be used to create a CEDAR attribute-value field.

Using this class, we can create an attribute-value field as follows:

<!-- readme-test: compile -->
```java
AttributeValueField attributeValueField = AttributeValueField.builder().
      withName("Additional Patient Characteristics").
      build();
```

### Creating Section Break Fields

The `SectionBreakField` builder can be used to create a CEDAR section-break field.

Using this class, we can create a section break field as follows:

<!-- readme-test: compile -->
```java
SectionBreakField sectionBreakField = SectionBreakField.builder().
      withName("Patient Details Section").
      withContent("This section of the form contains details about a patient").
      build();
```

### Creating Image Fields

The `ImageField` builder can be used to create a CEDAR image field.

Using this class, we can create an image field as follows:

<!-- readme-test: compile -->
```java
ImageField imageField = ImageField.builder().
      withName("Patient Picture").
      withContent("https://example.org/patient.png").
      build();
```

### Creating YouTube Fields

The `YouTubeField` builder can be used to create a CEDAR YouTube field.

Using this class, we can create a YouTube field as follows:

<!-- readme-test: compile -->
```java
YouTubeField youTubeField = YouTubeField.builder().
      withName("Patient Video").
      withContent("link to video").
      build();
```

### Creating Rich Text Fields

The `RichTextField` builder can be used to create a CEDAR rich-text field.

Using this class, we can create a rich text field as follows:

<!-- readme-test: compile -->
```java
RichTextField richTextField = RichTextField.builder().
      withName("Patient Video").
      withContent("<http> ....").
      build();
```

## Generating Excel, TSV, and YAML Serializations of CEDAR Templates

To generate an Excel spreadsheet from a CEDAR template stored in a file:

```
    mvn exec:java@template2excel 
      -Dexec.args="-f <input_template_filename> 
                   -e <output_Excel_filename> 
                   -s https://terminology.metadatacenter.org/bioportal/integrated-search/ 
                   -k <CEDAR API key>"
```

To generate an Excel spreadsheet from a CEDAR template stored on the main CEDAR system:

```
    mvn exec:java@template2excel 
      -Dexec.args="-i <template_iri> 
                   -e <output_Excel_filename> 
                   -s https://terminology.metadatacenter.org/bioportal/integrated-search/ 
                   -r https://resource.metadatacenter.org/templates/ 
                   -k <CEDAR API key>"
```

e.g.,

```
    mvn exec:java@template2excel 
      -Dexec.args="-i https://repo.metadatacenter.org/templates/22bc762a-5020-419d-b170-24253ed9e8d9 
                   -e Sample.xlsx 
                   -s https://terminology.metadatacenter.org/bioportal/integrated-search/ 
                   -r https://resource.metadatacenter.org/templates/ 
                   -k <CEDAR API key>"
```

This will retrieve a JSON Schema-based template from CEDAR and convert it into an Excel file.

To generate a TSV file from a CEDAR template stored in a file:

    mvn exec:java@template2tsv
      -Dexec.args="-f <input_template_filename> 
                   -t <output_TSV_filename> 
                   -s https://terminology.metadatacenter.org/bioportal/integrated-search/ 
                   -k <CEDAR API key>"

To generate a TSV file from a CEDAR template stored on the main CEDAR system:

```
    mvn exec:java@template2tsv 
      -Dexec.args="-i <artifact_iri> 
                   -t <output_TSV_filename> 
                   -s https://terminology.metadatacenter.org/bioportal/integrated-search/ 
                   -r https://resource.metadatacenter.org/templates/ 
                   -k <CEDAR API key>"
```

### Converting Artifacts Between JSON and YAML

The artifact convertor reads a CEDAR artifact and writes it out again in either serialization.
The input and output formats are chosen independently: `-jif` or `-yif` selects the format the
artifact is read in, and `-jof` or `-yof` the format it is written in. All four combinations are
accepted, so the tool converts in either direction and can also normalize an artifact into the
canonical form of its own format.

To generate a YAML file from a JSON Schema template stored in a file:

    mvn exec:java@artifact-convertor 
      -Dexec.args="-tsf <input_artifact_filename> -jif -yof -f <output_filename>"

If the optional -cy argument is present then a compact YAML rendering of the artifact is generated; otherwise the full form is produced.
Compact YAML omits the model version, so a compact file must be read back with `-cy` as well.

If the `-f` option is omitted the YAML is written to the console.

Other file-based options are `-esf` for element schema artifacts, `-fsf` for field schema artifacts, and `-tif` for template instance artifacts.

To convert a YAML template back into JSON Schema, exchange the two format options:

    mvn exec:java@artifact-convertor
      -Dexec.args="-tsf <input_YAML_filename> -yif -jof -f <output_JSON_filename>"

To generate a YAML file from a CEDAR template stored on the main CEDAR system:

    mvn exec:java@artifact-convertor
      -Dexec.args="-tsi <artifact_iri>
                   -jif
                   -yof
                   -f <output_YAML_filename>
                   -r https://resource.metadatacenter.org
                   -k <CEDAR API key>"

Other IRI-based options are `-esi` for element schema artifacts, `-fsi` for field schema artifacts, and `-tii` for template instance artifacts.

For an artifact named by IRI, the input format also selects the `Accept` media type of the
request, and the Resource Server negotiates its response accordingly. Passing `-yif` therefore
retrieves the artifact as YAML rather than converting a JSON response locally.

If the `-f` option is omitted the output is written to the console.

### Expanded (Fully Materialized) YAML

By default YAML lists individual terms explicitly and keeps ontologies and branches as
references. Writing these references requires no terminology server.

Passing a terminology integrated-search endpoint with `-t`, together with an API key with `-k`,
produces the **fully materialized** form instead. Each controlled-term constraint is expanded
inline into the full set of terms it resolves to, every term with its IRI and label, fetched
from the terminology server:

    mvn exec:java@artifact-convertor
      -Dexec.args="-tsi <artifact_iri>
                   -jif
                   -yof
                   -f <output_YAML_filename>
                   -r https://resource.metadatacenter.org
                   -t https://terminology.metadatacenter.org/bioportal/integrated-search/
                   -k <CEDAR API key>"

This is orthogonal to `-cy`. The `-t` option controls whether the terms are expanded, and `-cy`
controls whether the surrounding structure is compact. Omit `-cy`, as above, for the full
expanded form.

**Warning: the materialized form can produce very large files.** A field bound to a whole
ontology, or to a broad branch, materializes into every term beneath it, often thousands and
sometimes hundreds of thousands. Each such field in the template expands independently, so a
template that is a few kilobytes as references can become tens or hundreds of megabytes once
materialized. It also makes a network call per constraint, so it is slower. Materialize only
when you need the terms inline, and prefer narrow branches to whole ontologies.

To normalize a JSON Schema file from a CEDAR template stored in a file:

    mvn exec:java@artifact-convertor
      -Dexec.args="-tsf <input_artifact_filename> -jif -jof -f <output_filename>"

This will read a JSON-Schema-based template, render it as JSON Schema again, and write it into a file.


## Annotation maps

Annotation predicates must be absolute IRIs. A bare prefix and local name such as
`rdfs:comment` is ambiguous without a prefix declaration. Use its full IRI instead.
A nonempty annotation map requires `"_annotations": "@nest"` in the same object's JSON-LD
context. Writers regenerate the term from the annotations. Readers accept older documents
without it so an editor can correct them.

In YAML, all artifacts — including definitions, template instances, element occurrences,
and standalone element instances — use `annotations`. Each entry maps a predicate IRI to a
single `id` or `value`. A template must permit the annotation and context entries before an
annotated occurrence can be saved.

## Exporting Instance RDF

`RdfArtifactRenderer` accepts an instance and its template (or element schema). It completes sparse
instance context/type information through the JSON renderer, then converts with Titanium JSON-LD.

```java
RdfArtifactRenderer rdf = new RdfArtifactRenderer();
String nquads = rdf.renderNQuads(templateSchemaArtifact, templateInstanceArtifact);
String turtle = rdf.renderTurtle(templateSchemaArtifact, templateInstanceArtifact);
```

For a standalone JSON-LD processor, use `RdfConverter.prepare(instanceJson, templateJson)`
before expansion. A CEDAR field name containing a slash or a colon can require a local
alias even when its context declares the correct property IRI. The prepared copy preserves
that IRI. To export only annotations on schema definitions, pass
`RdfConverter.schemaAnnotationGraph(schemaJson)` to `RdfConverter.toNQuads` or `toTurtle`.

Both methods return text and leave the models unchanged. IRIs and string-valued typed literals keep
their exact spelling; native JSON numbers use JSON-LD numeric serialization. No remote contexts are
fetched and no identifiers are minted. Empty fields state no triples. Attribute-name lists are
structural; their named values supply the RDF statements. Malformed or unmapped populated values
raise `IllegalArgumentException` instead of being omitted.

Turtle currently uses the N-Triples subset of Turtle. It refuses named graphs, which N-Quads can
preserve. An entirely empty instance produces an empty string. RDF export does not promise reverse
reconstruction of CEDAR field order, empty fields or attribute-group membership.

## Building the Library

To build the code in this repository you must have the following items installed:

+ [Java 21](https://adoptium.net/temurin/releases/?version=21)
+ [Git](https://git-scm.com/)
+ Apache [Maven](https://maven.apache.org/) (or the bundled `./mvnw` wrapper)

First build the [CEDAR parent project](https://github.com/metadatacenter/cedar-parent) and the [CEDAR Model Library](https://github.com/metadatacenter/cedar-model-library).

Get a copy of the latest code:

```bash
git clone https://github.com/metadatacenter/cedar-artifact-library.git
cd cedar-artifact-library
./mvnw clean install
```

From a configured CEDAR workspace, `cedarcli build libraries` (or `cedarcli build java`) builds
this repository in dependency order. See the
[CEDAR backend runbook](https://github.com/metadatacenter/cedar-development/blob/develop/ops/BACKEND-RUNBOOK.md)
for full build and test details.
