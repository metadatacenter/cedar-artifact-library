package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.*;
import org.metadatacenter.artifacts.model.core.fields.*;
import org.metadatacenter.artifacts.model.core.fields.constraints.*;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBinding;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.*;

/** Independent feature expectations plus live fixture verification; TS consumes these exact outputs. */
public class FieldConcordanceMatrixTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final JsonArtifactRenderer JSON = new JsonArtifactRenderer();
  private static final Path FIXTURE = Path.of("src/test/resources/concordance/field-matrix.json");
  private static final List<String> FEATURES = List.of("baseline", "identifier", "language", "annotations", "labels",
    "version", "published", "derivedFrom", "previousVersion", "provenance", "allMetadata", "schemaText");

  /**
   * The keys that say where a controlled-term constraint's terms come from: `iri`, the source's
   * canonical identity; `sourceSystem`, the system that serves it; and `version`, the snapshot it is
   * pinned to, which is absent or the string "latest" for the newest one. Each kind of constraint has
   * a cell carrying all three with the full version. Each library reads and writes these keys through
   * one routine that every kind shares, so the other forms a version can take are varied on the
   * ontology constraint alone. Those cells carry `iri` and `sourceSystem` too.
   */
  private static final List<String> SOURCE_KINDS = List.of("ontology", "class", "branch", "localAcronym");
  private static final List<String> VERSION_FORMS = List.of("absent", "id", "id-effectiveDate", "id-declaredVersion");
  private static final URI SOURCE_IRI = URI.create("http://purl.obolibrary.org/obo/doid.owl");
  private static final URI LOCAL_SOURCE_IRI = URI.create("https://example.org/vocabularies/local");
  private static final String SOURCE_SYSTEM = "bioportal";
  private static final String VERSION_ID = "e1dc041e5f2a";
  private static final String VERSION_EFFECTIVE_DATE = "2026-07-01";
  private static final String VERSION_DECLARED_VERSION = "2026-06-30";

  private static LinkedHashMap<String, Supplier<FieldSchemaArtifactBuilder<?>>> types() {
    var types = new LinkedHashMap<String, Supplier<FieldSchemaArtifactBuilder<?>>>();
    types.put("text", TextField::builder);
    types.put("textarea", TextAreaField::builder);
    types.put("phone", PhoneNumberField::builder);
    types.put("email", EmailField::builder);
    types.put("numeric", () -> NumericField.builder().withNumericType(XsdNumericDatatype.DECIMAL));
    types.put("temporal", () -> TemporalField.builder().withTemporalRules(
      new org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.TemporalRules(
        XsdTemporalDatatype.DATE, Optional.of(TemporalGranularity.DAY), Optional.empty())));
    types.put("radio", RadioField::builder);
    types.put("checkbox", CheckboxField::builder);
    types.put("singleList", ListField::builder);
    types.put("multipleList", () -> ListField.builder().withMultipleChoice(true));
    types.put("attributeValue", AttributeValueField::builder);
    types.put("controlledTerm", ControlledTermField::builder);
    types.put("link", LinkField::builder);
    types.put("ror", RorField::builder);
    types.put("orcid", OrcidField::builder);
    types.put("pfas", PfasField::builder);
    types.put("rrid", RridField::builder);
    types.put("pubmed", PubMedField::builder);
    types.put("nihGrant", NihGrantIdField::builder);
    types.put("doi", DoiField::builder);
    types.put("image", ImageField::builder);
    types.put("youtube", YouTubeField::builder);
    types.put("richText", RichTextField::builder);
    types.put("sectionBreak", SectionBreakField::builder);
    types.put("pageBreak", PageBreakField::builder);
    types.put("duration", DurationField::builder);
    types.put("boolean", BooleanField::builder);
    return types;
  }

  /**
   * The settings a field type has beyond the metadata every field shares, each one a case of its own:
   * its value constraints, its rendering, and the deployment flags a dynamic field carries. The
   * paragraph lengths had a Java fixture and a TypeScript conformance test of their own; they are
   * the length rows here.
   */
  private static List<String> settings(FieldSchemaArtifactBuilder<?> b) {
    List<String> settings = new ArrayList<>();
    if (b instanceof TextField.TextFieldBuilder || b instanceof TextAreaField.TextAreaFieldBuilder
        || b instanceof EmailField.EmailFieldBuilder || b instanceof PhoneNumberField.PhoneNumberFieldBuilder)
      settings.addAll(List.of("length-none", "length-zero", "length-min", "length-max", "length-both"));
    if (b instanceof TextField.TextFieldBuilder) settings.add("regex");
    if (b instanceof NumericField.NumericFieldBuilder) settings.addAll(List.of("numericBounds", "decimalPlaces", "unit"));
    if (b instanceof DurationDefaultableFieldBuilder) settings.add("durationRange");
    if (b instanceof TemporalField.TemporalFieldBuilder) settings.add("timePrecision");
    if (b instanceof RadioField.RadioFieldBuilder || b instanceof CheckboxField.CheckboxFieldBuilder
        || b instanceof ListField.ListFieldBuilder) settings.add("options");
    if (b instanceof ControlledTermField.ControlledTermFieldBuilder) {
      settings.addAll(List.of("ontology", "class", "branch", "localTerm", "actions"));
      for (String kind : SOURCE_KINDS) settings.add(kind + "-version-full");
      for (String form : VERSION_FORMS) settings.add("ontology-version-" + form);
    }
    if (isDynamic(b)) {
      // An attribute-value field carries no value constraints, and its builder takes the two flags
      // that would be kept there and does nothing with them.
      if (!(b instanceof AttributeValueField.AttributeValueFieldBuilder)) settings.addAll(List.of("required", "recommended"));
      settings.addAll(List.of("hidden", "continuePreviousLine"));
      if (b instanceof TextField.TextFieldBuilder || b instanceof ControlledTermField.ControlledTermFieldBuilder)
        settings.add("valueRecommendation");
    }
    return settings;
  }

  /** Whether the builder makes a field that takes a value, which is what has line placement. */
  private static boolean isDynamic(FieldSchemaArtifactBuilder<?> b) {
    try {
      b.getClass().getMethod("withContinuePreviousLine", boolean.class);
      return true;
    } catch (NoSuchMethodException staticField) {
      return false;
    }
  }

  /** A dynamic builder's setter that no common type declares, by name. */
  private static void set(FieldSchemaArtifactBuilder<?> b, String setter) {
    try {
      b.getClass().getMethod(setter, boolean.class).invoke(b, true);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(setter, e);
    }
  }

  private static boolean has(String feature, String name) {
    return feature.equals(name) || feature.equals("allMetadata") && !name.equals("published") && !name.equals("schemaText");
  }

  /**
   * An attribute-value field with a display setting its builder refuses. The validator refuses it too,
   * but a stored one can still be read and written, and both libraries must do that alike.
   */
  private static FieldSchemaArtifact storedAttributeValue(Supplier<FieldSchemaArtifactBuilder<?>> factory, String setting) {
    ObjectNode json = JSON.renderFieldSchemaArtifact(build(factory, "baseline"));
    ((ObjectNode) json.at("/items/_ui")).put(setting, true);
    return new JsonArtifactReader().readFieldSchemaArtifact(json);
  }

  private static FieldSchemaArtifact build(Supplier<FieldSchemaArtifactBuilder<?>> factory, String feature) {
    return build(factory, feature, false);
  }

  private static FieldSchemaArtifact build(Supplier<FieldSchemaArtifactBuilder<?>> factory, String feature, boolean nested) {
    if (factory.get() instanceof AttributeValueField.AttributeValueFieldBuilder && Set.of("hidden", "continuePreviousLine").contains(feature))
      return storedAttributeValue(factory, feature);
    var b = factory.get().withName("Field").withDescription(feature.equals("emptyDescription") ? "" : "Field help")
      .withJsonLdId(URI.create("https://example.org/fields/field"));
    if (nested && isDynamic(b) && !(b instanceof AttributeValueField.AttributeValueFieldBuilder))
      b.withPropertyUri(URI.create("https://example.org/properties/property-key"));
    if (has(feature, "identifier")) b.withIdentifier("ID-42");
    if (has(feature, "language")) b.withLanguage("fr");
    if (has(feature, "annotations")) b.withAnnotations(Annotations.builder()
      .withLiteralAnnotation("https://example.org/note", "Résumé – preserved")
      .withIriAnnotation("https://example.org/terms/reference", URI.create("https://example.org/reference")).build());
    if (has(feature, "labels")) b.withPreferredLabel("Preferred").withAlternateLabels(List.of("Alternate", "Autre"));
    if (feature.equals("alternateLabel")) b.withAlternateLabels(List.of("Alternate"));
    if (has(feature, "version")) b.withVersion(Version.fromString("2.3.4")).withStatus(Status.DRAFT);
    if (feature.equals("published")) b.withVersion(Version.fromString("2.3.4")).withStatus(Status.PUBLISHED);
    if (has(feature, "derivedFrom")) b.withDerivedFrom(URI.create("https://example.org/fields/source"));
    if (has(feature, "previousVersion")) b.withPreviousVersion(URI.create("https://example.org/fields/previous"));
    if (has(feature, "provenance")) b.withCreatedBy(URI.create("https://example.org/users/creator"))
      .withModifiedBy(URI.create("https://example.org/users/editor"))
      .withCreatedOn(OffsetDateTime.parse("2026-01-01T01:02:03Z"))
      .withLastUpdatedOn(OffsetDateTime.parse("2026-02-01T04:05:06Z"));
    // Only the description: `title` is derived from the name, so a custom one does not survive a
    // round trip and DerivedTitleTest is where that is asserted.
    if (feature.equals("schemaText")) b.withInternalDescription("Custom schema description");
    if (feature.equals("default")) {
      if (b instanceof LiteralDefaultableFieldBuilder d) d.withDefaultValue("Example");
      else if (b instanceof IriDefaultableFieldBuilder d) d.withDefaultValue(URI.create("https://example.org/value"));
      else if (b instanceof NumericDefaultableFieldBuilder d) d.withDefaultValue(0);
      else if (b instanceof BooleanDefaultableFieldBuilder d) d.withDefaultValue(false);
      else if (b instanceof DurationDefaultableFieldBuilder d) d.withDefaultValue("PT90M");
      else if (b instanceof TemporalDefaultableFieldBuilder d) d.withDefaultValue("2026-09-09");
      else if (b instanceof ControlledTermDefaultableFieldBuilder d) d.withDefaultValue(URI.create("https://example.org/term"), "Term");
      else throw new IllegalArgumentException("Unsupported default");
    }
    if (feature.startsWith("length-")) {
      Integer min = feature.equals("length-zero") ? Integer.valueOf(0)
        : feature.equals("length-min") || feature.equals("length-both") ? Integer.valueOf(20) : null;
      Integer max = feature.equals("length-zero") ? Integer.valueOf(0)
        : feature.equals("length-max") || feature.equals("length-both") ? Integer.valueOf(500) : null;
      if (b instanceof TextField.TextFieldBuilder t) {
        if (min != null) t.withMinLength(min);
        if (max != null) t.withMaxLength(max);
      } else if (b instanceof TextAreaField.TextAreaFieldBuilder t) {
        if (min != null) t.withMinLength(min);
        if (max != null) t.withMaxLength(max);
      } else if (b instanceof EmailField.EmailFieldBuilder t) {
        if (min != null) t.withMinLength(min);
        if (max != null) t.withMaxLength(max);
      } else if (b instanceof PhoneNumberField.PhoneNumberFieldBuilder t) {
        if (min != null) t.withMinLength(min);
        if (max != null) t.withMaxLength(max);
      }
    }
    if (feature.equals("regex")) ((TextField.TextFieldBuilder) b).withRegex("^[A-Z]+$");
    if (feature.equals("numericBounds")) ((NumericField.NumericFieldBuilder) b).withMinValue(1).withMaxValue(10.5);
    if (feature.equals("decimalPlaces")) ((NumericField.NumericFieldBuilder) b).withDecimalPlaces(2);
    if (feature.equals("unit")) ((NumericField.NumericFieldBuilder) b).withUnitOfMeasure("mg");
    if (feature.equals("durationRange")) ((DurationField.DurationFieldBuilder)b).withMinValue("PT0S")
      .withMaxValue("P2D").withCoarsestGranularity(TemporalGranularity.HOUR).withFinestGranularity(TemporalGranularity.MINUTE);
    if (feature.equals("timePrecision")) ((TemporalField.TemporalFieldBuilder) b).withTemporalRules(
      new org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.TemporalRules(
        XsdTemporalDatatype.DATETIME, Optional.of(TemporalGranularity.SECOND), Optional.of(true)))
      .withInputTimeFormat(InputTimeFormat.TWENTY_FOUR_HOUR);
    if (feature.equals("options")) {
      if (b instanceof RadioField.RadioFieldBuilder r) r.withOption("First", true).withOption("Second", false);
      else if (b instanceof CheckboxField.CheckboxFieldBuilder c) c.withOption("First", true).withOption("Second", false);
      else if (b instanceof ListField.ListFieldBuilder l) l.withOption("First", true).withOption("Second", false);
    }
    if (b instanceof ControlledTermField.ControlledTermFieldBuilder ct) {
      if (feature.equals("ontology")) ct.withOntologyValueConstraint("DOID", "Disease Ontology");
      if (feature.equals("class")) ct.withClassValueConstraint(URI.create("http://purl.obolibrary.org/obo/DOID_530"), "DOID",
        "eyelid disease", "eyelid disease", ValueType.ONTOLOGY_CLASS);
      if (feature.equals("branch")) ct.withBranchValueConstraint(URI.create("http://purl.obolibrary.org/obo/DOID_4"), "DOID",
        "DOID", "disease", 3);
      if (feature.equals("localTerm")) ct.withClassValueConstraint(URI.create("https://example.org/terms/red"),
        "LOCAL", "Red", "Red", ValueType.VALUE);
      if (feature.equals("actions")) ct.withOntologyValueConstraint("DOID", "Disease Ontology")
        .withValueConstraintsAction(URI.create("http://purl.obolibrary.org/obo/DOID_530"), "DOID", ValueType.ONTOLOGY_CLASS,
          ValueConstraintsActionType.MOVE, URI.create("https://data.bioontology.org/ontologies/DOID"), 0);
    }
    if (feature.equals("required")) b.withRequiredValue(true);
    if (feature.equals("recommended")) b.withRecommendedValue(true);
    if (feature.equals("hidden")) b.withHidden(true);
    if (feature.equals("continuePreviousLine")) set(b, "withContinuePreviousLine");
    if (feature.equals("valueRecommendation")) set(b, "withValueRecommendationEnabled");
    if (feature.startsWith("size-")) {
      Integer width = feature.contains("width") ? 320 : null;
      Integer height = feature.contains("height") ? 180 : null;
      if (b instanceof ImageField.ImageFieldBuilder i) {
        if (width != null) i.withWidth(width);
        if (height != null) i.withHeight(height);
      } else if (b instanceof YouTubeField.YouTubeFieldBuilder y) {
        if (width != null) y.withWidth(width);
        if (height != null) y.withHeight(height);
      } else throw new IllegalArgumentException("Unsupported dimensions");
    }
    FieldSchemaArtifact field = b.build();
    return feature.contains("-version-") ? sourced((ControlledTermField) field, feature) : field;
  }

  /** The constraint kind a source-explicit feature names, and the form its version takes. */
  private static String sourceKind(String feature) { return feature.substring(0, feature.indexOf("-version-")); }
  private static String versionForm(String feature) { return feature.substring(feature.indexOf("-version-") + 9); }

  private static Optional<VersionSpec> version(String form) {
    return switch (form) {
      case "absent" -> Optional.empty();
      case "id" -> Optional.of(new VersionSpec(VERSION_ID, Optional.empty(), Optional.empty()));
      case "id-effectiveDate" -> Optional.of(new VersionSpec(VERSION_ID, Optional.of(VERSION_EFFECTIVE_DATE), Optional.empty()));
      case "id-declaredVersion" -> Optional.of(new VersionSpec(VERSION_ID, Optional.empty(), Optional.of(VERSION_DECLARED_VERSION)));
      case "full" -> Optional.of(new VersionSpec(VERSION_ID, Optional.of(VERSION_EFFECTIVE_DATE), Optional.of(VERSION_DECLARED_VERSION)));
      default -> throw new IllegalArgumentException(form);
    };
  }

  /**
   * The field with one constraint of the feature's kind carrying the source-explicit keys. The field
   * builder takes a constraint built in advance only for an ontology, so the field is assembled with
   * its constraints in place of the empty ones the builder gave it.
   */
  private static ControlledTermField sourced(ControlledTermField f, String feature) {
    Optional<URI> iri = Optional.of(sourceKind(feature).equals("localAcronym") ? LOCAL_SOURCE_IRI : SOURCE_IRI);
    Optional<String> sourceSystem = Optional.of(SOURCE_SYSTEM);
    Optional<VersionSpec> version = version(versionForm(feature));
    var constraints = ControlledTermValueConstraints.builder();
    switch (sourceKind(feature)) {
      case "ontology" -> constraints.withOntologyValueConstraint(new OntologyValueConstraint(
        Optional.empty(), "DOID", "Disease Ontology", Optional.empty(), iri,
        sourceSystem, version));
      case "class" -> constraints.withClassValueConstraint(new ClassValueConstraint(
        URI.create("http://purl.obolibrary.org/obo/DOID_530"), "DOID", "eyelid disease", "eyelid disease",
        ValueType.ONTOLOGY_CLASS, iri, sourceSystem, version));
      case "branch" -> constraints.withBranchValueConstraint(new BranchValueConstraint(
        URI.create("http://purl.obolibrary.org/obo/DOID_4"), "DOID", "DOID", "disease", 3, iri, sourceSystem, version));
      case "localAcronym" -> constraints.withClassValueConstraint(new ClassValueConstraint(
        URI.create("https://example.org/terms/red"), "LOCAL", "Red", "Red", ValueType.ONTOLOGY_CLASS, iri, sourceSystem, version));
      default -> throw new IllegalArgumentException(feature);
    }
    return ControlledTermField.create(f.internalName(), f.internalDescription(), f.jsonLdContext(), f.jsonLdTypes(),
      f.jsonLdId(), f.name(), f.description(), f.identifier(), f.version(), f.status(), f.previousVersion(),
      f.derivedFrom(), f.isMultiple(), f.minItems(), f.maxItems(), f.propertyUri(), f.createdBy(), f.modifiedBy(),
      f.createdOn(), f.lastUpdatedOn(), f.preferredLabel(), f.alternateLabels(), f.language(), f.fieldUi(),
      Optional.of(constraints.build()), f.annotations());
  }

  private static JsonNode definition(JsonNode json) { return json.has("items") ? json.get("items") : json; }

  /**
   * The document as JSON says it, whatever number types the model held. A bound the reader holds as a
   * long or a decimal is written as the same text as one held as an int, and only the text reaches
   * anyone, so documents are compared as their text reads back.
   */
  private static JsonNode normal(JsonNode json) {
    try {
      return MAPPER.readTree(MAPPER.writeValueAsString(json));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
  private static void expect(JsonNode json, String pointer, String expected) {
    assertEquals(expected, json.at(pointer).asText(), pointer);
  }

  /** Expected values come from the test contract, never from another renderer's output. */
  private static void assertFeature(JsonNode json, String feature) {
    try {
      assertFeatureOf(json, feature);
    } catch (AssertionError e) {
      throw new AssertionError(feature + ": " + e.getMessage() + " in " + json.path("_ui").path("inputType").asText()
        + " " + json.path("_valueConstraints") + " " + json.path("_ui"), e);
    }
  }

  private static void assertFeatureOf(JsonNode json, String feature) {
    expect(json, "/schema:name", "Field");
    expect(json, "/schema:description", feature.equals("emptyDescription") ? "" : "Field help");
    expect(json, "/@id", "https://example.org/fields/field");
    if (has(feature, "identifier")) expect(json, "/schema:identifier", "ID-42");
    if (has(feature, "language")) expect(json, "/@context/@language", "fr");
    if (has(feature, "annotations")) {
      expect(json, "/_annotations/https:~1~1example.org~1note/@value", "Résumé – preserved");
      expect(json, "/_annotations/https:~1~1example.org~1terms~1reference/@id", "https://example.org/reference");
      expect(json, "/@context/_annotations", "@nest");
    } else assertTrue(json.at("/@context/_annotations").isMissingNode(), "@context/_annotations");
    if (has(feature, "labels")) {
      expect(json, "/skos:prefLabel", "Preferred");
      assertEquals(MAPPER.valueToTree(List.of("Alternate", "Autre")), json.get("skos:altLabel"));
    }
    if (feature.equals("alternateLabel")) {
      assertTrue(json.path("skos:prefLabel").isMissingNode() || json.path("skos:prefLabel").isNull(), "skos:prefLabel");
      assertEquals(MAPPER.valueToTree(List.of("Alternate")), json.get("skos:altLabel"));
    }
    if (has(feature, "version") || feature.equals("published")) expect(json, "/pav:version", "2.3.4");
    expect(json, "/bibo:status", feature.equals("published") ? "bibo:published" : "bibo:draft");
    if (has(feature, "derivedFrom")) expect(json, "/pav:derivedFrom", "https://example.org/fields/source");
    if (has(feature, "previousVersion")) expect(json, "/pav:previousVersion", "https://example.org/fields/previous");
    if (has(feature, "provenance")) {
      expect(json, "/pav:createdBy", "https://example.org/users/creator");
      expect(json, "/oslc:modifiedBy", "https://example.org/users/editor");
      expect(json, "/pav:createdOn", "2026-01-01T01:02:03Z");
      expect(json, "/pav:lastUpdatedOn", "2026-02-01T04:05:06Z");
    }
    if (feature.equals("schemaText")) {
      // The title is composed from the name whatever a document supplies; the description is the
      // author's and survives. DerivedTitleTest asserts the composition itself.
      expect(json, "/title", "Field field schema");
      expect(json, "/description", "Custom schema description");
    }
    if (feature.equals("default")) {
      String input = json.at("/_ui/inputType").asText();
      JsonNode value = json.at("/_valueConstraints/defaultValue");
      if (input.equals("numeric")) assertEquals(0, value.intValue());
      else if (input.equals("boolean")) assertTrue(value.isBoolean() && !value.booleanValue());
      else if (input.equals("duration")) assertEquals("PT90M", value.asText());
      else if (input.equals("temporal")) assertEquals("2026-09-09", value.asText());
      else if (input.equals("textfield") && json.at("/properties").has("@id")) {
        expect(value, "/termUri", "https://example.org/term");
        expect(value, "/rdfs:label", "Term");
      } else assertEquals(json.at("/properties").has("@id") ? "https://example.org/value" : "Example", value.asText());
      assertFalse(value.isMissingNode(), "defaultValue is missing");
    }
    if (feature.startsWith("length-")) {
      boolean zero = feature.equals("length-zero");
      String min = zero ? "0" : feature.equals("length-min") || feature.equals("length-both") ? "20" : null;
      String max = zero ? "0" : feature.equals("length-max") || feature.equals("length-both") ? "500" : null;
      if (min != null) expect(json, "/_valueConstraints/minLength", min);
      else assertTrue(json.at("/_valueConstraints/minLength").isMissingNode(), "minLength");
      if (max != null) expect(json, "/_valueConstraints/maxLength", max);
      else assertTrue(json.at("/_valueConstraints/maxLength").isMissingNode(), "maxLength");
    }
    if (feature.equals("regex")) expect(json, "/_valueConstraints/regex", "^[A-Z]+$");
    if (feature.equals("numericBounds")) {
      expect(json, "/_valueConstraints/minValue", "1");
      expect(json, "/_valueConstraints/maxValue", "10.5");
    }
    if (feature.equals("decimalPlaces")) expect(json, "/_valueConstraints/decimalPlace", "2");
    if (feature.equals("unit")) expect(json, "/_valueConstraints/unitOfMeasure", "mg");
    if (feature.equals("durationRange")) {
      expect(json, "/_valueConstraints/durationType", "xsd:duration");
      expect(json, "/_valueConstraints/minValue", "PT0S");
      expect(json, "/_valueConstraints/maxValue", "P2D");
      expect(json, "/_valueConstraints/coarsestGranularity", "hour");
      expect(json, "/_valueConstraints/finestGranularity", "minute");
    }
    if (feature.equals("timePrecision")) {
      expect(json, "/_valueConstraints/temporalType", "xsd:dateTime");
      expect(json, "/_valueConstraints/temporalGranularity", "second");
      expect(json, "/_ui/inputTimeFormat", "24h");
      expect(json, "/_valueConstraints/timezoneEnabled", "true");
    }
    if (feature.equals("options")) {
      expect(json, "/_valueConstraints/literals/0/label", "First");
      expect(json, "/_valueConstraints/literals/0/selectedByDefault", "true");
      expect(json, "/_valueConstraints/literals/1/label", "Second");
    }
    if (feature.equals("ontology") || feature.equals("actions")) {
      assertTrue(json.at("/_valueConstraints/ontologies/0/uri").isMissingNode(), "ontology uri");
      expect(json, "/_valueConstraints/ontologies/0/acronym", "DOID");
    }
    if (feature.equals("class")) expect(json, "/_valueConstraints/classes/0/uri", "http://purl.obolibrary.org/obo/DOID_530");
    if (feature.equals("branch")) {
      expect(json, "/_valueConstraints/branches/0/uri", "http://purl.obolibrary.org/obo/DOID_4");
      expect(json, "/_valueConstraints/branches/0/maxDepth", "3");
    }
    if (feature.equals("localTerm")) expect(json, "/_valueConstraints/classes/0/uri", "https://example.org/terms/red");
    if (feature.equals("actions")) {
      expect(json, "/_valueConstraints/actions/0/termUri", "http://purl.obolibrary.org/obo/DOID_530");
      expect(json, "/_valueConstraints/actions/0/action", "move");
    }
    if (feature.contains("-version-")) {
      String kind = sourceKind(feature);
      String list = "/_valueConstraints/" + Map.of("ontology", "ontologies", "class", "classes", "branch", "branches",
        "localAcronym", "classes").get(kind) + "/0";
      if (kind.equals("ontology"))
        assertTrue(json.at(list + "/uri").isMissingNode(), list + "/uri");
      else
        expect(json, list + "/uri", requireNonNull(Map.of("class", "http://purl.obolibrary.org/obo/DOID_530",
          "branch", "http://purl.obolibrary.org/obo/DOID_4", "localAcronym", "https://example.org/terms/red").get(kind)));
      expect(json, list + "/iri", (kind.equals("localAcronym") ? LOCAL_SOURCE_IRI : SOURCE_IRI).toString());
      expect(json, list + "/sourceSystem", SOURCE_SYSTEM);
      String form = versionForm(feature);
      if (form.equals("absent")) assertTrue(json.at(list + "/version").isMissingNode(), "version");
      else {
        expect(json, list + "/version/id", VERSION_ID);
        if (form.equals("full") || form.equals("id-effectiveDate"))
          expect(json, list + "/version/effectiveDate", VERSION_EFFECTIVE_DATE);
        else assertTrue(json.at(list + "/version/effectiveDate").isMissingNode(), "effectiveDate");
        if (form.equals("full") || form.equals("id-declaredVersion"))
          expect(json, list + "/version/declaredVersion", VERSION_DECLARED_VERSION);
        else assertTrue(json.at(list + "/version/declaredVersion").isMissingNode(), "declaredVersion");
      }
    }
    if (feature.equals("required")) expect(json, "/_valueConstraints/requiredValue", "true");
    if (feature.equals("recommended")) expect(json, "/_valueConstraints/recommendedValue", "true");
    if (feature.equals("hidden")) expect(json, "/_ui/hidden", "true");
    if (feature.equals("continuePreviousLine")) expect(json, "/_ui/continuePreviousLine", "true");
    if (feature.equals("valueRecommendation")) expect(json, "/_ui/valueRecommendationEnabled", "true");
    if (feature.startsWith("size-")) {
      if (feature.contains("width")) expect(json, "/_ui/_size/width", "320");
      else assertTrue(json.at("/_ui/_size/width").isMissingNode());
      if (feature.contains("height")) expect(json, "/_ui/_size/height", "180");
      else assertTrue(json.at("/_ui/_size/height").isMissingNode());
    }
  }

  /** The settings a parent states of its child, which a field written on its own does not have. */
  private static final Set<String> PARENT_SETTINGS = Set.of("required", "recommended");

  /** A field written on its own carries every setting but a parent's, and states no requirement. */
  private static void assertStandalone(JsonNode json, String feature) {
    if (!PARENT_SETTINGS.contains(feature)) {
      assertFeature(json, feature);
      return;
    }
    expect(json, "/_valueConstraints/requiredValue", "false");
    assertTrue(json.at("/_valueConstraints/recommendedValue").isMissingNode(), "recommendedValue");
  }

  private static ObjectNode renderCase(String type, Supplier<FieldSchemaArtifactBuilder<?>> factory, String feature) {
    FieldSchemaArtifact field = build(factory, feature);
    ObjectNode result = MAPPER.createObjectNode().put("id", type + "/" + feature).put("type", type).put("feature", feature);
    ObjectNode json = JSON.renderFieldSchemaArtifact(field);
    assertStandalone(definition(json), feature);
    assertEquals(normal(json), normal(JSON.renderFieldSchemaArtifact(new JsonArtifactReader().readFieldSchemaArtifact(json))),
      type + "/" + feature);
    result.set("json", json);
    for (boolean compact : List.of(false, true)) {
      result.put(compact ? "compactYaml" : "yaml", YamlSerializer.getYAML(field, compact, true));
      var yaml = new YamlArtifactRenderer(compact).renderFieldSchemaArtifact(field);
      var restored = new YamlArtifactReader(compact).readFieldSchemaArtifact(yaml);
      if (!compact && !feature.equals("schemaText")) assertStandalone(definition(JSON.renderFieldSchemaArtifact(restored)), feature);
      result.set(compact ? "jsonFromCompactYaml" : "jsonFromYaml", JSON.renderFieldSchemaArtifact(restored));
    }
    // A container's description is empty only in the case that names that.
    boolean emptyContainer = feature.equals("emptyContainerDescription");
    FieldSchemaArtifact childField = build(factory, feature, true);
    var template = TemplateSchemaArtifact.builder().withName("Matrix").withDescription(emptyContainer ? "" : "Matrix template")
      .withJsonLdId(URI.create("https://example.org/templates/matrix"))
      .withFieldSchema("property-key", childField, "Display label", "Display description").build();
    ObjectNode templateJson = JSON.renderTemplateSchemaArtifact(template);
    assertFeature(definition(templateJson.at("/properties/property-key")), feature);
    result.set("templateJson", templateJson);
    for (boolean compact : List.of(false, true)) {
      result.put(compact ? "templateCompactYaml" : "templateYaml", YamlSerializer.getYAML(template, compact, true));
      var yaml = new YamlArtifactRenderer(compact).renderTemplateSchemaArtifact(template);
      var restored = new YamlArtifactReader(compact).readTemplateSchemaArtifact(yaml);
      ObjectNode restoredJson = JSON.renderTemplateSchemaArtifact(restored);
      if (!compact && !feature.equals("schemaText")) assertFeature(definition(restoredJson.at("/properties/property-key")), feature);
      result.set(compact ? "templateJsonFromCompactYaml" : "templateJsonFromYaml", restoredJson);
    }
    // The same placement in an element, which an element's own writers and readers carry, so a field
    // setting kept in a template can still be lost in one.
    var element = ElementSchemaArtifact.builder().withName("Matrix element").withDescription(emptyContainer ? "" : "Matrix element")
      .withJsonLdId(URI.create("https://example.org/template-elements/matrix"))
      .withFieldSchema("property-key", childField, "Display label", "Display description").build();
    ObjectNode elementJson = JSON.renderElementSchemaArtifact(element);
    assertFeature(definition(elementJson.at("/properties/property-key")), feature);
    result.set("elementJson", elementJson);
    for (boolean compact : List.of(false, true)) {
      result.put(compact ? "elementCompactYaml" : "elementYaml", YamlSerializer.getYAML(element, compact, true));
      var yaml = new YamlArtifactRenderer(compact).renderElementSchemaArtifact(element);
      var restored = new YamlArtifactReader(compact).readElementSchemaArtifact(yaml);
      ObjectNode restoredJson = JSON.renderElementSchemaArtifact(restored);
      if (!compact && !feature.equals("schemaText")) assertFeature(definition(restoredJson.at("/properties/property-key")), feature);
      result.set(compact ? "elementJsonFromCompactYaml" : "elementJsonFromYaml", restoredJson);
    }
    return result;
  }

  /**
   * A text field bound to a value constraint, with an identifier of its own, alone and as a child. A bound
   * field read from YAML holds no rules until its constraint is supplied, and the JSON renderer refuses it
   * until then, so this is no case: a case records the JSON of each document read back. Its documents are
   * recorded whole.
   */
  private static ObjectNode boundField() throws Exception {
    var reference = new ValueConstraintReference(
      URI.create("https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001"),
      Version.fromString("1.2.2"));
    TextField rules = TextField.builder().withName("Field").withDescription("Field help").withIdentifier("ID-42")
      .withJsonLdId(URI.create("https://example.org/fields/field"))
      .withPropertyUri(URI.create("https://example.org/properties/property-key"))
      .withMinLength(6).withMaxLength(20).build();
    FieldSchemaArtifact field = rules.withValueConstraintBinding(Optional.of(ValueConstraintBinding.snapshot(reference)),
      rules.valueConstraints());
    var template = TemplateSchemaArtifact.builder().withName("Matrix").withDescription("Matrix template")
      .withJsonLdId(URI.create("https://example.org/templates/matrix"))
      .withFieldSchema("property-key", field, "Display label", "Display description").build();
    var element = ElementSchemaArtifact.builder().withName("Matrix element").withDescription("Matrix element")
      .withJsonLdId(URI.create("https://example.org/template-elements/matrix"))
      .withFieldSchema("property-key", field, "Display label", "Display description").build();
    ObjectNode row = MAPPER.createObjectNode().put("id", "text/bound");
    row.set("json", JSON.renderFieldSchemaArtifact(field));
    row.set("templateJson", JSON.renderTemplateSchemaArtifact(template));
    row.set("elementJson", JSON.renderElementSchemaArtifact(element));
    for (boolean compact : List.of(false, true)) {
      var renderer = new YamlArtifactRenderer(compact);
      var reader = new YamlArtifactReader(compact);
      row.put(compact ? "compactYaml" : "yaml", sameReadBack(YamlSerializer.getYAML(field, compact, true),
        YamlSerializer.getYAML(reader.readFieldSchemaArtifact(renderer.renderFieldSchemaArtifact(field)), compact, true)));
      row.put(compact ? "templateCompactYaml" : "templateYaml", sameReadBack(YamlSerializer.getYAML(template, compact, true),
        YamlSerializer.getYAML(reader.readTemplateSchemaArtifact(renderer.renderTemplateSchemaArtifact(template)), compact, true)));
      row.put(compact ? "elementCompactYaml" : "elementYaml", sameReadBack(YamlSerializer.getYAML(element, compact, true),
        YamlSerializer.getYAML(reader.readElementSchemaArtifact(renderer.renderElementSchemaArtifact(element)), compact, true)));
    }
    return row;
  }

  /** The YAML of a bound field, which reads back to itself and states the identifier before the constraint. */
  private static String sameReadBack(String written, String readBack) {
    assertEquals(written, readBack);
    assertTrue(written.matches("(?s).*\\n *identifier: \"ID-42\"\\n *constraint:\\n.*"), written);
    return written;
  }

  @Test public void fieldConcordanceMatrix() throws Exception {
    var factories = types();
    Set<Class<?>> covered = new HashSet<>();
    factories.values().forEach(factory -> covered.add(factory.get().getClass()));
    assertEquals(Set.of(FieldSchemaArtifactBuilder.class.getPermittedSubclasses()), covered, "Every Java field builder needs a matrix row");
    ArrayNode cases = MAPPER.createArrayNode();
    factories.forEach((type, factory) -> {
      for (String feature : FEATURES) cases.add(renderCase(type, factory, feature));
      var b = factory.get();
      if (b instanceof LiteralDefaultableFieldBuilder || b instanceof IriDefaultableFieldBuilder || b instanceof NumericDefaultableFieldBuilder
        || b instanceof BooleanDefaultableFieldBuilder || b instanceof DurationDefaultableFieldBuilder || b instanceof TemporalDefaultableFieldBuilder || b instanceof ControlledTermDefaultableFieldBuilder)
        cases.add(renderCase(type, factory, "default"));
      if (type.equals("image") || type.equals("youtube"))
        for (String size : List.of("size-none", "size-width", "size-height", "size-width-height")) cases.add(renderCase(type, factory, size));
      // The documents some inputs read as: one alternate label and no preferred one, and an empty
      // description on the field and on its template and element. An empty description is valid.
      if (type.equals("text"))
        for (String feature : List.of("alternateLabel", "emptyDescription", "emptyContainerDescription"))
          cases.add(renderCase(type, factory, feature));
      for (String setting : settings(b)) cases.add(renderCase(type, factory, setting));
    });
    ObjectNode fixture = compress(cases);
    fixture.set("bound", MAPPER.createArrayNode().add(boundField()));
    fixture.set("inputs", inputs(cases));
    if (Boolean.getBoolean("updateFieldConcordance")) {
      Files.createDirectories(FIXTURE.getParent());
      Files.writeString(FIXTURE, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(fixture) + "\n");
    }
    assertTrue(Files.exists(FIXTURE), "Generate with -DupdateFieldConcordance=true");
    assertEquals(MAPPER.readTree(Files.readString(FIXTURE)), normal(fixture), "Java matrix fixtures are stale; regenerate and refresh TS concordance fixtures");
  }

  private static final ObjectMapper YAML_INPUT = new ObjectMapper(new YAMLFactory());

  /**
   * Where an input's documents sit: the field written on its own, or the field as the one child of a
   * template or an element. Each scope names the documents a case records for it: the JSON an input
   * states, the full YAML it states, and the JSON a reader writes back from that YAML.
   */
  private enum Scope {
    FIELD("json", "yaml", "jsonFromYaml"),
    TEMPLATE("templateJson", "templateYaml", "templateJsonFromYaml"),
    ELEMENT("elementJson", "elementYaml", "elementJsonFromYaml");

    private final String json;
    private final String yaml;
    private final String jsonFromYaml;

    Scope(String json, String yaml, String jsonFromYaml) {
      this.json = json;
      this.yaml = yaml;
      this.jsonFromYaml = jsonFromYaml;
    }

    private Artifact readJson(JsonNode json) {
      var reader = new JsonArtifactReader();
      return switch (this) {
        case FIELD -> reader.readFieldSchemaArtifact((ObjectNode) json);
        case TEMPLATE -> reader.readTemplateSchemaArtifact((ObjectNode) json);
        case ELEMENT -> reader.readElementSchemaArtifact((ObjectNode) json);
      };
    }

    private Artifact readYaml(String yaml) throws Exception {
      @SuppressWarnings("unchecked")
      LinkedHashMap<String, Object> source = YAML_INPUT.readValue(yaml, LinkedHashMap.class);
      var reader = new YamlArtifactReader(false);
      return switch (this) {
        case FIELD -> reader.readFieldSchemaArtifact(source);
        case TEMPLATE -> reader.readTemplateSchemaArtifact(source);
        case ELEMENT -> reader.readElementSchemaArtifact(source);
      };
    }

    private JsonNode render(Artifact artifact) {
      return switch (this) {
        case FIELD -> JSON.renderFieldSchemaArtifact((FieldSchemaArtifact) artifact);
        case TEMPLATE -> JSON.renderTemplateSchemaArtifact((TemplateSchemaArtifact) artifact);
        case ELEMENT -> JSON.renderElementSchemaArtifact((ElementSchemaArtifact) artifact);
      };
    }
  }

  /**
   * A document stated in a form no writer produces, built from a case by changing its JSON, its full
   * YAML, or both, and what both readers must make of it: refuse it, or produce the documents of the
   * case it reads as. A form the input leaves unchanged is not part of it.
   */
  private static final class Input {
    private final String type;
    private final String feature;
    private Scope scope = Scope.FIELD;
    private String from;
    private @Nullable String readsAs;
    private @Nullable String mentioning;
    private final List<Consumer<ObjectNode>> json = new ArrayList<>();
    private final List<UnaryOperator<String>> yaml = new ArrayList<>();

    private Input(String type, String feature) {
      this.type = type;
      this.feature = feature;
      this.from = type + "/baseline";
    }

    Input in(Scope scope) {
      this.scope = scope;
      return this;
    }

    Input from(String feature) {
      this.from = type + "/" + feature;
      return this;
    }

    /** Sets the value at a JSON pointer whose last segment is a key of an object. */
    Input set(String pointer, @Nullable Object value) {
      JsonNode node = value == null ? MAPPER.nullNode() : value instanceof JsonNode n ? n : MAPPER.valueToTree(value);
      json.add(document -> parent(document, pointer).set(key(pointer), node));
      return this;
    }

    Input remove(String pointer) {
      json.add(document -> parent(document, pointer).remove(key(pointer)));
      return this;
    }

    /** Replaces lines of the YAML, which must occur exactly once, or removes them when the replacement is null. */
    Input line(String lines, @Nullable String replacement) {
      yaml.add(source -> {
        String text = "\n" + source;
        String needle = "\n" + lines + "\n";
        int at = text.indexOf(needle);
        assertTrue(at >= 0, type + "/" + feature + ": the YAML states " + lines);
        assertEquals(-1, text.indexOf(needle, at + 1), type + "/" + feature + ": the YAML states " + lines + " once");
        return (text.substring(0, at) + (replacement == null ? "\n" : "\n" + replacement + "\n")
          + text.substring(at + needle.length())).substring(1);
      });
      return this;
    }

    /** Replaces a line of the YAML and every line after it. */
    Input tail(String line, String replacement) {
      yaml.add(source -> {
        int at = ("\n" + source).indexOf("\n" + line + "\n");
        assertTrue(at >= 0, type + "/" + feature + ": the YAML states " + line);
        return source.substring(0, at) + replacement + "\n";
      });
      return this;
    }

    Input refused() {
      this.readsAs = null;
      return this;
    }

    Input readsAs(String feature) {
      this.readsAs = type + "/" + feature;
      return this;
    }

    /** A word every refusal's message must contain. */
    Input mentioning(String word) {
      this.mentioning = word;
      return this;
    }

    private static ObjectNode parent(ObjectNode document, String pointer) {
      String parent = pointer.substring(0, pointer.lastIndexOf('/'));
      return parent.isEmpty() ? document : (ObjectNode) document.at(parent);
    }

    private static String key(String pointer) {
      return pointer.substring(pointer.lastIndexOf('/') + 1);
    }
  }

  private static Input input(String type, String feature) {
    return new Input(type, feature);
  }

  /** The pointer of the field in a template or an element. */
  private static final String CHILD = "/properties/property-key";

  /**
   * Documents in forms no writer produces, each stating one value the readers must refuse or read in
   * one way. Each is recorded, as a case is, against the case whose documents a reader must produce
   * from it, or against the case it was built from where both readers refuse it.
   */
  private static List<Input> inputSpecs() {
    List<Input> inputs = new ArrayList<>();

    // The meta-schema admits the version "latest", which both readers take to mean the newest
    // snapshot, as they take an absent version. It refuses a version object with no `id`, or with an
    // empty or blank one, and both readers refuse them too.
    String pinnedVersion = "      version:\n        id: \"" + VERSION_ID + "\"";
    inputs.add(input("controlledTerm", "ontology-version-latest").from("ontology-version-id")
      .set("/_valueConstraints/ontologies/0/version", "latest").line(pinnedVersion, "      version: \"latest\"")
      .readsAs("ontology-version-absent"));
    inputs.add(input("controlledTerm", "ontology-version-empty-object").from("ontology-version-id")
      .set("/_valueConstraints/ontologies/0/version", MAPPER.createObjectNode())
      .refused().mentioning("version"));
    inputs.add(input("controlledTerm", "ontology-version-empty-object-yaml").from("ontology-version-id")
      .line(pinnedVersion, "      version: {}")
      .refused().mentioning("version"));
    inputs.add(input("controlledTerm", "ontology-version-empty-id").from("ontology-version-id")
      .set("/_valueConstraints/ontologies/0/version", MAPPER.createObjectNode().put("id", ""))
      .refused().mentioning("version"));
    inputs.add(input("controlledTerm", "ontology-version-empty-id-yaml").from("ontology-version-id")
      .line(pinnedVersion, "      version:\n        id: \"\"")
      .refused().mentioning("version"));
    inputs.add(input("controlledTerm", "ontology-version-blank-id").from("ontology-version-id")
      .set("/_valueConstraints/ontologies/0/version", MAPPER.createObjectNode().put("id", "   "))
      .refused().mentioning("version"));
    inputs.add(input("controlledTerm", "ontology-version-blank-id-yaml").from("ontology-version-id")
      .line(pinnedVersion, "      version:\n        id: \"   \"")
      .refused().mentioning("version"));

    names(inputs);
    defaults(inputs);
    children(inputs);
    flags(inputs);
    inapplicableRecommendations(inputs);
    settings(inputs);
    yamlSpellings(inputs);
    labels(inputs);
    return inputs;
  }

  /**
   * The meta-schema requires every template, element and field, at any depth, to state a title, a
   * `schema:name` and a `schema:description`, and requires the name to be non-empty. A title is
   * composed from the name whatever a document states, so an empty one reads as any other. YAML has
   * no title, and a YAML artifact that leaves out its description has an empty one.
   */
  private static void names(List<Input> inputs) {
    record Position(String prefix, Scope scope, String pointer, String name, String description, String empty) {}
    List<Position> positions = List.of(
      new Position("field", Scope.FIELD, "", "name: \"Field\"", "description: \"Field help\"", "emptyDescription"),
      new Position("template", Scope.TEMPLATE, "", "name: \"Matrix\"", "description: \"Matrix template\"",
        "emptyContainerDescription"),
      new Position("element", Scope.ELEMENT, "", "name: \"Matrix element\"", "description: \"Matrix element\"",
        "emptyContainerDescription"),
      new Position("template-child", Scope.TEMPLATE, CHILD, "    name: \"Field\"", "    description: \"Field help\"",
        "emptyDescription"),
      new Position("element-child", Scope.ELEMENT, CHILD, "    name: \"Field\"", "    description: \"Field help\"",
        "emptyDescription"));
    for (Position p : positions) {
      String indent = p.name().substring(0, p.name().indexOf("name"));
      inputs.add(input("text", p.prefix() + "-title-absent").in(p.scope()).remove(p.pointer() + "/title").refused());
      inputs.add(input("text", p.prefix() + "-title-null").in(p.scope()).set(p.pointer() + "/title", null).refused());
      inputs.add(input("text", p.prefix() + "-title-empty").in(p.scope()).set(p.pointer() + "/title", "").readsAs("baseline"));
      inputs.add(input("text", p.prefix() + "-name-absent").in(p.scope()).remove(p.pointer() + "/schema:name")
        .line(p.name(), null).refused());
      inputs.add(input("text", p.prefix() + "-name-null").in(p.scope()).set(p.pointer() + "/schema:name", null)
        .line(p.name(), indent + "name: null").refused());
      inputs.add(input("text", p.prefix() + "-name-empty").in(p.scope()).set(p.pointer() + "/schema:name", "")
        .line(p.name(), indent + "name: \"\"").refused());
      inputs.add(input("text", p.prefix() + "-description-absent-json").in(p.scope())
        .remove(p.pointer() + "/schema:description").refused());
      inputs.add(input("text", p.prefix() + "-description-absent-yaml").in(p.scope()).line(p.description(), null)
        .readsAs(p.empty()));
      inputs.add(input("text", p.prefix() + "-description-null").in(p.scope()).set(p.pointer() + "/schema:description", null)
        .line(p.description(), indent + "description: null").refused());
      inputs.add(input("text", p.prefix() + "-description-empty").in(p.scope()).set(p.pointer() + "/schema:description", "")
        .line(p.description(), indent + "description: \"\"").readsAs(p.empty()));
    }
  }

  /** A literal default is a string. A controlled-term default is a term with a non-empty label. */
  private static void defaults(List<Input> inputs) {
    String text = "default: \"Example\"";
    inputs.add(input("text", "default-number").from("default").set("/_valueConstraints/defaultValue", 7)
      .line(text, "default: 7").refused());
    inputs.add(input("text", "default-boolean").from("default").set("/_valueConstraints/defaultValue", true)
      .line(text, "default: true").refused());
    inputs.add(input("text", "default-list").from("default").set("/_valueConstraints/defaultValue", List.of("Example"))
      .line(text, "default:\n  - \"Example\"").refused());
    inputs.add(input("text", "default-object").from("default").set("/_valueConstraints/defaultValue", Map.of("@value", "Example"))
      .line(text, "default:\n  value: \"Example\"").refused());
    // JSON reads an empty literal default as none, and YAML refuses it.
    inputs.add(input("text", "default-empty-json").from("default").set("/_valueConstraints/defaultValue", "").readsAs("baseline"));
    inputs.add(input("text", "default-empty-yaml").from("default").line(text, "default: \"\"").refused());
    inputs.add(input("temporal", "default-empty-json").from("default").set("/_valueConstraints/defaultValue", "")
      .readsAs("baseline"));
    inputs.add(input("temporal", "default-empty-yaml").from("default").line("default: \"2026-09-09\"", "default: \"\"")
      .refused());

    String term = "default:\n  id: \"https://example.org/term\"\n  label: \"Term\"";
    inputs.add(input("controlledTerm", "default-without-term").from("default")
      .set("/_valueConstraints/defaultValue", Map.of("rdfs:label", "Term")).line(term, "default:\n  label: \"Term\"").refused());
    inputs.add(input("controlledTerm", "default-list").from("default")
      .set("/_valueConstraints/defaultValue", List.of(orderedMap("termUri", "https://example.org/term", "rdfs:label", "Term")))
      .line(term, "default:\n  - id: \"https://example.org/term\"\n    label: \"Term\"").refused());
    inputs.add(input("controlledTerm", "default-boolean").from("default").set("/_valueConstraints/defaultValue", true)
      .line(term, "default: true").refused());
    inputs.add(input("controlledTerm", "default-without-label").from("default")
      .set("/_valueConstraints/defaultValue", Map.of("termUri", "https://example.org/term"))
      .line(term, "default:\n  id: \"https://example.org/term\"").refused());
    inputs.add(input("controlledTerm", "default-empty-label").from("default")
      .set("/_valueConstraints/defaultValue/rdfs:label", "").line("  label: \"Term\"", "  label: \"\"").refused());
    inputs.add(input("controlledTerm", "default-number-label").from("default")
      .set("/_valueConstraints/defaultValue/rdfs:label", 5).line("  label: \"Term\"", "  label: 5").refused());
    // The JSON reader passes over a controlled-term default stated as a string or a number, and the
    // YAML reader refuses both.
    inputs.add(input("controlledTerm", "default-text-json").from("default")
      .set("/_valueConstraints/defaultValue", "https://example.org/term").readsAs("baseline"));
    inputs.add(input("controlledTerm", "default-text-yaml").from("default")
      .line(term, "default: \"https://example.org/term\"").refused());
    inputs.add(input("controlledTerm", "default-number-json").from("default").set("/_valueConstraints/defaultValue", 7)
      .readsAs("baseline"));
    inputs.add(input("controlledTerm", "default-number-yaml").from("default").line(term, "default: 7").refused());
  }

  /** A container's YAML children are a list. */
  private static void children(List<Input> inputs) {
    for (Scope scope : List.of(Scope.TEMPLATE, Scope.ELEMENT)) {
      String prefix = scope == Scope.TEMPLATE ? "template" : "element";
      inputs.add(input("text", prefix + "-children-text").in(scope).tail("children:", "children: \"property-key\"").refused());
      inputs.add(input("text", prefix + "-children-mapping").in(scope).line("  - key: \"property-key\"", "  property-key:").refused());
    }
  }

  /** A flag is a boolean. JSON reads a stated null as false, and YAML refuses it. */
  private static void flags(List<Input> inputs) {
    inputs.add(input("text", "hidden-text").from("hidden").set("/_ui/hidden", "true")
      .line("hidden: true", "hidden: \"true\"").refused());
    inputs.add(input("text", "hidden-number").from("hidden").set("/_ui/hidden", 1).line("hidden: true", "hidden: 1").refused());
    inputs.add(input("text", "hidden-null-json").from("hidden").set("/_ui/hidden", null).readsAs("baseline"));
    inputs.add(input("text", "hidden-null-yaml").from("hidden").line("hidden: true", "hidden: null").refused());
    inputs.add(input("text", "continuePreviousLine-text").from("continuePreviousLine").set("/_ui/continuePreviousLine", "true")
      .line("continuePreviousLine: true", "continuePreviousLine: \"true\"").refused());
    inputs.add(input("text", "valueRecommendation-text").from("valueRecommendation").set("/_ui/valueRecommendationEnabled", "true")
      .line("valueRecommendation: true", "valueRecommendation: \"true\"").refused());
    inputs.add(input("text", "required-text").set("/_valueConstraints/requiredValue", "true").refused());
    inputs.add(input("text", "required-null").set("/_valueConstraints/requiredValue", null).readsAs("baseline"));
    inputs.add(input("text", "template-child-required-text").in(Scope.TEMPLATE).from("required")
      .set(CHILD + "/_valueConstraints/requiredValue", "true").line("      required: true", "      required: \"true\"").refused());
    inputs.add(input("text", "template-child-required-null-json").in(Scope.TEMPLATE).from("required")
      .set(CHILD + "/_valueConstraints/requiredValue", null).readsAs("baseline"));
    inputs.add(input("text", "template-child-required-null-yaml").in(Scope.TEMPLATE).from("required")
      .line("      required: true", "      required: null").refused());
    inputs.add(input("text", "template-child-recommended-number").in(Scope.TEMPLATE).from("recommended")
      .set(CHILD + "/_valueConstraints/recommendedValue", 1).line("      recommended: true", "      recommended: 1").refused());
    String override = "      overrideDescription: \"Display description\"";
    inputs.add(input("text", "template-child-multiple-text").in(Scope.TEMPLATE)
      .line(override, override + "\n      multiple: \"true\"").refused());
    inputs.add(input("multipleList", "multipleChoice-text").set("/_valueConstraints/multipleChoice", "true").refused());
    inputs.add(input("singleList", "option-selected-text").from("options")
      .set("/_valueConstraints/literals/0/selectedByDefault", "true").line("    selected: true", "    selected: \"true\"").refused());
  }

  /**
   * Only a text field and a controlled-term field offer value recommendations. The meta-schema accepts the flag on
   * every other field that takes a value. JSON reads those fields without it, and YAML refuses it.
   */
  private static void inapplicableRecommendations(List<Input> inputs) {
    String name = "name: \"Field\"";
    String override = "      overrideDescription: \"Display description\"";
    for (String type : List.of("textarea", "phone", "email", "numeric", "temporal", "duration", "boolean", "radio", "checkbox",
      "singleList", "multipleList", "link", "ror", "orcid", "pfas", "rrid", "pubmed", "nihGrant", "doi")) {
      inputs.add(input(type, "valueRecommendation-json").set("/_ui/valueRecommendationEnabled", true).readsAs("baseline"));
      inputs.add(input(type, "valueRecommendation-yaml").line(name, name + "\nvalueRecommendation: true").refused());
      String child = type.equals("checkbox") || type.equals("multipleList") ? CHILD + "/items" : CHILD;
      inputs.add(input(type, "template-child-valueRecommendation-json").in(Scope.TEMPLATE)
        .set(child + "/_ui/valueRecommendationEnabled", true).readsAs("baseline"));
      inputs.add(input(type, "template-child-valueRecommendation-yaml").in(Scope.TEMPLATE)
        .line(override, override + "\n      valueRecommendation: true").refused());
    }
  }

  /** A text setting is a string and an integer setting an int. JSON reads a stated null as no value, and YAML refuses it. */
  private static void settings(List<Input> inputs) {
    inputs.add(input("text", "name-number").set("/schema:name", 5).line("name: \"Field\"", "name: 5").refused());
    inputs.add(input("text", "description-boolean").set("/schema:description", true)
      .line("description: \"Field help\"", "description: true").refused());
    inputs.add(input("text", "title-number").set("/title", 5).refused());
    inputs.add(input("text", "regex-number").from("regex").set("/_valueConstraints/regex", 5)
      .line("regex: \"^[A-Z]+$\"", "regex: 5").refused());
    inputs.add(input("text", "regex-null-json").from("regex").set("/_valueConstraints/regex", null).readsAs("baseline"));
    inputs.add(input("text", "regex-null-yaml").from("regex").line("regex: \"^[A-Z]+$\"", "regex: null").refused());
    inputs.add(input("text", "length-min-text").from("length-min").set("/_valueConstraints/minLength", "20")
      .line("minLength: 20", "minLength: \"20\"").refused());
    inputs.add(input("text", "length-min-fraction").from("length-min").set("/_valueConstraints/minLength", 20.5)
      .line("minLength: 20", "minLength: 20.5").refused());
    inputs.add(input("text", "length-min-beyond-int").from("length-min").set("/_valueConstraints/minLength", 3000000000L)
      .line("minLength: 20", "minLength: 3000000000").refused());
    inputs.add(input("text", "length-min-boolean").from("length-min").set("/_valueConstraints/minLength", true)
      .line("minLength: 20", "minLength: true").refused());
    inputs.add(input("text", "length-min-null-json").from("length-min").set("/_valueConstraints/minLength", null)
      .readsAs("baseline"));
    inputs.add(input("text", "length-min-null-yaml").from("length-min").line("minLength: 20", "minLength: null").refused());
    inputs.add(input("textarea", "length-max-text").from("length-max").set("/_valueConstraints/maxLength", "500")
      .line("maxLength: 500", "maxLength: \"500\"").refused());
    inputs.add(input("numeric", "decimalPlaces-text").from("decimalPlaces").set("/_valueConstraints/decimalPlace", "2")
      .line("decimalPlaces: 2", "decimalPlaces: \"2\"").refused());
    inputs.add(input("numeric", "decimalPlaces-fraction").from("decimalPlaces").set("/_valueConstraints/decimalPlace", 2.5)
      .line("decimalPlaces: 2", "decimalPlaces: 2.5").refused());
    inputs.add(input("numeric", "unit-number").from("unit").set("/_valueConstraints/unitOfMeasure", 5)
      .line("unit: \"mg\"", "unit: 5").refused());

    // An integer has no decimal places. The validation library refuses a numeric field whose datatype
    // is an integer type and which states a number of decimal places other than zero, and both readers
    // apply its rule. Each input is the decimal field with two decimal places, given an integer datatype.
    String integerRefusal = "cannot have decimal places";
    for (String datatype : List.of("xsd:byte", "xsd:short", "xsd:int", "xsd:long"))
      inputs.add(input("numeric", "decimalPlaces-" + datatype.substring(4)).from("decimalPlaces")
        .set("/_valueConstraints/numberType", datatype).line("datatype: xsd:decimal", "datatype: " + datatype)
        .refused().mentioning(integerRefusal));
    for (Scope scope : List.of(Scope.TEMPLATE, Scope.ELEMENT))
      inputs.add(input("numeric", (scope == Scope.TEMPLATE ? "template" : "element") + "-child-decimalPlaces-long")
        .in(scope).from("decimalPlaces").set(CHILD + "/_valueConstraints/numberType", "xsd:long")
        .line("    datatype: xsd:decimal", "    datatype: xsd:long").refused().mentioning(integerRefusal));
    inputs.add(input("text", "template-header-number").in(Scope.TEMPLATE).set("/_ui/header", 5).refused());
    inputs.add(input("text", "template-footer-boolean").in(Scope.TEMPLATE).set("/_ui/footer", true).refused());

    // A context's language is read only from text; any other value is no language.
    inputs.add(input("text", "language-number").set("/@context/@language", 5).readsAs("baseline"));
    inputs.add(input("text", "language-object").set("/@context/@language", Map.of("@value", "fr")).readsAs("baseline"));
    inputs.add(input("text", "template-language-number").in(Scope.TEMPLATE).set("/@context/@language", 5).readsAs("baseline"));
    inputs.add(input("text", "element-language-number").in(Scope.ELEMENT).set("/@context/@language", 5).readsAs("baseline"));
    inputs.add(input("text", "template-child-language-number").in(Scope.TEMPLATE).set(CHILD + "/@context/@language", 5)
      .readsAs("baseline"));

    // JSON reads a term constraint's source IRI stated as null as no IRI, as it reads the empty
    // string. YAML refuses null.
    String sourceName = "      name: \"Disease Ontology\"";
    inputs.add(input("controlledTerm", "ontology-iri-null-json").from("ontology")
      .set("/_valueConstraints/ontologies/0/iri", null).readsAs("ontology"));
    inputs.add(input("controlledTerm", "ontology-iri-null-yaml").from("ontology")
      .line(sourceName, sourceName + "\n      iri: null").refused());
    inputs.add(input("controlledTerm", "ontology-iri-empty-json").from("ontology")
      .set("/_valueConstraints/ontologies/0/iri", "").readsAs("ontology"));
    inputs.add(input("controlledTerm", "class-iri-null").from("class").set("/_valueConstraints/classes/0/iri", null)
      .readsAs("class"));

    // YAML refuses a source IRI stated as the empty string on every kind of term constraint, as it refuses
    // any other empty IRI. An optional one is left out where there is none.
    inputs.add(input("controlledTerm", "ontology-iri-empty-yaml").from("ontology")
      .line(sourceName, sourceName + "\n      iri: \"\"").refused().mentioning("iri"));
    String termLabel = "      acronym: \"DOID\"";
    inputs.add(input("controlledTerm", "class-iri-empty-yaml").from("class")
      .line(termLabel, termLabel + "\n      iri: \"\"").refused().mentioning("iri"));
    String maxDepth = "      acronym: \"DOID\"";
    inputs.add(input("controlledTerm", "branch-iri-empty-yaml").from("branch")
      .line(maxDepth, maxDepth + "\n      iri: \"\"").refused().mentioning("iri"));
    String localTermLabel = "    source: \"LOCAL\"";
    inputs.add(input("controlledTerm", "localTerm-iri-empty-yaml").from("localTerm")
      .line(localTermLabel, "    source: {name: LOCAL, iri: \"\"}").refused().mentioning("source"));

    // An action's source URI is required by the meta-schema, so YAML refuses an action that leaves it out
    // as well as one that states it empty.
    String actionIri = "      serviceUri: \"https://data.bioontology.org/ontologies/DOID\"";
    inputs.add(input("controlledTerm", "action-iri-empty-yaml").from("actions")
      .line(actionIri, "      serviceUri: \"\"").refused().mentioning("serviceUri"));
    inputs.add(input("controlledTerm", "action-iri-absent-yaml").from("actions")
      .line(actionIri, null).refused());
  }

  /**
   * Shapes the YAML form does not have: a version stated as a number, an empty language, two children
   * with one key, a setting the field type leaves no choice about, and a datatype spelled other than
   * by its name. Each refusal states the key.
   */
  private static void yamlSpellings(List<Input> inputs) {
    inputs.add(input("text", "version-number-yaml").line("status: draft\nversion: 0.0.1", "status: draft\nversion: 1.0")
      .refused().mentioning("version"));
    inputs.add(input("controlledTerm", "ontology-version-declaredVersion-number-yaml")
      .from("ontology-version-id-declaredVersion")
      .line("        declaredVersion: \"2026-06-30\"", "        declaredVersion: 2026").refused().mentioning("declaredVersion"));
    inputs.add(input("text", "language-empty-yaml").from("language").line("language: \"fr\"", "language: \"\"")
      .refused().mentioning("language"));

    String lastLine = "      overrideDescription: \"Display description\"";
    String secondChild = String.join("\n", lastLine,
      "  - key: \"property-key\"",
      "    type: text-field",
      "    name: \"Second\"",
      "    modelVersion: 1.6.0",
      "    configuration:",
      "      propertyIri: \"https://example.org/properties/second\"");
    for (Scope scope : List.of(Scope.TEMPLATE, Scope.ELEMENT)) {
      String prefix = scope == Scope.TEMPLATE ? "template" : "element";
      inputs.add(input("text", prefix + "-language-empty-yaml").in(scope)
        .line("type: " + prefix, "type: " + prefix + "\nlanguage: \"\"").refused().mentioning("language"));
      inputs.add(input("text", prefix + "-child-language-empty-yaml").in(scope).from("language")
        .line("    language: \"fr\"", "    language: \"\"").refused().mentioning("language"));
      inputs.add(input("text", prefix + "-child-key-repeated-yaml").in(scope).line(lastLine, secondChild)
        .refused().mentioning("property-key"));
      for (String type : List.of("checkbox", "multipleList", "attributeValue"))
        for (boolean multiple : new boolean[] {true, false})
          inputs.add(input(type, prefix + "-child-multiple-" + multiple + "-yaml").in(scope)
            .line("      minItems: 0", "      multiple: " + multiple + "\n      minItems: 0")
            .refused().mentioning("multiple"));
      inputs.add(input("sectionBreak", prefix + "-child-propertyIri-yaml").in(scope)
        .line(lastLine, lastLine + "\n      propertyIri: \"https://example.org/properties/property-key\"")
        .refused().mentioning("propertyIri"));
    }

    inputs.add(input("temporal", "day-inputTimeFormat-yaml").line("granularity: day", "granularity: day\ninputTimeFormat: 24h")
      .refused().mentioning("inputTimeFormat"));
    Map<String, String> datatypes = Map.of("numeric", "decimal", "temporal", "date", "boolean", "boolean", "duration", "duration");
    for (String type : List.of("numeric", "temporal", "boolean", "duration")) {
      String name = datatypes.get(type);
      inputs.add(input(type, "datatype-upper-case-yaml").line("datatype: xsd:" + name, "datatype: xsd:" + name.toUpperCase(Locale.ROOT))
        .refused().mentioning("datatype"));
      inputs.add(input(type, "datatype-expanded-yaml")
        .line("datatype: xsd:" + name, "datatype: \"http://www.w3.org/2001/XMLSchema#" + name + "\"")
        .refused().mentioning("datatype"));
    }
  }

  /**
   * Preferred and alternate labels, and the labels and descriptions a parent states of its child, are
   * text. JSON reads a single alternate label stated as a string as the list's one entry, and the
   * empty string as no entry. YAML requires a list of strings.
   */
  private static void labels(List<Input> inputs) {
    inputs.add(input("text", "preferred-label-number").from("labels").set("/skos:prefLabel", 5)
      .line("prefLabel: \"Preferred\"", "prefLabel: 5").refused());
    String description = "description: \"Field help\"";
    inputs.add(input("text", "preferred-label-null-json").set("/skos:prefLabel", null).readsAs("baseline"));
    inputs.add(input("text", "preferred-label-null-yaml").line(description, description + "\nprefLabel: null").refused());
    inputs.add(input("text", "alternate-label-number-entry").from("labels").set("/skos:altLabel", List.of("Alternate", 5))
      .refused());
    inputs.add(input("text", "alternate-label-text-json").from("alternateLabel").set("/skos:altLabel", "Alternate")
      .readsAs("alternateLabel"));
    inputs.add(input("text", "alternate-label-text-yaml").from("alternateLabel")
      .line("altLabels:\n  - \"Alternate\"", "altLabels: \"Alternate\"").refused());
    inputs.add(input("text", "alternate-label-empty-text-json").set("/skos:altLabel", "").readsAs("baseline"));
    inputs.add(input("text", "alternate-label-empty-text-yaml")
      .line(description, description + "\naltLabels: \"\"").refused());
    inputs.add(input("text", "alternate-label-number-json").set("/skos:altLabel", 5).refused());
    inputs.add(input("text", "alternate-label-number-yaml").line(description, description + "\naltLabels: 5").refused());
    for (Scope scope : List.of(Scope.TEMPLATE, Scope.ELEMENT)) {
      String prefix = scope == Scope.TEMPLATE ? "template" : "element";
      inputs.add(input("text", prefix + "-child-label-number").in(scope).set("/_ui/propertyLabels/property-key", 5)
        .line("      overrideLabel: \"Display label\"", "      overrideLabel: 5").refused());
      inputs.add(input("text", prefix + "-child-description-boolean").in(scope).set("/_ui/propertyDescriptions/property-key", true)
        .line("      overrideDescription: \"Display description\"", "      overrideDescription: true").refused());
      inputs.add(input("text", prefix + "-child-labels-text").in(scope).set("/_ui/propertyLabels", "Display label").refused());
      inputs.add(input("text", prefix + "-child-descriptions-list").in(scope)
        .set("/_ui/propertyDescriptions", List.of("Display description")).refused());
    }
  }

  private static LinkedHashMap<String, Object> orderedMap(Object... entries) {
    LinkedHashMap<String, Object> map = new LinkedHashMap<>();
    for (int i = 0; i < entries.length; i += 2) map.put((String) entries[i], entries[i + 1]);
    return map;
  }

  private static ArrayNode inputs(ArrayNode cases) throws Exception {
    ArrayNode rows = MAPPER.createArrayNode();
    Set<String> ids = new HashSet<>();
    for (Input input : inputSpecs()) {
      ObjectNode row = record(cases, input);
      assertTrue(ids.add(row.path("id").asText()), row.path("id").asText() + ": one input per id");
      rows.add(row);
    }
    return rows;
  }

  private static JsonNode caseOf(ArrayNode cases, String id) {
    for (JsonNode c : cases) if (c.path("id").asText().equals(id)) return c;
    throw new IllegalArgumentException(id);
  }

  /** Asserts what both readers make of an input, and records the input against the case it is compared with. */
  private static ObjectNode record(ArrayNode cases, Input input) throws Exception {
    String id = input.type + "/" + input.feature;
    Scope scope = input.scope;
    JsonNode from = caseOf(cases, input.from);
    JsonNode readsAs = input.readsAs == null ? null : caseOf(cases, input.readsAs);
    ObjectNode json = null;
    if (!input.json.isEmpty()) {
      json = from.get(scope.json).deepCopy();
      for (var change : input.json) change.accept(json);
    }
    String yaml = null;
    if (!input.yaml.isEmpty()) {
      yaml = from.get(scope.yaml).asText();
      for (var change : input.yaml) yaml = change.apply(yaml);
    }
    assertTrue(json != null || yaml != null, id + ": the input changes a document");
    if (readsAs == null) {
      if (json != null) {
        ObjectNode document = json;
        var refusal = assertThrows(Exception.class, () -> scope.readJson(document), id + ": the JSON reader refuses it");
        if (input.mentioning != null) assertTrue(requireNonNull(refusal.getMessage()).contains(input.mentioning), id + ": " + refusal.getMessage());
      }
      if (yaml != null) {
        String document = yaml;
        var refusal = assertThrows(Exception.class, () -> scope.readYaml(document), id + ": the YAML reader refuses it");
        if (input.mentioning != null) assertTrue(requireNonNull(refusal.getMessage()).contains(input.mentioning), id + ": " + refusal.getMessage());
      }
    } else {
      String expectedYaml = readsAs.get(scope.yaml).asText();
      if (json != null) {
        Artifact fromJson = scope.readJson(json);
        assertEquals(normal(readsAs.get(scope.json)), normal(scope.render(fromJson)), id + ": JSON → model → JSON");
        assertEquals(expectedYaml, YamlSerializer.getYAML(fromJson, false, true), id + ": JSON → model → YAML");
      }
      if (yaml != null) {
        Artifact fromYaml = scope.readYaml(yaml);
        assertEquals(normal(readsAs.get(scope.jsonFromYaml)), normal(scope.render(fromYaml)), id + ": YAML → model → JSON");
        assertEquals(expectedYaml, YamlSerializer.getYAML(fromYaml, false, true), id + ": YAML → model → YAML");
      }
    }
    JsonNode against = readsAs != null ? readsAs : from;
    ObjectNode row = MAPPER.createObjectNode().put("id", id).put("type", input.type).put("feature", input.feature)
      .put("against", against.path("id").asText()).put("refused", readsAs == null);
    if (input.mentioning != null) row.put("mentioning", input.mentioning);
    if (json != null) {
      row.set(scope.json, changes(against.get(scope.json), json));
      assertEquals(json, applyChanges(against.get(scope.json), row.get(scope.json)), id + ": the fixture rebuilds the input");
    }
    if (yaml != null) {
      row.set(scope.yaml, lineChanges(against.get(scope.yaml).asText(), yaml));
      assertEquals(yaml, applyLineChanges(against.get(scope.yaml).asText(), row.get(scope.yaml)), id + ": the fixture rebuilds the input");
    }
    return row;
  }

  // The fixture records each type's baseline whole, and every other case as what it changes: in its
  // JSON, the keys it sets and removes; in its YAML, the lines it replaces. A document read back from
  // YAML is recorded against the case's own JSON, which it mostly equals. Every case asserts that
  // what it records rebuilds exactly what Java wrote, so a reader of the fixture reads Java's output.

  private static final List<String> JSON_DOCUMENTS = List.of("json", "templateJson", "elementJson");
  private static final List<String> YAML_DOCUMENTS = List.of("yaml", "compactYaml", "templateYaml", "templateCompactYaml",
    "elementYaml", "elementCompactYaml");
  /**
   * A document read back from YAML, and the document of the case it is recorded against, in the order
   * the fixture records them. A {@code Map.of} iterates in an order that differs from one JVM run to
   * the next, so each regeneration reordered every case's keys.
   */
  private static final Map<String, String> READ_BACK = new LinkedHashMap<>();
  static {
    READ_BACK.put("elementJsonFromYaml", "elementJson");
    READ_BACK.put("templateJsonFromYaml", "templateJson");
    READ_BACK.put("jsonFromCompactYaml", "json");
    READ_BACK.put("jsonFromYaml", "json");
    READ_BACK.put("templateJsonFromCompactYaml", "templateJson");
    READ_BACK.put("elementJsonFromCompactYaml", "elementJson");
  }

  private static ObjectNode compress(ArrayNode cases) {
    ObjectNode bases = MAPPER.createObjectNode();
    for (JsonNode c : cases) {
      if (!c.path("feature").asText().equals("baseline")) continue;
      ObjectNode base = MAPPER.createObjectNode();
      for (String document : JSON_DOCUMENTS) base.set(document, c.get(document));
      for (String document : YAML_DOCUMENTS) base.set(document, c.get(document));
      bases.set(c.path("type").asText(), base);
    }
    ArrayNode compressed = MAPPER.createArrayNode();
    for (JsonNode c : cases) {
      JsonNode base = bases.get(c.path("type").asText());
      ObjectNode row = MAPPER.createObjectNode().put("id", c.path("id").asText()).put("type", c.path("type").asText())
        .put("feature", c.path("feature").asText());
      for (String document : JSON_DOCUMENTS) row.set(document, changes(base.get(document), c.get(document)));
      for (String document : YAML_DOCUMENTS) row.set(document, lineChanges(base.get(document).asText(), c.get(document).asText()));
      READ_BACK.forEach((document, against) -> row.set(document, changes(c.get(against), c.get(document))));
      assertEquals(c, expand(row, base), c.path("id").asText() + ": the fixture rebuilds what Java wrote");
      compressed.add(row);
    }
    ObjectNode fixture = MAPPER.createObjectNode();
    fixture.set("bases", bases);
    fixture.set("cases", compressed);
    return fixture;
  }

  /** The case a fixture row records, rebuilt from its type's baseline. */
  private static ObjectNode expand(JsonNode row, JsonNode base) {
    ObjectNode c = MAPPER.createObjectNode().put("id", row.path("id").asText()).put("type", row.path("type").asText())
      .put("feature", row.path("feature").asText());
    for (String document : JSON_DOCUMENTS) c.set(document, applyChanges(base.get(document), row.get(document)));
    for (String document : YAML_DOCUMENTS) c.put(document, applyLineChanges(base.get(document).asText(), row.get(document)));
    READ_BACK.forEach((document, against) -> c.set(document, applyChanges(c.get(against), row.get(document))));
    return c;
  }

  /** The keys `to` sets or removes relative to `from`, each at its path; a list or a scalar changes whole. */
  private static ArrayNode changes(JsonNode from, JsonNode to) {
    ArrayNode changes = MAPPER.createArrayNode();
    collectChanges(from, to, MAPPER.createArrayNode(), changes);
    return changes;
  }

  private static void collectChanges(JsonNode from, JsonNode to, ArrayNode path, ArrayNode changes) {
    if (from.equals(to)) return;
    if (from.isObject() && to.isObject()) {
      from.fieldNames().forEachRemaining(key -> {
        if (!to.has(key)) changes.add(MAPPER.createObjectNode().<ObjectNode>set("at", path.deepCopy().add(key)).put("remove", true));
      });
      to.fieldNames().forEachRemaining(key -> {
        if (from.has(key)) collectChanges(from.get(key), to.get(key), path.deepCopy().add(key), changes);
        else changes.add(MAPPER.createObjectNode().<ObjectNode>set("at", path.deepCopy().add(key)).set("set", to.get(key)));
      });
      return;
    }
    changes.add(MAPPER.createObjectNode().<ObjectNode>set("at", path).set("set", to));
  }

  private static JsonNode applyChanges(JsonNode from, JsonNode changes) {
    JsonNode result = from.deepCopy();
    for (JsonNode change : changes) {
      JsonNode at = change.get("at");
      if (at.isEmpty()) {
        result = change.get("set").deepCopy();
        continue;
      }
      ObjectNode parent = (ObjectNode) result;
      for (int i = 0; i < at.size() - 1; i++) parent = (ObjectNode) parent.get(at.get(i).asText());
      String key = at.get(at.size() - 1).asText();
      if (change.has("remove")) parent.remove(key);
      else parent.set(key, change.get("set").deepCopy());
    }
    return result;
  }

  /** The lines `to` replaces in `from`: how many to keep at each end, and what goes between. */
  private static ObjectNode lineChanges(String from, String to) {
    String[] a = from.split("\n", -1);
    String[] b = to.split("\n", -1);
    int prefix = 0;
    while (prefix < a.length && prefix < b.length && a[prefix].equals(b[prefix])) prefix++;
    int suffix = 0;
    while (suffix < a.length - prefix && suffix < b.length - prefix
      && a[a.length - 1 - suffix].equals(b[b.length - 1 - suffix])) suffix++;
    ArrayNode lines = MAPPER.createArrayNode();
    for (int i = prefix; i < b.length - suffix; i++) lines.add(b[i]);
    ObjectNode changes = MAPPER.createObjectNode();
    changes.set("keep", MAPPER.createArrayNode().add(prefix).add(suffix));
    changes.set("lines", lines);
    return changes;
  }

  private static String applyLineChanges(String from, JsonNode changes) {
    String[] a = from.split("\n", -1);
    int prefix = changes.get("keep").get(0).asInt();
    int suffix = changes.get("keep").get(1).asInt();
    List<String> lines = new ArrayList<>(Arrays.asList(a).subList(0, prefix));
    changes.get("lines").forEach(line -> lines.add(line.asText()));
    lines.addAll(Arrays.asList(a).subList(a.length - suffix, a.length));
    return String.join("\n", lines);
  }
}
