package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class FhirValueSetDirectoryImporterTest
{
  private static final ObjectMapper JSON = new ObjectMapper();

  private static Path exchangeDir()
  {
    Path sibling = Path.of("..", "cedar-test-artifacts", "contracts", "fhir", "exchange").toAbsolutePath().normalize();
    if (Files.isDirectory(sibling)) return sibling;
    return Path.of(System.getProperty("user.home"), "CEDAR", "cedar-test-artifacts", "contracts", "fhir", "exchange");
  }

  @Test
  void offlinePlanDryRunApplyPublishCategoryAttachAndIdempotentRerun(@TempDir Path tempDir) throws Exception
  {
    Path fixtures = exchangeDir().resolve("resolver-fixtures.json");
    Assumptions.assumeTrue(Files.isRegularFile(fixtures), "Fixture file not present");

    // Stage a directory containing: (1) supported base ValueSet, (2) dependent ValueSet referencing it, (3) unsupported ValueSet.
    Path srcDir = tempDir.resolve("input-valuesets");
    Files.createDirectories(srcDir);
    Files.writeString(srcDir.resolve("01-base.json"), """
        {
          "resourceType": "ValueSet",
          "url": "https://example.org/fhir/ValueSet/base-ncit",
          "version": "1.0.0",
          "title": "Base NCIt",
          "status": "active",
          "compose": {
            "include": [{
              "system": "http://ncicb.nci.nih.gov/xml/owl/EVS/Thesaurus.owl",
              "version": "26.11e",
              "concept": [{"code": "C3224", "display": "Melanoma"}]
            }]
          }
        }
        """);
    Files.writeString(srcDir.resolve("02-dependent.json"), """
        {
          "resourceType": "ValueSet",
          "url": "https://example.org/fhir/ValueSet/grouped-ncit",
          "version": "1.0.0",
          "title": "Grouped NCIt",
          "status": "active",
          "compose": {
            "include": [
              {"valueSet": ["https://example.org/fhir/ValueSet/base-ncit|1.0.0"]},
              {"system": "http://human-phenotype-ontology.org", "version": "2025-05-06", "concept": [{"code": "HP:0001250"}]}
            ]
          }
        }
        """);
    Files.writeString(srcDir.resolve("03-unsupported.json"), """
        {
          "resourceType": "ValueSet",
          "url": "https://example.org/fhir/ValueSet/loinc-prop",
          "version": "1.0.0",
          "title": "Unsupported LOINC Property Filter",
          "status": "active",
          "compose": {
            "include": [{"system": "http://loinc.org", "filter": [{"property": "SCALE_TYP", "op": "=", "value": "Doc"}]}]
          }
        }
        """);
    Files.writeString(srcDir.resolve("04-not-a-valueset.json"), "{\"resourceType\":\"CodeSystem\"}");

    // 1. Offline plan
    Path offlineWork = tempDir.resolve("work-offline");
    var offlineCfg = FhirValueSetDirectoryImporter.parseArgs(new String[]{
        "--offline", "--source", srcDir.toString(), "--work-dir", offlineWork.toString(),
        "--fixture-resolver", fixtures.toString()
    });
    var offlineSum = FhirValueSetDirectoryImporter.run(offlineCfg);
    assertEquals(3, offlineSum.totalScanned());
    assertEquals(1, offlineSum.eligible()); // 02-dependent awaits published base-ncit!
    assertEquals(2, offlineSum.unsupportedCount());
    assertTrue(Files.isRegularFile(offlineWork.resolve("plan.json")));
    assertTrue(Files.isRegularFile(offlineWork.resolve("summary.json")));

    // 2. Connected stub Resource Server: dry-run -> apply (with publish + category) -> idempotent rerun!
    Map<String, ObjectNode> storedById = new LinkedHashMap<>();
    List<String> attachedLog = new ArrayList<>();
    List<String> publishedLog = new ArrayList<>();
    AtomicInteger seq = new AtomicInteger(1);

    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    try {
      server.createContext("/", ex -> {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        byte[] bodyBytes = ex.getRequestBody().readAllBytes();
        if ("GET".equals(method) && path.startsWith("/folders/") && path.endsWith("/contents")) {
          ObjectNode resp = JSON.createObjectNode();
          ArrayNode arr = resp.putArray("resources");
          for (ObjectNode item : storedById.values()) arr.add(item);
          byte[] out = JSON.writeValueAsBytes(resp);
          ex.sendResponseHeaders(200, out.length);
          ex.getResponseBody().write(out);
        } else if ("POST".equals(method) && "/value-constraints".equals(path)) {
          ObjectNode doc = (ObjectNode) JSON.readTree(bodyBytes);
          assertTrue(doc.has("@id") && doc.get("@id").isNull(), "POST /value-constraints must send @id: null");
          String id = String.format("https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-%012d", seq.getAndIncrement());
          doc.put("@id", id);
          doc.put("pav:version", "0.0.1");
          doc.put("bibo:status", "bibo:draft");
          storedById.put(id, doc);
          byte[] out = JSON.writeValueAsBytes(doc);
          ex.getResponseHeaders().add("ETag", "\"draft-etag-" + seq.get() + "\"");
          ex.sendResponseHeaders(201, out.length);
          ex.getResponseBody().write(out);
        } else if ("POST".equals(method) && "/command/attach-categories".equals(path)) {
          JsonNode req = JSON.readTree(bodyBytes);
          attachedLog.add(req.get("artifactId").asText() + "->" + req.get("categoryIds").toString());
          ex.sendResponseHeaders(204, -1);
        } else if ("PATCH".equals(method) && path.endsWith("/publication")) {
          assertNotNull(ex.getRequestHeaders().getFirst("If-Match"), "PATCH /publication requires If-Match ETag");
          JsonNode req = JSON.readTree(bodyBytes);
          String rawId = path.substring("/value-constraints/".length(), path.length() - "/publication".length());
          String decodedId = java.net.URLDecoder.decode(rawId, StandardCharsets.UTF_8);
          ObjectNode doc = storedById.get(decodedId);
          doc.put("pav:version", req.get("newVersion").asText());
          doc.put("bibo:status", "bibo:published");
          publishedLog.add(decodedId + "@" + req.get("newVersion").asText());
          byte[] out = JSON.writeValueAsBytes(doc);
          ex.sendResponseHeaders(200, out.length);
          ex.getResponseBody().write(out);
        } else {
          ex.sendResponseHeaders(404, 0);
        }
        ex.close();
      });
      server.start();
      String resourceBase = "http://127.0.0.1:" + server.getAddress().getPort();
      String folderId = "https://repo.metadatacenter.org/folders/f1";
      String catId = "https://repo.metadatacenter.org/categories/fhir-valuesets";

      // Apply with --publish + --category-id: BOTH base-ncit AND grouped-ncit succeed because base-ncit publishes first!
      Path applyWork = tempDir.resolve("work-apply");
      var applyCfg = FhirValueSetDirectoryImporter.parseArgs(new String[]{
          "--apply", "--source", srcDir.toString(), "--work-dir", applyWork.toString(),
          "--fixture-resolver", fixtures.toString(),
          "--resource-url", resourceBase, "--api-key", "test-key",
          "--folder-id", folderId, "--category-id", catId, "--publish"
      });
      var applySum = FhirValueSetDirectoryImporter.run(applyCfg);
      assertEquals(3, applySum.totalScanned());
      assertEquals(2, applySum.createdCount());
      assertEquals(2, applySum.publishedCount());
      assertEquals(2, applySum.categoryAttachmentsCount());
      assertEquals(1, applySum.unsupportedCount());
      assertEquals(0, applySum.applyErrorCount());
      assertEquals(2, attachedLog.size());
      assertEquals(2, publishedLog.size());
      assertTrue(Files.isRegularFile(applyWork.resolve("apply-report.json")));

      // Connected dry-run on same folder -> both existing are skipped cleanly!
      Path rerunWork = tempDir.resolve("work-dryrun");
      var dryCfg = FhirValueSetDirectoryImporter.parseArgs(new String[]{
          "--dry-run", "--source", srcDir.toString(), "--work-dir", rerunWork.toString(),
          "--fixture-resolver", fixtures.toString(),
          "--resource-url", resourceBase, "--api-key", "test-key",
          "--folder-id", folderId
      });
      var drySum = FhirValueSetDirectoryImporter.run(dryCfg);
      assertEquals(0, drySum.createCount());
      assertEquals(2, drySum.skipExistingCount());
      assertEquals(1, drySum.unsupportedCount());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void excludeSystemAndSharedRefsFileAcrossRuns(@TempDir Path tempDir) throws Exception
  {
    Path fixtures = exchangeDir().resolve("resolver-fixtures.json");
    Assumptions.assumeTrue(Files.isRegularFile(fixtures), "Fixture file not present");

    Path srcDir = tempDir.resolve("src-excl");
    Files.createDirectories(srcDir);
    // SNOMED ValueSet (even though fixture resolver holds SNOMED, --exclude-system must exclude it!)
    Files.writeString(srcDir.resolve("01-snomed.json"), """
        {
          "resourceType": "ValueSet",
          "url": "https://example.org/fhir/ValueSet/snomed-excluded",
          "version": "1.0.0",
          "title": "SNOMED Excluded",
          "status": "active",
          "compose": {
            "include": [{
              "system": "http://snomed.info/sct",
              "concept": [{"code": "73211009", "display": "Diabetes mellitus"}]
            }]
          }
        }
        """);
    // Chained ValueSet referencing a pre-existing published ref loaded from --refs-file
    Files.writeString(srcDir.resolve("02-cross-pkg.json"), """
        {
          "resourceType": "ValueSet",
          "url": "https://example.org/fhir/ValueSet/cross-pkg-child",
          "version": "1.0.0",
          "title": "Cross Package Child",
          "status": "active",
          "compose": {
            "include": [{"valueSet": ["https://example.org/fhir/ValueSet/already-published-in-tho"]}]
          }
        }
        """);

    Path refsFile = tempDir.resolve("published-refs.json");
    Files.writeString(refsFile, """
        {
          "https://example.org/fhir/ValueSet/already-published-in-tho": {
            "id": "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000099",
            "version": "2.0.0"
          }
        }
        """);

    Path work = tempDir.resolve("work-excl");
    var cfg = FhirValueSetDirectoryImporter.parseArgs(new String[]{
        "--offline",
        "--source", srcDir.toString(),
        "--work-dir", work.toString(),
        "--fixture-resolver", fixtures.toString(),
        "--exclude-system", "http://snomed.info/sct",
        "--refs-file", refsFile.toString()
    });
    var sum = FhirValueSetDirectoryImporter.run(cfg);
    assertEquals(2, sum.totalScanned());
    assertEquals(1, sum.excludedCount());
    assertEquals(1, sum.unsupportedCount());
    assertEquals(1, sum.eligible());
    assertTrue(sum.entries().stream().anyMatch(e -> "excluded-system".equals(e.action())));
    assertTrue(sum.entries().stream().anyMatch(e -> "create".equals(e.action())
        && "https://example.org/fhir/ValueSet/cross-pkg-child".equals(e.canonicalUrl())));
  }
}
