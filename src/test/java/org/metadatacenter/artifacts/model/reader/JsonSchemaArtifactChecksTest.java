package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.NumericField;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.NumericValueConstraints;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;

import java.math.BigInteger;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The checks the JSON reader makes of an element or a field document, and the version and status it
 * supplies where a document states none. A template's checks are covered elsewhere; an element's and a
 * field's are made by their own code, at the root and below it, so each is required here on its own.
 */
public class JsonSchemaArtifactChecksTest
{
  private static final JsonArtifactRenderer RENDERER = new JsonArtifactRenderer();

  private static ElementSchemaArtifact element()
  {
    return ElementSchemaArtifact.builder().withName("Address")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/checks"))
      .withFieldSchema(TextField.builder().withName("Street")
        .withPropertyUri(URI.create("https://example.org/properties/street")).build())
      .build();
  }

  private static FieldSchemaArtifact field()
  {
    return TextField.builder().withName("Street")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-fields/checks")).build();
  }

  private static TemplateSchemaArtifact template()
  {
    return TemplateSchemaArtifact.builder().withName("Study")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/checks"))
      .withElementSchema(ElementSchemaArtifact.builder(element())
        .withPropertyUri(URI.create("https://example.org/properties/address")).build())
      .build();
  }

  /** The element's JSON with one change, which must be refused as {@code keyAndPath}. */
  private static void assertElementRefused(String keyAndPath, Consumer<ObjectNode> change)
  {
    ObjectNode json = RENDERER.renderElementSchemaArtifact("Address", element());
    new JsonArtifactReader().readElementSchemaArtifact(json.deepCopy());
    change.accept(json);
    assertEquals(keyAndPath, Refusals.keyAndPath(() -> new JsonArtifactReader().readElementSchemaArtifact(json)));
  }

  /** The field's JSON with one change, which must be refused as {@code keyAndPath}. */
  private static void assertFieldRefused(String keyAndPath, Consumer<ObjectNode> change)
  {
    ObjectNode json = RENDERER.renderFieldSchemaArtifact("Street", field());
    new JsonArtifactReader().readFieldSchemaArtifact(json.deepCopy());
    change.accept(json);
    assertEquals(keyAndPath, Refusals.keyAndPath(() -> new JsonArtifactReader().readFieldSchemaArtifact(json)));
  }

  /** The template's JSON with one change to its element, which must be refused as {@code keyAndPath}. */
  private static void assertNestedElementRefused(String keyAndPath, Consumer<ObjectNode> change)
  {
    ObjectNode json = RENDERER.renderTemplateSchemaArtifact(template());
    new JsonArtifactReader().readTemplateSchemaArtifact(json.deepCopy());
    change.accept((ObjectNode) json.at("/properties/Address"));
    assertEquals(keyAndPath, Refusals.keyAndPath(() -> new JsonArtifactReader().readTemplateSchemaArtifact(json)));
  }

  @Test public void anElementDeclaringAnotherModelVersionIsRefused()
  {
    assertElementRefused("schema:schemaVersion at ", json -> json.put("schema:schemaVersion", "0.1.0"));
  }

  @Test public void aNestedElementDeclaringAnotherModelVersionIsRefused()
  {
    assertNestedElementRefused("schema:schemaVersion at /properties/Address",
      json -> json.put("schema:schemaVersion", "0.1.0"));
  }

  @Test public void aFieldDeclaringAnotherModelVersionIsRefused()
  {
    assertFieldRefused("schema:schemaVersion at ", json -> json.put("schema:schemaVersion", "0.1.0"));
  }

  @Test public void anElementNamingAnotherJsonSchemaDialectIsRefused()
  {
    assertElementRefused("$schema at ", json -> json.put("$schema", "https://json-schema.org/draft/2020-12/schema"));
  }

  // A nested element may leave $schema out, but one it states must still be draft 4.
  @Test public void aNestedElementNamingAnotherJsonSchemaDialectIsRefused()
  {
    assertNestedElementRefused("$schema at /properties/Address",
      json -> json.put("$schema", "https://json-schema.org/draft/2020-12/schema"));
  }

  @Test public void anElementWhoseJsonSchemaTypeIsNotObjectIsRefused()
  {
    assertElementRefused("type at ", json -> json.put("type", "string"));
  }

  @Test public void anElementTypedAsATemplateIsRefused()
  {
    assertElementRefused("@type at ", json -> json.put("@type", "https://schema.metadatacenter.org/core/Template"));
  }

  @Test public void anElementWithoutAJsonLdTypeIsRefused()
  {
    assertElementRefused("@type at ", json -> json.remove("@type"));
  }

  @Test public void aFieldTypedAsAnElementIsRefused()
  {
    assertFieldRefused("@type at ",
      json -> json.put("@type", "https://schema.metadatacenter.org/core/TemplateElement"));
  }

