package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

// Both the exchange and the directory importer suites must use the same reviewed inputs.
record FhirExchangeFixtures(JsonNode cases, Path resolverFile)
{
  private static final ObjectMapper JSON = new ObjectMapper();

  static FhirExchangeFixtures load() throws IOException, NoSuchAlgorithmException
  {
    return load(Path.of("..", "cedar-test-artifacts", "contracts", "fhir", "exchange")
        .toAbsolutePath().normalize());
  }

  static FhirExchangeFixtures load(Path dir) throws IOException, NoSuchAlgorithmException
  {
    assertTrue(Files.isDirectory(dir), "Required FHIR exchange corpus missing at " + dir
        + ". Check out cedar-test-artifacts beside cedar-artifact-library.");
    Path manifestFile = dir.resolve("manifest.json");
    Path casesFile = dir.resolve("cases.json");
    Path resolverFile = dir.resolve("resolver-fixtures.json");
    JsonNode manifest = parseJson(manifestFile, readRequired(manifestFile));
    Set<String> expected = caseIds(manifest.path("caseIds"), manifestFile + " caseIds", JsonNode::textValue);
    assertTrue(expected.size() >= 20, manifestFile + " must list at least 20 reviewed cases, found " + expected.size());

    byte[] casesBytes = readRequired(casesFile);
    JsonNode cases = parseJson(casesFile, casesBytes);
    Set<String> actual = caseIds(cases, casesFile.toString(), c -> c.path("id").textValue());
    if (!actual.equals(expected)) {
      Set<String> missing = new LinkedHashSet<>(expected);
      missing.removeAll(actual);
      Set<String> extra = new LinkedHashSet<>(actual);
      extra.removeAll(expected);
      fail(casesFile + " differs from manifest.json caseIds. Missing " + missing + ", unexpected " + extra);
    }
    JsonNode hashes = manifest.path("sha256");
    checkHash(hashes, casesFile, casesBytes);
    checkHash(hashes, resolverFile, readRequired(resolverFile));
    return new FhirExchangeFixtures(cases, resolverFile);
  }

  private static Set<String> caseIds(JsonNode entries, String source, Function<JsonNode, String> idOf)
  {
    assertTrue(entries.isArray(), source + " must be an array");
    Set<String> ids = new LinkedHashSet<>();
    for (int i = 0; i < entries.size(); i++) {
      String id = idOf.apply(entries.get(i));
      assertTrue(id != null && !id.isBlank(), source + " requires a nonblank string ID at index " + i);
      assertTrue(ids.add(id), source + " contains duplicate case ID " + id);
    }
    return ids;
  }

  private static byte[] readRequired(Path file) throws IOException
  {
    assertTrue(Files.isRegularFile(file), "Required FHIR exchange file missing at " + file
        + ". Restore the matching cedar-test-artifacts checkout.");
    return Files.readAllBytes(file);
  }

  private static JsonNode parseJson(Path file, byte[] bytes)
  {
    try {
      return JSON.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
          DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).readTree(bytes);
    } catch (IOException e) {
      return fail("Invalid JSON in " + file + ": " + e.getMessage(), e);
    }
  }

  static String sha256(byte[] bytes) throws NoSuchAlgorithmException
  {
    return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
  }

  private static void checkHash(JsonNode hashes, Path file, byte[] bytes) throws NoSuchAlgorithmException
  {
    String expected = hashes.path(file.getFileName().toString()).textValue();
    assertNotNull(expected, "Missing or invalid sha256 in manifest.json for " + file);
    assertEquals(expected, sha256(bytes), "SHA-256 mismatch against manifest.json for " + file);
  }
}
