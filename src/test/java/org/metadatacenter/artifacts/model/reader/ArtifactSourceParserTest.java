package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.metadatacenter.model.policy.JsonSourcePolicy;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.*;

class ArtifactSourceParserTest {
  @Test void normativeSourceCorpus() throws Exception {
    var mapper = JsonSourcePolicy.apply(new ObjectMapper());
    try (var input = getClass().getResourceAsStream("/concordance/source-policy.json")) {
      for (var row : mapper.readTree(input).get("cases")) {
        String source = row.get("source").asText(), format = row.get("format").asText();
        String id = row.get("id").asText();
        if (row.get("expected").isNull()) {
          assertThrows(IOException.class, () -> {
            if (format.equals("json")) ArtifactSourceParser.json(source);
            else ArtifactSourceParser.yaml(source);
          }, id);
        } else {
          Object parsed = format.equals("json") ? ArtifactSourceParser.json(source) : ArtifactSourceParser.yaml(source);
          var rendered = mapper.valueToTree(parsed);
          assertEquals(mapper.readTree(row.get("expected").asText()), rendered, id);
          assertEquals(rendered, ArtifactSourceParser.json(mapper.writeValueAsString(parsed)), id);
        }
      }
    }
  }

  /** Six levels of ten aliases each; the last expands to more than a million nodes. */
  private static String aliasExpansion(int levels) {
    StringBuilder yaml = new StringBuilder("l0: &l0 [x, x, x, x, x, x, x, x, x, x]\n");
    for (int level = 1; level < levels; level++) {
      yaml.append("l").append(level).append(": &l").append(level).append(" [");
      for (int alias = 0; alias < 10; alias++)
        yaml.append(alias == 0 ? "" : ", ").append("*l").append(level - 1);
      yaml.append("]\n");
    }
    return yaml.toString();
  }

  // SnakeYAML allows fifty aliases to a collection, enough to expand a short document to millions of
  // values. The parser stops counting at a million and refuses the document.
  @Test void aDocumentWhoseAliasesExpandPastAMillionNodesIsRefused() throws Exception {
    assertEquals(5, ArtifactSourceParser.yaml(aliasExpansion(5)).size());
    IOException refused = assertThrows(IOException.class, () -> ArtifactSourceParser.yaml(aliasExpansion(6)));
    assertTrue(refused.getMessage().contains("alias expansion limit"), refused.getMessage());
  }
}
