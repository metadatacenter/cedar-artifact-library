package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;

/** The complete {@code @context} of each kind of schema artifact, for a test that writes the rest of one by hand. */
public final class SchemaContexts
{
  private SchemaContexts() {}

  /** A template's or an element's. */
  public static ObjectNode parent()
  {
    return (ObjectNode)new JsonArtifactRenderer()
      .renderElementSchemaArtifact(ElementSchemaArtifact.builder().withName("Any").build()).get("@context");
  }

  /** A field's, other than a static field's. */
  public static ObjectNode field()
  {
    return (ObjectNode)new JsonArtifactRenderer().renderFieldSchemaArtifact(TextField.builder().withName("Any").build())
      .get("@context");
  }
}
