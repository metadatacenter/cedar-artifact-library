package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.core.json.JsonWriteFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.AttributeValueField;
import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.LinkField;
import org.metadatacenter.artifacts.model.core.LinkFieldInstance;
import org.metadatacenter.artifacts.model.core.ReservedNames;
import org.metadatacenter.artifacts.model.core.SectionBreakField;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.TextFieldInstance;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.model.validation.CedarValidator;
import org.metadatacenter.model.validation.IriReference;
import org.metadatacenter.model.validation.report.CedarValidationReport;
import org.metadatacenter.model.ResourceVersion;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every name, version, IRI and vocabulary-system rule, at each position the rule governs, as each Java checker judges
 * it; TypeScript reads the same cases.
 *
 * <p>Four rules are each implemented several times over: which names a child or an invented
 * attribute may take, what a version looks like, what an IRI is, and how a vocabulary's system is
 * spelled. The validator, this library's
 * JSON and YAML readers, the server's {@code ResourceVersion} and the TypeScript library each hold
 * their own copy. When the copies disagree, one component stores what another cannot read, or a
 * read silently changes what was stored.
 *
 * <p>Each case puts one input into one position of an artifact every checker accepts, and asks
 * each checker whether it takes the result unchanged, rewrites it or refuses it. The expected
 * verdict comes from the rule, not from any checker. A name {@link ReservedNames} reserves for
 * a child or for an attribute is refused there, and so is one with no visible character. A version is three numbers without leading
 * zeros, each of which fits an int, and is not 0.0.0. A field's value is an absolute RFC 3987 IRI
 * kept as spelled. Every other position holds an identifier, which is such an IRI without a space
 * separator; an empty link default is read as no default. The IRI of a property, a term or a class is
 * written in full too: a prefixed name such as {@code schema:name}, which is an IRI whose scheme is
 * {@code schema}, is refused there and nowhere else. A vocabulary's system is a lowercase letter
 * followed by lowercase letters, digits or hyphens. The validator cannot rewrite, so where a
 * reader is expected to, the validator is expected to accept. Where the rule has not been decided,
 * the case records the verdicts and expects nothing. A disagreement fails the matrix unless it is
 * listed in {@link #KNOWN}, and a listed one that no longer occurs fails it too.
 */
public class RuleConcordanceMatrixTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final ObjectMapper FIXTURE_WRITER = JsonMapper.builder()
      .enable(JsonWriteFeature.ESCAPE_NON_ASCII).build();
  private static final JsonArtifactRenderer JSON = new JsonArtifactRenderer();
  private static final Path FIXTURE = Path.of("src/test/resources/concordance/rule-matrix.json");

  private static final String ACCEPTED = "accepted";
  private static final String REWRITTEN = "rewritten";
  private static final String REFUSED = "refused";
  /** Refused, but with an exception outside the reader's {@link ArtifactParseException} contract. */
  private static final String CRASHED = "crashed";

  private static final String TEMPLATE_ID = "https://example.org/slot/template";
  private static final String ELEMENT_ID = "https://example.org/slot/element";
  private static final String INSTANCE_ID = "https://example.org/slot/instance";
  private static final String ELEMENT_INSTANCE_ID = "https://example.org/slot/element-instance";
  private static final String PROPERTY = "https://example.org/slot/property";
  private static final String CLASS = "https://example.org/slot/class";
  private static final String ONTOLOGY = "https://example.org/slot/ontology";
  private static final String DEFAULT_IRI = "https://example.org/slot/default";
  private static final String DERIVED_FROM = "https://example.org/slot/derived-from";
  private static final String VALUE_IRI = "https://example.org/slot/value";
  private static final String OCCURRENCE = "https://example.org/slot/occurrence";
  private static final String BRANCH = "https://example.org/slot/branch";
  private static final String ACTION_TERM = "https://example.org/slot/action-term";
  private static final String DEFAULT_TERM = "https://example.org/slot/default-term";
  private static final String TEMPLATE_CLASS = "https://example.org/slot/template-class";
  private static final String TEMPLATE_CLASSES = "https://example.org/slot/template-classes";
  private static final String ELEMENT_CLASS = "https://example.org/slot/element-class";
  private static final String INSTANCE_CLASS = "https://example.org/slot/instance-class";
  private static final String OCCURRENCE_CLASS = "https://example.org/slot/occurrence-class";
  private static final String ANSWER_CLASS = "https://example.org/slot/answer-class";

  /** A kind of artifact the matrix holds one example of, as JSON and as YAML. */
  private record Base(ObjectNode json, LinkedHashMap<String, Object> yaml) {}

  /**
   * Where a rule applies: an artifact of a kind, and the value it holds there, which a case replaces
   * with its input wherever that value occurs as a key or a string.
   */
  private record Position(String rule, String name, String base, String slot, @Nullable String sibling) {

    /** Whether the slot is an attribute's name, which may not take a key of an answer or an element occurrence. */
    private boolean attribute() {
      return name.startsWith("attribute name");
    }

    /** Whether the slot holds an IRI that is written in full: a property's, a term's or a class's. */
    private boolean standalone() {
      return rule.equals("iris") && STANDALONE.contains(name);
    }
  }

  private static final Set<String> STANDALONE = Set.of("property IRI", "class constraint", "branch constraint",
      "action term", "default term", "class a template gives its instances", "classes a template gives its instances",
      "class an element gives its occurrences", "attribute property IRI", "attribute property IRI in an occurrence",
      "attribute property IRI in an element instance", "instance class", "occurrence class", "answer class");

  private static final List<Position> POSITIONS = List.of(
      new Position("names", "template child key", "template", "slotchild", null),
      new Position("names", "element child key", "element", "slotchild", null),
      new Position("names", "attribute-value field key in a template", "template", "slotav", null),
      new Position("names", "attribute-value field key in an element", "element", "slotav", null),
      new Position("names", "attribute name in a template instance", "templateInstance", "slotattr", "slotchild"),
      new Position("names", "attribute name in a nested element instance", "templateInstance", "slotnestedattr", "slotelementchild"),
      new Position("names", "attribute name in an element instance", "elementInstance", "slotelementattr", "slotchild"),
      new Position("versions", "template version", "template", "4.5.6", null),
      new Position("versions", "element version", "element", "4.5.7", null),
      new Position("versions", "field version", "field", "4.5.8", null),
      new Position("versions", "static field version", "staticField", "4.5.9", null),
      new Position("iris", "template identifier", "template", TEMPLATE_ID, null),
      new Position("iris", "derived from", "template", DERIVED_FROM, null),
      new Position("iris", "property IRI", "template", PROPERTY, null),
      new Position("iris", "ontology constraint", "template", ONTOLOGY, null),
      new Position("iris", "class constraint", "template", CLASS, null),
      new Position("iris", "branch constraint", "template", BRANCH, null),
      new Position("iris", "action term", "template", ACTION_TERM, null),
      new Position("iris", "default term", "template", DEFAULT_TERM, null),
      new Position("iris", "class a template gives its instances", "typedTemplate", TEMPLATE_CLASS, null),
      new Position("iris", "classes a template gives its instances", "manyTypedTemplate", TEMPLATE_CLASSES, null),
      new Position("iris", "class an element gives its occurrences", "typedElement", ELEMENT_CLASS, null),
      new Position("iris", "default value", "template", DEFAULT_IRI, null),
      new Position("iris", "instance identifier", "templateInstance", INSTANCE_ID, null),
      new Position("iris", "based on", "templateInstance", TEMPLATE_ID, null),
      new Position("iris", "element occurrence identifier", "templateInstance", OCCURRENCE, null),
      new Position("iris", "attribute property IRI", "templateInstance", property("slotattr"), null),
      new Position("iris", "attribute property IRI in an occurrence", "templateInstance", property("slotnestedattr"), null),
      new Position("iris", "attribute property IRI in an element instance", "elementInstance", property("slotelementattr"), null),
      new Position("iris", "instance class", "templateInstance", INSTANCE_CLASS, null),
      new Position("iris", "occurrence class", "templateInstance", OCCURRENCE_CLASS, null),
      new Position("iris", "answer class", "templateInstance", ANSWER_CLASS, null),
      new Position("iris", "field value", "templateInstance", VALUE_IRI, null),
      new Position("systems", "ontology constraint system", "template", "slot-ontology-system", null),
      new Position("systems", "class constraint system", "template", "slot-class-system", null),
      new Position("systems", "branch constraint system", "template", "slot-branch-system", null));

  /** Inputs that stand for another name in the same position, resolved when a case is built. */
  private static final String SIBLING = "<sibling child key>";
  private static final String DUPLICATE = "<another attribute in the same field>";

  private static final List<String> NAMES = List.of("ordinary", "Ordinary Name", "Gr\u00f6\u00dfe", "a/b", "@foo", "@id",
      "@context", "@type", "@value", "@language", "schema:name", "schema:description", "schema:identifier",
      "schema:isBasedOn", "pav:derivedFrom", "pav:createdOn", "oslc:modifiedBy", "rdfs:label", "skos:prefLabel",
      "skos:notation", "skos:altLabel", "_annotations", "__proto__", "constructor", "prototype", "name",
      "description", "id", "type", "children", "isBasedOn", "derivedFrom", "annotations", "createdOn", "value", "label",
      "notation", "prefLabel", "language", "datatype", "instanceType", "vocabulary", "sourceSystem",
      "Language", "propertyIri", "", " ",
      "\u001c", "\u001d", "\u001e", "\u001f", "\u00a0", "\u2007", "\u202f", "\ufeff",
      "é", "e\u0301", "\ud83d\ude00", SIBLING, DUPLICATE);

  private static final List<String> VERSIONS = List.of("1.0.0", "0.0.1", "10.20.30", "0.0.0", "01.2.3", "1.02.3",
      "1.0", "1", "1.2.3.4", "1.2.3-rc1", "v1.0.0", " 1.0.0", "1.0.0 ", "", "banana", "2147483647.0.0",
      "2147483648.0.0", "99999999999.0.0");

  private static final List<String> IRIS = List.of("https://example.org/plain", "https://example.org/Niger\u00a0NER",
      "https://example.org/Niger%C2%A0NER", "https://example.org/caf\u00e9", "https://example.org/\u2003term",
      "https://example.org/\ud83d\ude00", "https://example.org/?q=\ue000", "urn:example:Niger\u00a0NER", "",
      "relative/path", "https://example.org/a b", "https://example.org/a\tb", "https://example.org/\u0085",
      "https://example.org/%xx", "https://example.org/a#b#c", "://example.org/a", "https://example.org/\ud800",
      "https://example.org/\uffff", "https://example.org/\ue000", "https://example.org/#\ue000");

  /** Names a prefix could stand for: each is an absolute IRI by its syntax, and none is written in full. */
  private static final List<String> PREFIXED = List.of("schema:name", "rdfs:label", "bhadz:link", "xsd:string",
      "SCHEMA:name", "schema:", "doi:name", "did:name", "tag:name", "tel:name", "mailto:name", "data:name");

  /** IRIs written in full whose scheme is not http or https, each with the syntax of its own scheme. */
  private static final List<String> OPAQUE = List.of("urn:example", "mailto:someone@example.org", "did:example:123",
      "doi:10.1000/182", "tag:example.org,2026:term", "tel:+16505550100", "data:,term", "info:/term", "HTTPS://example.org/a");

  private static final List<String> SYSTEMS = List.of("bioportal", "bioportal-current", "fhir", "a", "a1", "a-",
      "BioPortal", "bioPortal", "1a", "-a", "bio portal", " bioportal", "bioportal ", "bioportal\n", "bio_portal",
      "bio.portal", "https://data.bioontology.org", "caf\u00e9", " ", "");

  /** One checker's verdict on one case, where it differs from the rule's or, with no rule, from the JSON reader's. */
  private record Disagreement(Position position, String input, String checker, String verdict) {}

  /** A class of disagreement that is open on purpose, with why. */
  private record Known(String name, String reason, Predicate<Disagreement> matches) {}

  private static final Set<String> RELATIVE = Set.of("", "relative/path");

  /** The one position whose IRI is a value someone entered rather than an identifier. */
  private static final String FIELD_VALUE = "field value";

  /** The one position where an empty IRI is read as no value rather than refused. */
  private static final String DEFAULT_VALUE = "default value";

  /**
   * The disagreements that are decisions still to be made. The matrix fails on a disagreement no
   * entry matches and on an entry that matches nothing, so each one goes when it is decided.
   */
  private static final List<Known> KNOWN = List.of(
      new Known("relative references in a field value", "A link or controlled-term value is what someone "
          + "entered, and 179 production instances hold a relative one. The rule that refuses a relative "
          + "identifier does not reach a value, and nobody has ruled on one.",
          d -> d.position().name().equals(FIELD_VALUE) && RELATIVE.contains(d.input())
              && !d.verdict().equals(REFUSED)));

  private static Map<String, Base> bases() {
    // Every child states its property, as the editors' children do.
    var nestedText = TextField.builder().withName("Nested text")
        .withJsonLdId(URI.create("https://example.org/fields/nested-text"))
        .withPropertyUri(URI.create(property("slotelementchild"))).build();
    var nestedAttributes = AttributeValueField.builder().withName("Nested attributes")
        .withJsonLdId(URI.create("https://example.org/fields/nested-attributes")).build();
    var group = ElementSchemaArtifact.builder().withName("Group")
        .withJsonLdId(URI.create("https://example.org/elements/group")).withPropertyUri(URI.create(property("group")))
        .withFieldSchema("slotelementchild", nestedText).withFieldSchema("slotelementav", nestedAttributes).build();
    var text = TextField.builder().withName("Text").withJsonLdId(URI.create("https://example.org/fields/text"))
        .withPropertyUri(URI.create(PROPERTY)).build();
    var attributes = AttributeValueField.builder().withName("Attributes")
        .withJsonLdId(URI.create("https://example.org/fields/attributes")).build();
    var term = ControlledTermField.builder().withName("Term").withJsonLdId(URI.create("https://example.org/fields/term"))
        .withPropertyUri(URI.create(property("term")))
        .withOntologyValueConstraint(URI.create(ONTOLOGY), "SLOT", "Slot ontology")
        .withClassValueConstraint(URI.create(CLASS), "SLOT", "Slot class", "Slot class", ValueType.ONTOLOGY_CLASS)
        .withOntologyValueConstraint(new OntologyValueConstraint(
            Optional.of(URI.create("https://example.org/ontologies/system")), "ONTOLOGY", "Ontology system", Optional.empty(),
            Optional.empty(), Optional.of("slot-ontology-system"), Optional.empty()))
        .withClassValueConstraint(new ClassValueConstraint(URI.create("https://example.org/classes/system"), "CLASS",
            "Class system", "Class system", ValueType.ONTOLOGY_CLASS, Optional.empty(), Optional.of("slot-class-system"),
            Optional.empty()))
        .withBranchValueConstraint(new BranchValueConstraint(URI.create("https://example.org/branches/system"), "BRANCH",
            "BRANCH", "Branch system", 0, Optional.empty(), Optional.of("slot-branch-system"), Optional.empty()))
        .withBranchValueConstraint(new BranchValueConstraint(URI.create(BRANCH), "SLOT", "SLOT", "Slot branch", 0,
            Optional.empty(), Optional.empty(), Optional.empty()))
        .withValueConstraintsAction(URI.create(ACTION_TERM), "SLOT", ValueType.ONTOLOGY_CLASS,
            ValueConstraintsActionType.DELETE, URI.create("https://example.org/ontologies/slot"))
        .withDefaultValue(URI.create(DEFAULT_TERM), "Default term")
        .build();
    var link = LinkField.builder().withName("Link").withJsonLdId(URI.create("https://example.org/fields/link"))
        .withPropertyUri(URI.create(property("link")))
        .withDefaultValue(URI.create(DEFAULT_IRI)).build();
    var template = TemplateSchemaArtifact.builder().withName("Rules").withJsonLdId(URI.create(TEMPLATE_ID))
        .withVersion(Version.fromString("4.5.6")).withDerivedFrom(URI.create(DERIVED_FROM))
        .withFieldSchema("slotchild", text).withElementSchema("group", group).withFieldSchema("slotav", attributes)
        .withFieldSchema("term", term).withFieldSchema("link", link).build();
    var typedTemplate = TemplateSchemaArtifact.builder().withName("Typed").withJsonLdId(URI.create(TEMPLATE_ID))
        .withInstanceJsonLdType(URI.create(TEMPLATE_CLASS)).withFieldSchema("slotchild", text).build();
    var manyTypedTemplate = TemplateSchemaArtifact.builder().withName("Typed").withJsonLdId(URI.create(TEMPLATE_ID))
        .withInstanceJsonLdTypes(List.of(URI.create("https://example.org/classes/first"), URI.create(TEMPLATE_CLASSES)))
        .withFieldSchema("slotchild", text).build();
    var typedElement = ElementSchemaArtifact.builder().withName("Typed element").withJsonLdId(URI.create(ELEMENT_ID))
        .withInstanceJsonLdType(URI.create(ELEMENT_CLASS)).withFieldSchema("slotchild", text).build();

    var element = ElementSchemaArtifact.builder().withName("Rules element").withJsonLdId(URI.create(ELEMENT_ID))
        .withVersion(Version.fromString("4.5.7"))
        .withFieldSchema("slotchild", TextField.builder().withName("Element text")
            .withJsonLdId(URI.create("https://example.org/fields/element-text"))
            .withPropertyUri(URI.create(property("element-text"))).build())
        .withFieldSchema("slotav", AttributeValueField.builder().withName("Element attributes")
            .withJsonLdId(URI.create("https://example.org/fields/element-attributes")).build())
        .build();
    var field = TextField.builder().withName("Rules field").withJsonLdId(URI.create("https://example.org/slot/field"))
        .withVersion(Version.fromString("4.5.8")).build();
    var staticField = SectionBreakField.builder().withName("Rules section")
        .withJsonLdId(URI.create("https://example.org/slot/static-field")).withVersion(Version.fromString("4.5.9"))
        .build();

    var nested = ElementInstanceArtifact.builder().withJsonLdId(URI.create(OCCURRENCE))
        .withJsonLdType(URI.create(OCCURRENCE_CLASS))
        .withJsonLdContextEntry("slotelementchild", URI.create(property("slotelementchild")))
        .withSingleInstanceFieldInstance("slotelementchild", TextFieldInstance.builder().withValue("nested").build())
        .withJsonLdContextEntry("slotnestedattr", URI.create(property("slotnestedattr")))
        .withAttributeValueFieldGroup("slotelementav", attributes("slotnestedattr")).build();
    var instance = TemplateInstanceArtifact.builder().withName("Rules instance").withJsonLdId(URI.create(INSTANCE_ID))
        .withJsonLdType(URI.create(INSTANCE_CLASS))
        .withIsBasedOn(URI.create(TEMPLATE_ID)).withJsonLdContextEntry("slotchild", URI.create(PROPERTY))
        .withJsonLdContextEntry("group", URI.create(property("group")))
        .withJsonLdContextEntry("term", URI.create(property("term")))
        .withJsonLdContextEntry("link", URI.create(property("link")))
        .withSingleInstanceFieldInstance("slotchild", TextFieldInstance.builder().withValue("text").build())
        .withSingleInstanceElementInstance("group", nested)
        .withJsonLdContextEntry("slotattr", URI.create(property("slotattr")))
        .withJsonLdContextEntry("slotattrtwo", URI.create(property("slotattrtwo")))
        .withAttributeValueFieldGroup("slotav", attributes("slotattr", "slotattrtwo"))
        .withSingleInstanceFieldInstance("term", FieldInstanceArtifact.createWithIri(List.of(URI.create(ANSWER_CLASS)),
            Optional.of("https://example.org/terms/answer"), Optional.empty(), Optional.of("Answer"), Optional.empty(),
            Optional.empty(), Optional.empty(), false))
        .withSingleInstanceFieldInstance("link", LinkFieldInstance.builder().withValue(URI.create(VALUE_IRI)).build())
        .build();
    var elementInstance = ElementInstanceArtifact.builder().withJsonLdId(URI.create(ELEMENT_INSTANCE_ID))
        .withJsonLdContextEntry("slotchild", URI.create(property("element-text")))
        .withSingleInstanceFieldInstance("slotchild", TextFieldInstance.builder().withValue("text").build())
        .withJsonLdContextEntry("slotelementattr", URI.create(property("slotelementattr")))
        .withAttributeValueFieldGroup("slotav", attributes("slotelementattr")).build();

    var yaml = new YamlArtifactRenderer(false);
    Map<String, Base> bases = new LinkedHashMap<>();
    bases.put("template", new Base(JSON.renderTemplateSchemaArtifact(template), yaml.renderTemplateSchemaArtifact(template)));
    bases.put("typedTemplate", new Base(JSON.renderTemplateSchemaArtifact(typedTemplate),
        yaml.renderTemplateSchemaArtifact(typedTemplate)));
    bases.put("manyTypedTemplate", new Base(JSON.renderTemplateSchemaArtifact(manyTypedTemplate),
        yaml.renderTemplateSchemaArtifact(manyTypedTemplate)));
    bases.put("typedElement", new Base(JSON.renderElementSchemaArtifact(typedElement),
        yaml.renderElementSchemaArtifact(typedElement)));
    bases.put("element", new Base(JSON.renderElementSchemaArtifact(element), yaml.renderElementSchemaArtifact(element)));
    bases.put("field", new Base(JSON.renderFieldSchemaArtifact(field), yaml.renderFieldSchemaArtifact(field)));
    bases.put("staticField", new Base(JSON.renderFieldSchemaArtifact(staticField),
        yaml.renderFieldSchemaArtifact(staticField)));
    bases.put("templateInstance", new Base(JSON.renderTemplateInstanceArtifact(instance),
        yaml.renderTemplateInstanceArtifact(instance)));
    bases.put("elementInstance", new Base(JSON.renderElementInstanceArtifact(elementInstance),
        yaml.renderElementInstanceArtifact(elementInstance)));
    return bases;
  }

  private static String property(String child) {
    return "https://example.org/properties/" + child;
  }

  private static LinkedHashMap<String, FieldInstanceArtifact> attributes(String... names) {
    var attributes = new LinkedHashMap<String, FieldInstanceArtifact>();
    for (String name : names) attributes.put(name, TextFieldInstance.builder().withValue("value of " + name).build());
    return attributes;
  }

  /** A copy of a JSON tree with every key and string equal to {@code from} replaced by {@code to}. */
  private static JsonNode replaceJson(JsonNode node, String from, String to) {
    if (node.isTextual()) return node.asText().equals(from) ? TextNode.valueOf(to) : node;
    if (node.isArray()) {
      ArrayNode copy = MAPPER.createArrayNode();
      node.forEach(item -> copy.add(replaceJson(item, from, to)));
      return copy;
    }
    if (node.isObject()) {
      ObjectNode copy = MAPPER.createObjectNode();
      node.fields().forEachRemaining(entry ->
          copy.set(entry.getKey().equals(from) ? to : entry.getKey(), replaceJson(entry.getValue(), from, to)));
      return copy;
    }
    return node;
  }

  /** The same replacement in a YAML tree. */
  private static Object replaceYaml(Object node, String from, String to) {
    if (node instanceof String text) return text.equals(from) ? to : text;
    if (node instanceof List<?> list) {
      List<Object> copy = new ArrayList<>();
      list.forEach(item -> copy.add(replaceYaml(item, from, to)));
      return copy;
    }
    if (node instanceof Map<?, ?> map) {
      LinkedHashMap<String, Object> copy = new LinkedHashMap<>();
      map.forEach((key, value) -> copy.put(key.equals(from) ? to : (String) key, replaceYaml(value, from, to)));
      return copy;
    }
    return node;
  }

  private static boolean holds(JsonNode node, String value) {
    if (node.isTextual()) return node.asText().equals(value);
    if (node.isObject()) {
      var fields = node.fields();
      while (fields.hasNext()) {
        var entry = fields.next();
        if (entry.getKey().equals(value) || holds(entry.getValue(), value)) return true;
      }
      return false;
    }
    if (node.isArray()) for (JsonNode item : node) if (holds(item, value)) return true;
    return false;
  }

  private static String validator(String base, ObjectNode document, Map<String, Base> bases) throws Exception {
    var report = report(base, document, bases);
    return report.getValidationStatus().equals(CedarValidationReport.IS_VALID) ? ACCEPTED : REFUSED;
  }

  private static org.metadatacenter.model.validation.report.ValidationReport report(String base, ObjectNode document,
                                                                                  Map<String, Base> bases)
      throws Exception {
    var validator = new CedarValidator();
    return switch (base) {
      case "template", "typedTemplate", "manyTypedTemplate" -> validator.validateTemplate(document);
      case "element", "typedElement" -> validator.validateTemplateElement(document);
      case "field", "staticField" -> validator.validateTemplateField(document);
      case "templateInstance" -> validator.validateTemplateInstance(document, requireNonNull(bases.get("template")).json());
      case "elementInstance" -> validator.validateElementInstance(document, requireNonNull(bases.get("element")).json());
      default -> throw new IllegalArgumentException(base);
    };
  }

  private static String jsonReader(String base, ObjectNode document) {
    var reader = new JsonArtifactReader();
    ObjectNode written;
    try {
      written = switch (base) {
        case "template", "typedTemplate", "manyTypedTemplate" -> JSON.renderTemplateSchemaArtifact(reader.readTemplateSchemaArtifact(document.deepCopy()));
        case "element", "typedElement" -> JSON.renderElementSchemaArtifact(reader.readElementSchemaArtifact(document.deepCopy()));
        case "field", "staticField" -> JSON.renderFieldSchemaArtifact(reader.readFieldSchemaArtifact(document.deepCopy()));
        case "templateInstance" ->
            JSON.renderTemplateInstanceArtifact(reader.readTemplateInstanceArtifact(document.deepCopy()));
        case "elementInstance" ->
            JSON.renderElementInstanceArtifact(reader.readElementInstanceArtifact(document.deepCopy()));
        default -> throw new IllegalArgumentException(base);
      };
    } catch (ArtifactParseException | IllegalArgumentException | IllegalStateException refused) {
      return REFUSED;
    } catch (RuntimeException crashed) {
      return CRASHED;
    }
    return written.equals(document) ? ACCEPTED : REWRITTEN;
  }

  @SuppressWarnings("unchecked")
  private static String yamlReader(String base, LinkedHashMap<String, Object> document) {
    var reader = new YamlArtifactReader(false);
    var renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> written;
    try {
      written = switch (base) {
        case "template", "typedTemplate", "manyTypedTemplate" -> renderer.renderTemplateSchemaArtifact(reader.readTemplateSchemaArtifact(document));
        case "element", "typedElement" -> renderer.renderElementSchemaArtifact(reader.readElementSchemaArtifact(document));
        case "field", "staticField" -> renderer.renderFieldSchemaArtifact(reader.readFieldSchemaArtifact(document));
        case "templateInstance" -> renderer.renderTemplateInstanceArtifact(reader.readTemplateInstanceArtifact(document));
        case "elementInstance" -> renderer.renderElementInstanceArtifact(reader.readElementInstanceArtifact(document));
        default -> throw new IllegalArgumentException(base);
      };
    } catch (ArtifactParseException | IllegalArgumentException | IllegalStateException refused) {
      return REFUSED;
    } catch (RuntimeException crashed) {
      return CRASHED;
    }
    return MAPPER.valueToTree(written).equals(MAPPER.valueToTree(document)) ? ACCEPTED : REWRITTEN;
  }

  /** The verdict the rule gives, or null where the rule has not been decided. */
  private static String expected(Position position, String input) {
    return switch (position.rule()) {
      case "names" -> {
        if (input.isBlank() || input.equals(SIBLING) || input.equals(DUPLICATE)) yield REFUSED;
        boolean reserved = position.attribute() ? ReservedNames.isReservedAttributeName(input)
            : ReservedNames.isReservedName(input);
        yield reserved ? REFUSED : ACCEPTED;
      }
      case "versions" -> {
        if (!input.matches("(0|[1-9]\\d*)\\.(0|[1-9]\\d*)\\.(0|[1-9]\\d*)") || input.equals("0.0.0")) yield REFUSED;
        boolean fits = true;
        for (String part : input.split("\\.")) fits &= part.length() < 10 || Long.parseLong(part) <= Integer.MAX_VALUE;
        yield fits ? ACCEPTED : REFUSED;
      }
      case "iris" -> {
        if (input.isEmpty() && position.name().equals(DEFAULT_VALUE)) yield REWRITTEN;
        boolean identifier = !position.name().equals(FIELD_VALUE);
        if (position.standalone() && PREFIXED.contains(input)) yield REFUSED;
        if (identifier && input.codePoints().anyMatch(Character::isSpaceChar)) yield REFUSED;
        try {
          yield !input.isEmpty() && IriReference.toUri(input).isAbsolute() ? ACCEPTED : REFUSED;
        } catch (Exception notAnIri) {
          yield REFUSED;
        }
      }
      case "systems" -> input.matches("[a-z][a-z0-9-]*") ? ACCEPTED : REFUSED;
      default -> throw new IllegalArgumentException(position.rule());
    };
  }

  private static String resolve(Position position, String input) {
    if (input.equals(SIBLING)) return requireNonNull(position.sibling());
    if (input.equals(DUPLICATE)) return "slotattrtwo";
    return input;
  }

  private static List<String> inputs(Position position) {
    return switch (position.rule()) {
      case "names" -> NAMES.stream().filter(name -> !(name.equals(SIBLING) && position.sibling() == null))
          .filter(name -> !(name.equals(DUPLICATE) && !position.slot().equals("slotattr"))).toList();
      case "versions" -> VERSIONS;
      case "iris" -> Stream.of(IRIS, PREFIXED, OPAQUE).flatMap(List::stream).toList();
      case "systems" -> SYSTEMS;
      default -> throw new IllegalArgumentException(position.rule());
    };
  }

  @Test
  @SuppressWarnings("unchecked")
  public void ruleConcordanceMatrix() throws Exception {
    Map<String, Base> bases = bases();
    for (var entry : bases.entrySet()) {
      Base base = entry.getValue();
      assertEquals(ACCEPTED, validator(entry.getKey(), base.json(), bases), entry.getKey() + ": the validator: "
          + MAPPER.valueToTree(report(entry.getKey(), base.json(), bases).getErrors()));
      assertEquals(ACCEPTED, jsonReader(entry.getKey(), base.json()), entry.getKey() + ": the JSON reader");
      assertEquals(ACCEPTED, yamlReader(entry.getKey(), base.yaml()), entry.getKey() + ": the YAML reader");
    }

    ArrayNode positions = MAPPER.createArrayNode();
    Map<String, Disagreement> disagreements = new TreeMap<>();
    for (Position position : POSITIONS) {
      ArrayNode cases = positions.addObject().put("rule", position.rule()).put("name", position.name())
          .put("base", position.base()).put("slot", position.slot()).putArray("cases");
      Base base = requireNonNull(bases.get(position.base()));
      assertTrue(holds(base.json(), position.slot()), position.name() + ": the JSON holds the slot");
      boolean inYaml = holds(MAPPER.valueToTree(base.yaml()), position.slot());
      for (String input : inputs(position)) {
        String value = resolve(position, input);
        String id = position.name() + " / " + FIXTURE_WRITER.writeValueAsString(input);
        ObjectNode json = (ObjectNode) replaceJson(base.json(), position.slot(), value);
        var yaml = (LinkedHashMap<String, Object>) replaceYaml(base.yaml(), position.slot(), value);

        ObjectNode verdicts = MAPPER.createObjectNode();
        verdicts.put("validator", validator(position.base(), json, bases));
        // A reader that has no template cannot tell an attribute from the sibling it collides with,
        // and a YAML mapping cannot hold one key twice, so those lanes have nothing to say.
        if (!input.equals(SIBLING)) verdicts.put("json", jsonReader(position.base(), json));
        if (inYaml && !input.equals(DUPLICATE)) verdicts.put("yaml", yamlReader(position.base(), yaml));
        if (position.rule().equals("versions")) {
          verdicts.put("resourceVersion", ResourceVersion.forValueWithValidation(value).isValid() ? ACCEPTED : REFUSED);
        }

        String expected = expected(position, input);
        ObjectNode result = cases.addObject().put("input", input);
        // An input standing for another name says which.
        if (!value.equals(input)) result.put("value", value);
        if (expected == null) result.putNull("expected"); else result.put("expected", expected);
        result.set("java", verdicts);

        verdicts.fields().forEachRemaining(verdict -> {
          String wanted = expected != null && expected.equals(REWRITTEN) && verdict.getKey().equals("validator")
              ? ACCEPTED : expected;
          boolean agrees = wanted == null ? verdict.getValue().asText().equals(verdicts.path("json").asText())
              : verdict.getValue().asText().equals(wanted);
          if (!agrees) disagreements.put(id + " / " + verdict.getKey(),
              new Disagreement(position, input, verdict.getKey(), verdict.getValue().asText()));
        });
      }
    }

    ObjectNode fixture = MAPPER.createObjectNode();
    ObjectNode fixtureBases = fixture.putObject("bases");
    bases.forEach((name, base) -> fixtureBases.putObject(name).<ObjectNode>set("json", base.json())
        .set("yaml", MAPPER.valueToTree(base.yaml())));
    fixture.set("positions", positions);

    List<String> opened = disagreements.entrySet().stream()
        .filter(entry -> KNOWN.stream().noneMatch(known -> known.matches().test(entry.getValue())))
        .map(entry -> entry.getKey() + ": " + entry.getValue().verdict()).toList();
    List<String> closed = KNOWN.stream()
        .filter(known -> disagreements.values().stream().noneMatch(known.matches())).map(Known::name).toList();
    Files.writeString(Path.of("target/rule-matrix-disagreements.txt"), String.join("\n", opened) + "\n");
    assertTrue(opened.isEmpty() && closed.isEmpty(), "Unlisted disagreements:\n  " + String.join("\n  ", opened)
        + "\nListed disagreements that no longer occur:\n  " + String.join("\n  ", closed));

    if (Boolean.getBoolean("updateRuleConcordance")) {
      Files.createDirectories(FIXTURE.getParent());
      Files.writeString(FIXTURE, FIXTURE_WRITER.writerWithDefaultPrettyPrinter().writeValueAsString(fixture) + "\n");
    }
    assertTrue(Files.exists(FIXTURE), "Generate with -DupdateRuleConcordance=true");
    assertEquals(MAPPER.readTree(Files.readString(FIXTURE)), fixture,
        "Java matrix fixtures are stale; regenerate and refresh the TypeScript concordance fixture");
  }
}
