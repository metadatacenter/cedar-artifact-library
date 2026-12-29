package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.*;

class ValueConstraintContextTest
{
  @Test void customPrefixesAndTopLevelNestAreRejected()
  {
    ObjectNode source = json(TEXT_DEFINITION_JSON);
    ObjectNode context = (ObjectNode) source.get("@context");
    source.putObject("@nest");
    assertThrows(ArtifactParseException.class, () -> jsonDefinition(source));
    source.remove("@nest");
    context.put("sample", "https://example.org/sample/");
    assertThrows(ArtifactParseException.class, () -> jsonDefinition(source));
    context.put("sample", "relative");
    assertThrows(ArtifactParseException.class, () -> jsonDefinition(source));
    context.remove("sample");
    context.put("schema", "https://example.org/shadow/");
    assertThrows(ArtifactParseException.class, () -> jsonDefinition(source));
    assertThrows(ArtifactParseException.class, () -> definition(TEXT_DEFINITION + """
      extensions:
        prefixes:
          sample: https://example.org/sample/
        properties: {}
      """));
  }
}
