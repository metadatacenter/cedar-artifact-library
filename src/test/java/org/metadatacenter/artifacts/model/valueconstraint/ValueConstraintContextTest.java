package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.renderer.JsonValueConstraintRenderer;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.*;

class ValueConstraintContextTest
{
  @Test void contextPrefixesSurviveBothServerRoundTrips() throws Exception
  {
    ObjectNode source = json(TEXT_DEFINITION_JSON);
    ((ObjectNode) source.get("@context")).put("sample", "https://example.org/sample/");
    var artifact = jsonDefinition(source);
    var writer = new JsonValueConstraintRenderer();
    assertEquals(source, writer.renderValueConstraintArtifact(artifact));

    String yaml = YamlSerializer.getYAML(ValueConstraintArtifact.builder(artifact).build(), false, true);
    assertTrue(yaml.contains("type: value-constraint\n"));
    assertEquals(source, writer.renderValueConstraintArtifact(definition(yaml)));
  }

  @Test void invalidPrefixesAndTopLevelNestAreRejected()
  {
    ObjectNode source = json(TEXT_DEFINITION_JSON);
    ObjectNode context = (ObjectNode) source.get("@context");
    source.putObject("@nest");
    assertThrows(ArtifactParseException.class, () -> jsonDefinition(source));
    source.remove("@nest");
    context.put("sample", "relative");
    assertThrows(ArtifactParseException.class, () -> jsonDefinition(source));
    context.put("sample", "https://example.org/").put("schema", "https://example.org/shadow/");
    assertThrows(ArtifactParseException.class, () -> jsonDefinition(source));
    assertThrows(ArtifactParseException.class, () -> definition(TEXT_DEFINITION + """
      extensions:
        prefixes:
          schema: https://example.org/shadow/
        properties: {}
      """));
  }
}
