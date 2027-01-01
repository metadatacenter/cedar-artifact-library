package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.ControlledTermFieldInstance;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.LinkFieldInstance;
import org.metadatacenter.artifacts.model.core.OrcidFieldInstance;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TermProvenance;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.ArtifactSourceParser;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Where a filled term came from, through the JSON and YAML readers and writers: {@code sourceSystem},
 * {@code sourceIri} and {@code version} beside a value's {@code @id} in JSON, and {@code system},
 * {@code iri} and {@code version} under {@code vocabulary} in YAML.
 */
public class TermProvenanceRoundTripTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static final String CONTEXT = """
    "@context": {"xsd": "http://www.w3.org/2001/XMLSchema#", "pav": "http://purl.org/pav/",
      "schema": "http://schema.org/", "oslc": "http://open-services.net/ns/core#",
      "skos": "http://www.w3.org/2004/02/skos/core#",
      "rdfs": "http://www.w3.org/2000/01/rdf-schema#",
      "pav:createdOn": {"@type": "xsd:dateTime"}, "pav:createdBy": {"@type": "@id"},
      "pav:lastUpdatedOn": {"@type": "xsd:dateTime"}, "oslc:modifiedBy": {"@type": "@id"},
      "schema:isBasedOn": {"@type": "@id"}, "schema:name": {"@type": "xsd:string"},
      "schema:description": {"@type": "xsd:string"},
      "rdfs:label": {"@type": "xsd:string"}, "skos:notation": {"@type": "xsd:string"},
      "Disease": "https://schema.metadatacenter.org/properties/disease",
      "Author": "https://schema.metadatacenter.org/properties/author"}""";

  private static final String DISEASE = """
    {"@id": "http://purl.obolibrary.org/obo/DOID_9351", "rdfs:label": "diabetes mellitus",
     "skos:notation": "DOID:9351", "sourceSystem": "bioportal",
     "sourceIri": "http://purl.obolibrary.org/obo/doid",
     "version": {"id": "63ef56df1a", "effectiveDate": "2026-07-01", "declaredVersion": "1.40"}}""";

  private static final String AUTHOR = """
    {"@id": "https://orcid.org/0000-0002-1825-0097", "rdfs:label": "Josiah Carberry",
     "sourceSystem": "orcid", "sourceIri": "https://orcid.org/"}""";

  private static String instanceWith(String fields)
  {
    return "{" + CONTEXT + """
      , "@id": "https://repo.metadatacenter.org/template-instances/i1",
      "schema:isBasedOn": "https://repo.metadatacenter.org/templates/t1",
      "schema:name": "Instance", "schema:description": "",
      "pav:createdOn": null, "pav:createdBy": null,
      "pav:lastUpdatedOn": null, "oslc:modifiedBy": null,
      """ + fields + "}";
  }

  private static TemplateInstanceArtifact readJson(String json) throws Exception
  {
    return new JsonArtifactReader().readTemplateInstanceArtifact((ObjectNode) MAPPER.readTree(json));
  }

  private static TemplateInstanceArtifact readYaml(String yaml) throws Exception
  {
    return new YamlArtifactReader().readTemplateInstanceArtifact(ArtifactSourceParser.yaml(yaml));
  }

  @Test public void jsonRoundTripKeepsEachValuesProvenanceInOrder() throws Exception
  {
    String source = instanceWith("\"Disease\": [" + DISEASE + ", " + AUTHOR + "]");
    TemplateInstanceArtifact read = readJson(source);
    List<FieldInstanceArtifact> values = read.multiInstanceFieldInstances().get("Disease");
    assertEquals(TermProvenance.of("bioportal", "http://purl.obolibrary.org/obo/doid",
        new VersionSpec("63ef56df1a", Optional.of("2026-07-01"), Optional.of("1.40"))), values.get(0).provenance());
    assertEquals(TermProvenance.of("orcid", "https://orcid.org/", null), values.get(1).provenance());

    ObjectNode rendered = new JsonArtifactRenderer().renderTemplateInstanceArtifact(read);
    JsonNode disease = rendered.get("Disease").get(0);
    assertEquals(List.of("@id", "rdfs:label", "skos:notation", "sourceSystem", "sourceIri", "version"),
        fieldNames(disease));
    assertEquals(List.of("id", "effectiveDate", "declaredVersion"), fieldNames(disease.get("version")));
    assertEquals(MAPPER.readTree(DISEASE), disease);
    assertEquals(MAPPER.readTree(AUTHOR), rendered.get("Disease").get(1));
  }

  @Test public void yamlRoundTripKeepsProvenanceAndQuotesTheVersionLabels() throws Exception
  {
    TemplateInstanceArtifact read = readJson(instanceWith("\"Disease\": " + DISEASE));
    for (boolean compact : List.of(false, true)) {
      String yaml = YamlSerializer.getYAML(read, compact, true);
      assertTrue(yaml.contains("""
              vocabulary:
                system: "bioportal"
                iri: "http://purl.obolibrary.org/obo/doid"
                version:
                  id: "63ef56df1a"
                  effectiveDate: "2026-07-01"
                  declaredVersion: "1.40"
          """), yaml);
      TemplateInstanceArtifact back = readYaml(yaml);
      assertEquals(read.singleInstanceFieldInstances().get("Disease").provenance(),
          back.singleInstanceFieldInstances().get("Disease").provenance());
      assertEquals(new JsonArtifactRenderer().renderTemplateInstanceArtifact(read).get("Disease"),
          new JsonArtifactRenderer().renderTemplateInstanceArtifact(back).get("Disease"));
      assertEquals(yaml, YamlSerializer.getYAML(back, compact, true));
    }
  }

  @Test public void anInstanceWithoutProvenanceIsUnchanged() throws Exception
  {
    String plain = "{\"@id\": \"http://purl.obolibrary.org/obo/DOID_9351\", \"rdfs:label\": \"diabetes mellitus\"}";
    TemplateInstanceArtifact read = readJson(instanceWith("\"Disease\": " + plain));
    assertSame(TermProvenance.NONE, read.singleInstanceFieldInstances().get("Disease").provenance());
    ObjectNode rendered = new JsonArtifactRenderer().renderTemplateInstanceArtifact(read);
    assertEquals(MAPPER.readTree(plain), rendered.get("Disease"));
    String yaml = YamlSerializer.getYAML(read, false, true);
    assertFalse(yaml.contains("vocabulary"), yaml);
    assertFalse(yaml.contains("version"), yaml);
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "{\"@id\": \"https://e.org/t\", \"sourceSystem\": null}",
      "{\"@id\": \"https://e.org/t\", \"sourceSystem\": \"\"}",
      "{\"@id\": \"https://e.org/t\", \"sourceSystem\": 7}",
      "{\"@id\": \"https://e.org/t\", \"sourceIri\": \"not an iri\"}",
      "{\"@id\": \"https://e.org/t\", \"version\": \"latest\"}",
      "{\"@id\": \"https://e.org/t\", \"version\": {}}",
      "{\"@id\": \"https://e.org/t\", \"version\": {\"id\": \"\"}}",
      "{\"@id\": \"https://e.org/t\", \"version\": {\"id\": \"  \"}}",
      "{\"@id\": \"https://e.org/t\", \"version\": {\"id\": \"a\", \"effectiveDate\": 20260701}}",
      "{\"@id\": \"https://e.org/t\", \"version\": {\"id\": \"a\", \"declaredVersion\": null}}",
      "{\"@id\": \"https://e.org/t\", \"version\": {\"id\": \"a\", \"released\": \"2026\"}}",
      "{\"sourceSystem\": \"bioportal\"}",
      "{\"@id\": null, \"sourceSystem\": \"bioportal\"}",
      "{\"@value\": \"x\", \"sourceSystem\": \"bioportal\"}"
  })
  public void theJsonReaderRefusesMalformedProvenance(String value)
  {
    assertThrows(ArtifactParseException.class, () -> readJson(instanceWith("\"Disease\": " + value)));
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "id: 'https://e.org/t', vocabulary: {system: 7}",
      "id: 'https://e.org/t', vocabulary: {system: ''}",
      "id: 'https://e.org/t', vocabulary: {iri: 'not an iri'}",
      "id: 'https://e.org/t', vocabulary: {iri: ''}",
      "id: 'https://e.org/t', vocabulary: {version: latest}",
      "id: 'https://e.org/t', vocabulary: {version: {id: '  '}}",
      "id: 'https://e.org/t', vocabulary: {version: {id: a, declaredVersion: 1.40}}",
      "id: 'https://e.org/t', vocabulary: {version: {id: a, released: '2026'}}",
      "id: 'https://e.org/t', vocabulary: {system: bioportal, acronym: DOID}",
      "id: 'https://e.org/t', vocabulary: {}",
      "id: 'https://e.org/t', vocabulary: null",
      "id: 'https://e.org/t', vocabulary: bioportal",
      "id: 'https://e.org/t', sourceSystem: bioportal",
      "id: 'https://e.org/t', sourceIri: 'https://e.org/v'",
      "id: 'https://e.org/t', sourceVersion: {id: a}",
      "value: x, vocabulary: {system: bioportal}",
      "label: x, vocabulary: {system: bioportal}"
  })
  public void theYamlReaderRefusesMalformedProvenance(String field)
  {
    String yaml = "type: instance\nname: \"i\"\nisBasedOn: \"https://repo.metadatacenter.org/templates/t1\"\n"
        + "children:\n  Disease: {" + field + "}\n";
    assertThrows(ArtifactParseException.class, () -> readYaml(yaml));
  }

  /** The YAML parser keeps an unquoted date as its text, so the label is unchanged; a number is refused. */
  @Test public void anUnquotedYamlDateReadsAsTheSameString() throws Exception
  {
    String yaml = "type: instance\nname: \"i\"\nisBasedOn: \"https://repo.metadatacenter.org/templates/t1\"\n"
        + "children:\n  Disease:\n    id: \"https://e.org/t\"\n    vocabulary:\n      version:\n"
        + "        id: \"a\"\n        effectiveDate: 2026-07-01\n";
    assertEquals(Optional.of("2026-07-01"), readYaml(yaml).singleInstanceFieldInstances().get("Disease").provenance()
        .version().orElseThrow().effectiveDate());
  }

  @Test public void builtIriInstancesCarryProvenance()
  {
    TermProvenance provenance = TermProvenance.of("bioportal", "http://purl.obolibrary.org/obo/doid",
        new VersionSpec("63ef56df1a", Optional.empty(), Optional.empty()));
    ControlledTermFieldInstance term = ControlledTermFieldInstance.builder()
        .withValue(URI.create("http://purl.obolibrary.org/obo/DOID_9351")).withLabel("diabetes mellitus")
        .withProvenance(provenance).build();
    assertEquals(provenance, term.provenance());
    assertEquals(provenance, ControlledTermFieldInstance.builder(term).build().provenance());
    assertEquals(TermProvenance.NONE, ControlledTermFieldInstance.builder(term).withProvenance(null).build().provenance());
    TermProvenance orcid = TermProvenance.of("orcid", "https://orcid.org/", null);
    assertEquals(orcid, OrcidFieldInstance.builder().withValue(URI.create("https://orcid.org/0000-0002-1825-0097"))
        .withProvenance(orcid).build().provenance());
    assertEquals(TermProvenance.NONE, LinkFieldInstance.builder().withValue(URI.create("https://e.org")).build().provenance());
    assertThrows(IllegalStateException.class, () -> LinkFieldInstance.builder().withProvenance(orcid).build());
    assertThrows(IllegalArgumentException.class, () -> TermProvenance.of("", null, null));
    assertThrows(IllegalArgumentException.class, () -> TermProvenance.of(null, "not an iri", null));
    assertSame(TermProvenance.NONE, TermProvenance.of(null, null, null));
  }

  private static List<String> fieldNames(JsonNode node)
  {
    List<String> names = new java.util.ArrayList<>();
    node.fieldNames().forEachRemaining(names::add);
    return names;
  }
}
