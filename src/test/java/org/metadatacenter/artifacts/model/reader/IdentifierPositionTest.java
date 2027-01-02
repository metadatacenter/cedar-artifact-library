package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Every artifact and nested child identifier must be a standalone full IRI — temporary relative
 * identifiers such as {@code tmp-...} are refused at every depth.
 */
public class IdentifierPositionTest
{
  private static final String TEMPORARY = "tmp-1542056961440-10793276";

  private final JsonArtifactReader jsonReader = new JsonArtifactReader();
  private final JsonArtifactRenderer jsonRenderer = new JsonArtifactRenderer();

  private ObjectNode templateWithChild()
  {
    TextField text = TextField.builder().withName("Text").withJsonLdId(URI.create("https://example.org/fields/text"))
      .withPropertyUri(URI.create("https://example.org/properties/text")).build();
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("Identifiers")
      .withJsonLdId(URI.create("https://example.org/templates/identifiers")).withFieldSchema("text", text).build();
    return jsonRenderer.renderTemplateSchemaArtifact(template);
  }

  @Test
  public void refusesAChildsTemporaryIdentifier()
  {
    ObjectNode rendering = templateWithChild();
    ((ObjectNode) rendering.get("properties").get("text")).put("@id", TEMPORARY);

    assertThrows(ArtifactParseException.class, () -> jsonReader.readTemplateSchemaArtifact(rendering));
  }

  @Test
  public void refusesATemporaryArtifactIdentifier()
  {
    ObjectNode rendering = templateWithChild();
    rendering.put("@id", TEMPORARY);

    assertThrows(ArtifactParseException.class, () -> jsonReader.readTemplateSchemaArtifact(rendering));
  }
}