  @Test public void aFieldWithoutAJsonLdTypeIsRefused()
  {
    assertFieldRefused("@type at ", json -> json.remove("@type"));
  }

  @Test public void aTemplateStatingNoVersionOrStatusIsReadAsADraftAtTheDefaultVersion()
  {
    ObjectNode json = RENDERER.renderTemplateSchemaArtifact(template());
    json.remove("pav:version");
    json.remove("bibo:status");

    TemplateSchemaArtifact read = new JsonArtifactReader().readTemplateSchemaArtifact(json);

    assertEquals(Optional.of(Version.DEFAULT), read.version());
    assertEquals(Optional.of(Status.DRAFT), read.status());
  }

  @Test public void aStandaloneElementStatingNoVersionOrStatusIsReadAsADraftAtTheDefaultVersion()
  {
    ObjectNode json = RENDERER.renderElementSchemaArtifact("Address", element());
    json.remove("pav:version");
    json.remove("bibo:status");

    ElementSchemaArtifact read = new JsonArtifactReader().readElementSchemaArtifact(json);

    assertEquals(Optional.of(Version.DEFAULT), read.version());
    assertEquals(Optional.of(Status.DRAFT), read.status());
  }

  // A child keeps the absence it was stored with, so a template whose children state neither reads
  // back as it was written.
  @Test public void aNestedElementStatingNoVersionOrStatusKeepsNeither()
  {
    ObjectNode json = RENDERER.renderTemplateSchemaArtifact(template());
    ObjectNode nested = (ObjectNode) json.at("/properties/Address");
    nested.remove("pav:version");
    nested.remove("bibo:status");

    ElementSchemaArtifact read = new JsonArtifactReader().readTemplateSchemaArtifact(json)
      .getElementSchemaArtifact("Address");

    assertEquals(Optional.empty(), read.version());
    assertEquals(Optional.empty(), read.status());
  }

  // Stored fields have held their alternate labels as one string as well as a list of strings.
  @Test public void anAlternateLabelStoredAsOneStringIsReadAsAListOfOne()
  {
    ObjectNode json = RENDERER.renderFieldSchemaArtifact("Street", field());
    json.put("skos:altLabel", "Road");

    assertEquals(List.of("Road"), new JsonArtifactReader().readFieldSchemaArtifact(json).alternateLabels());
  }

  @Test public void anEmptyAlternateLabelStoredAsOneStringIsReadAsNoLabel()
  {
    ObjectNode json = RENDERER.renderFieldSchemaArtifact("Street", field());
    json.put("skos:altLabel", "");

    assertEquals(List.of(), new JsonArtifactReader().readFieldSchemaArtifact(json).alternateLabels());
  }

  // The canonical encoding writes a numeric default as a string; an older bare number is still read.
  @Test public void aNumericDefaultStoredAsABareNumberIsRead()
  {
    FieldSchemaArtifact count = NumericField.builder().withName("Count").withNumericType(XsdNumericDatatype.INT)
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-fields/count")).build();
    ObjectNode json = RENDERER.renderFieldSchemaArtifact("Count", count);
    ((ObjectNode) json.get("_valueConstraints")).put("defaultValue", 5);

    FieldSchemaArtifact read = new JsonArtifactReader().readFieldSchemaArtifact(json);

    NumericValueConstraints constraints = (NumericValueConstraints) read.valueConstraints().orElseThrow();
    assertEquals(new BigInteger("5"), new BigInteger(constraints.defaultValue().orElseThrow().value().toString()));
  }

  // A child may take a name an instance also uses for its own properties only if it is not a schema
  // artifact, however its @type is spelled.
  @Test public void aChildUnderAnInstancePropertyNameIsRefusedWhenItsTypeListNamesAField()
  {
    ObjectNode json = RENDERER.renderTemplateSchemaArtifact(TemplateSchemaArtifact.builder().withName("Study")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/checks"))
      .withFieldSchema(TextField.builder().withName("Title")
        .withPropertyUri(URI.create("https://example.org/properties/title")).build()).build());
    ObjectNode properties = (ObjectNode) json.get("properties");
    ObjectNode title = (ObjectNode) properties.get("Title").deepCopy();
    title.putArray("@type").add("https://schema.metadatacenter.org/core/TemplateField");
    properties.set("rdfs:label", title);

    assertEquals("rdfs:label at /properties/rdfs:label",
      Refusals.keyAndPath(() -> new JsonArtifactReader().readTemplateSchemaArtifact(json)));
  }

  // A part too large for an int is refused as a parse error at its key, not by a number parser.
  @Test public void aVersionWithAPartTooLargeForAnIntIsRefusedAtItsKey()
  {
    assertElementRefused("pav:version at ", json -> json.put("pav:version", "1.0.2147483648"));
  }
}
