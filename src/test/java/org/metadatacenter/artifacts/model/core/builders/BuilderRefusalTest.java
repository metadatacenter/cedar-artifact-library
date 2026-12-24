package org.metadatacenter.artifacts.model.core.builders;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.*;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraintsAction;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.model.validation.CedarValidator;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The settings the builders refuse because the validator does. Each test takes a document the builders
 * can write, puts the refused setting into its JSON, and checks two things about the result. The
 * validator refuses it, so the builder is right to. The reader still opens it, so a stored artifact
 * that holds the setting can be repaired.
 */
class BuilderRefusalTest
{
  private static final JsonArtifactRenderer JSON = new JsonArtifactRenderer();
  private static final CedarValidator VALIDATOR = new CedarValidator();
  private static final URI TERM = URI.create("https://example.org/terms/1");
  private static final URI SOURCE = URI.create("https://example.org/ontology");
  private static final TextField TEXT = TextField.builder().withName("Text").build();
  private static final ElementSchemaArtifact ELEMENT = ElementSchemaArtifact.builder().withName("Element").build();

  @ParameterizedTest @ValueSource(strings = { "a.b", ".", "$a" })
  void childNames(String name) throws Exception
  {
    TemplateSchemaArtifact.Builder template = TemplateSchemaArtifact.builder().withName("Template");
    ElementSchemaArtifact.Builder element = ElementSchemaArtifact.builder().withName("Element");
    refused(() -> template.withFieldSchema(name, TEXT));
    refused(() -> template.withFieldSchema(name, TEXT, "label"));
    refused(() -> template.withFieldSchema(name, TEXT, "label", "description"));
    refused(() -> template.withElementSchema(name, ELEMENT));
    refused(() -> template.withElementSchema(name, ELEMENT, "label"));
    refused(() -> template.withElementSchema(name, ELEMENT, "label", "description"));
    refused(() -> element.withFieldSchema(name, TEXT));
    refused(() -> element.withFieldSchema(name, TEXT, "label"));
    refused(() -> element.withFieldSchema(name, TEXT, "label", "description"));
    refused(() -> element.withElementSchema(name, ELEMENT));
    refused(() -> element.withElementSchema(name, ELEMENT, "label"));
    refused(() -> element.withElementSchema(name, ELEMENT, "label", "description"));

    ObjectNode document = JSON.renderTemplateSchemaArtifact(template.withFieldSchema("PLACEHOLDER", TEXT).build());
    invalidButReadable(renamed(document, "PLACEHOLDER", name));
  }

  @ParameterizedTest @ValueSource(strings = { "a$", "a b", "schema", "a\nb" })
  void otherChildNamesAreAccepted(String name) throws Exception
  {
    valid(JSON.renderTemplateSchemaArtifact(
      TemplateSchemaArtifact.builder().withName("Template").withFieldSchema(name, TEXT).build()));
  }

  @Test void repeatedAlternateLabels() throws Exception
  {
    List<String> repeated = List.of("a", "a");
    refused(() -> TextField.builder().withAlternateLabels(repeated));
    refused(() -> ElementSchemaArtifact.builder().withAlternateLabels(repeated));

    ObjectNode field = JSON.renderFieldSchemaArtifact(
      TextField.builder().withName("Text").withAlternateLabels(List.of("a", "b")).build());
    ((ArrayNode)field.get("skos:altLabel")).set(1, "a");
    invalidButReadable(field);

    valid(JSON.renderFieldSchemaArtifact(
      AttributeValueField.builder().withName("Attributes").withAlternateLabels(repeated).build()));
    valid(JSON.renderFieldSchemaArtifact(
      SectionBreakField.builder().withName("Section").withAlternateLabels(repeated).build()));
  }

  @Test void attributeValueDisplaySettings() throws Exception
  {
    AttributeValueField.AttributeValueFieldBuilder builder = AttributeValueField.builder().withName("Attributes");
    refused(() -> builder.withHidden(true));
    refused(() -> builder.withContinuePreviousLine(true));
    refused(() -> builder.withValueRecommendationEnabled(true));

    AttributeValueField field = builder.withHidden(false).withContinuePreviousLine(false)
      .withValueRecommendationEnabled(false).build();
    valid(JSON.renderFieldSchemaArtifact(field));
    for (String setting : List.of("hidden", "continuePreviousLine", "valueRecommendationEnabled")) {
      ObjectNode document = JSON.renderFieldSchemaArtifact(field);
      ((ObjectNode)document.at("/items/_ui")).put(setting, true);
      invalidButReadable(document);
    }
  }

  @ParameterizedTest @ValueSource(strings = { "a b", "https://example.org/a b", "http:", "%zz" })
  void valueSetCollections(String collection) throws Exception
  {
    refused(() -> ControlledTermField.builder().withValueSetValueConstraint(TERM, collection, "Values"));
    refused(() -> ControlledTermField.builder().withValueSetValueConstraint(TERM, collection, "Values", 3));

    ObjectNode document = JSON.renderFieldSchemaArtifact(
      ControlledTermField.builder().withName("Term").withValueSetValueConstraint(TERM, "CADSR-VS", "Values").build());
    ((ObjectNode)document.at("/_valueConstraints/valueSets/0")).put("vsCollection", collection);
    invalidButReadable(document);
  }

