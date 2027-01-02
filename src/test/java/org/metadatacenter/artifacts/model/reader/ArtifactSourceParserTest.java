package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.metadatacenter.model.policy.JsonSourcePolicy;
import java.io.IOException;
import java.util.Objects;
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

  @Test void aSyntaxRefusalStatesTheLine() {
    for (String[] c : new String[][] {
      {"type: text-field\nname: a\nname: b\n", "Duplicate mapping key: name on line 3"},
      {"type: text-field\nname: !x a\n", "Unsupported artifact YAML tag: !x on line 2"},
      {"type: text-field\nname: !!int a\n", "Invalid YAML integer on line 2"}})
      assertTrue(Objects.requireNonNull(assertThrows(IOException.class, () -> ArtifactSourceParser.yaml(c[0])).getMessage())
        .contains(c[1]), c[0]);
  }

  // SnakeYAML allows fifty aliases to a collection, enough to expand a short document to millions of
  // values. The parser stops counting at a million and refuses the document.
  @Test void aDocumentWhoseAliasesExpandPastAMillionNodesIsRefused() throws Exception {
    assertEquals(5, ArtifactSourceParser.yaml(aliasExpansion(5)).size());
    IOException refused = assertThrows(IOException.class, () -> ArtifactSourceParser.yaml(aliasExpansion(6)));
    String message = Objects.requireNonNull(refused.getMessage());
    assertTrue(message.contains("alias expansion limit"), message);
  }

  /** A document of exactly {@code codePoints} code points: a prefix, one quoted string, and an ending. */
  private static String sized(String prefix, int codePoints, String unit, String ending) {
    String start = prefix + "x: \"", end = "\"" + ending;
    int fixed = start.codePointCount(0, start.length()) + end.codePointCount(0, end.length());
    return start + unit.repeat(codePoints - fixed) + end;
  }

  /**
   * SnakeYAML refuses a document of more than 3,145,728 code points, its default limit. It does not count a
   * final line break, and it starts counting again at a document start marker: after the marker, or at it
   * where directives precede it. The TypeScript library counts the same code points, so this test pins
   * where the limit falls.
   */
  @Test void aDocumentPastTheCodePointLimitIsRefused() throws Exception {
    int limit = 3 * 1024 * 1024;
    String astral = new String(Character.toChars(0x1F600));
    String[][] cases = {{"", "\n", "1"}, {"", "\r\n", "2"}, {"", "", "0"}, {"---\n", "\n", "4"},
        {"# c\n---\n", "\n", "8"}, {"%YAML 1.2\n---\n", "\n", "11"}};
    for (String[] c : cases) {
      int allowed = limit + Integer.parseInt(c[2]);
      assertEquals(1, ArtifactSourceParser.yaml(sized(c[0], allowed, "a", c[1])).size(), c[0] + c[1]);
      assertThrows(IOException.class, () -> ArtifactSourceParser.yaml(sized(c[0], allowed + 1, "a", c[1])), c[0] + c[1]);
    }
    assertEquals(1, ArtifactSourceParser.yaml(sized("", limit + 1, astral, "\n")).size());
    assertThrows(IOException.class, () -> ArtifactSourceParser.yaml(sized("", limit + 2, astral, "\n")));
  }

  /** Aliases to a scalar take no part in SnakeYAML's collection alias limit, only in the expansion count. */
  @Test void scalarAliasesCountOnlyTowardTheExpansionLimit() throws Exception {
    // The root, the scalar, the list and each use of the scalar: a million nodes exactly.
    assertEquals(2, ArtifactSourceParser.yaml("a: &A v\nx: [" + "*A,".repeat(999_996) + "*A]\n").size());
    IOException refused = assertThrows(IOException.class,
        () -> ArtifactSourceParser.yaml("a: &A v\nx: [" + "*A,".repeat(999_997) + "*A]\n"));
    String message = Objects.requireNonNull(refused.getMessage());
    assertTrue(message.contains("alias expansion limit"), message);
  }

  /**
   * Repeating a large scalar through aliases stays well below both SnakeYAML's code-point limit and
   * the million-node limit, yet would expand to hundreds of megabytes on serialization. The parser
   * caps expanded scalar and key text at twice SnakeYAML's code-point limit.
   */
  @Test void scalarAliasTextAmplificationIsRefused() {
    String big = "x".repeat(100_000);
    String yaml = "a: &big \"" + big + "\"\nb: [" + "*big,".repeat(100) + "*big]\n";
    IOException refused = assertThrows(IOException.class, () -> ArtifactSourceParser.yaml(yaml));
    String message = Objects.requireNonNull(refused.getMessage());
    assertTrue(message.contains("alias expansion limit"), message);
  }

  /**
   * The JSON source's limit on a number's length is Jackson's, and YAML has none. SnakeYAML resolves a plain
   * scalar of at most 1,024 characters by its spelling and reads a longer one as text, so a number past that
   * length is a string. A tagged one is still a number.
   */
  @Test void aYamlNumberPastTheResolverLimitIsText() throws Exception {
    String digits = "7".repeat(1024);
    assertEquals(new java.math.BigInteger(digits), ArtifactSourceParser.yaml("n: " + digits + "\n").get("n"));
    assertEquals(new java.math.BigDecimal("0." + digits.substring(2)),
        ArtifactSourceParser.yaml("n: 0." + digits.substring(2) + "\n").get("n"));
    assertEquals(digits + "7", ArtifactSourceParser.yaml("n: " + digits + "7\n").get("n"));
    assertEquals("0." + digits.substring(1), ArtifactSourceParser.yaml("n: 0." + digits.substring(1) + "\n").get("n"));
    assertEquals(new java.math.BigInteger(digits + "7"), ArtifactSourceParser.yaml("n: !!int " + digits + "7\n").get("n"));
  }
}
