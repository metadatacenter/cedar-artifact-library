package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A field value may carry a list of types under {@code @type}.
 *
 * JSON-LD allows a list, the value schema every template declares allows one, and the validator accepts
 * it on a literal, an IRI, a controlled term and a label alike. The readers refused a list on any value
 * that held more than classes, because the YAML form had one slot for a datatype and keeping the first
 * entry would have dropped the rest. The model now keeps the list, the JSON writer writes it back as
 * stored, and the YAML form writes several types as a list, so nothing is dropped. An unfilled value is
 * still left out of the YAML form.
 */
class MultipleInstanceTypeTest
{
  private static final String FIRST = "http://purl.bioontology.org/ontology/LNC/LA17713-1";
  private static final String SECOND = "http://ncicb.nci.nih.gov/xml/owl/EVS/Thesaurus.owl#C3671";
  private static final String TYPES = "[\"" + FIRST + "\",\"" + SECOND + "\"]";

  private static ObjectNode instanceWithField(String field) throws Exception
  {
    return (ObjectNode)new ObjectMapper().readTree("{\"schema:name\":\"Example\","
        + "\"schema:isBasedOn\":\"https://example.org/t\",\"field\":" + field + "}");
  }

  /** Each value shape the validator accepts with a list of types, read, written as JSON and through YAML. */
  @ParameterizedTest
  @ValueSource(strings = {
      "{\"@value\":\"Mark D Wilkinson\",\"@type\":" + TYPES + "}",
      "{\"@id\":\"http://ncicb.nci.nih.gov/xml/owl/EVS/Thesaurus.owl#C100069\",\"@type\":" + TYPES + "}",
      "{\"@id\":\"http://ncicb.nci.nih.gov/xml/owl/EVS/Thesaurus.owl#C100069\","
          + "\"rdfs:label\":\"Cardiac Valve Injury\",\"@type\":" + TYPES + "}",
      "{\"rdfs:label\":\"Cardiac Valve Injury\",\"@type\":" + TYPES + "}",
      "{\"@type\":" + TYPES + ",\"skos:notation\":\"C100069\"}"
  })
  void readersAndWritersKeepAListOfTypes(String field) throws Exception
  {
    ObjectNode source = instanceWithField(field);

    var instance = new JsonArtifactReader().readTemplateInstanceArtifact(source);

    assertEquals(List.of(URI.create(FIRST), URI.create(SECOND)),
        requireNonNull(instance.singleInstanceFieldInstances().get("field")).jsonLdTypes());
    assertEquals(source.get("field"), new JsonArtifactRenderer().renderTemplateInstanceArtifact(instance).get("field"));
    for (boolean compact : List.of(false, true)) {
      var yaml = new YamlArtifactRenderer(compact).renderTemplateInstanceArtifact(instance);
      var restored = new YamlArtifactReader(compact).readTemplateInstanceArtifact(yaml);
      assertEquals(source.get("field"), new JsonArtifactRenderer().renderTemplateInstanceArtifact(restored).get("field"));
    }
  }

  @Test void jsonReaderAcceptsOneTypeWrittenEitherWay() throws Exception
  {
    String xsdString = "http://www.w3.org/2001/XMLSchema#string";
    for (String type : new String[] { "\"" + xsdString + "\"", "[\"" + xsdString + "\"]" }) {
      ObjectNode source = instanceWithField("{\"@value\":\"text\",\"@type\":" + type + "}");

      var instance = new JsonArtifactReader().readTemplateInstanceArtifact(source);

      assertEquals(List.of(URI.create(xsdString)),
          requireNonNull(instance.singleInstanceFieldInstances().get("field")).jsonLdTypes());
    }
  }

  @Test void yamlReaderReadsAListOfDatatypes()
  {
    var field = new LinkedHashMap<String, Object>();
    field.put("datatype", List.of(FIRST, "xsd:string"));
    field.put("value", "Mark D Wilkinson");

    var instance = new YamlArtifactReader().readTemplateInstanceArtifact(yamlInstance(field));

    assertEquals(List.of(URI.create(FIRST), URI.create("http://www.w3.org/2001/XMLSchema#string")),
        requireNonNull(instance.singleInstanceFieldInstances().get("field")).jsonLdTypes());
  }

  @Test void yamlReaderRefusesAnEmptyOrMalformedListOfDatatypes()
  {
    for (List<?> datatypes : List.of(List.of(), java.util.Arrays.asList(FIRST, 7), List.of(FIRST, ""))) {
      var field = new LinkedHashMap<String, Object>();
      field.put("datatype", datatypes);
      field.put("value", "Mark D Wilkinson");

      assertThrows(RuntimeException.class,
          () -> new YamlArtifactReader().readTemplateInstanceArtifact(yamlInstance(field)), datatypes.toString());
    }
  }

  private static LinkedHashMap<String, Object> yamlInstance(LinkedHashMap<String, Object> field)
  {
    var yaml = new LinkedHashMap<String, Object>();
    yaml.put("type", "instance");
    yaml.put("name", "Example");
    yaml.put("isBasedOn", "https://example.org/t");
    yaml.put("children", new LinkedHashMap<>(Map.of("field", field)));
    return yaml;
  }

  @Test void theModelKeepsTwoTypesOnAFilledValue()
  {
    var field = FieldInstanceArtifact.create(List.of(URI.create(FIRST), URI.create(SECOND)), Optional.empty(),
        Optional.of("text"), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

    assertEquals(2, field.jsonLdTypes().size());
  }

  @Test void jsonReaderKeepsTheClassesOfAnUnfilledValue() throws Exception
  {
    ObjectNode source = instanceWithField("{\"@type\":[\"" + FIRST + "\",\"" + SECOND + "\"]}");

    var instance = new JsonArtifactReader().readTemplateInstanceArtifact(source);

    assertEquals(List.of(URI.create(FIRST), URI.create(SECOND)),
        requireNonNull(instance.singleInstanceFieldInstances().get("field")).jsonLdTypes());
    assertEquals(source.get("field"), new JsonArtifactRenderer().renderTemplateInstanceArtifact(instance).get("field"));
    var children = new YamlArtifactRenderer(false).renderTemplateInstanceArtifact(instance).get("children");
    assertFalse(children instanceof Map<?, ?> map && map.containsKey("field"));
  }

  @Test void theModelKeepsTheClassesOfAnUnfilledValue()
  {
    var field = FieldInstanceArtifact.create(List.of(URI.create(FIRST), URI.create(SECOND)), Optional.empty(),
        Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

    assertEquals(2, field.jsonLdTypes().size());
  }
}
