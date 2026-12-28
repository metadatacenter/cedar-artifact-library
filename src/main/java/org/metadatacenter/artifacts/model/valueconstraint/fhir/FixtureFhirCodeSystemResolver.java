package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic offline {@link FhirCodeSystemResolver} and {@link FhirCodeSystemResolver.ValueSetReferenceResolver}
 * loaded from {@code contracts/fhir/exchange/resolver-fixtures.json}.
 */
public final class FixtureFhirCodeSystemResolver
    implements FhirCodeSystemResolver, FhirCodeSystemResolver.ValueSetReferenceResolver
{
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final Pattern LOINC_DOT = Pattern.compile("^(\\d+)\\.(\\d{2})$");
  private static final Pattern LOINC_COMPACT = Pattern.compile("^(\\d)(\\d{2})$");
  private static final Pattern SNOMED_URI = Pattern.compile(
      "^https?://snomed\\.info/sct/(\\d+)(?:/version/(\\d{8}))?$", Pattern.CASE_INSENSITIVE);
  private static final Pattern HEX64 = Pattern.compile("^[0-9a-fA-F]{64}$");

  private record CodeEntry(String iri, String label) {}

  private record Snapshot(
      String id,
      @Nullable String effectiveDate,
      List<String> declaredVersions,
      boolean latest,
      boolean notationsCaptured,
      boolean caseSensitive,
      @Nullable String codeMappingId,
      Map<String, CodeEntry> codes)
  {
    @Nullable String primaryDeclaredVersion()
    {
      return declaredVersions.isEmpty() ? null : declaredVersions.get(declaredVersions.size() - 1);
    }

    VersionTriple toTriple(@Nullable String matchedDeclared)
    {
      String decl = matchedDeclared != null ? matchedDeclared : primaryDeclaredVersion();
      return new VersionTriple(id, effectiveDate, decl);
    }
  }

  private record SystemSpec(
      String canonicalSystem,
      List<String> aliases,
      String sourceSystem,
      String sourceAcronym,
      String sourceIri,
      String name,
      String tier,
      String versionStyle,
      String iriPrefix,
      List<Snapshot> snapshots)
  {
    boolean matchesUri(String uri)
    {
      if (canonicalSystem.equals(uri)) return true;
      for (String alias : aliases) {
        if (alias.equals(uri)) return true;
      }
      return false;
    }

    Optional<Snapshot> latestSnapshot()
    {
      for (Snapshot s : snapshots) {
        if (s.latest()) return Optional.of(s);
      }
      return snapshots.isEmpty() ? Optional.empty() : Optional.of(snapshots.get(snapshots.size() - 1));
    }
  }

  private record ValueSetRefSpec(String canonicalUrl, @Nullable String version, ValueConstraintReference cedarRef) {}

  private final String registryVersion;
  private final List<SystemSpec> systems;
  private final List<ValueSetRefSpec> valueSetRefs;

  private FixtureFhirCodeSystemResolver(
      String registryVersion, List<SystemSpec> systems, List<ValueSetRefSpec> valueSetRefs)
  {
    this.registryVersion = registryVersion;
    this.systems = systems;
    this.valueSetRefs = valueSetRefs;
  }

  public static FixtureFhirCodeSystemResolver load(Path path) throws IOException
  {
    return parse(JSON.readTree(Files.readAllBytes(path)));
  }

  public static FixtureFhirCodeSystemResolver parse(JsonNode root)
  {
    String regVer = root.path("registryVersion").asText("fixture");
    List<SystemSpec> systems = new ArrayList<>();
    for (JsonNode cs : root.path("codeSystems")) {
      List<String> aliases = new ArrayList<>();
      for (JsonNode a : cs.path("aliases")) aliases.add(a.asText());
      List<Snapshot> snapshots = new ArrayList<>();
      for (JsonNode sn : cs.path("snapshots")) {
        List<String> decls = new ArrayList<>();
        for (JsonNode d : sn.path("declaredVersions")) decls.add(d.asText());
        Map<String, CodeEntry> codes = new LinkedHashMap<>();
        JsonNode codesNode = sn.path("codes");
        if (codesNode.isObject()) {
          var fields = codesNode.fields();
          while (fields.hasNext()) {
            var e = fields.next();
            codes.put(e.getKey(), new CodeEntry(
                e.getValue().path("iri").asText(),
                e.getValue().path("label").asText(e.getKey())));
          }
        }
        snapshots.add(new Snapshot(
            sn.path("id").asText(),
            nullableText(sn.get("effectiveDate")),
            List.copyOf(decls),
            sn.path("latest").asBoolean(false),
            sn.path("notationsCaptured").asBoolean(true),
            sn.path("caseSensitive").asBoolean(true),
            nullableText(sn.get("codeMappingId")),
            Map.copyOf(codes)));
      }
      systems.add(new SystemSpec(
          cs.path("canonicalSystem").asText(),
          List.copyOf(aliases),
          cs.path("sourceSystem").asText(),
          cs.path("sourceAcronym").asText(),
          cs.path("sourceIri").asText(),
          cs.path("name").asText(),
          cs.path("tier").asText("curated"),
          cs.path("versionStyle").asText("exact"),
          cs.path("iriPrefix").asText(""),
          List.copyOf(snapshots)));
    }
    List<ValueSetRefSpec> refs = new ArrayList<>();
    for (JsonNode r : root.path("valueSetReferences")) {
      refs.add(new ValueSetRefSpec(
          r.path("canonicalUrl").asText(),
          nullableText(r.get("version")),
          new ValueConstraintReference(
              URI.create(r.path("cedarId").asText()),
              Version.fromString(r.path("cedarVersion").asText()))));
    }
    return new FixtureFhirCodeSystemResolver(regVer, List.copyOf(systems), List.copyOf(refs));
  }

  @Override
  public BatchResponse resolveBatch(BatchRequest request)
  {
    List<FhirToCedarAnswer> f2c = request.fhirToCedar() == null ? List.of()
        : request.fhirToCedar().stream().map(this::resolveFhirToCedar).toList();
    List<CedarToFhirAnswer> c2f = request.cedarToFhir() == null ? List.of()
        : request.cedarToFhir().stream().map(this::resolveCedarToFhir).toList();
    return new BatchResponse(registryVersion, f2c, c2f);
  }

  private FhirToCedarAnswer resolveFhirToCedar(FhirToCedarQuery q)
  {
    String rawSystem = q.system();
    String system = rawSystem;
    String requestedVersion = blankToNull(q.version());
    int pipe = rawSystem.indexOf('|');
    if (pipe >= 0) {
      system = rawSystem.substring(0, pipe).trim();
      String inlineVer = blankToNull(rawSystem.substring(pipe + 1));
      if (inlineVer != null && requestedVersion != null && !inlineVer.equals(requestedVersion)) {
        return new FhirToCedarAnswer("invalid", system, requestedVersion, q.code(),
            null, null, null, null, false, null, null, null, null, null, null, null, null,
            "conflictingVersion", "Inline version conflicts with explicit version.", null, null, null);
      }
      if (requestedVersion == null) requestedVersion = inlineVer;
    }

    String preferredRelease = extractMappingRelease(q.codeMapping());
    if (requestedVersion == null && preferredRelease != null) {
      requestedVersion = preferredRelease;
    }

    SystemSpec spec = findBySystemUri(system);
    if (spec == null) {
      return new FhirToCedarAnswer("unmapped", system, requestedVersion, q.code(),
          null, null, null, null, false, null, null, null, null, null, null, null, null,
          "unknownCodeSystem", "No authoritative mapping or catalog source found for " + system + ".", null, null, null);
    }

    List<VersionTriple> held = spec.snapshots().stream().map(s -> s.toTriple(null)).toList();
    if (spec.snapshots().isEmpty()) {
      String status = requestedVersion != null ? "unheld" : "resolvedUnheld";
      return new FhirToCedarAnswer(status, spec.canonicalSystem(), requestedVersion, q.code(),
          spec.sourceSystem(), spec.sourceAcronym(), spec.sourceIri(), spec.tier(),
          false, null, null, null, held,
          q.code() != null && requestedVersion == null ? deriveIri(spec, q.code()) : null,
          null, null, q.code() != null ? Boolean.FALSE : null,
          "sourceNotHeld", "No local snapshots are held for " + spec.canonicalSystem() + ".", null, null, null);
    }

    Snapshot chosen = null;
    boolean ambiguous = false;
    String matchKind = "latest";
    String matchedDeclared = null;

    if (requestedVersion == null) {
      chosen = spec.latestSnapshot().orElseThrow();
    } else if (HEX64.matcher(requestedVersion).matches()) {
      for (Snapshot s : spec.snapshots()) {
        if (s.id().equalsIgnoreCase(requestedVersion)) {
          chosen = s;
          matchKind = "contentHash";
          break;
        }
      }
      if (chosen == null) {
        return unheld(spec, requestedVersion, q.code(), held, "versionNotHeld",
            "Release " + requestedVersion + " of " + spec.canonicalSystem() + " is not held locally.");
      }
    } else {
      List<Snapshot> matches = new ArrayList<>();
      for (Snapshot s : spec.snapshots()) {
        if (matchesDeclaredVersion(spec, s, requestedVersion)) {
          matches.add(s);
        }
      }
      if (matches.isEmpty()) {
        String reason = "snomed".equals(spec.versionStyle()) && SNOMED_URI.matcher(requestedVersion).matches()
            ? "editionNotHeld" : "versionNotHeld";
        return unheld(spec, requestedVersion, q.code(), held, reason,
            "Requested version '" + requestedVersion + "' of " + spec.canonicalSystem() + " is not held locally.");
      }
      if (preferredRelease != null) {
        for (Snapshot s : matches) {
          if (s.id().equals(preferredRelease)) {
            chosen = s;
            ambiguous = false;
            break;
          }
        }
      }
      if (chosen == null) {
        // Prefer latest/newest matching snapshot when ambiguous, matching CodeSystemVersionResolver behavior.
        chosen = matches.get(matches.size() - 1);
        ambiguous = matches.size() > 1;
      }
      matchKind = "loinc".equals(spec.versionStyle()) && !chosen.declaredVersions().contains(requestedVersion)
          ? "normalizedLoincVersion" : "declaredVersion";
      String reqFinal = requestedVersion;
      if (chosen.declaredVersions().stream().anyMatch(d -> d.equalsIgnoreCase(reqFinal))) {
        matchedDeclared = reqFinal;
      }
    }

    if (preferredRelease != null && !preferredRelease.equals(chosen.id())) {
      return new FhirToCedarAnswer("invalid", spec.canonicalSystem(), requestedVersion, q.code(),
          spec.sourceSystem(), spec.sourceAcronym(), spec.sourceIri(), spec.tier(),
          true, null, null, null, null, null, null, null, null,
          "invalidCodeMapping", "The code mapping belongs to a different release from the resolved version.",
          null, null, null);
    }

    String termIri = null;
    String termLabel = null;
    String notation = null;
    Boolean termVerified = null;
    String matchedBy = null;
    JsonNode cm = buildCodeMapping(spec, chosen);
    String status = "resolved";
    String reason = null;
    String detail = null;

    if (q.code() != null && !q.code().isBlank()) {
      CodeEntry entry = chosen.codes().get(q.code());
      if (entry == null) {
        status = "unmapped";
        termVerified = Boolean.FALSE;
        reason = "codeNotFoundInRelease";
        detail = "Code '" + q.code() + "' was not found in release " + chosen.id() + ".";
      } else {
        termIri = entry.iri();
        termLabel = entry.label();
        notation = chosen.notationsCaptured() ? q.code() : null;
        termVerified = Boolean.TRUE;
        matchedBy = chosen.notationsCaptured() ? "notation" : "derived";
      }
    }

    return new FhirToCedarAnswer(
        status, spec.canonicalSystem(), requestedVersion, q.code(),
        spec.sourceSystem(), spec.sourceAcronym(), spec.sourceIri(), spec.tier(),
        true, chosen.toTriple(matchedDeclared), ambiguous, matchKind, null,
        termIri, termLabel, notation, termVerified, reason, detail, null, matchedBy, cm);
  }

  private CedarToFhirAnswer resolveCedarToFhir(CedarToFhirQuery q)
  {
    SystemSpec spec = findByCedar(q.sourceSystem(), q.sourceAcronym(), q.sourceIri());
    if (spec == null) {
      return new CedarToFhirAnswer("unmapped", q.sourceSystem(), q.sourceAcronym(), q.sourceIri(),
          null, null, null, null, null, null, "unknownSource", "Source not found in fixture registry.", null);
    }
    Snapshot snap = null;
    if (q.versionId() != null && !q.versionId().isBlank()) {
      for (Snapshot s : spec.snapshots()) {
        if (s.id().equals(q.versionId())) {
          snap = s;
          break;
        }
      }
      if (snap == null) {
        return new CedarToFhirAnswer("unheld", spec.sourceSystem(), spec.sourceAcronym(), spec.sourceIri(),
            spec.canonicalSystem(), null, null, null, spec.tier(), null,
            "versionNotHeld", "Version " + q.versionId() + " not held.", null);
      }
    } else {
      snap = spec.latestSnapshot().orElse(null);
    }
    if (snap == null) {
      return new CedarToFhirAnswer("unheld", spec.sourceSystem(), spec.sourceAcronym(), spec.sourceIri(),
          spec.canonicalSystem(), null, null, null, spec.tier(), null,
          "sourceNotHeld", "No snapshots held for " + spec.sourceAcronym() + ".", null);
    }

    String fhirVer = formatFhirVersion(spec.versionStyle(), snap.primaryDeclaredVersion());
    String code = null;
    String display = null;
    Boolean codeFromNotation = null;
    if (q.termIri() != null && !q.termIri().isBlank()) {
      for (var e : snap.codes().entrySet()) {
        if (e.getValue().iri().equals(q.termIri())) {
          code = e.getKey();
          display = e.getValue().label();
          codeFromNotation = snap.notationsCaptured();
          break;
        }
      }
      if (code == null) {
        return new CedarToFhirAnswer("unmapped", spec.sourceSystem(), spec.sourceAcronym(), spec.sourceIri(),
            spec.canonicalSystem(), fhirVer, null, null, spec.tier(), null,
            "termNotFoundInRelease", "Term " + q.termIri() + " not found in release " + snap.id() + ".", null);
      }
    } else {
      codeFromNotation = snap.notationsCaptured();
    }

    return new CedarToFhirAnswer(
        "resolved", spec.sourceSystem(), spec.sourceAcronym(), spec.sourceIri(),
        spec.canonicalSystem(), fhirVer, code, display, spec.tier(), codeFromNotation,
        null, null, buildCodeMapping(spec, snap));
  }

  @Override
  public Optional<ValueConstraintReference> resolveFhirValueSet(String canonicalUrl, @Nullable String version)
  {
    for (ValueSetRefSpec r : valueSetRefs) {
      if (r.canonicalUrl().equals(canonicalUrl)
          && (version == null || version.equals(r.version()))) {
        return Optional.of(r.cedarRef());
      }
    }
    return Optional.empty();
  }

  @Override
  public Optional<String> resolveCedarReference(ValueConstraintReference reference)
  {
    for (ValueSetRefSpec r : valueSetRefs) {
      if (r.cedarRef().equals(reference)) {
        return Optional.of(r.version() != null ? r.canonicalUrl() + "|" + r.version() : r.canonicalUrl());
      }
    }
    return Optional.empty();
  }

  private @Nullable SystemSpec findBySystemUri(String uri)
  {
    for (SystemSpec s : systems) {
      if (s.matchesUri(uri)) return s;
    }
    return null;
  }

  private @Nullable SystemSpec findByCedar(
      @Nullable String sourceSystem, @Nullable String sourceAcronym, @Nullable String sourceIri)
  {
    String sys = sourceSystem == null || sourceSystem.isBlank() ? "bioportal" : sourceSystem;
    if (sourceAcronym != null && !sourceAcronym.isBlank()) {
      for (SystemSpec s : systems) {
        if (s.sourceSystem().equalsIgnoreCase(sys) && s.sourceAcronym().equalsIgnoreCase(sourceAcronym)) {
          return s;
        }
      }
    }
    if (sourceIri != null && !sourceIri.isBlank()) {
      for (SystemSpec s : systems) {
        if (s.sourceIri().equals(sourceIri) || s.matchesUri(sourceIri)) {
          return s;
        }
      }
    }
    return null;
  }

  private static boolean matchesDeclaredVersion(SystemSpec spec, Snapshot snap, String requested)
  {
    for (String decl : snap.declaredVersions()) {
      if (decl.equalsIgnoreCase(requested)) return true;
      if ("loinc".equals(spec.versionStyle())
          && normalizeLoinc(decl).equalsIgnoreCase(normalizeLoinc(requested))) {
        return true;
      }
    }
    return false;
  }

  static String normalizeLoinc(String raw)
  {
    String trimmed = raw.trim();
    Matcher dot = LOINC_DOT.matcher(trimmed);
    if (dot.matches()) return dot.group(1) + "." + dot.group(2);
    Matcher compact = LOINC_COMPACT.matcher(trimmed);
    if (compact.matches()) return compact.group(1) + "." + compact.group(2);
    return trimmed;
  }

  private static @Nullable String formatFhirVersion(String versionStyle, @Nullable String declared)
  {
    if (declared == null || declared.isBlank()) return null;
    if ("loinc".equals(versionStyle)) return normalizeLoinc(declared);
    return declared;
  }

  private static String deriveIri(SystemSpec spec, String code)
  {
    return spec.iriPrefix() + code;
  }

  private static JsonNode buildCodeMapping(SystemSpec spec, Snapshot snap)
  {
    ObjectNode cm = JSON.createObjectNode();
    cm.put("format", "CEDAR-code-mapping-v1");
    cm.put("id", snap.codeMappingId() != null ? snap.codeMappingId() : "cm-" + spec.sourceAcronym().toLowerCase(Locale.ROOT) + "-" + snap.id().substring(0, 12));
    cm.put("sourceSystem", spec.sourceSystem());
    cm.put("sourceAcronym", spec.sourceAcronym());
    cm.put("release", snap.id());
    cm.put("notationsCaptured", snap.notationsCaptured());
    cm.put("caseSensitive", snap.caseSensitive());
    return cm;
  }

  private static @Nullable String extractMappingRelease(@Nullable JsonNode mapping)
  {
    if (mapping != null && mapping.isObject() && mapping.hasNonNull("release")) {
      return blankToNull(mapping.get("release").asText());
    }
    return null;
  }

  private static FhirToCedarAnswer unheld(
      SystemSpec spec, String requestedVersion, @Nullable String code, List<VersionTriple> held,
      String reason, String detail)
  {
    return new FhirToCedarAnswer("unheld", spec.canonicalSystem(), requestedVersion, code,
        spec.sourceSystem(), spec.sourceAcronym(), spec.sourceIri(), spec.tier(),
        true, null, null, null, held, null, null, null, code != null ? Boolean.FALSE : null,
        reason, detail, null, null, null);
  }

  private static @Nullable String nullableText(@Nullable JsonNode node)
  {
    return node == null || node.isNull() || !node.isTextual() ? null : blankToNull(node.asText());
  }

  private static @Nullable String blankToNull(@Nullable String s)
  {
    if (s == null) return null;
    String t = s.trim();
    return t.isEmpty() ? null : t;
  }
}
