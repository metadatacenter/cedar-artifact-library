package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.renderer.JsonValueConstraintRenderer;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintArtifact;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * Batch FHIR R4/R5 ValueSet directory / archive importer for CEDAR (mirroring the caDSR direct
 * importer's offline-plan -> connected dry-run -> apply workflow).
 *
 * <p>Accepts one or more {@code --source} paths (individual ValueSet JSON files, directories
 * scanned recursively for {@code resourceType == "ValueSet"} JSON documents, or HL7/FHIR NPM
 * {@code .tgz} packages), writes deterministic {@code plan.json} and {@code summary.json} into
 * {@code --work-dir}, and in {@code --apply} mode creates standalone CEDAR value constraints in
 * {@code --folder-id}, optionally publishes them ({@code --publish}), and optionally attaches one
 * or more CEDAR categories ({@code --category-id}). Re-runs are idempotent by matching FHIR
 * {@code ValueSet.url} stored in CEDAR's {@code schema:identifier}.
 */
public final class FhirValueSetDirectoryImporter
{
  private static final ObjectMapper JSON = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
  private static final int TAR_BLOCK = 512;
  private static final int MAX_DEPENDENCY_PASSES = 6;

  public enum Mode
  {
    OFFLINE,
    DRY_RUN,
    APPLY
  }

  public record Config(
      Mode mode,
      List<Path> sources,
      Path workDir,
      FhirVersion fhirVersion,
      boolean strictUnheldPins,
      @Nullable String terminologyUrl,
      @Nullable Path fixtureResolverPath,
      @Nullable String resourceUrl,
      @Nullable String apiKey,
      @Nullable String folderId,
      List<String> categoryIds,
      boolean publish,
      boolean insecureTls,
      Set<String> excludedSystems,
      @Nullable Path refsFile,
      boolean verifyUnheldLive)
  {
    public Config
    {
      Objects.requireNonNull(mode, "mode");
      sources = List.copyOf(Objects.requireNonNull(sources, "sources"));
      Objects.requireNonNull(workDir, "workDir");
      Objects.requireNonNull(fhirVersion, "fhirVersion");
      categoryIds = List.copyOf(Objects.requireNonNull(categoryIds, "categoryIds"));
      excludedSystems = Set.copyOf(Objects.requireNonNull(excludedSystems, "excludedSystems"));
    }

    public Config(
        Mode mode,
        List<Path> sources,
        Path workDir,
        FhirVersion fhirVersion,
        boolean strictUnheldPins,
        @Nullable String terminologyUrl,
        @Nullable Path fixtureResolverPath,
        @Nullable String resourceUrl,
        @Nullable String apiKey,
        @Nullable String folderId,
        List<String> categoryIds,
        boolean publish,
        boolean insecureTls,
        Set<String> excludedSystems,
        @Nullable Path refsFile)
    {
      this(mode, sources, workDir, fhirVersion, strictUnheldPins, terminologyUrl, fixtureResolverPath,
          resourceUrl, apiKey, folderId, categoryIds, publish, insecureTls, excludedSystems, refsFile, false);
    }

    public Config(
        Mode mode,
        List<Path> sources,
        Path workDir,
        FhirVersion fhirVersion,
        boolean strictUnheldPins,
        @Nullable String terminologyUrl,
        @Nullable Path fixtureResolverPath,
        @Nullable String resourceUrl,
        @Nullable String apiKey,
        @Nullable String folderId,
        List<String> categoryIds,
        boolean publish,
        boolean insecureTls)
    {
      this(mode, sources, workDir, fhirVersion, strictUnheldPins, terminologyUrl, fixtureResolverPath,
          resourceUrl, apiKey, folderId, categoryIds, publish, insecureTls, Set.of(), null, false);
    }
  }

  public record SourceValueSet(String sourceLabel, @Nullable String canonicalUrl, @Nullable String version, JsonNode node) {}

  public record PlannedEntry(
      String sourceLabel,
      @Nullable String canonicalUrl,
      @Nullable String fhirVersionString,
      String action,
      FhirExchangeFidelity fidelity,
      @Nullable ValueConstraintArtifact artifact,
      FhirExchangeReport report,
      @Nullable String existingCedarId,
      @Nullable String createdCedarId,
      boolean published,
      List<String> attachedCategories,
      @Nullable String applyError) {}

  public record RunSummary(
      Mode mode,
      int totalScanned,
      int eligible,
      int createCount,
      int skipExistingCount,
      int unsupportedCount,
      int excludedCount,
      int createdCount,
      int publishedCount,
      int categoryAttachmentsCount,
      int applyErrorCount,
      List<PlannedEntry> entries) {}

  private FhirValueSetDirectoryImporter() {}

  public static void main(String[] args) throws Exception
  {
    Config config = parseArgs(args);
    RunSummary summary = run(config);
    System.out.printf(
        "fhir-valueset-import (%s): scanned=%d eligible=%d create=%d skipExisting=%d excluded=%d unsupported=%d created=%d published=%d categories=%d errors=%d%n",
        summary.mode(), summary.totalScanned(), summary.eligible(), summary.createCount(),
        summary.skipExistingCount(), summary.excludedCount(), summary.unsupportedCount(), summary.createdCount(),
        summary.publishedCount(), summary.categoryAttachmentsCount(), summary.applyErrorCount());
    if (summary.applyErrorCount() > 0) {
      System.exit(1);
    }
  }

  public static Config parseArgs(String[] args)
  {
    Mode mode = Mode.OFFLINE;
    List<Path> sources = new ArrayList<>();
    Path workDir = null;
    FhirVersion fhirVersion = FhirVersion.R4;
    boolean strictUnheldPins = true;
    String terminologyUrl = null;
    Path fixtureResolverPath = null;
    String resourceUrl = null;
    String apiKey = System.getenv("CEDAR_API_KEY");
    String folderId = null;
    List<String> categoryIds = new ArrayList<>();
    Set<String> excludedSystems = new LinkedHashSet<>();
    Path refsFile = null;
    boolean publish = false;
    boolean insecureTls = false;
    boolean verifyUnheldLive = false;

    for (int i = 0; i < args.length; i++) {
      String arg = args[i];
      switch (arg) {
        case "--offline" -> mode = Mode.OFFLINE;
        case "--dry-run" -> mode = Mode.DRY_RUN;
        case "--apply" -> mode = Mode.APPLY;
        case "--source" -> sources.add(Path.of(requireArg(args, ++i, "--source")));
        case "--work-dir" -> workDir = Path.of(requireArg(args, ++i, "--work-dir"));
        case "--fhir-version" -> {
          String raw = requireArg(args, ++i, "--fhir-version");
          fhirVersion = FhirVersion.fromFormatToken(raw)
              .orElseThrow(() -> new IllegalArgumentException("Unsupported --fhir-version: " + raw));
        }
        case "--strict-unheld-pins" -> strictUnheldPins = Boolean.parseBoolean(requireArg(args, ++i, "--strict-unheld-pins"));
        case "--terminology-url" -> terminologyUrl = requireArg(args, ++i, "--terminology-url");
        case "--fixture-resolver" -> fixtureResolverPath = Path.of(requireArg(args, ++i, "--fixture-resolver"));
        case "--resource-url" -> resourceUrl = requireArg(args, ++i, "--resource-url");
        case "--api-key" -> apiKey = requireArg(args, ++i, "--api-key");
        case "--folder-id" -> folderId = requireArg(args, ++i, "--folder-id");
        case "--category-id" -> categoryIds.add(requireArg(args, ++i, "--category-id"));
        case "--exclude-system" -> excludedSystems.add(requireArg(args, ++i, "--exclude-system").trim());
        case "--refs-file" -> refsFile = Path.of(requireArg(args, ++i, "--refs-file"));
        case "--publish" -> publish = true;
        case "--insecure" -> insecureTls = true;
        case "--verify-unheld-live" -> verifyUnheldLive = true;
        default -> throw new IllegalArgumentException("Unknown argument: " + arg);
      }
    }
    if (sources.isEmpty()) {
      throw new IllegalArgumentException("At least one --source <file|dir|tgz> is required.");
    }
    if (workDir == null) {
      throw new IllegalArgumentException("--work-dir <dir> is required.");
    }
    if (terminologyUrl == null && fixtureResolverPath == null) {
      throw new IllegalArgumentException("Specify either --terminology-url <url> or --fixture-resolver <file>.");
    }
    if (mode != Mode.OFFLINE) {
      if (resourceUrl == null || resourceUrl.isBlank()) {
        throw new IllegalArgumentException("--resource-url is required for --dry-run and --apply.");
      }
      if (folderId == null || folderId.isBlank()) {
        throw new IllegalArgumentException("--folder-id is required for --dry-run and --apply.");
      }
      if (apiKey == null || apiKey.isBlank()) {
        throw new IllegalArgumentException("--api-key (or CEDAR_API_KEY) is required for --dry-run and --apply.");
      }
    }
    return new Config(mode, sources, workDir, fhirVersion, strictUnheldPins,
        terminologyUrl, fixtureResolverPath, resourceUrl, apiKey, folderId, categoryIds, publish, insecureTls,
        excludedSystems, refsFile, verifyUnheldLive);
  }

  public static RunSummary run(Config config) throws IOException
  {
    Objects.requireNonNull(config, "config");
    Files.createDirectories(config.workDir());

    HttpClient http = buildHttpClient(config.insecureTls());
    FhirCodeSystemResolver resolver;
    FhirCodeSystemResolver.ValueSetReferenceResolver baseRefResolver = FhirCodeSystemResolver.ValueSetReferenceResolver.NONE;
    if (config.fixtureResolverPath() != null) {
      FixtureFhirCodeSystemResolver fixture = FixtureFhirCodeSystemResolver.load(config.fixtureResolverPath());
      resolver = fixture;
      baseRefResolver = fixture;
    } else {
      resolver = new HttpFhirCodeSystemResolver(Objects.requireNonNull(config.terminologyUrl()), http, Duration.ofSeconds(30));
    }

    // Collect ValueSets deterministically from all sources.
    List<SourceValueSet> discovered = discoverValueSets(config.sources());

    // In connected modes, inspect existing value constraints in the target folder by schema:identifier.
    Map<String, ExistingArtifact> existingByCanonical = new LinkedHashMap<>();
    if (config.mode() != Mode.OFFLINE) {
      existingByCanonical.putAll(listExistingFolderValueConstraints(
          http, Objects.requireNonNull(config.resourceUrl()),
          Objects.requireNonNull(config.apiKey()), Objects.requireNonNull(config.folderId())));
    }

    // Multi-pass reference map: combines persisted refsFile, base fixtures, existing published CEDAR constraints, and newly published ones.
    Map<String, ValueConstraintReference> publishedRefs = new LinkedHashMap<>();
    if (config.refsFile() != null && Files.isRegularFile(config.refsFile())) {
      publishedRefs.putAll(loadRefsFile(config.refsFile()));
    }
    for (var e : existingByCanonical.entrySet()) {
      if (e.getValue().published() && e.getValue().version() != null && Version.isValidVersion(e.getValue().version())) {
        try {
          publishedRefs.put(e.getKey(), new ValueConstraintReference(
              URI.create(e.getValue().cedarId()), Version.fromString(e.getValue().version())));
        } catch (IllegalArgumentException ignored) {
          // Ignore non-value-constraint IDs
        }
      }
    }

    FhirCodeSystemResolver.ValueSetReferenceResolver finalBaseRef = baseRefResolver;
    FhirCodeSystemResolver.ValueSetReferenceResolver dynamicRefResolver = new FhirCodeSystemResolver.ValueSetReferenceResolver()
    {
      @Override
      public Optional<ValueConstraintReference> resolveFhirValueSet(String canonicalUrl, @Nullable String version)
      {
        if (version != null) {
          ValueConstraintReference verRef = publishedRefs.get(canonicalUrl + "|" + version);
          if (verRef != null) return Optional.of(verRef);
        }
        ValueConstraintReference baseRef = publishedRefs.get(canonicalUrl);
        if (baseRef != null) return Optional.of(baseRef);
        return finalBaseRef.resolveFhirValueSet(canonicalUrl, version);
      }

      @Override
      public Optional<String> resolveCedarReference(ValueConstraintReference reference)
      {
        return finalBaseRef.resolveCedarReference(reference);
      }
    };

    FhirValueSetImporter importer = new FhirValueSetImporter(resolver, dynamicRefResolver);
    FhirValueSetImporter.ImportOptions importOptions = new FhirValueSetImporter.ImportOptions(
        config.fhirVersion(), config.strictUnheldPins(), true, config.verifyUnheldLive());
    JsonValueConstraintRenderer jsonRenderer = new JsonValueConstraintRenderer();

    // Order independent ValueSets before dependent grouping ValueSets; retry remaining unresolved
    // dependent ValueSets across passes whenever earlier creations publish new references.
    List<SourceValueSet> independent = new ArrayList<>();
    List<SourceValueSet> dependent = new ArrayList<>();
    for (SourceValueSet svs : discovered) {
      if (hasValueSetReferences(svs.node())) {
        dependent.add(svs);
      } else {
        independent.add(svs);
      }
    }
    List<SourceValueSet> pending = new ArrayList<>(discovered.size());
    pending.addAll(independent);
    pending.addAll(dependent);

    List<PlannedEntry> entries = new ArrayList<>(discovered.size());
    int eligible = 0;
    int createCount = 0;
    int skipExistingCount = 0;
    int unsupportedCount = 0;
    int excludedCount = 0;
    int createdCount = 0;
    int publishedCount = 0;
    int categoryAttachmentsCount = 0;
    int applyErrorCount = 0;

    int processedForLog = 0;
    int maxPasses = config.mode() == Mode.APPLY && config.publish() ? MAX_DEPENDENCY_PASSES : 1;

    for (int pass = 0; pass < maxPasses && !pending.isEmpty(); pass++) {
      boolean hasAnotherPass = pass + 1 < maxPasses;
      List<SourceValueSet> retryNextPass = new ArrayList<>();
      int newlyPublishedThisPass = 0;

      for (SourceValueSet svs : pending) {
        // Explicit system policy exclusion (e.g. SNOMED CT, CPT) — checked before calling resolver.
        if (!config.excludedSystems().isEmpty()) {
          String excludedSystem = firstExcludedSystem(svs.node(), config.excludedSystems());
          if (excludedSystem != null) {
            excludedCount++;
            unsupportedCount++;
            FhirExchangeReport exclReport = new FhirExchangeReport(
                config.fhirVersion(), FhirExchangeFidelity.UNSUPPORTED, List.of(), List.of(), List.of(),
                List.of(FhirExchangeDiagnostic.error("excludedCodeSystem", "/compose",
                    "Excluded code system '" + excludedSystem + "' by importer policy.")));
            entries.add(new PlannedEntry(svs.sourceLabel(), svs.canonicalUrl(), svs.version(),
                "excluded-system", FhirExchangeFidelity.UNSUPPORTED, null, exclReport, null, null, false, List.of(), null));
            continue;
          }
        }

        FhirValueSetImporter.ImportResult res = importer.importNode(svs.node(), importOptions);
        if (res.artifact().isEmpty()) {
          if (hasAnotherPass && isOnlyUnresolvedValueSetRef(res.report())) {
            retryNextPass.add(svs);
            continue;
          }
          unsupportedCount++;
          entries.add(new PlannedEntry(svs.sourceLabel(), svs.canonicalUrl(), svs.version(),
              "unsupported", res.report().fidelity(), null, res.report(), null, null, false, List.of(), null));
          continue;
        }
        eligible++;
        ValueConstraintArtifact artifact = res.artifact().get();
        ExistingArtifact existing = svs.canonicalUrl() != null ? existingByCanonical.get(svs.canonicalUrl()) : null;
        if (existing != null) {
          skipExistingCount++;
          if (existing.published() && svs.canonicalUrl() != null && existing.version() != null
              && Version.isValidVersion(existing.version())) {
            recordPublishedRef(publishedRefs, svs.canonicalUrl(), svs.version(), existing.cedarId(), existing.version());
          }
          entries.add(new PlannedEntry(svs.sourceLabel(), svs.canonicalUrl(), svs.version(),
              "skip-existing", res.report().fidelity(), artifact, res.report(), existing.cedarId(), null,
              existing.published(), List.of(), null));
          continue;
        }

        createCount++;
        if (config.mode() != Mode.APPLY) {
          entries.add(new PlannedEntry(svs.sourceLabel(), svs.canonicalUrl(), svs.version(),
              "create", res.report().fidelity(), artifact, res.report(), null, null, false, List.of(), null));
          continue;
        }

        // Apply mode: POST draft -> optional publish -> optional attach categories.
        try {
          ObjectNode body = jsonRenderer.renderValueConstraintArtifact(artifact);
          body.putNull("@id");
          body.remove("pav:version");
          body.remove("bibo:status");
          CreatedArtifact created = postValueConstraint(http, Objects.requireNonNull(config.resourceUrl()),
              Objects.requireNonNull(config.apiKey()), Objects.requireNonNull(config.folderId()), body);
          String createdId = created.id();
          createdCount++;

          boolean didPublish = false;
          if (config.publish()) {
            String rawVer = artifact.version().map(Version::toString).orElse("1.0.0");
            String targetVer = "0.0.1".equals(rawVer) ? "1.0.0" : rawVer;
            publishValueConstraint(http, Objects.requireNonNull(config.resourceUrl()),
                Objects.requireNonNull(config.apiKey()), createdId, created.etag(), targetVer);
            didPublish = true;
            publishedCount++;
            newlyPublishedThisPass++;
            if (svs.canonicalUrl() != null) {
              recordPublishedRef(publishedRefs, svs.canonicalUrl(), svs.version(), createdId, targetVer);
            }
          }

          List<String> attached = new ArrayList<>();
          if (!config.categoryIds().isEmpty()) {
            attachCategories(http, Objects.requireNonNull(config.resourceUrl()),
                Objects.requireNonNull(config.apiKey()), createdId, config.categoryIds());
            attached.addAll(config.categoryIds());
            categoryAttachmentsCount += config.categoryIds().size();
          }

          entries.add(new PlannedEntry(svs.sourceLabel(), svs.canonicalUrl(), svs.version(),
              "created", res.report().fidelity(), artifact, res.report(), null, createdId, didPublish, attached, null));
        } catch (Exception e) {
          applyErrorCount++;
          entries.add(new PlannedEntry(svs.sourceLabel(), svs.canonicalUrl(), svs.version(),
              "apply-failed", res.report().fidelity(), artifact, res.report(), null, null, false, List.of(),
              e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
        }

        processedForLog++;
        if (processedForLog % 100 == 0) {
          System.out.printf("  [progress] applied=%d created=%d skipped=%d excluded=%d unsupported=%d errors=%d%n",
              processedForLog, createdCount, skipExistingCount, excludedCount, unsupportedCount, applyErrorCount);
        }
      }

      if (retryNextPass.isEmpty()) {
        pending = List.of();
        break;
      }
      if (newlyPublishedThisPass == 0) {
        // No new references were published in this pass; finalize remaining retries as unsupported.
        for (SourceValueSet svs : retryNextPass) {
          FhirValueSetImporter.ImportResult res = importer.importNode(svs.node(), importOptions);
          unsupportedCount++;
          entries.add(new PlannedEntry(svs.sourceLabel(), svs.canonicalUrl(), svs.version(),
              "unsupported", res.report().fidelity(), null, res.report(), null, null, false, List.of(), null));
        }
        pending = List.of();
        break;
      }
      pending = retryNextPass;
    }

    if (config.refsFile() != null && !publishedRefs.isEmpty()) {
      saveRefsFile(config.refsFile(), publishedRefs);
    }

    RunSummary summary = new RunSummary(config.mode(), discovered.size(), eligible, createCount,
        skipExistingCount, unsupportedCount, excludedCount, createdCount, publishedCount, categoryAttachmentsCount,
        applyErrorCount, List.copyOf(entries));
    writeWorkDirArtifacts(config.workDir(), summary);
    return summary;
  }

  private static void recordPublishedRef(
      Map<String, ValueConstraintReference> publishedRefs,
      String canonicalUrl,
      @Nullable String fhirVersion,
      String cedarId,
      String cedarVersion)
  {
    ValueConstraintReference ref = new ValueConstraintReference(URI.create(cedarId), Version.fromString(cedarVersion));
    publishedRefs.put(canonicalUrl, ref);
    if (fhirVersion != null && !fhirVersion.isBlank()) {
      publishedRefs.put(canonicalUrl + "|" + fhirVersion, ref);
    }
  }

  private static @Nullable String firstExcludedSystem(JsonNode vs, Set<String> excludedSystems)
  {
    JsonNode compose = vs.path("compose");
    for (String key : List.of("include", "exclude")) {
      JsonNode arr = compose.path(key);
      if (arr.isArray()) {
        for (JsonNode g : arr) {
          JsonNode sysNode = g.get("system");
          if (sysNode != null && sysNode.isTextual()) {
            String raw = sysNode.asText().trim();
            int pipe = raw.indexOf('|');
            String base = pipe >= 0 ? raw.substring(0, pipe) : raw;
            if (excludedSystems.contains(base) || excludedSystems.contains(raw)) {
              return base;
            }
          }
        }
      }
    }
    return null;
  }

  private static boolean isOnlyUnresolvedValueSetRef(FhirExchangeReport report)
  {
    boolean sawUnresolvedRef = false;
    for (FhirExchangeDiagnostic d : report.diagnostics()) {
      if (d.severity() == FhirExchangeDiagnostic.Severity.ERROR) {
        if ("unresolvedValueSetReference".equals(d.code())) {
          sawUnresolvedRef = true;
        } else {
          return false;
        }
      }
    }
    return sawUnresolvedRef;
  }

  private static Map<String, ValueConstraintReference> loadRefsFile(Path refsFile) throws IOException
  {
    Map<String, ValueConstraintReference> out = new LinkedHashMap<>();
    JsonNode root = JSON.readTree(Files.readAllBytes(refsFile));
    if (root != null && root.isObject()) {
      var fields = root.fields();
      while (fields.hasNext()) {
        var e = fields.next();
        JsonNode val = e.getValue();
        String id = val.path("id").asText("");
        String ver = val.path("version").asText("");
        if (!id.isBlank() && Version.isValidVersion(ver)) {
          out.put(e.getKey(), new ValueConstraintReference(URI.create(id), Version.fromString(ver)));
        }
      }
    }
    return out;
  }

  private static void saveRefsFile(Path refsFile, Map<String, ValueConstraintReference> refs) throws IOException
  {
    Path parent = refsFile.toAbsolutePath().getParent();
    if (parent != null) {
      Files.createDirectories(parent);
    }
    ObjectNode root = JSON.createObjectNode();
    for (var e : refs.entrySet()) {
      ObjectNode item = root.putObject(e.getKey());
      item.put("id", e.getValue().id().toString());
      item.put("version", e.getValue().version().toString());
    }
    Files.writeString(refsFile, JSON.writeValueAsString(root) + "\n", StandardCharsets.UTF_8);
  }

  public static List<SourceValueSet> discoverValueSets(List<Path> sources) throws IOException
  {
    List<SourceValueSet> out = new ArrayList<>();
    for (Path source : sources) {
      if (Files.isRegularFile(source)) {
        String name = source.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".tgz") || name.endsWith(".tar.gz")) {
          readTgzValueSets(source, out);
        } else if (name.endsWith(".json")) {
          maybeAddValueSet(source.toString(), Files.readAllBytes(source), out);
        }
      } else if (Files.isDirectory(source)) {
        List<Path> jsonFiles;
        try (var stream = Files.walk(source)) {
          jsonFiles = stream.filter(Files::isRegularFile)
              .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
              .sorted(Comparator.comparing(Path::toString))
              .toList();
        }
        for (Path p : jsonFiles) {
          maybeAddValueSet(source.relativize(p).toString(), Files.readAllBytes(p), out);
        }
      } else {
        throw new IOException("Source path does not exist: " + source);
      }
    }
    return out;
  }

  private static void maybeAddValueSet(String label, byte[] bytes, List<SourceValueSet> out)
  {
    try {
      JsonNode node = JSON.readTree(bytes);
      if (node != null && node.isObject() && "ValueSet".equals(node.path("resourceType").asText())) {
        String url = node.hasNonNull("url") && node.get("url").isTextual() ? node.get("url").asText().trim() : null;
        String ver = node.hasNonNull("version") && node.get("version").isTextual() ? node.get("version").asText().trim() : null;
        out.add(new SourceValueSet(label, url != null && !url.isEmpty() ? url : null,
            ver != null && !ver.isEmpty() ? ver : null, node));
      }
    } catch (IOException ignored) {
      // Skip non-JSON files silently when walking a directory
    }
  }

  private static void readTgzValueSets(Path tgzPath, List<SourceValueSet> out) throws IOException
  {
    Map<String, byte[]> entries = new LinkedHashMap<>();
    try (InputStream fis = new BufferedInputStream(Files.newInputStream(tgzPath));
         InputStream gzis = new GZIPInputStream(fis)) {
      byte[] header = new byte[TAR_BLOCK];
      String paxPath = null;
      while (true) {
        int read = readFully(gzis, header);
        if (read < TAR_BLOCK || isZeroBlock(header)) break;
        byte typeFlag = header[156];
        long size = parseOctal(header, 124, 12);
        String name = paxPath != null ? paxPath : parseTarName(header);
        paxPath = null;
        byte[] content = readBytesExact(gzis, size);
        long pad = (TAR_BLOCK - (size % TAR_BLOCK)) % TAR_BLOCK;
        if (pad > 0) skipFully(gzis, pad);
        if (typeFlag == 'x') {
          paxPath = extractPaxPath(content);
          continue;
        }
        if (typeFlag == 'L') {
          paxPath = new String(content, StandardCharsets.UTF_8).replace("\0", "").trim();
          continue;
        }
        if (typeFlag == 0 || typeFlag == '0') {
          String norm = name.startsWith("./") ? name.substring(2) : name;
          String base = norm.contains("/") ? norm.substring(norm.lastIndexOf('/') + 1) : norm;
          if (base.startsWith("ValueSet-") && base.endsWith(".json")
              && (norm.equals(base) || norm.equals("package/" + base))) {
            entries.put(norm, content);
          }
        }
      }
    }
    List<String> sortedNames = new ArrayList<>(entries.keySet());
    sortedNames.sort(String::compareTo);
    for (String name : sortedNames) {
      byte[] bytes = entries.get(name);
      if (bytes != null) maybeAddValueSet(tgzPath.getFileName() + "!" + name, bytes, out);
    }
  }

  private record ExistingArtifact(String cedarId, @Nullable String version, boolean published) {}

  private static Map<String, ExistingArtifact> listExistingFolderValueConstraints(
      HttpClient http, String resourceUrl, String apiKey, String folderId) throws IOException
  {
    Map<String, ExistingArtifact> map = new LinkedHashMap<>();
    String base = trimSlash(resourceUrl);
    String encFolder = URLEncoder.encode(folderId, StandardCharsets.UTF_8);
    int offset = 0;
    int limit = 200;
    while (true) {
      URI uri = URI.create(base + "/folders/" + encFolder + "/contents?resource_types=value-constraint&limit=" + limit + "&offset=" + offset);
      HttpRequest req = HttpRequest.newBuilder(uri)
          .timeout(Duration.ofSeconds(30))
          .header("Authorization", "apiKey " + apiKey)
          .header("Accept", "application/json")
          .GET()
          .build();
      JsonNode body = sendJson(http, req, 200);
      JsonNode resources = body.path("resources");
      if (!resources.isArray() || resources.isEmpty()) break;
      for (JsonNode r : resources) {
        String id = r.path("@id").asText("");
        if (id.isBlank()) continue;
        String identifier = r.hasNonNull("schema:identifier") ? r.get("schema:identifier").asText("") : "";
        String version = r.hasNonNull("pav:version") ? r.get("pav:version").asText(null) : null;
        boolean published = "bibo:published".equals(r.path("bibo:status").asText(""));
        if (identifier.isBlank()) {
          String encId = URLEncoder.encode(id, StandardCharsets.UTF_8);
          HttpRequest getReq = HttpRequest.newBuilder(URI.create(base + "/value-constraints/" + encId))
              .timeout(Duration.ofSeconds(30))
              .header("Authorization", "apiKey " + apiKey)
              .header("Accept", "application/json")
              .GET()
              .build();
          JsonNode full = sendJson(http, getReq, 200);
          identifier = full.hasNonNull("schema:identifier") ? full.get("schema:identifier").asText("") : "";
          if (version == null && full.hasNonNull("pav:version")) version = full.get("pav:version").asText(null);
          published = "bibo:published".equals(full.path("bibo:status").asText(""));
        }
        if (!identifier.isBlank()) {
          map.putIfAbsent(identifier, new ExistingArtifact(id, version, published));
        }
      }
      if (resources.size() < limit) break;
      offset += limit;
    }
    return map;
  }

  private record CreatedArtifact(String id, @Nullable String etag) {}

  private static CreatedArtifact postValueConstraint(
      HttpClient http, String resourceUrl, String apiKey, String folderId, ObjectNode body) throws IOException
  {
    String base = trimSlash(resourceUrl);
    String encFolder = URLEncoder.encode(folderId, StandardCharsets.UTF_8);
    HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/value-constraints?folder_id=" + encFolder))
        .timeout(Duration.ofSeconds(30))
        .header("Authorization", "apiKey " + apiKey)
        .header("Content-Type", "application/json")
        .header("Accept", "application/json")
        .POST(HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(body)))
        .build();
    try {
      HttpResponse<byte[]> rawResp = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
      if (rawResp.statusCode() != 201 && rawResp.statusCode() != 200) {
        String snippet = new String(rawResp.body(), StandardCharsets.UTF_8);
        if (snippet.length() > 300) snippet = snippet.substring(0, 300) + "...";
        throw new IOException("POST " + req.uri() + " returned HTTP " + rawResp.statusCode() + ": " + snippet);
      }
      JsonNode resp = JSON.readTree(rawResp.body());
      String id = resp.path("@id").asText("");
      if (id.isBlank()) {
        throw new IOException("POST /value-constraints response missing @id");
      }
      String etag = rawResp.headers().firstValue("ETag").orElse(null);
      return new CreatedArtifact(id, etag);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IOException("Interrupted calling " + req.uri(), e);
    }
  }

  private static void attachCategories(
      HttpClient http, String resourceUrl, String apiKey, String artifactId, List<String> categoryIds) throws IOException
  {
    String base = trimSlash(resourceUrl);
    ObjectNode payload = JSON.createObjectNode();
    payload.put("artifactId", artifactId);
    ArrayNode cats = payload.putArray("categoryIds");
    for (String c : categoryIds) cats.add(c);
    HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/command/attach-categories"))
        .timeout(Duration.ofSeconds(30))
        .header("Authorization", "apiKey " + apiKey)
        .header("Content-Type", "application/json")
        .header("Accept", "application/json")
        .POST(HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(payload)))
        .build();
    sendJson(http, req, 200);
  }

  private static void publishValueConstraint(
      HttpClient http, String resourceUrl, String apiKey, String artifactId, @Nullable String etag, String newVersion)
      throws IOException
  {
    String base = trimSlash(resourceUrl);
    String encId = URLEncoder.encode(artifactId, StandardCharsets.UTF_8);
    String resolvedEtag = etag;
    if (resolvedEtag == null || resolvedEtag.isBlank()) {
      HttpRequest getReq = HttpRequest.newBuilder(URI.create(base + "/value-constraints/" + encId))
          .timeout(Duration.ofSeconds(30))
          .header("Authorization", "apiKey " + apiKey)
          .header("Accept", "application/json")
          .GET()
          .build();
      try {
        HttpResponse<byte[]> getResp = http.send(getReq, HttpResponse.BodyHandlers.ofByteArray());
        resolvedEtag = getResp.headers().firstValue("ETag").orElse(null);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IOException("Interrupted fetching ETag for " + artifactId, e);
      }
    }
    ObjectNode payload = JSON.createObjectNode();
    payload.put("newVersion", newVersion);
    HttpRequest.Builder reqBuilder = HttpRequest.newBuilder(URI.create(base + "/value-constraints/" + encId + "/publication"))
        .timeout(Duration.ofSeconds(30))
        .header("Authorization", "apiKey " + apiKey)
        .header("Content-Type", "application/json")
        .header("Accept", "application/json")
        .method("PATCH", HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(payload)));
    if (resolvedEtag != null && !resolvedEtag.isBlank()) {
      reqBuilder.header("If-Match", resolvedEtag);
    }
    sendJson(http, reqBuilder.build(), 200);
  }

  private static JsonNode sendJson(HttpClient http, HttpRequest req, int expectedStatus) throws IOException
  {
    try {
      HttpResponse<byte[]> resp = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
      if (resp.statusCode() != expectedStatus
          && !(expectedStatus == 200 && (resp.statusCode() == 201 || resp.statusCode() == 204))) {
        String snippet = new String(resp.body(), StandardCharsets.UTF_8);
        if (snippet.length() > 300) snippet = snippet.substring(0, 300) + "...";
        throw new IOException(req.method() + " " + req.uri() + " returned HTTP " + resp.statusCode() + ": " + snippet);
      }
      return resp.body().length == 0 ? JSON.createObjectNode() : JSON.readTree(resp.body());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IOException("Interrupted calling " + req.uri(), e);
    }
  }

  private static void writeWorkDirArtifacts(Path workDir, RunSummary summary) throws IOException
  {
    ObjectNode sumNode = JSON.createObjectNode();
    sumNode.put("format", "cedar-fhir-valueset-import-plan/1");
    sumNode.put("mode", summary.mode().name().toLowerCase(Locale.ROOT));
    sumNode.put("totalScanned", summary.totalScanned());
    sumNode.put("eligible", summary.eligible());
    sumNode.put("createCount", summary.createCount());
    sumNode.put("skipExistingCount", summary.skipExistingCount());
    sumNode.put("excludedCount", summary.excludedCount());
    sumNode.put("unsupportedCount", summary.unsupportedCount());
    sumNode.put("createdCount", summary.createdCount());
    sumNode.put("publishedCount", summary.publishedCount());
    sumNode.put("categoryAttachmentsCount", summary.categoryAttachmentsCount());
    sumNode.put("applyErrorCount", summary.applyErrorCount());

    Files.writeString(workDir.resolve("summary.json"), JSON.writeValueAsString(sumNode) + "\n", StandardCharsets.UTF_8);

    ObjectNode planNode = sumNode.deepCopy();
    ArrayNode items = planNode.putArray("entries");
    for (PlannedEntry e : summary.entries()) {
      ObjectNode en = items.addObject();
      en.put("source", e.sourceLabel());
      if (e.canonicalUrl() != null) en.put("canonicalUrl", e.canonicalUrl());
      if (e.fhirVersionString() != null) en.put("fhirVersion", e.fhirVersionString());
      en.put("action", e.action());
      en.put("fidelity", e.fidelity().wireValue());
      if (e.existingCedarId() != null) en.put("existingCedarId", e.existingCedarId());
      if (e.createdCedarId() != null) en.put("createdCedarId", e.createdCedarId());
      if (e.published()) en.put("published", true);
      if (!e.attachedCategories().isEmpty()) {
        ArrayNode cats = en.putArray("attachedCategories");
        for (String c : e.attachedCategories()) cats.add(c);
      }
      if (e.applyError() != null) en.put("applyError", e.applyError());
      en.set("report", e.report().toJson(JSON));
    }
    String fileName = summary.mode() == Mode.APPLY ? "apply-report.json" : "plan.json";
    Files.writeString(workDir.resolve(fileName), JSON.writeValueAsString(planNode) + "\n", StandardCharsets.UTF_8);
  }

  private static boolean hasValueSetReferences(JsonNode vs)
  {
    JsonNode compose = vs.path("compose");
    for (String key : List.of("include", "exclude")) {
      JsonNode arr = compose.path(key);
      if (arr.isArray()) {
        for (JsonNode g : arr) {
          JsonNode refs = g.path("valueSet");
          if (refs.isArray() && !refs.isEmpty()) return true;
        }
      }
    }
    return false;
  }

  private static HttpClient buildHttpClient(boolean insecureTls)
  {
    HttpClient.Builder b = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10));
    if (insecureTls) {
      try {
        TrustManager[] trustAll = new TrustManager[]{
            new X509TrustManager()
            {
              @Override public void checkClientTrusted(X509Certificate[] c, String a) {}
              @Override public void checkServerTrusted(X509Certificate[] c, String a) {}
              @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            }
        };
        SSLContext sc = SSLContext.getInstance("TLS");
        sc.init(null, trustAll, new SecureRandom());
        b.sslContext(sc);
      } catch (GeneralSecurityException e) {
        throw new IllegalStateException("Failed to initialize TLS context", e);
      }
    }
    return b.build();
  }

  private static String requireArg(String[] args, int index, String flag)
  {
    if (index >= args.length || args[index].isBlank()) {
      throw new IllegalArgumentException(flag + " requires a value.");
    }
    return args[index];
  }

  private static String trimSlash(String url)
  {
    return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
  }

  private static int readFully(InputStream in, byte[] buf) throws IOException
  {
    int off = 0;
    while (off < buf.length) {
      int n = in.read(buf, off, buf.length - off);
      if (n < 0) return off;
      off += n;
    }
    return off;
  }

  private static byte[] readBytesExact(InputStream in, long size) throws IOException
  {
    if (size <= 0) return new byte[0];
    ByteArrayOutputStream baos = new ByteArrayOutputStream((int) Math.min(size, 65536));
    byte[] buf = new byte[8192];
    long rem = size;
    while (rem > 0) {
      int n = in.read(buf, 0, (int) Math.min(buf.length, rem));
      if (n < 0) throw new EOFException("Unexpected EOF inside tar entry");
      baos.write(buf, 0, n);
      rem -= n;
    }
    return baos.toByteArray();
  }

  private static void skipFully(InputStream in, long n) throws IOException
  {
    long rem = n;
    while (rem > 0) {
      long skipped = in.skip(rem);
      if (skipped <= 0) {
        if (in.read() < 0) return;
        rem--;
      } else {
        rem -= skipped;
      }
    }
  }

  private static boolean isZeroBlock(byte[] block)
  {
    for (byte b : block) if (b != 0) return false;
    return true;
  }

  private static long parseOctal(byte[] buf, int off, int len)
  {
    long val = 0;
    int end = off + len;
    int i = off;
    while (i < end && (buf[i] == ' ' || buf[i] == 0)) i++;
    while (i < end && buf[i] >= '0' && buf[i] <= '7') {
      val = (val << 3) + (buf[i] - '0');
      i++;
    }
    return val;
  }

  private static String parseTarName(byte[] header)
  {
    String name = cString(header, 0, 100);
    String prefix = cString(header, 345, 155);
    return prefix.isEmpty() ? name : prefix + "/" + name;
  }

  private static String cString(byte[] buf, int off, int len)
  {
    int end = off;
    while (end < off + len && buf[end] != 0) end++;
    return new String(buf, off, end - off, StandardCharsets.UTF_8);
  }

  private static @Nullable String extractPaxPath(byte[] content)
  {
    String text = new String(content, StandardCharsets.UTF_8);
    for (String line : text.split("\n")) {
      int sp = line.indexOf(' ');
      if (sp > 0) {
        String kv = line.substring(sp + 1);
        if (kv.startsWith("path=")) return kv.substring("path=".length());
      }
    }
    return null;
  }
}
