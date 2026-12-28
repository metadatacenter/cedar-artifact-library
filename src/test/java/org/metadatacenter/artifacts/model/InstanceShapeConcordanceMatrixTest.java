package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.LinkField;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.model.validation.CedarValidator;
import org.metadatacenter.model.validation.report.ErrorItem;
import org.metadatacenter.model.validation.report.ValidationReport;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Whether the server would store an instance of one template, for instance shapes the shared corpus
 * holds no example of: an {@code @context} that is not an object, an {@code @id} or a
 * {@code schema:isBasedOn} of the wrong type, a field value of the wrong shape, and the like.
 *
 * <p>The verdict is the one {@code cedar-model-validation-library} gives the instance as it stands,
 * which is the verdict the server applies to a write. The embeddable editor decides whether an owner may
 * save with the TypeScript library, so the TypeScript library's CI holds that decision to each verdict
 * recorded here. Each case states the verdict expected of it, and the test asserts that the validator
 * gives it, so a change in the validator's judgement fails here before the fixture moves.
 *
 * <p>The fixture holds the template, written by this library, and one stored instance the validator
 * accepts. Each case changes that instance with JSON Patch {@code add} and {@code remove} operations,
 * and records the verdict and where the validator places its errors.
 */
public class InstanceShapeConcordanceMatrixTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final Path FIXTURE = Path.of("src/test/resources/concordance/instance-shape-matrix.json");
  private static final String TEMPLATE_ID = "https://example.org/templates/shapes";
  private static final String TITLE_PROPERTY = "https://example.org/properties/title";
  private static final String NAME_PROPERTY = "https://example.org/properties/name";

  private static ObjectNode template() {
    var title = TextField.builder().withName("Title").withJsonLdId(URI.create("https://example.org/fields/title"))
        .withPropertyUri(URI.create(TITLE_PROPERTY)).build();
    var keyword = TextField.builder().withName("Keyword").withPropertyUri(URI.create("https://example.org/properties/keyword")).withJsonLdId(URI.create("https://example.org/fields/keyword"))
        .withIsMultiple(true).withMinItems(0).build();
    var homepage = LinkField.builder().withName("Homepage").withPropertyUri(URI.create("https://example.org/properties/homepage")).withJsonLdId(URI.create("https://example.org/fields/homepage"))
        .build();
    var name = TextField.builder().withName("Name").withJsonLdId(URI.create("https://example.org/fields/name"))
        .withPropertyUri(URI.create(NAME_PROPERTY)).build();
    var author = ElementSchemaArtifact.builder().withJsonLdId(URI.create("https://example.org/elements/author"))
        .withName("Author").withPropertyUri(URI.create("https://example.org/properties/author")).withDescription("Author").withFieldSchema(name).build();
    var template = TemplateSchemaArtifact.builder().withJsonLdId(URI.create(TEMPLATE_ID)).withName("Shapes")
        .withDescription("Instance shapes").withFieldSchema(title).withFieldSchema(keyword).withFieldSchema(homepage)
        .withElementSchema("Author", author).build();
    return new JsonArtifactRenderer().renderTemplateSchemaArtifact(template);
  }

  /** An instance of the template as the server stores it: named, stamped and with every identifier minted. */
  private static final String INSTANCE = """
      {
        "@context": {
          "rdfs": "http://www.w3.org/2000/01/rdf-schema#",
          "xsd": "http://www.w3.org/2001/XMLSchema#",
          "pav": "http://purl.org/pav/",
          "schema": "http://schema.org/",
          "oslc": "http://open-services.net/ns/core#",
          "skos": "http://www.w3.org/2004/02/skos/core#",
          "rdfs:label": {"@type": "xsd:string"},
          "schema:isBasedOn": {"@type": "@id"},
          "schema:name": {"@type": "xsd:string"},
          "schema:description": {"@type": "xsd:string"},
          "pav:derivedFrom": {"@type": "@id"},
          "pav:createdOn": {"@type": "xsd:dateTime"},
          "pav:createdBy": {"@type": "@id"},
          "pav:lastUpdatedOn": {"@type": "xsd:dateTime"},
          "oslc:modifiedBy": {"@type": "@id"},
          "skos:notation": {"@type": "xsd:string"},
          "Keyword": "https://example.org/properties/keyword",
          "Homepage": "https://example.org/properties/homepage",
          "Author": "https://example.org/properties/author",
          "Title": "https://example.org/properties/title"
        },
        "@id": "https://repo.metadatacenter.org/template-instances/00000000-0000-4000-8000-000000000001",
        "schema:isBasedOn": "https://example.org/templates/shapes",
        "schema:name": "Shapes instance",
        "schema:description": "",
        "pav:createdOn": "2026-01-01T00:00:00-08:00",
        "pav:createdBy": "https://metadatacenter.org/users/00000000-0000-4000-8000-000000000000",
        "pav:lastUpdatedOn": "2026-01-01T00:00:00-08:00",
        "oslc:modifiedBy": "https://metadatacenter.org/users/00000000-0000-4000-8000-000000000000",
        "Title": {"@value": "Cardiology cohort"},
        "Keyword": [{"@value": "heart"}, {"@value": "cohort"}],
        "Homepage": {"@id": "https://example.org/cohort"},
        "Author": {
          "@context": {"Name": "https://example.org/properties/name"},
          "@id": "https://repo.metadatacenter.org/template-element-instances/00000000-0000-4000-8000-000000000001",
          "Name": {"@value": "Ada Lovelace"}
        }
      }
      """;

  private record Case(String id, List<Map<String, Object>> patch, boolean valid) {}

  // The operations, and every value with more than one key, keep their keys in the order written, so
  // the fixture reads the same from one run to the next.
  private static Map<String, Object> put(String path, @Nullable Object value) {
    var operation = ordered("op", "add", "path", path);
    operation.put("value", value);
    return operation;
  }

  private static Map<String, Object> drop(String path) {
    return ordered("op", "remove", "path", path);
  }

  private static Map<String, Object> ordered(Object... keysAndValues) {
    Map<String, Object> map = new LinkedHashMap<>();
    for (int i = 0; i < keysAndValues.length; i += 2) map.put((String) keysAndValues[i], keysAndValues[i + 1]);
    return map;
  }

  private static Case valid(String id, Map<String, Object> operation) {
    return new Case(id, List.of(operation), true);
  }

  private static Case refused(String id, Map<String, Object> operation) {
    return new Case(id, List.of(operation), false);
  }

  /** The cases, each with the verdict the validator gives it. */
  private static List<Case> cases() {
    String user = "https://metadatacenter.org/users/00000000-0000-4000-8000-000000000000";
    Map<String, Object> elementContext = Map.of("Name", NAME_PROPERTY);
    List<Case> cases = new ArrayList<>();
    cases.add(new Case("baseline", List.of(), true));

    // A JSON-LD context may be a string, a list or null, but an instance's is an object.
    cases.add(refused("context-string", put("/@context", "http://schema.org/")));
    cases.add(refused("context-array", put("/@context", List.of("http://schema.org/"))));
    cases.add(refused("context-number", put("/@context", 5)));
    cases.add(refused("context-null", put("/@context", null)));
    cases.add(refused("context-missing", drop("/@context")));
    cases.add(refused("context-empty", put("/@context", Map.of())));
    cases.add(refused("element-context-string", put("/Author/@context", NAME_PROPERTY)));
    cases.add(refused("element-context-array", put("/Author/@context", List.of(elementContext))));
    cases.add(refused("element-context-null", put("/Author/@context", null)));
    cases.add(refused("element-context-missing", drop("/Author/@context")));

    // An identifier is a string.
    cases.add(refused("id-number", put("/@id", 5)));
    cases.add(refused("id-boolean", put("/@id", true)));
    cases.add(refused("id-array", put("/@id", List.of(TEMPLATE_ID))));
    cases.add(refused("id-object", put("/@id", Map.of("@id", TEMPLATE_ID))));
    cases.add(refused("id-empty", put("/@id", "")));
    // The schema admits a null identifier, the form an instance awaiting one takes.
    cases.add(valid("id-null", put("/@id", null)));
    cases.add(valid("element-id-null", put("/Author/@id", null)));
    cases.add(refused("element-id-number", put("/Author/@id", 5)));
    cases.add(refused("element-id-array", put("/Author/@id", List.of(TEMPLATE_ID))));

    // An instance names the template it is based on, by its identifier.
    cases.add(refused("based-on-missing", drop("/schema:isBasedOn")));
    cases.add(refused("based-on-null", put("/schema:isBasedOn", null)));
    cases.add(refused("based-on-number", put("/schema:isBasedOn", 5)));
    cases.add(refused("based-on-array", put("/schema:isBasedOn", List.of(TEMPLATE_ID))));
    cases.add(refused("based-on-object", put("/schema:isBasedOn", Map.of("@id", TEMPLATE_ID))));
    cases.add(refused("based-on-empty", put("/schema:isBasedOn", "")));

    // An instance's name and description are text, and the provenance the server stamps has its types.
    cases.add(refused("name-number", put("/schema:name", 5)));
    cases.add(refused("name-null", put("/schema:name", null)));
    cases.add(refused("description-number", put("/schema:description", 5)));
    cases.add(refused("description-missing", drop("/schema:description")));
    cases.add(refused("created-by-number", put("/pav:createdBy", 5)));
    cases.add(refused("created-by-empty", put("/pav:createdBy", "")));
    cases.add(refused("created-on-number", put("/pav:createdOn", 5)));
    cases.add(refused("last-updated-on-boolean", put("/pav:lastUpdatedOn", true)));
    cases.add(refused("modified-by-array", put("/oslc:modifiedBy", List.of(user))));

    // A field value has the shape its field gives it: an object for a single value, a list of objects
    // for a repeated one, and an element where the template places an element.
    cases.add(refused("value-array", put("/Title", List.of(Map.of("@value", "Cardiology cohort")))));
    cases.add(refused("value-string", put("/Title", "Cardiology cohort")));
    cases.add(refused("value-null", put("/Title", null)));
    cases.add(refused("value-empty", put("/Title", Map.of())));
    cases.add(refused("value-number", put("/Title", Map.of("@value", 5))));
    cases.add(refused("value-missing", drop("/Title")));
    cases.add(refused("repeated-object", put("/Keyword", Map.of("@value", "heart"))));
    cases.add(valid("repeated-empty", put("/Keyword", List.of())));
    cases.add(refused("repeated-strings", put("/Keyword", List.of("heart"))));
    cases.add(refused("link-number", put("/Homepage", Map.of("@id", 5))));
    cases.add(refused("link-not-iri", put("/Homepage", Map.of("@id", "not an IRI"))));
    cases.add(refused("element-array", put("/Author", List.of(ordered("@context", elementContext,
        "Name", Map.of("@value", "Ada Lovelace"))))));
    cases.add(refused("element-string", put("/Author", "Ada Lovelace")));
    cases.add(refused("element-value-array", put("/Author/Name", List.of(Map.of("@value", "Ada Lovelace")))));
    cases.add(refused("undeclared-field", put("/Unknown", Map.of("@value", "Probe"))));
    cases.add(refused("context-term-number", put("/@context/Title", 5)));
    cases.add(refused("created-by-relative", put("/pav:createdBy", "user")));
    cases.add(refused("modified-by-relative", put("/oslc:modifiedBy", "user")));
    cases.add(refused("literal-label", put("/Title/rdfs:label", "title")));
    cases.add(refused("literal-language-null", put("/Title/@language", null)));
    cases.add(refused("literal-language-invalid", put("/Title/@language", "not_a_tag")));
    cases.add(valid("literal-language", put("/Title/@language", "fr-CA")));
    cases.add(refused("literal-language-and-datatype", put("/Title",
        ordered("@value", "text", "@language", "en", "@type", "xsd:string"))));
    cases.add(refused("relative-datatype", put("/Title/@type", "relative")));
    cases.add(refused("unknown-root-term", put("/@context/unknown", Map.of())));
    cases.add(refused("unknown-nested-term", put("/Author/@context/unknown", Map.of())));
    cases.add(refused("missing-label-prefix", drop("/@context/rdfs")));
    cases.add(refused("missing-notation-prefix", drop("/@context/skos")));
    for (String term : List.of("schema:isBasedOn", "schema:name", "schema:description", "pav:derivedFrom",
        "pav:createdOn", "pav:createdBy", "pav:lastUpdatedOn", "oslc:modifiedBy", "rdfs:label", "skos:notation")) {
      cases.add(refused("empty-" + term, put("/@context/" + term, Map.of())));
      cases.add(refused("redirect-" + term, put("/@context/" + term + "/@id", "https://example.org/other")));
    }
    cases.add(new Case("annotated-occurrence", List.of(put("/Author/@context/_annotations", "@nest"),
        put("/Author/_annotations", Map.of("https://example.org/examined", Map.of("@value", "yes")))), true));
    return cases;
  }

  private static JsonNode patched(JsonNode document, List<Map<String, Object>> operations) {
    JsonNode copy = document.deepCopy();
    for (Map<String, Object> operation : operations) {
      String path = (String) requireNonNull(operation.get("path"));
      String[] keys = path.substring(1).split("/", -1);
      ObjectNode parent = (ObjectNode) copy;
      for (int i = 0; i < keys.length - 1; i++) parent = (ObjectNode) parent.get(unescape(keys[i]));
      String last = unescape(keys[keys.length - 1]);
      if ("remove".equals(operation.get("op"))) parent.remove(last);
      else parent.set(last, MAPPER.valueToTree(operation.get("value")));
    }
    return copy;
  }

  private static String unescape(String key) {
    return key.replace("~1", "/").replace("~0", "~");
  }

  private static final Pattern MISSING = Pattern.compile("missing required properties \\(\\[(.*)]\\)");
  private static final Pattern QUOTED = Pattern.compile("'([^']*)'");

  /** Where an error lies, as JSON Pointers: a missing property where the property belongs. */
  private static List<String> locations(ErrorItem error) {
    String location = error.getLocation() == null || error.getLocation().equals("/") ? "" : error.getLocation();
    Matcher missing = MISSING.matcher(error.getMessage() == null ? "" : error.getMessage());
    if (!missing.find()) return List.of(location);
    List<String> found = new ArrayList<>();
    Matcher name = QUOTED.matcher(missing.group(1));
    while (name.find()) found.add(location + "/" + name.group(1).replace("~", "~0").replace("/", "~1"));
    return found;
  }

  @Test
  public void instanceShapeConcordanceMatrix() throws Exception {
    ObjectNode template = template();
    JsonNode instance = MAPPER.readTree(INSTANCE);
    CedarValidator validator = new CedarValidator();
    ArrayNode recorded = MAPPER.createArrayNode();
    List<String> wrong = new ArrayList<>();
    for (Case c : cases()) {
      ValidationReport report = validator.validateTemplateInstance(patched(instance, c.patch()), template);
      boolean valid = "true".equals(report.getValidationStatus());
      if (valid != c.valid()) wrong.add(c.id() + " is " + (valid ? "valid" : "invalid: " + report.getErrors()));
      ObjectNode row = recorded.addObject().put("id", c.id());
      row.set("patch", MAPPER.valueToTree(c.patch()));
      row.put("javaValid", valid);
      // The validator reports errors in no fixed order, so the fixture holds the first messages in sorted order.
      TreeSet<String> places = new TreeSet<>();
      TreeSet<String> messages = new TreeSet<>();
      for (ErrorItem error : report.getErrors()) {
        places.addAll(locations(error));
        messages.add(String.valueOf(error.getMessage()));
      }
      row.set("javaErrors", MAPPER.valueToTree(messages.stream().limit(3).toList()));
      row.set("javaLocations", MAPPER.valueToTree(places));
    }
    assertEquals(List.of(), wrong, "The validator's verdicts differ from the ones each case states");

    ObjectNode fixture = MAPPER.createObjectNode();
    fixture.set("template", template);
    fixture.set("instance", instance);
    fixture.set("cases", recorded);
    if (Boolean.getBoolean("updateInstanceShapeConcordance")) {
      Files.createDirectories(FIXTURE.getParent());
      Files.writeString(FIXTURE, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(fixture) + "\n");
    }
    assertTrue(Files.exists(FIXTURE), "Generate with -DupdateInstanceShapeConcordance=true");
    assertEquals(MAPPER.readTree(Files.readString(FIXTURE)), fixture,
        "Java matrix fixtures are stale; regenerate and refresh the TypeScript concordance fixture");
  }
}