  @ParameterizedTest @ValueSource(strings = { "CADSR-VS", "https://example.org/a", "https://é.org/ü", "" })
  void otherValueSetCollectionsAreAccepted(String collection) throws Exception
  {
    valid(JSON.renderFieldSchemaArtifact(
      ControlledTermField.builder().withName("Term").withValueSetValueConstraint(TERM, collection, "Values").build()));
  }

  @Test void actionsWithoutASource() throws Exception
  {
    ControlledTermValueConstraintsAction.Builder action = new ControlledTermValueConstraintsAction.Builder()
      .withTermUri(TERM).withSource("DOID").withType(ValueType.ONTOLOGY_CLASS)
      .withAction(ValueConstraintsActionType.DELETE);
    assertThrows(IllegalStateException.class, action::build);

    ControlledTermField field = ControlledTermField.builder().withName("Term")
      .withOntologyValueConstraint(SOURCE, "DOID", "Diseases")
      .withValueConstraintsAction(TERM, "DOID", ValueType.ONTOLOGY_CLASS, ValueConstraintsActionType.DELETE, SOURCE)
      .build();
    assertEquals(List.of(action.withSourceUri(SOURCE).build()),
      field.valueConstraints().orElseThrow().asControlledTermValueConstraints().actions());

    ObjectNode document = JSON.renderFieldSchemaArtifact(field);
    valid(document);
    ((ObjectNode)document.at("/_valueConstraints/actions/0")).remove("sourceUri");
    invalidButReadable(document);
  }

  @ParameterizedTest @ValueSource(strings = { "", "a\nb", "a\n", "a\rb", "a\u0085b", "a\u2028b", "a\u2029b" })
  void templateAnnotationNames(String name) throws Exception
  {
    Annotations annotations = Annotations.builder().withLiteralAnnotation(name, "value").build();
    refused(() -> TemplateSchemaArtifact.builder().withAnnotations(annotations));

    ObjectNode document = JSON.renderTemplateSchemaArtifact(TemplateSchemaArtifact.builder().withName("Template")
      .withAnnotations(Annotations.builder().withLiteralAnnotation("PLACEHOLDER", "value").build()).build());
    invalidButReadable(renamed(document, "PLACEHOLDER", name));

    valid(JSON.renderElementSchemaArtifact(
      ElementSchemaArtifact.builder().withName("Element").withAnnotations(annotations).build()));
    valid(JSON.renderFieldSchemaArtifact(TextField.builder().withName("Text").withAnnotations(annotations).build()));
  }

  /** A stored artifact is copied to be repaired, so a copy builder takes what the setters refuse. */
  @Test void aCopyKeepsWhatItCopied() throws Exception
  {
    ObjectNode document = JSON.renderTemplateSchemaArtifact(
      TemplateSchemaArtifact.builder().withName("Template").withFieldSchema("PLACEHOLDER", TEXT).build());
    TemplateSchemaArtifact stored =
      new JsonArtifactReader().readTemplateSchemaArtifact(renamed(document, "PLACEHOLDER", "a.b"));

    assertEquals(stored, TemplateSchemaArtifact.builder(stored).build());
    valid(JSON.renderTemplateSchemaArtifact(
      TemplateSchemaArtifact.builder(stored).withoutFieldSchema("a.b").withFieldSchema("a_b", TEXT).build()));
  }

  private static void refused(Executable call)
  {
    assertThrows(IllegalArgumentException.class, call);
  }

  private static void valid(ObjectNode document) throws Exception
  {
    assertEquals("true", verdict(document));
  }

  private static void invalidButReadable(ObjectNode document) throws Exception
  {
    assertEquals("false", verdict(document));
    if (isTemplate(document))
      assertDoesNotThrow(() -> new JsonArtifactReader().readTemplateSchemaArtifact(document));
    else
      assertDoesNotThrow(() -> new JsonArtifactReader().readFieldSchemaArtifact(document));
  }

  private static String verdict(ObjectNode document) throws Exception
  {
    String type = document.path("@type").asText(document.at("/items/@type").asText());
    return (isTemplate(document) ? VALIDATOR.validateTemplate(document)
      : type.endsWith("/TemplateElement") ? VALIDATOR.validateTemplateElement(document)
      : VALIDATOR.validateTemplateField(document)).getValidationStatus();
  }

  private static boolean isTemplate(ObjectNode document)
  {
    return document.path("@type").asText().endsWith("/Template");
  }

  /** The document with every property and every text value that is {@code from} replaced by {@code to}. */
  private static ObjectNode renamed(ObjectNode document, String from, String to)
  {
    ObjectNode result = document.objectNode();
    document.properties().forEach(entry ->
      result.set(entry.getKey().equals(from) ? to : entry.getKey(), renamedValue(entry.getValue(), from, to)));
    return result;
  }

  private static JsonNode renamedValue(JsonNode value, String from, String to)
  {
    if (value instanceof ObjectNode object)
      return renamed(object, from, to);
    if (value instanceof ArrayNode array) {
      ArrayNode result = array.arrayNode();
      array.forEach(item -> result.add(renamedValue(item, from, to)));
      return result;
    }
    return value.isTextual() && value.asText().equals(from) ? TextNode.valueOf(to) : value;
  }
}
