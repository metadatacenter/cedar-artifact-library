package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchOperator;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.reader.JsonValueConstraintReader;
import org.metadatacenter.artifacts.model.reader.YamlValueConstraintReader;
import org.metadatacenter.artifacts.model.renderer.JsonValueConstraintRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlValueConstraintRenderer;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintArtifact;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedOperand;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedRules;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class FhirValueSetExchangeTest
{
  private static final ObjectMapper JSON = new ObjectMapper();

  record ExchangeFixtures(JsonNode cases, Path resolverFile) {}

  static ExchangeFixtures exchangeFixtures() throws Exception
  {
    return loadExchange(Path.of("..", "cedar-test-artifacts", "contracts", "fhir", "exchange")
        .toAbsolutePath().normalize());
  }

  private static ExchangeFixtures loadExchange(Path dir) throws Exception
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
    return new ExchangeFixtures(cases, resolverFile);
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

  private static String sha256(byte[] bytes) throws NoSuchAlgorithmException
  {
    return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
  }

  private static void checkHash(JsonNode hashes, Path file, byte[] bytes) throws NoSuchAlgorithmException
  {
    String expected = hashes.path(file.getFileName().toString()).textValue();
    assertNotNull(expected, "Missing or invalid sha256 in manifest.json for " + file);
    assertEquals(expected, sha256(bytes), "SHA-256 mismatch against manifest.json for " + file);
  }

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
    manifest.putObject("sha256").put("cases.json", sha256(bytes)).put("resolver-fixtures.json", sha256(resolver));
    Files.write(dir.resolve("manifest.json"), JSON.writeValueAsBytes(manifest));
  }

  private static void assertRejected(Path dir, String... details)
  {
    var error = assertThrows(AssertionError.class, () -> loadExchange(dir));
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

  @Test
  void sharedContractCasesMatchSpecificationAndModel170() throws Exception
  {
    ExchangeFixtures fixtures = exchangeFixtures();
    FixtureFhirCodeSystemResolver resolver = FixtureFhirCodeSystemResolver.load(fixtures.resolverFile());
    FhirValueSetImporter importer = new FhirValueSetImporter(resolver, resolver);
    FhirValueSetExporter exporter = new FhirValueSetExporter(resolver, resolver);

    JsonValueConstraintRenderer jsonRenderer = new JsonValueConstraintRenderer();
    JsonValueConstraintReader jsonReader = new JsonValueConstraintReader();
    YamlValueConstraintRenderer yamlRenderer = new YamlValueConstraintRenderer(false);
    YamlValueConstraintReader yamlReader = new YamlValueConstraintReader();

    for (JsonNode c : fixtures.cases()) {
      String id = c.get("id").asText();
      String kind = c.get("kind").asText();
      JsonNode exp = c.get("expect");

      switch (kind) {
        case "roundtrip", "import-and-export" -> {
          FhirVersion fv = FhirVersion.fromFormatToken(c.get("fhirVersion").asText()).orElseThrow();
          var imp = importer.importNode(c.get("fhir"), FhirValueSetImporter.ImportOptions.defaults(fv));
          assertTrue(imp.artifact().isPresent(), id + ": expected artifact, diagnostics=" + imp.report().diagnostics());
          assertEquals(exp.get("importFidelity").asText(), imp.report().fidelity().wireValue(), id);
          ValueConstraintArtifact artifact = imp.artifact().get();

          // Prove model 1.7.0 JSON + YAML round-trip compliance!
          ObjectNode renderedJson = jsonRenderer.renderValueConstraintArtifact(artifact);
          ValueConstraintArtifact rereadJson = jsonReader.readValueConstraintArtifact(renderedJson);
          assertEquals(artifact.rules(), rereadJson.rules(), id + " JSON model round-trip");
          var renderedYaml = yamlRenderer.renderValueConstraintArtifact(artifact);
          ValueConstraintArtifact rereadYaml = yamlReader.readValueConstraintArtifact(renderedYaml);
          assertEquals(artifact.rules(), rereadYaml.rules(), id + " YAML model round-trip");

          if (exp.has("identifier")) {
            assertEquals(exp.get("identifier").asText(), artifact.identifier().orElse(null), id);
          }
          if (exp.has("cedarVersion")) {
            assertEquals(exp.get("cedarVersion").asText(), artifact.version().map(Version::toString).orElse(null), id);
          }
          if (exp.path("cedarVersionOmitted").asBoolean(false)) {
            assertTrue(artifact.version().isEmpty(), id);
          }
          if (exp.has("status")) {
            Status want = "published".equals(exp.get("status").asText()) ? Status.PUBLISHED : Status.DRAFT;
            assertEquals(want, artifact.status().orElse(null), id);
          }

          CodedRules coded = assertInstanceOf(CodedRules.class, artifact.rules());
          if (exp.has("valuesCount")) assertEquals(exp.get("valuesCount").asInt(), coded.values().size(), id);
          if (exp.has("excludeCount")) assertEquals(exp.get("excludeCount").asInt(), coded.exclude().size(), id);
          if (exp.has("includeInactive")) assertEquals(exp.get("includeInactive").asBoolean(), coded.includeInactive(), id);

          if (exp.has("droppedMetadataContains")) {
            for (JsonNode m : exp.get("droppedMetadataContains")) {
              assertTrue(imp.report().droppedMetadata().contains(m.asText()), id + " droppedMetadata: " + imp.report().droppedMetadata());
            }
          }
          if (exp.has("diagnosticCodesContains")) {
            Set<String> codes = imp.report().diagnostics().stream().map(FhirExchangeDiagnostic::code).collect(Collectors.toSet());
            for (JsonNode dc : exp.get("diagnosticCodesContains")) {
              assertTrue(codes.contains(dc.asText()), id + " diagnostics: " + codes);
            }
          }
          if (exp.has("expectedAcronyms")) {
            List<String> actual = new ArrayList<>();
            for (CodedOperand op : coded.values()) {
              if (op instanceof CodedOperand.ClassOperand co) actual.add(co.constraint().source());
              else if (op instanceof CodedOperand.BranchOperand bo) actual.add(bo.constraint().acronym());
              else if (op instanceof CodedOperand.OntologyOperand oo) actual.add(oo.constraint().acronym());
            }
            List<String> want = new ArrayList<>();
            exp.get("expectedAcronyms").forEach(n -> want.add(n.asText()));
            assertEquals(want, actual, id);
          }
          if (exp.has("expectedBranchOperators")) {
            List<String> actual = coded.values().stream()
                .map(o -> ((CodedOperand.BranchOperand) o).constraint().effectiveOperator().getText())
                .toList();
            List<String> want = new ArrayList<>();
            exp.get("expectedBranchOperators").forEach(n -> want.add(n.asText()));
            assertEquals(want, actual, id);
          }
          if (exp.path("hasIntersection").asBoolean(false)) {
            assertTrue(coded.values().stream().anyMatch(CodedOperand.IntersectionOperand.class::isInstance), id);
          }
          if (exp.path("hasReference").asBoolean(false)) {
            assertTrue(coded.references().findAny().isPresent(), id);
          }

          // Export back to FHIR (with extensions & strict plain)
          var expExt = exporter.export(artifact, FhirValueSetExporter.ExportOptions.defaults(fv));
          assertTrue(expExt.valueSet().isPresent(), id + " export with extensions");
          if (exp.has("exportWithExtensionsFidelity")) {
            assertEquals(exp.get("exportWithExtensionsFidelity").asText(), expExt.report().fidelity().wireValue(), id);
          }
          if (exp.has("expectedFhirFilterOps")) {
            List<String> ops = new ArrayList<>();
            for (JsonNode inc : expExt.valueSet().get().path("compose").path("include")) {
              for (JsonNode f : inc.path("filter")) ops.add(f.path("op").asText());
            }
            List<String> want = new ArrayList<>();
            exp.get("expectedFhirFilterOps").forEach(n -> want.add(n.asText()));
            assertEquals(want, ops, id);
          }
          if (exp.has("exportPlainFidelity")) {
            var expPlain = exporter.export(artifact, FhirValueSetExporter.ExportOptions.strictPlain(fv));
            assertEquals(exp.get("exportPlainFidelity").asText(), expPlain.report().fidelity().wireValue(), id);
            if (exp.path("plainRoundTripExactVersionIds").asBoolean(false)) {
              var reimp = importer.importNode(expPlain.valueSet().orElseThrow(), FhirValueSetImporter.ImportOptions.defaults(fv));
              assertEquals(artifact.rules(), reimp.artifact().orElseThrow().rules(), id + " plain round-trip rules");
            }
          }
          if (exp.has("exportR4Fidelity")) {
            var expR4 = exporter.export(artifact, FhirValueSetExporter.ExportOptions.defaults(FhirVersion.R4));
            assertEquals(exp.get("exportR4Fidelity").asText(), expR4.report().fidelity().wireValue(), id);
            assertTrue(expR4.report().diagnostics().stream()
                .anyMatch(d -> exp.get("exportR4ErrorCode").asText().equals(d.code())), id);
          }
        }
        case "cedar-roundtrip", "cedar-export" -> {
          FhirVersion fv = FhirVersion.fromFormatToken(c.get("fhirVersion").asText()).orElseThrow();
          ValueConstraintArtifact artifact = buildCedarFromFixture(c.get("cedar"));

          var expExt = exporter.export(artifact, FhirValueSetExporter.ExportOptions.defaults(fv));
          assertEquals(exp.get("exportWithExtensionsFidelity").asText(), expExt.report().fidelity().wireValue(), id);

          if (exp.has("errorCodesContains")) {
            Set<String> codes = expExt.report().diagnostics().stream().map(FhirExchangeDiagnostic::code).collect(Collectors.toSet());
            for (JsonNode ec : exp.get("errorCodesContains")) {
              assertTrue(codes.contains(ec.asText()), id + " errors: " + codes);
            }
            continue;
          }
          if (exp.has("diagnosticCodesContains")) {
            Set<String> codes = expExt.report().diagnostics().stream().map(FhirExchangeDiagnostic::code).collect(Collectors.toSet());
            for (JsonNode dc : exp.get("diagnosticCodesContains")) {
              assertTrue(codes.contains(dc.asText()), id + " diagnostics: " + codes);
            }
          }
          assertTrue(expExt.valueSet().isPresent(), id);
          JsonNode inc0 = expExt.valueSet().get().path("compose").path("include").get(0);
          if (exp.has("exportedFhirVersionString")) {
            assertEquals(exp.get("exportedFhirVersionString").asText(), inc0.path("version").asText(), id);
          }
          if (exp.path("exportedFhirVersionOmitted").asBoolean(false)) {
            assertFalse(inc0.has("version"), id + " version must be omitted when publisher version absent");
          }
          if (exp.has("pinPrecisionLossReasons")) {
            Set<String> reasons = expExt.report().pinPrecisionLosses().stream()
                .map(l -> l.reason().wireValue()).collect(Collectors.toSet());
            for (JsonNode r : exp.get("pinPrecisionLossReasons")) {
              assertTrue(reasons.contains(r.asText()), id + " losses: " + reasons);
            }
          }

          if (exp.has("roundTripWithExtensionsExactVersionId")) {
            var reimpExt = importer.importNode(expExt.valueSet().get(), FhirValueSetImporter.ImportOptions.defaults(fv));
            assertTrue(reimpExt.artifact().isPresent(), id + " reimport with extensions: " + reimpExt.report().diagnostics());
            String verId = firstVersionId(reimpExt.artifact().get());
            assertEquals(exp.get("roundTripWithExtensionsExactVersionId").asText(), verId, id + " exact pin preserved");
          }

          if (exp.has("exportPlainFidelity")) {
            var expPlain = exporter.export(artifact, FhirValueSetExporter.ExportOptions.strictPlain(fv));
            assertEquals(exp.get("exportPlainFidelity").asText(), expPlain.report().fidelity().wireValue(), id);
            if (exp.has("plainPinPrecisionLossReasons")) {
              Set<String> reasons = expPlain.report().pinPrecisionLosses().stream()
                  .map(l -> l.reason().wireValue()).collect(Collectors.toSet());
              for (JsonNode r : exp.get("plainPinPrecisionLossReasons")) {
                assertTrue(reasons.contains(r.asText()), id + " plain losses: " + reasons);
              }
            }
            if (exp.has("roundTripPlainDriftsToVersionId")) {
              var reimpPlain = importer.importNode(expPlain.valueSet().orElseThrow(), FhirValueSetImporter.ImportOptions.defaults(fv));
              assertTrue(reimpPlain.artifact().isPresent(), id);
              assertEquals(exp.get("roundTripPlainDriftsToVersionId").asText(), firstVersionId(reimpPlain.artifact().get()), id);
            }
          }
        }
        case "identical-content-pair" -> {
          var impR4 = importer.importNode(c.get("fhirR4"), FhirValueSetImporter.ImportOptions.defaults(FhirVersion.R4));
          var impR5 = importer.importNode(c.get("fhirR5"), FhirValueSetImporter.ImportOptions.defaults(FhirVersion.R5));
          assertTrue(impR4.artifact().isPresent() && impR5.artifact().isPresent(), id);
          assertEquals(exp.get("sharedVersionId").asText(), firstVersionId(impR4.artifact().get()), id + " R4 hash");
          assertEquals(exp.get("sharedVersionId").asText(), firstVersionId(impR5.artifact().get()), id + " R5 hash");

          var expR4 = exporter.export(impR4.artifact().get(), FhirValueSetExporter.ExportOptions.defaults(FhirVersion.R4));
          var expR5 = exporter.export(impR5.artifact().get(), FhirValueSetExporter.ExportOptions.defaults(FhirVersion.R5));
          assertEquals(exp.get("r4ExportedIncludeVersion").asText(),
              expR4.valueSet().orElseThrow().path("compose").path("include").get(0).path("version").asText(), id);
          assertEquals(exp.get("r5ExportedIncludeVersion").asText(),
              expR5.valueSet().orElseThrow().path("compose").path("include").get(0).path("version").asText(), id);
        }
        case "import-refusal" -> {
          FhirVersion fv = FhirVersion.fromFormatToken(c.get("fhirVersion").asText()).orElseThrow();
          var imp = importer.importNode(c.get("fhir"), FhirValueSetImporter.ImportOptions.defaults(fv));
          assertTrue(imp.artifact().isEmpty(), id + " expected refusal");
          assertEquals(exp.get("importFidelity").asText(), imp.report().fidelity().wireValue(), id);
          Set<String> codes = imp.report().diagnostics().stream().map(FhirExchangeDiagnostic::code).collect(Collectors.toSet());
          for (JsonNode ec : exp.get("errorCodesContains")) {
            assertTrue(codes.contains(ec.asText()), id + " expected error " + ec.asText() + ", got " + codes);
          }
        }
        default -> fail("Unknown contract case kind: " + kind);
      }
    }
  }

  @Test
  void edgeCasesPinMismatchInvalidInputsAndHttpResolver() throws Exception
  {
    FixtureFhirCodeSystemResolver resolver = FixtureFhirCodeSystemResolver.load(exchangeFixtures().resolverFile());
    FhirValueSetImporter importer = new FhirValueSetImporter(resolver, resolver);
    FhirValueSetExporter exporter = new FhirValueSetExporter(resolver, resolver);

    // FhirVersion tokens
    assertEquals(Optional.of(FhirVersion.R4), FhirVersion.fromFormatToken("fhir-r4"));
    assertEquals(Optional.of(FhirVersion.R4), FhirVersion.fromFormatToken("4.0"));
    assertEquals(Optional.of(FhirVersion.R5), FhirVersion.fromFormatToken("fhir-r5"));
    assertEquals(Optional.of(FhirVersion.R5), FhirVersion.fromFormatToken("5.0.0"));
    assertTrue(FhirVersion.fromFormatToken("r3").isEmpty());
    assertTrue(FhirVersion.fromFormatToken(null).isEmpty());

    // Malformed JSON and wrong resourceType
    assertEquals(FhirExchangeFidelity.UNSUPPORTED,
        importer.importJson("{not json", FhirValueSetImporter.ImportOptions.defaults(FhirVersion.R4)).report().fidelity());
    assertEquals(FhirExchangeFidelity.UNSUPPORTED,
        importer.importJson("{\"resourceType\":\"CodeSystem\"}", FhirValueSetImporter.ImportOptions.defaults(FhirVersion.R4)).report().fidelity());
    assertEquals(FhirExchangeFidelity.UNSUPPORTED,
        importer.importJson("{\"resourceType\":\"ValueSet\",\"compose\":{\"include\":[]}}",
            FhirValueSetImporter.ImportOptions.defaults(FhirVersion.R4)).report().fidelity());

    // Pin extension version mismatch warning falls back to compose.include.version
    String mismatchVs = """
        {
          "resourceType": "ValueSet",
          "url": "https://example.org/fhir/ValueSet/pin-mismatch",
          "version": "1.0.0",
          "title": "Pin Mismatch",
          "status": "retired",
          "compose": {
            "include": [{
              "system": "http://hl7.org/fhir/administrative-gender",
              "version": "5.0.0",
              "extension": [{
                "url": "https://schema.metadatacenter.org/fhir/StructureDefinition/cedar-source-pin",
                "extension": [
                  {"url": "versionId", "valueString": "2200000000000000000000000000000000000000000000000000000000000001"},
                  {"url": "declaredVersion", "valueString": "4.0.1"}
                ]
              }]
            }]
          }
        }
        """;
    var mismatchRes = importer.importJson(mismatchVs, FhirValueSetImporter.ImportOptions.defaults(FhirVersion.R5));
    assertTrue(mismatchRes.artifact().isPresent());
    assertTrue(mismatchRes.report().diagnostics().stream().anyMatch(d -> "pinExtensionVersionMismatch".equals(d.code())));
    assertTrue(mismatchRes.report().diagnostics().stream().anyMatch(d -> "unmappedFhirStatus".equals(d.code())));
    assertEquals("2200000000000000000000000000000000000000000000000000000000000002",
        firstVersionId(mismatchRes.artifact().get()));

    // Report JSON serialization
    ObjectNode reportJson = mismatchRes.report().toJson(JSON);
    assertEquals("5.0.0", reportJson.get("fhirVersion").asText());
    assertEquals("exact", reportJson.get("fidelity").asText());
    assertTrue(mismatchRes.report().isSupported());
    assertFalse(mismatchRes.report().hasErrors());

    // Cross-system intersection export refusal
    CodedRules crossSystem = new CodedRules(List.of(new CodedOperand.IntersectionOperand(List.of(
        new CodedOperand.OntologyOperand(new OntologyValueConstraint(Optional.empty(), "NCIT", "NCIT",
            Optional.empty(), Optional.of(URI.create("http://ncicb.nci.nih.gov/xml/owl/EVS/Thesaurus.owl")),
            Optional.of("bioportal"), Optional.empty())),
        new CodedOperand.OntologyOperand(new OntologyValueConstraint(Optional.empty(), "HP", "HP",
            Optional.empty(), Optional.of(URI.create("http://purl.obolibrary.org/obo/hp.owl")),
            Optional.of("bioportal"), Optional.empty()))
    ))));
    ValueConstraintArtifact crossArtifact = ValueConstraintArtifact.builder()
        .withName("Cross System").withRules(crossSystem).build();
    var crossExp = exporter.export(crossArtifact, FhirValueSetExporter.ExportOptions.defaults(FhirVersion.R4));
    assertEquals(FhirExchangeFidelity.UNSUPPORTED, crossExp.report().fidelity());
    assertTrue(crossExp.report().diagnostics().stream().anyMatch(d -> "unsupportedCrossSystemIntersection".equals(d.code())));

    // HttpFhirCodeSystemResolver round-trip over local HTTP stub (200 + 500 error)
    HttpServer stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    try {
      stub.createContext("/code-systems/resolve", ex -> {
        byte[] reqBody = ex.getRequestBody().readAllBytes();
        var batchReq = JSON.readValue(reqBody, FhirCodeSystemResolver.BatchRequest.class);
        if ((batchReq.fhirToCedar() != null && batchReq.fhirToCedar().size() > 200)
            || (batchReq.cedarToFhir() != null && batchReq.cedarToFhir().size() > 200)) {
          byte[] err = "{\"error\":\"too many items\"}".getBytes(StandardCharsets.UTF_8);
          ex.sendResponseHeaders(400, err.length);
          ex.getResponseBody().write(err);
          ex.close();
          return;
        }
        var batchResp = resolver.resolveBatch(batchReq);
        byte[] respBytes = JSON.writeValueAsBytes(batchResp);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(200, respBytes.length);
        ex.getResponseBody().write(respBytes);
        ex.close();
      });
      stub.createContext("/fail/code-systems/resolve", ex -> {
        byte[] err = "{\"error\":\"boom\"}".getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(500, err.length);
        ex.getResponseBody().write(err);
        ex.close();
      });
      stub.start();
      String baseUrl = "http://127.0.0.1:" + stub.getAddress().getPort();
      HttpFhirCodeSystemResolver httpResolver = new HttpFhirCodeSystemResolver(baseUrl);
      var batch = httpResolver.resolveBatch(FhirCodeSystemResolver.BatchRequest.ofFhirToCedar(
          List.of(new FhirCodeSystemResolver.FhirToCedarQuery("http://human-phenotype-ontology.org", "2025-05-06", "HP:0001250"))));
      assertEquals(1, batch.fhirToCedarOrEmpty().size());
      assertEquals("resolved", batch.fhirToCedarOrEmpty().get(0).status());

      // Large batch > 200 items must be chunked transparently
      List<FhirCodeSystemResolver.FhirToCedarQuery> largeBatch = new ArrayList<>();
      for (int i = 0; i < 250; i++) {
        largeBatch.add(new FhirCodeSystemResolver.FhirToCedarQuery(
            "http://human-phenotype-ontology.org", "2025-05-06", "HP:0001250"));
      }
      var chunked = httpResolver.resolveBatch(FhirCodeSystemResolver.BatchRequest.ofFhirToCedar(largeBatch));
      assertEquals(250, chunked.fhirToCedarOrEmpty().size());
      assertEquals("resolved", chunked.fhirToCedarOrEmpty().get(249).status());

      HttpFhirCodeSystemResolver failingResolver = new HttpFhirCodeSystemResolver(baseUrl + "/fail");
      assertThrows(IllegalStateException.class, () -> failingResolver.resolveBatch(
          FhirCodeSystemResolver.BatchRequest.ofFhirToCedar(List.of())));
    } finally {
      stub.stop(0);
    }

    // Opt-in verifyUnheldLive accepts live-verified unpinned SNOMED CT (lossy) and rejects missing codes
    FhirCodeSystemResolver liveStub = req -> {
      List<FhirCodeSystemResolver.FhirToCedarAnswer> out = new ArrayList<>();
      for (var q : req.fhirToCedar()) {
        boolean live = Boolean.TRUE.equals(req.verifyUnheldLive());
        if (live && "http://snomed.info/sct".equals(q.system()) && q.version() == null && "73211009".equals(q.code())) {
          out.add(new FhirCodeSystemResolver.FhirToCedarAnswer(
              "resolvedUnheld", "http://snomed.info/sct", null, "73211009",
              "bioportal", "SNOMEDCT", "http://purl.bioontology.org/ontology/SNOMEDCT", "curated", false,
              null, null, null, List.of(),
              "http://purl.bioontology.org/ontology/SNOMEDCT/73211009", "Diabetes mellitus", "73211009",
              Boolean.TRUE, "verifiedLiveBioPortal", "Verified live against BioPortal (SNOMEDCT).",
              null, "liveBioPortal", null));
        } else {
          out.add(new FhirCodeSystemResolver.FhirToCedarAnswer(
              "unmapped", q.system(), q.version(), q.code(),
              "bioportal", "SNOMEDCT", "http://purl.bioontology.org/ontology/SNOMEDCT", "curated", false,
              null, null, null, List.of(), null, null, null, Boolean.FALSE,
              "codeNotFoundInLiveSource", "Not found live.", null, null, null));
        }
      }
      return new FhirCodeSystemResolver.BatchResponse("test", out, List.of());
    };
    FhirValueSetImporter liveImporter = new FhirValueSetImporter(liveStub);
    String unpinnedSnomed = """
        {"resourceType":"ValueSet","url":"https://example.org/vs/sct-live","title":"Live SCT","status":"active",
         "compose":{"include":[{"system":"http://snomed.info/sct","concept":[{"code":"73211009"}]}]}}
        """;
    var liveOk = liveImporter.importJson(unpinnedSnomed,
        new FhirValueSetImporter.ImportOptions(FhirVersion.R4, true, true, true));
    assertTrue(liveOk.artifact().isPresent());
    assertEquals(FhirExchangeFidelity.LOSSY, liveOk.report().fidelity());
    assertTrue(liveOk.report().diagnostics().stream().anyMatch(d -> "verifiedLiveBioPortal".equals(d.code())));
    CodedRules liveRules = assertInstanceOf(CodedRules.class, liveOk.artifact().get().rules());
    CodedOperand.ClassOperand liveClass = assertInstanceOf(CodedOperand.ClassOperand.class, liveRules.values().get(0));
    assertEquals("Diabetes mellitus", liveClass.constraint().label());

    String badSnomed = """
        {"resourceType":"ValueSet","url":"https://example.org/vs/sct-bad","title":"Bad SCT","status":"active",
         "compose":{"include":[{"system":"http://snomed.info/sct","concept":[{"code":"9999999999"}]}]}}
        """;
    var liveBad = liveImporter.importJson(badSnomed,
        new FhirValueSetImporter.ImportOptions(FhirVersion.R4, true, true, true));
    assertTrue(liveBad.artifact().isEmpty());
    assertTrue(liveBad.report().diagnostics().stream().anyMatch(d -> "codeNotFoundInLiveSource".equals(d.code())));
  }

  private static ValueConstraintArtifact buildCedarFromFixture(JsonNode n)
  {
    ValueConstraintArtifact.Builder b = ValueConstraintArtifact.builder()
        .withName(n.get("name").asText())
        .withDescription(n.path("description").asText(""));
    if (n.hasNonNull("identifier")) b.withIdentifier(n.get("identifier").asText());
    if (n.hasNonNull("version")) b.withVersion(Version.fromString(n.get("version").asText()));
    if (n.hasNonNull("status")) {
      b.withStatus("published".equals(n.get("status").asText()) ? Status.PUBLISHED : Status.DRAFT);
    }
    if ("xsd:string".equals(n.path("datatype").asText())) {
      b.withRules(new ValueConstraintRules.StringRules(
          n.has("minLength") ? Optional.of(n.get("minLength").asInt()) : Optional.empty(),
          n.has("maxLength") ? Optional.of(n.get("maxLength").asInt()) : Optional.empty(),
          Optional.empty()));
      return b.build();
    }
    List<CodedOperand> values = new ArrayList<>();
    for (JsonNode v : n.path("values")) {
      Optional<VersionSpec> ver = Optional.empty();
      if (v.hasNonNull("version")) {
        JsonNode vn = v.get("version");
        ver = Optional.of(new VersionSpec(
            vn.get("id").asText(),
            vn.hasNonNull("effectiveDate") ? Optional.of(vn.get("effectiveDate").asText()) : Optional.empty(),
            vn.hasNonNull("declaredVersion") ? Optional.of(vn.get("declaredVersion").asText()) : Optional.empty()));
      }
      Optional<URI> iri = v.hasNonNull("iri") ? Optional.of(URI.create(v.get("iri").asText())) : Optional.empty();
      Optional<String> ss = v.hasNonNull("sourceSystem") ? Optional.of(v.get("sourceSystem").asText()) : Optional.empty();
      String type = v.get("type").asText();
      if ("class".equals(type)) {
        values.add(new CodedOperand.ClassOperand(new ClassValueConstraint(
            URI.create(v.get("uri").asText()), v.get("source").asText(),
            v.get("label").asText(), v.get("prefLabel").asText(), ValueType.ONTOLOGY_CLASS, iri, ss, ver)));
      } else if ("branch".equals(type)) {
        values.add(new CodedOperand.BranchOperand(new BranchValueConstraint(
            URI.create(v.get("uri").asText()), v.get("source").asText(), v.get("acronym").asText(),
            v.get("name").asText(), v.path("maxDepth").asInt(0), iri, ss, ver, Optional.empty(),
            v.hasNonNull("operator") ? BranchOperator.fromText(v.get("operator").asText()) : Optional.empty())));
      }
    }
    b.withRules(new CodedRules(values));
    return b.build();
  }

  private static String firstVersionId(ValueConstraintArtifact artifact)
  {
    CodedRules coded = (CodedRules) artifact.rules();
    CodedOperand op = coded.values().get(0);
    if (op instanceof CodedOperand.ClassOperand c) return c.constraint().version().orElseThrow().id();
    if (op instanceof CodedOperand.OntologyOperand o) return o.constraint().version().orElseThrow().id();
    if (op instanceof CodedOperand.BranchOperand b) return b.constraint().version().orElseThrow().id();
    throw new AssertionError("No version on " + op);
  }
}
