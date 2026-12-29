package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class FhirExchangeFixturesTest
{
  private static final ObjectMapper JSON = new ObjectMapper();

  private static final List<String> TEST_IDS = IntStream.range(0, 20).mapToObj(i -> "case-" + i).toList();

  // Keep the hashes valid when testing ID checks independently of byte integrity.
  private static void writeCorpus(Path dir, List<String> expected, List<String> actual) throws Exception
  {
    var cases = JSON.createArrayNode();
    actual.forEach(id -> cases.addObject().put("id", id));
    byte[] bytes = JSON.writeValueAsBytes(cases);
    Files.write(dir.resolve("cases.json"), bytes);
    byte[] resolver = "{}".getBytes(StandardCharsets.UTF_8);
    Files.write(dir.resolve("resolver-fixtures.json"), resolver);
    ObjectNode manifest = JSON.createObjectNode();
    manifest.set("caseIds", JSON.valueToTree(expected));
    manifest.putObject("sha256").put("cases.json", FhirExchangeFixtures.sha256(bytes)).put("resolver-fixtures.json", FhirExchangeFixtures.sha256(resolver));
    Files.write(dir.resolve("manifest.json"), JSON.writeValueAsBytes(manifest));
  }

  private static void assertRejected(Path dir, String... details)
  {
    var error = assertThrows(AssertionError.class, () -> FhirExchangeFixtures.load(dir));
    for (String detail : details) assertTrue(error.getMessage().contains(detail), error::getMessage);
  }

  @Test
  void requiresSiblingCorpus(@TempDir Path dir)
  {
    Path missing = dir.resolve("cedar-test-artifacts/contracts/fhir/exchange");
    assertRejected(missing, missing.toString(), "Check out cedar-test-artifacts");
  }

  @ParameterizedTest
  @ValueSource(strings = {"manifest.json", "cases.json", "resolver-fixtures.json"})
  void requiresEveryExchangeFile(String file, @TempDir Path dir) throws Exception
  {
    writeCorpus(dir, TEST_IDS, TEST_IDS);
    Files.delete(dir.resolve(file));
    assertRejected(dir, "missing", file);
  }

  @Test
  void reportsDamagedManifest(@TempDir Path dir) throws Exception
  {
    Files.writeString(dir.resolve("manifest.json"), "{");
    assertRejected(dir, "Invalid JSON", "manifest.json");
  }

  @ParameterizedTest
  @ValueSource(strings = {"cases.json", "resolver-fixtures.json"})
  void checksRawBytesEvenWhenJsonIsUnchanged(String file, @TempDir Path dir) throws Exception
  {
    writeCorpus(dir, TEST_IDS, TEST_IDS);
    Files.writeString(dir.resolve(file), "\n", StandardOpenOption.APPEND);
    assertRejected(dir, "SHA-256 mismatch", file);
  }

  @Test
  void rejectsTruncatedInventoryEvenWhenFilesAgree(@TempDir Path dir) throws Exception
  {
    var truncated = TEST_IDS.subList(0, 19);
    writeCorpus(dir, truncated, truncated);
    assertRejected(dir, "manifest.json", "at least 20");
  }

  @ParameterizedTest
  @ValueSource(strings = {" ", "case-0"})
  void rejectsBlankAndDuplicateIdsInEitherFile(String id, @TempDir Path dir) throws Exception
  {
    var invalid = new ArrayList<>(TEST_IDS);
    invalid.add(id);
    String reason = id.isBlank() ? "nonblank" : "duplicate";
    writeCorpus(dir, invalid, TEST_IDS);
    assertRejected(dir, "manifest.json", reason);
    writeCorpus(dir, TEST_IDS, invalid);
    assertRejected(dir, "cases.json", reason);
  }

  @Test
  void identifiesMissingExtraAndReplacedCases(@TempDir Path dir) throws Exception
  {
    var actual = new ArrayList<>(TEST_IDS);
    actual.removeLast();
    writeCorpus(dir, TEST_IDS, actual);
    assertRejected(dir, "Missing [case-19]");
    actual.add("replacement");
    writeCorpus(dir, TEST_IDS, actual);
    assertRejected(dir, "Missing [case-19]", "unexpected [replacement]");
    actual.add("case-19");
    writeCorpus(dir, TEST_IDS, actual);
    assertRejected(dir, "unexpected [replacement]");
  }
}
