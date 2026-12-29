package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.Annotations;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.model.rdf.RdfConverter;
import org.metadatacenter.artifacts.model.core.SectionBreakField;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.TextFieldInstance;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.JsonValueConstraintRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.artifacts.model.tools.InstanceInflater;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;
import org.metadatacenter.model.validation.CedarValidator;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.TEXT_DEFINITION_JSON;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.json;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.jsonDefinition;

/**
 * Where the JSON writers put {@code "_annotations": "@nest"}, that they write it exactly when an artifact
 * holds annotations, and that the readers neither keep it as a child property IRI nor write it twice.
 */
class AnnotationsNestContextTest
{
  private static final String ANNOTATIONS = "_annotations";
  private static final Annotations SOME = Annotations.builder()
    .withIriAnnotation("https://datacite.com/doi", URI.create("https://doi.org/10.82658/8vc1-abcd"))
    .withLiteralAnnotation("http://www.w3.org/2000/01/rdf-schema#comment", "checked").build();
  private static final URI TEMPLATE_ID = URI.create("https://repo.metadatacenter.org/templates/nest");

  private final JsonArtifactRenderer renderer = new JsonArtifactRenderer();
  private final JsonArtifactReader reader = new JsonArtifactReader();

  private static List<String> contextKeys(JsonNode artifact)
  {
    List<String> keys = new ArrayList<>();
    artifact.get("@context").fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private static void assertNestedLast(JsonNode artifact)
  {
    List<String> keys = contextKeys(artifact);
    assertEquals(ANNOTATIONS, keys.get(keys.size() - 1), keys.toString());
    assertEquals("@nest", artifact.at("/@context/_annotations").asText());
    assertEquals(1, keys.stream().filter(ANNOTATIONS::equals).count());
  }

  private static void assertNotNested(JsonNode artifact)
  {
    assertFalse(artifact.has(ANNOTATIONS));
    assertFalse(artifact.get("@context").has(ANNOTATIONS), contextKeys(artifact).toString());
  }

  private static TemplateSchemaArtifact.Builder template()
  {
    return TemplateSchemaArtifact.builder().withName("Study").withJsonLdId(TEMPLATE_ID).withLanguage("en")
      .withFieldSchema(TextField.builder().withName("Title").withPropertyUri(URI.create("https://example.org/title"))
        .build());
  }

  @Test void schemaArtifactsNestTheirAnnotationsAtTheEndOfTheirContext()
  {
    TextField field = TextField.builder().withName("Title").withLanguage("en").withAnnotations(SOME).build();
    SectionBreakField staticField = SectionBreakField.builder().withName("Part").withContent("Part")
      .withAnnotations(SOME).build();
    ElementSchemaArtifact element = ElementSchemaArtifact.builder().withName("Address").withAnnotations(SOME).build();
    TemplateSchemaArtifact template = template().withAnnotations(SOME).build();

    assertNestedLast(renderer.renderFieldSchemaArtifact(field));
    assertNestedLast(renderer.renderFieldSchemaArtifact(staticField));
    assertNestedLast(renderer.renderElementSchemaArtifact(element));
    assertNestedLast(renderer.renderTemplateSchemaArtifact(template));
    assertEquals("en", renderer.renderTemplateSchemaArtifact(template).at("/@context/@language").asText());
  }

  @Test void schemaArtifactsWithoutAnnotationsCarryNoNestingTerm()
  {
    assertNotNested(renderer.renderFieldSchemaArtifact(TextField.builder().withName("Title").build()));
    assertNotNested(renderer.renderElementSchemaArtifact(ElementSchemaArtifact.builder().withName("Address").build()));
    assertNotNested(renderer.renderTemplateSchemaArtifact(template().build()));
    assertNotNested(renderer.renderTemplateSchemaArtifact(
      template().withAnnotations(Annotations.builder().build()).build()));
  }

  @Test void theRenderedSchemaArtifactsAreValid() throws Exception
  {
    CedarValidator validator = new CedarValidator();
    ObjectNode template = renderer.renderTemplateSchemaArtifact(template().withAnnotations(SOME).build());
    assertTrue(validator.validateTemplate(template).canSave(), validator.validateTemplate(template).getFindings().toString());
    ObjectNode field = renderer.renderFieldSchemaArtifact(TextField.builder().withName("Title").withAnnotations(SOME).build());
    assertTrue(validator.validateTemplateField(field).canSave());

    ((ObjectNode) template.get("@context")).remove(ANNOTATIONS);
    assertFalse(validator.validateTemplate(template).canSave());
  }

  @Test void readingAndRewritingASchemaArtifactNestsOnce()
  {
    ObjectNode first = renderer.renderTemplateSchemaArtifact(template().withAnnotations(SOME).build());
    TemplateSchemaArtifact read = reader.readTemplateSchemaArtifact(first);
    ObjectNode second = renderer.renderTemplateSchemaArtifact(read);

    assertEquals(first, second);
    assertNestedLast(second);
    assertEquals(SOME, read.annotations().orElseThrow());
  }

  @Test void removingTheAnnotationsRemovesTheNestingTerm()
  {
    TemplateSchemaArtifact read =
      reader.readTemplateSchemaArtifact(renderer.renderTemplateSchemaArtifact(template().withAnnotations(SOME).build()));
    TemplateSchemaArtifact stripped = TemplateSchemaArtifact.builder(read).withAnnotations(null).build();
    TemplateSchemaArtifact emptied =
      TemplateSchemaArtifact.builder(read).withAnnotations(Annotations.builder().build()).build();

    assertTrue(stripped.annotations().isEmpty());
    assertNotNested(renderer.renderTemplateSchemaArtifact(stripped));
    assertNotNested(renderer.renderTemplateSchemaArtifact(emptied));
  }

  @Test void yamlCarriesNoContextAndJsonFromItNestsTheAnnotations()
  {
    YamlArtifactRenderer yamlRenderer = new YamlArtifactRenderer(false);
    YamlArtifactReader yamlReader = new YamlArtifactReader();

    TemplateSchemaArtifact template = template().withAnnotations(SOME).build();
    var yaml = yamlRenderer.renderTemplateSchemaArtifact(template);
    assertFalse(yaml.toString().contains("@nest"), yaml.toString());
    assertNestedLast(renderer.renderTemplateSchemaArtifact(yamlReader.readTemplateSchemaArtifact(yaml)));
    assertNotNested(renderer.renderTemplateSchemaArtifact(
      yamlReader.readTemplateSchemaArtifact(yamlRenderer.renderTemplateSchemaArtifact(template().build()))));

    TemplateInstanceArtifact instance = instance(true);
    ObjectNode fromYaml = renderer.renderTemplateInstanceArtifact(template,
      yamlReader.readTemplateInstanceArtifact(yamlRenderer.renderTemplateInstanceArtifact(instance)));
    assertInstanceNesting(fromYaml);
    assertFalse(renderer.renderTemplateInstanceArtifact(template, instance(false)).get("@context").has(ANNOTATIONS));
  }

  @Test void repeatedOccurrencesKeepTheirOwnAnnotationsThroughFullAndCompactYaml() throws Exception
  {
    var element = ElementSchemaArtifact.builder().withName("Visit").withIsMultiple(true)
      .withPropertyUri(URI.create("https://example.org/visit")).build();
    var study = template().withElementSchema(element).build();
    var schema = renderer.renderTemplateSchemaArtifact(study);
    var validator = new CedarValidator();
    assertTrue(validator.validateTemplate(schema).canSave());
    var visit = ElementInstanceArtifact.builder().withJsonLdId(URI.create("urn:visit:one")).withAnnotations(SOME).build();
    var plain = ElementInstanceArtifact.builder().withJsonLdId(URI.create("urn:visit:two")).build();
    var record = TemplateInstanceArtifact.builder().withIsBasedOn(TEMPLATE_ID).withName("Record")
      .withMultiInstanceElementInstances("Visit", List.of(visit, plain)).build();
    var original = renderer.renderTemplateInstanceArtifact(study, record);
    var report = validator.validateTemplateInstance(original, schema);
    assertTrue(report.canSave(), report.getErrors().toString());
    assertTrue(RdfConverter.toNQuads(original, schema).contains("<urn:visit:one> <https://datacite.com/doi> <https://doi.org/10.82658/8vc1-abcd>"));
    for (boolean compact : List.of(false, true)) {
      var yaml = new YamlArtifactRenderer(compact).renderTemplateInstanceArtifact(record);
      assertFalse(yaml.toString().contains("@nest"));
      assertFalse(yaml.toString().contains("_annotations"));
      assertTrue(yaml.toString().contains("annotations="));
      var restored = new YamlArtifactReader(compact).readTemplateInstanceArtifact(yaml);
      var json = renderer.renderTemplateInstanceArtifact(study, restored);
      assertEquals(original.at("/Visit/0/_annotations"), json.at("/Visit/0/_annotations"));
      assertEquals("@nest", json.at("/Visit/0/@context/_annotations").asText());
      assertFalse(json.at("/Visit/1").has("_annotations"));
      assertTrue(validator.validateTemplateInstance(json, schema).canSave());
    }
  }

  private static TemplateInstanceArtifact instance(boolean annotated)
  {
    TemplateInstanceArtifact.Builder builder = TemplateInstanceArtifact.builder().withName("Record")
      .withIsBasedOn(TEMPLATE_ID)
      .withSingleInstanceFieldInstance("Title", TextFieldInstance.builder().withValue("Heart").build());
    if (annotated)
      builder.withAnnotations(SOME);
    return builder.build();
  }

  private static void assertInstanceNesting(JsonNode instance)
  {
    List<String> keys = contextKeys(instance);
    assertEquals(keys.indexOf("skos:notation") + 1, keys.indexOf(ANNOTATIONS), keys.toString());
    assertEquals(List.of("Title"), keys.subList(keys.indexOf(ANNOTATIONS) + 1, keys.size()));
    assertEquals(1, keys.stream().filter(ANNOTATIONS::equals).count());
  }

  @Test void anInstanceReadBackKeepsNoNestingTermAmongItsChildMappings()
  {
    TemplateSchemaArtifact template = template().withAnnotations(SOME).build();
    ObjectNode first = renderer.renderTemplateInstanceArtifact(template, instance(true));
    assertInstanceNesting(first);

    TemplateInstanceArtifact read = reader.readTemplateInstanceArtifact(first);
    assertFalse(read.jsonLdContext().containsKey(ANNOTATIONS), read.jsonLdContext().toString());
    assertFalse(read.childKeys().contains(ANNOTATIONS));
    assertEquals(first, renderer.renderTemplateInstanceArtifact(read));
    assertEquals(first, renderer.renderTemplateInstanceArtifact(InstanceInflater.inflate(template, read)));

    TemplateInstanceArtifact unannotated = TemplateInstanceArtifact.builder(read).withAnnotations(null).build();
    assertTrue(unannotated.annotations().isEmpty());
    assertFalse(renderer.renderTemplateInstanceArtifact(unannotated).get("@context").has(ANNOTATIONS));
  }

  @Test void valueConstraintsNestTheirAnnotationsAtTheEndOfTheirContext()
  {
    JsonValueConstraintRenderer writer = new JsonValueConstraintRenderer();
    ValueConstraintArtifact plain = jsonDefinition(json(TEXT_DEFINITION_JSON));
    assertNotNested(writer.renderValueConstraintArtifact(plain));

    ObjectNode annotated = writer.renderValueConstraintArtifact(ValueConstraintArtifact.builder(plain)
      .withAnnotations(SOME).build());
    assertNestedLast(annotated);
    ValueConstraintArtifact read = jsonDefinition(annotated);
    assertEquals(SOME, read.annotations().orElseThrow());
    assertEquals(annotated, writer.renderValueConstraintArtifact(read));
  }

  @Test void theYamlValueConstraintReaderRefusesAnAnnotationKeyThatIsNoAbsoluteIri() throws Exception
  {
    ValueConstraintArtifact annotated =
      ValueConstraintArtifact.builder(jsonDefinition(json(TEXT_DEFINITION_JSON))).withAnnotations(SOME).build();
    String yaml = YamlSerializer.getYAML(annotated, false, true);
    assertFalse(yaml.contains("@nest"), yaml);
    ValueConstraintArtifact read = ValueConstraintFixtures.definition(yaml);
    assertEquals(SOME, read.annotations().orElseThrow());
    assertNestedLast(new JsonValueConstraintRenderer().renderValueConstraintArtifact(read));

    String bare = yaml.replace("http://www.w3.org/2000/01/rdf-schema#comment", "note");
    assertTrue(bare.contains("note"), bare);
    assertThrows(ArtifactParseException.class, () -> ValueConstraintFixtures.definition(bare));
    String curie = yaml.replace("http://www.w3.org/2000/01/rdf-schema#comment", "rdfs:comment");
    assertThrows(ArtifactParseException.class, () -> ValueConstraintFixtures.definition(curie));
  }

  @Test void aValueConstraintWhoseContextMapsTheAnnotationsElsewhereIsRefused()
  {
    JsonValueConstraintRenderer writer = new JsonValueConstraintRenderer();
    ObjectNode annotated = writer.renderValueConstraintArtifact(ValueConstraintArtifact
      .builder(jsonDefinition(json(TEXT_DEFINITION_JSON))).withAnnotations(SOME).build());
    ((ObjectNode) annotated.get("@context")).put(ANNOTATIONS, "https://example.org/annotations");
    assertThrows(ArtifactParseException.class, () -> jsonDefinition(annotated));

    ((ObjectNode) annotated.get("@context")).put(ANNOTATIONS, "@nest");
    ObjectNode annotations = (ObjectNode) annotated.get(ANNOTATIONS);
    annotations.set("note", annotations.remove("http://www.w3.org/2000/01/rdf-schema#comment"));
    assertThrows(ArtifactParseException.class, () -> jsonDefinition(annotated));
  }

  @Test void emptyAnnotationsAreOmittedInBothFormats() throws Exception
  {
    Annotations none = Annotations.builder().build();
    var yaml = new YamlArtifactRenderer(false);
    var field = TextField.builder().withName("Title").withAnnotations(none).build();
    var element = ElementSchemaArtifact.builder().withName("Address").withAnnotations(none).build();
    var template = template().withAnnotations(none).build();
    var instance = TemplateInstanceArtifact.builder(instance(true)).withAnnotations(none).build();
    var constraint = ValueConstraintArtifact.builder(jsonDefinition(json(TEXT_DEFINITION_JSON))).withAnnotations(none).build();
    assertNotNested(renderer.renderFieldSchemaArtifact(field));
    assertNotNested(renderer.renderElementSchemaArtifact(element));
    assertNotNested(renderer.renderTemplateSchemaArtifact(template));
    assertNotNested(renderer.renderTemplateInstanceArtifact(instance));
    var document = new JsonValueConstraintRenderer().renderValueConstraintArtifact(constraint);
    assertNotNested(document);
    document.putObject(ANNOTATIONS);
    assertTrue(jsonDefinition(document).annotations().isEmpty());
    assertFalse(yaml.renderFieldSchemaArtifact(field).containsKey("annotations"));
    assertFalse(yaml.renderElementSchemaArtifact(element).containsKey("annotations"));
    assertFalse(yaml.renderTemplateSchemaArtifact(template).containsKey("annotations"));
    assertFalse(yaml.renderTemplateInstanceArtifact(instance).containsKey("annotations"));
    assertFalse(YamlSerializer.getYAML(constraint, false, true).contains("annotations:"));
  }

  @Test void schemaReadersAcceptAnAbsentNestingTermButRefuseAConflict()
  {
    var schema = renderer.renderTemplateSchemaArtifact(template().withAnnotations(SOME).build());
    var context = (ObjectNode) schema.get("@context");
    context.remove(ANNOTATIONS);
    assertNestedLast(renderer.renderTemplateSchemaArtifact(reader.readTemplateSchemaArtifact(schema)));
    context.put(ANNOTATIONS, "@id");
    assertThrows(ArtifactParseException.class, () -> reader.readTemplateSchemaArtifact(schema));
  }

  @Test void readersAndValidatorRefuseLossyAnnotations() throws Exception
  {
    var validator = new CedarValidator();
    var schema = renderer.renderTemplateSchemaArtifact(template().withAnnotations(SOME).build());
    var instance = renderer.renderTemplateInstanceArtifact(template().build(), instance(true));
    var constraint = new JsonValueConstraintRenderer().renderValueConstraintArtifact(
      ValueConstraintArtifact.builder(jsonDefinition(json(TEXT_DEFINITION_JSON))).withAnnotations(SOME).build());
    var mapper = new ObjectMapper();
    for (String object : List.of(
      "{\"ex:note\": {\"@value\": \"a\"}}",
      "{\"rdfs:comment\": {\"@id\": \"urn:id\"}}",
      "{\"urn:k\": {\"@value\": \"a\", \"@id\": \"urn:id\"}}",
      "{\"urn:k\": {\"@value\": \"a\", \"extra\": 1}}",
      "{\"urn:k\": {\"@id\": \"relative\"}}",
      "{\"urn:k\": {\"@value\": 1}}",
      "{\"urn:k\": {}}",
      "{\"urn:k\": null}",
      "null",
      "[]")) {
      JsonNode block = mapper.readTree(object);
      schema.set(ANNOTATIONS, block);
      instance.set(ANNOTATIONS, block);
      constraint.set(ANNOTATIONS, block);
      assertThrows(ArtifactParseException.class, () -> reader.readTemplateSchemaArtifact(schema), object);
      assertThrows(ArtifactParseException.class, () -> reader.readTemplateInstanceArtifact(instance), object);
      var element = instance.objectNode();
      element.putObject("@context");
      element.set(ANNOTATIONS, block);
      assertThrows(ArtifactParseException.class, () -> reader.readElementInstanceArtifact(element), object);
      assertThrows(ArtifactParseException.class, () -> jsonDefinition(constraint), object);
      assertFalse(validator.validateTemplate(schema).canSave(), object);
      assertFalse(validator.validateValueConstraint(constraint).canSave(), object);
    }
  }
  @Test void annotatedElementInstancesSurviveJsonAndYamlWithAttributeGroups() throws Exception {
    var source = (ObjectNode) new com.fasterxml.jackson.databind.ObjectMapper().readTree("""
      {"@context":{"_annotations":"@nest","Color":"urn:color"},"@id":"urn:element",
       "_annotations":{"urn:note":{"@value":"keep"},"urn:link":{"@id":"urn:target"}},
       "Extra":["Color"],"Color":{"@value":"red"}}
      """);
    var read = new JsonArtifactReader().readElementInstanceArtifact(source);
    var copy = org.metadatacenter.artifacts.model.core.ElementInstanceArtifact.builder(read).build();
    var rendered = new JsonArtifactRenderer().renderElementInstanceArtifact(copy);
    assertEquals(source.get("_annotations"), rendered.get("_annotations"));
    assertEquals("@nest", rendered.at("/@context/_annotations").textValue());
    var yaml = new YamlArtifactRenderer(false).renderElementInstanceArtifact(copy);
    assertTrue(yaml.containsKey("annotations"));
    assertFalse(yaml.containsKey("_annotations"));
    var restored = new YamlArtifactReader().readElementInstanceArtifact(yaml);
    assertEquals(copy.annotations(), restored.annotations());
    assertEquals(copy.attributeValueFieldInstanceGroups(), restored.attributeValueFieldInstanceGroups());
  }
}
