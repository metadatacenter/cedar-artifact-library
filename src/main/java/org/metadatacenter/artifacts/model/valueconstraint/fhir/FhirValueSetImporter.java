package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchOperator;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintArtifact;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.AtomicCodedOperand;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedOperand;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedRules;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Converts a FHIR R4 or R5 {@code ValueSet} JSON document into a CEDAR model 1.7.0
 * {@link ValueConstraintArtifact} alongside an explicit {@link FhirExchangeReport}.
 *
 * <p>Resolves all CodeSystem canonicals, versions, and codes in a single batched call to
 * {@link FhirCodeSystemResolver#resolveBatch}, never silently downgrades an unheld explicit pin
 * to {@code latest}, and never silently drops unsupported property filters or {@code lockedDate}.
 */
public final class FhirValueSetImporter
{
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final Pattern HEX64 = Pattern.compile("^[0-9a-fA-F]{64}$");

  /** Top-level FHIR ValueSet keys that map directly to CEDAR or are structural envelope keys. */
  private static final Set<String> MAPPED_TOP_KEYS = Set.of(
      "resourceType", "id", "url", "version", "name", "title", "status", "description",
      "language", "compose", "expansion", "meta", "text", "implicitRules", "contained");

  private final FhirCodeSystemResolver codeSystemResolver;
  private final FhirCodeSystemResolver.ValueSetReferenceResolver referenceResolver;

  public record ImportOptions(
      FhirVersion fhirVersion,
      boolean strictUnheldPins,
      boolean normalizeSingleSystemIsNotA,
      boolean verifyUnheldLive)
  {
    public ImportOptions
    {
      Objects.requireNonNull(fhirVersion, "fhirVersion");
    }

    public ImportOptions(
        FhirVersion fhirVersion,
        boolean strictUnheldPins,
        boolean normalizeSingleSystemIsNotA)
    {
      this(fhirVersion, strictUnheldPins, normalizeSingleSystemIsNotA, false);
    }

    public static ImportOptions defaults(FhirVersion fhirVersion)
    {
      return new ImportOptions(fhirVersion, true, true, false);
    }
  }

  public record ImportResult(
      Optional<ValueConstraintArtifact> artifact,
      FhirExchangeReport report)
  {
    public ImportResult
    {
      Objects.requireNonNull(artifact, "artifact");
      Objects.requireNonNull(report, "report");
    }
  }

  public FhirValueSetImporter(FhirCodeSystemResolver codeSystemResolver)
  {
    this(codeSystemResolver, FhirCodeSystemResolver.ValueSetReferenceResolver.NONE);
  }

  public FhirValueSetImporter(
      FhirCodeSystemResolver codeSystemResolver,
      FhirCodeSystemResolver.ValueSetReferenceResolver referenceResolver)
  {
    this.codeSystemResolver = Objects.requireNonNull(codeSystemResolver, "codeSystemResolver");
    this.referenceResolver = Objects.requireNonNull(referenceResolver, "referenceResolver");
  }

  public ImportResult importJson(String json, ImportOptions options)
  {
    Objects.requireNonNull(json, "json");
    Objects.requireNonNull(options, "options");
    JsonNode root;
    try {
      root = JSON.readTree(json);
    } catch (IOException e) {
      return unsupported(options.fhirVersion(),
          List.of(FhirExchangeDiagnostic.error("invalidJson", "", "Invalid FHIR ValueSet JSON: " + e.getMessage())));
    }
    return importNode(root, options);
  }

  public ImportResult importNode(JsonNode root, ImportOptions options)
  {
    Objects.requireNonNull(root, "root");
    Objects.requireNonNull(options, "options");

    List<FhirExchangeDiagnostic> diagnostics = new ArrayList<>();
    List<PinPrecisionLoss> losses = new ArrayList<>();
    List<String> droppedMetadata = new ArrayList<>();
    Map<String, JsonNode> codeMappingsById = new LinkedHashMap<>();

    if (!root.isObject()) {
      diagnostics.add(FhirExchangeDiagnostic.error("invalidResource", "", "FHIR ValueSet must be a JSON object."));
      return unsupported(options.fhirVersion(), diagnostics);
    }
    String resourceType = text(root, "resourceType");
    if (!"ValueSet".equals(resourceType)) {
      diagnostics.add(FhirExchangeDiagnostic.error("invalidResourceType", "/resourceType",
          "Expected resourceType 'ValueSet', got '" + resourceType + "'."));
      return unsupported(options.fhirVersion(), diagnostics);
    }

    // Track unmapped top-level FHIR metadata explicitly.
    var fieldNames = root.fieldNames();
    while (fieldNames.hasNext()) {
      String key = fieldNames.next();
      if (!MAPPED_TOP_KEYS.contains(key)) {
        String pointer = "/" + key;
        droppedMetadata.add(pointer);
        diagnostics.add(FhirExchangeDiagnostic.info("unmappedFhirMetadata", pointer,
            "FHIR metadata field '" + key + "' has no first-class CEDAR slot and is not carried in model 1.7.0."));
      }
    }

    JsonNode compose = root.get("compose");
    if (compose == null || !compose.isObject()) {
      diagnostics.add(FhirExchangeDiagnostic.error("emptyCompose", "/compose",
          "FHIR ValueSet has no compose definition."));
      return buildResult(Optional.empty(), options.fhirVersion(), losses, codeMappingsById, droppedMetadata, diagnostics, false, false);
    }
    if (compose.hasNonNull("lockedDate") && !compose.get("lockedDate").asText().isBlank()) {
      diagnostics.add(FhirExchangeDiagnostic.error("unsupportedLockedDate", "/compose/lockedDate",
          "compose.lockedDate is unsupported; pin explicit CodeSystem versions instead."));
    }
    if (compose.hasNonNull("property")) {
      droppedMetadata.add("/compose/property");
      diagnostics.add(FhirExchangeDiagnostic.info("unmappedFhirMetadata", "/compose/property",
          "R5 compose.property is not carried in CEDAR model 1.7.0."));
    }

    boolean includeInactive = compose.path("inactive").asBoolean(false);
    if (includeInactive) {
      diagnostics.add(FhirExchangeDiagnostic.info("inactiveSemanticsNote", "/compose/inactive",
          "compose.inactive=true mapped to CEDAR includeInactive=true (obsolete/inactive concepts admitted)."));
    }

    JsonNode includesNode = compose.get("include");
    if (includesNode == null || !includesNode.isArray() || includesNode.isEmpty()) {
      diagnostics.add(FhirExchangeDiagnostic.error("emptyCompose", "/compose/include",
          "FHIR ValueSet compose.include must be a non-empty array."));
      return buildResult(Optional.empty(), options.fhirVersion(), losses, codeMappingsById, droppedMetadata, diagnostics, false, false);
    }
    JsonNode excludesNode = compose.get("exclude");
    if (excludesNode != null && !excludesNode.isArray()) {
      diagnostics.add(FhirExchangeDiagnostic.error("invalidCompose", "/compose/exclude",
          "FHIR ValueSet compose.exclude must be an array when present."));
    }

    // Count include-group system occurrences so we can safely guard single-system `concept is-not-a`.
    Map<String, Integer> includeSystemCounts = new HashMap<>();
    for (JsonNode g : includesNode) {
      String rawSys = text(g, "system");
      if (rawSys != null) {
        String baseSys = stripInlineVersion(rawSys);
        includeSystemCounts.merge(baseSys, 1, Integer::sum);
      }
    }

    // Parse all include and exclude groups and collect batched fhirToCedar queries.
    List<ParsedGroup> includeGroups = new ArrayList<>();
    List<ParsedGroup> excludeGroups = new ArrayList<>();
    List<FhirCodeSystemResolver.FhirToCedarQuery> queries = new ArrayList<>();

    parseGroupList(includesNode, true, "/compose/include", includeSystemCounts, options,
        includeGroups, queries, diagnostics);
    if (excludesNode != null && excludesNode.isArray()) {
      parseGroupList(excludesNode, false, "/compose/exclude", includeSystemCounts, options,
          excludeGroups, queries, diagnostics);
    }

    if (hasError(diagnostics)) {
      return buildResult(Optional.empty(), options.fhirVersion(), losses, codeMappingsById, droppedMetadata, diagnostics, false, false);
    }

    // Single batched terminology resolution call across all groups and concepts.
    List<FhirCodeSystemResolver.FhirToCedarAnswer> answers = queries.isEmpty()
        ? List.of()
        : codeSystemResolver.resolveBatch(FhirCodeSystemResolver.BatchRequest.ofFhirToCedar(
                queries, options.verifyUnheldLive()))
            .fhirToCedarOrEmpty();
    if (answers.size() != queries.size()) {
      diagnostics.add(FhirExchangeDiagnostic.error("resolverProtocolError", "/compose",
          "Terminology resolver returned " + answers.size() + " answers for " + queries.size() + " queries."));
      return buildResult(Optional.empty(), options.fhirVersion(), losses, codeMappingsById, droppedMetadata, diagnostics, false, false);
    }

    List<CodedOperand> values = new ArrayList<>();
    List<CodedOperand> exclude = new ArrayList<>();
    boolean[] flags = new boolean[2]; // [0]=needsCodeMapping, [1]=lossy

    for (ParsedGroup g : includeGroups) {
      materializeGroup(g, answers, values, exclude, options, losses, codeMappingsById, diagnostics, flags);
    }
    for (ParsedGroup g : excludeGroups) {
      materializeGroup(g, answers, exclude, exclude, options, losses, codeMappingsById, diagnostics, flags);
    }
    values = deduplicateOperands(values, "include", "/compose/include", diagnostics);
    exclude = deduplicateOperands(exclude, "exclude", "/compose/exclude", diagnostics);

    if (hasError(diagnostics) || values.isEmpty()) {
      if (!hasError(diagnostics)) {
        diagnostics.add(FhirExchangeDiagnostic.error("emptyCompose", "/compose/include",
            "No coded value constraint operands could be produced from compose.include."));
      }
      return buildResult(Optional.empty(), options.fhirVersion(), losses, codeMappingsById, droppedMetadata, diagnostics, flags[0], flags[1]);
    }

    // Build ValueConstraintArtifact metadata (model 1.7.0, zero model changes).
    String url = text(root, "url");
    String title = text(root, "title");
    String machineName = text(root, "name");
    String id = text(root, "id");
    String artifactName = firstNonBlank(title, machineName, id, url != null ? tailSegment(url) : null, "FHIR ValueSet");
    String description = text(root, "description");
    String language = text(root, "language");
    String rawVersion = text(root, "version");
    String rawStatus = text(root, "status");

    ValueConstraintArtifact.Builder builder = ValueConstraintArtifact.builder()
        .withName(artifactName)
        .withDescription(description == null ? "" : description)
        .withRules(new CodedRules(values, exclude, includeInactive));

    if (url != null) {
      builder.withIdentifier(url);
    }
    if (language != null) {
      builder.withLanguage(language);
    }
    if (rawVersion != null) {
      if (Version.isValidVersion(rawVersion)) {
        builder.withVersion(Version.fromString(rawVersion));
      } else {
        diagnostics.add(FhirExchangeDiagnostic.warning("nonSemverFhirVersion", "/version",
            "FHIR ValueSet version '" + rawVersion + "' is not a CEDAR MAJOR.MINOR.PATCH version and was omitted from pav:version."));
      }
    }
    if (rawStatus != null) {
      switch (rawStatus.toLowerCase(Locale.ROOT)) {
        case "active" -> builder.withStatus(Status.PUBLISHED);
        case "draft" -> builder.withStatus(Status.DRAFT);
        default -> {
          builder.withStatus(Status.DRAFT);
          diagnostics.add(FhirExchangeDiagnostic.warning("unmappedFhirStatus", "/status",
              "FHIR status '" + rawStatus + "' has no direct CEDAR equivalent and was mapped to draft."));
        }
      }
    }

    ValueConstraintArtifact artifact = builder.build();
    return buildResult(Optional.of(artifact), options.fhirVersion(), losses, codeMappingsById, droppedMetadata, diagnostics, flags[0], flags[1]);
  }

  private record PinExtension(
      @Nullable String sourceSystem,
      @Nullable String sourceAcronym,
      @Nullable String versionId,
      @Nullable String effectiveDate,
      @Nullable String declaredVersion,
      @Nullable JsonNode codeMapping) {}

  private record ParsedConcept(String code, @Nullable String display, int queryIndex, String pointer) {}

  private record ParsedFilter(String op, BranchOperator branchOperator, String value, int queryIndex, String pointer) {}

  private record ParsedGroup(
      String pointer,
      boolean isInclude,
      @Nullable String rawSystem,
      @Nullable String explicitVersion,
      @Nullable PinExtension pin,
      boolean usedPinExtension,
      int systemQueryIndex,
      List<ParsedConcept> concepts,
      List<ParsedFilter> filters,
      boolean normalizedIsNotA,
      @Nullable String isNotAValue,
      int isNotAQueryIndex,
      List<ValueConstraintReference> valueSetRefs) {}

  private void parseGroupList(
      JsonNode groupsNode,
      boolean isInclude,
      String basePointer,
      Map<String, Integer> includeSystemCounts,
      ImportOptions options,
      List<ParsedGroup> out,
      List<FhirCodeSystemResolver.FhirToCedarQuery> queries,
      List<FhirExchangeDiagnostic> diagnostics)
  {
    for (int i = 0; i < groupsNode.size(); i++) {
      String groupPtr = basePointer + "/" + i;
      JsonNode group = groupsNode.get(i);
      if (group == null || !group.isObject()) {
        diagnostics.add(FhirExchangeDiagnostic.error("invalidCompose", groupPtr,
            "Compose group must be a JSON object."));
        continue;
      }

      String rawSystem = text(group, "system");
      String explicitVersion = text(group, "version");
      JsonNode conceptsNode = group.get("concept");
      JsonNode filtersNode = group.get("filter");
      JsonNode valueSetsNode = group.get("valueSet");

      boolean hasSystem = rawSystem != null;
      boolean hasConcepts = conceptsNode != null && conceptsNode.isArray() && !conceptsNode.isEmpty();
      boolean hasFilters = filtersNode != null && filtersNode.isArray() && !filtersNode.isEmpty();
      boolean hasValueSets = valueSetsNode != null && valueSetsNode.isArray() && !valueSetsNode.isEmpty();

      if (!hasSystem && !hasValueSets) {
        diagnostics.add(FhirExchangeDiagnostic.error("invalidCompose", groupPtr,
            "Compose group must specify system or valueSet."));
        continue;
      }
      if (hasConcepts && (hasFilters || hasValueSets)) {
        diagnostics.add(FhirExchangeDiagnostic.error("unsupportedConceptIntersection", groupPtr,
            "Combining explicit concepts with filters or valueSet references inside one group is unsupported."));
        continue;
      }

      String baseSystem = null;
      String effectiveExplicitVersion = explicitVersion;
      if (rawSystem != null) {
        baseSystem = stripInlineVersion(rawSystem);
        String inlineVer = extractInlineVersion(rawSystem);
        if (inlineVer != null) {
          if (effectiveExplicitVersion != null && !inlineVer.equals(effectiveExplicitVersion)) {
            diagnostics.add(FhirExchangeDiagnostic.error("conflictingVersion", groupPtr + "/version",
                "Inline system|version conflicts with explicit group version."));
            continue;
          }
          effectiveExplicitVersion = inlineVer;
        }
        if (!isAbsoluteUri(baseSystem)) {
          diagnostics.add(FhirExchangeDiagnostic.error("invalidSystemUri", groupPtr + "/system",
              "CodeSystem URI '" + rawSystem + "' must be an absolute URI."));
          continue;
        }
      }

      PinExtension pin = readPinExtension(group);
      boolean usePin = false;
      String queryVersion = effectiveExplicitVersion;
      JsonNode queryMapping = null;
      if (pin != null && hasSystem) {
        if (effectiveExplicitVersion != null && pin.declaredVersion() != null
            && !versionsCompatible(baseSystem, effectiveExplicitVersion, pin.declaredVersion())) {
          diagnostics.add(FhirExchangeDiagnostic.warning("pinExtensionVersionMismatch", groupPtr + "/extension",
              "cedar-source-pin declaredVersion '" + pin.declaredVersion()
                  + "' disagrees with compose version '" + effectiveExplicitVersion + "'; honoring compose version."));
        } else {
          usePin = true;
          if (pin.versionId() != null) {
            queryVersion = pin.versionId();
          }
          queryMapping = pin.codeMapping();
        }
      }

      // Resolve valueSet[] references (preferring cedar-reference extension when present).
      List<ValueConstraintReference> resolvedRefs = new ArrayList<>();
      if (hasValueSets) {
        ValueConstraintReference extRef = readCedarReferenceExtension(group);
        for (int v = 0; v < valueSetsNode.size(); v++) {
          String refPtr = groupPtr + "/valueSet/" + v;
          String rawRef = valueSetsNode.get(v).isTextual() ? valueSetsNode.get(v).asText().trim() : "";
          if (rawRef.isEmpty()) {
            diagnostics.add(FhirExchangeDiagnostic.error("unresolvedValueSetReference", refPtr,
                "Blank valueSet reference."));
            continue;
          }
          String refUrl = stripInlineVersion(rawRef);
          String refVer = extractInlineVersion(rawRef);
          Optional<ValueConstraintReference> found = valueSetsNode.size() == 1 && extRef != null
              ? Optional.of(extRef)
              : referenceResolver.resolveFhirValueSet(refUrl, refVer);
          if (found.isEmpty() && extRef != null) {
            found = Optional.of(extRef);
          }
          if (found.isPresent()) {
            resolvedRefs.add(found.get());
          } else {
            diagnostics.add(FhirExchangeDiagnostic.error("unresolvedValueSetReference", refPtr,
                "Referenced FHIR ValueSet '" + rawRef + "' is not mapped to a published CEDAR value constraint."));
          }
        }
      }

      int systemQueryIndex = -1;
      List<ParsedConcept> parsedConcepts = new ArrayList<>();
      List<ParsedFilter> parsedFilters = new ArrayList<>();
      boolean normalizedIsNotA = false;
      String isNotAValue = null;
      int isNotAQueryIndex = -1;

      if (hasSystem && baseSystem != null) {
        if (hasConcepts) {
          for (int c = 0; c < conceptsNode.size(); c++) {
            String cPtr = groupPtr + "/concept/" + c;
            JsonNode cn = conceptsNode.get(c);
            String code = text(cn, "code");
            if (code == null) {
              diagnostics.add(FhirExchangeDiagnostic.error("invalidCompose", cPtr,
                  "Concept entry is missing a non-blank code."));
              continue;
            }
            int idx = queries.size();
            queries.add(new FhirCodeSystemResolver.FhirToCedarQuery(baseSystem, queryVersion, code, queryMapping));
            parsedConcepts.add(new ParsedConcept(code, text(cn, "display"), idx, cPtr));
          }
        } else if (hasFilters) {
          boolean handledConceptFilter = false;
          // Check single-filter rewrites: `concept is-not-a X`, `concept = X`, and `concept in X,Y,...`.
          if (filtersNode.size() == 1 && !hasValueSets) {
            JsonNode onlyFilter = filtersNode.get(0);
            String prop = text(onlyFilter, "property");
            String op = text(onlyFilter, "op");
            String val = text(onlyFilter, "value");
            if ("concept".equals(prop) && "is-not-a".equals(op) && val != null) {
              int sameSystemCount = includeSystemCounts.getOrDefault(baseSystem, 0);
              if (isInclude && options.normalizeSingleSystemIsNotA() && sameSystemCount == 1) {
                normalizedIsNotA = true;
                isNotAValue = val;
                systemQueryIndex = queries.size();
                queries.add(new FhirCodeSystemResolver.FhirToCedarQuery(baseSystem, queryVersion, null, queryMapping));
                isNotAQueryIndex = queries.size();
                queries.add(new FhirCodeSystemResolver.FhirToCedarQuery(baseSystem, queryVersion, val, queryMapping));
                diagnostics.add(FhirExchangeDiagnostic.info("normalizedIsNotA", groupPtr + "/filter/0",
                    "Normalized single-system 'concept is-not-a " + val
                        + "' into ontology include plus branch (is-a) exclusion."));
              } else {
                diagnostics.add(FhirExchangeDiagnostic.error("unsupportedFilterOperator", groupPtr + "/filter/0/op",
                    "Filter operator 'is-not-a' is only supported as a sole include filter on an unshared system."));
              }
            } else if ("concept".equals(prop) && ("=".equals(op) || "in".equals(op))) {
              handledConceptFilter = true;
              List<String> filterCodes = parseConceptFilterCodes(op, val);
              if (filterCodes.isEmpty()) {
                diagnostics.add(FhirExchangeDiagnostic.error("invalidCompose", groupPtr + "/filter/0/value",
                    "Filter '" + prop + " " + op + "' must specify at least one non-blank code."));
              } else {
                for (String code : filterCodes) {
                  int idx = queries.size();
                  queries.add(new FhirCodeSystemResolver.FhirToCedarQuery(baseSystem, queryVersion, code, queryMapping));
                  parsedConcepts.add(new ParsedConcept(code, null, idx, groupPtr + "/filter/0"));
                }
                diagnostics.add(FhirExchangeDiagnostic.info("normalizedConceptFilter", groupPtr + "/filter/0",
                    "Normalized 'concept " + op + "' filter into " + filterCodes.size()
                        + " explicit class operand" + (filterCodes.size() == 1 ? "" : "s") + "."));
              }
            }
          }
          if (!normalizedIsNotA && !handledConceptFilter) {
            for (int f = 0; f < filtersNode.size(); f++) {
              String fPtr = groupPtr + "/filter/" + f;
              JsonNode fn = filtersNode.get(f);
              String prop = text(fn, "property");
              String op = text(fn, "op");
              String val = text(fn, "value");
              if (!"concept".equals(prop)) {
                diagnostics.add(FhirExchangeDiagnostic.error("unsupportedFilterProperty", fPtr + "/property",
                    "Filter property '" + prop + "' is unsupported; only hierarchy filters on 'concept' are supported."));
                continue;
              }
              if (op == null) {
                diagnostics.add(FhirExchangeDiagnostic.error("unsupportedFilterOperator", fPtr + "/op",
                    "Filter is missing an operator."));
                continue;
              }
              if ("=".equals(op) || "in".equals(op)) {
                diagnostics.add(FhirExchangeDiagnostic.error("unsupportedConceptIntersection", fPtr + "/op",
                    "Filter 'concept " + op + "' cannot be combined with other filters or valueSet references in one group."));
                continue;
              }
              BranchOperator branchOp = fromFhirOperator(op);
              if (branchOp == null) {
                // Avoid duplicate error if is-not-a was already rejected above.
                if (!"is-not-a".equals(op) || filtersNode.size() > 1 || hasValueSets) {
                  diagnostics.add(FhirExchangeDiagnostic.error("unsupportedFilterOperator", fPtr + "/op",
                      "Filter operator '" + op + "' is unsupported."));
                }
                continue;
              }
              if (val == null) {
                diagnostics.add(FhirExchangeDiagnostic.error("invalidCompose", fPtr + "/value",
                    "Hierarchy filter is missing a root code value."));
                continue;
              }
              int idx = queries.size();
              queries.add(new FhirCodeSystemResolver.FhirToCedarQuery(baseSystem, queryVersion, val, queryMapping));
              parsedFilters.add(new ParsedFilter(op, branchOp, val, idx, fPtr));
            }
          }
        } else {
          // Whole system include/exclude.
          systemQueryIndex = queries.size();
          queries.add(new FhirCodeSystemResolver.FhirToCedarQuery(baseSystem, queryVersion, null, queryMapping));
        }
      }

      out.add(new ParsedGroup(groupPtr, isInclude, baseSystem, effectiveExplicitVersion, pin, usePin,
          systemQueryIndex, parsedConcepts, parsedFilters, normalizedIsNotA, isNotAValue, isNotAQueryIndex,
          resolvedRefs));
    }
  }

  private void materializeGroup(
      ParsedGroup g,
      List<FhirCodeSystemResolver.FhirToCedarAnswer> answers,
      List<CodedOperand> targetList,
      List<CodedOperand> excludeList,
      ImportOptions options,
      List<PinPrecisionLoss> losses,
      Map<String, JsonNode> codeMappingsById,
      List<FhirExchangeDiagnostic> diagnostics,
      boolean[] flags)
  {
    if (g.normalizedIsNotA()) {
      FhirCodeSystemResolver.FhirToCedarAnswer sysAns = answers.get(g.systemQueryIndex());
      FhirCodeSystemResolver.FhirToCedarAnswer termAns = answers.get(g.isNotAQueryIndex());
      if (!checkAnswer(sysAns, g.pointer(), g.explicitVersion() != null || g.usedPinExtension(),
          options, losses, codeMappingsById, diagnostics, flags)) {
        return;
      }
      if (!checkAnswer(termAns, g.pointer() + "/filter/0", g.explicitVersion() != null || g.usedPinExtension(),
          options, losses, codeMappingsById, diagnostics, flags)) {
        return;
      }
      targetList.add(toOntologyOperand(sysAns, g));
      excludeList.add(toBranchOperand(termAns, g, BranchOperator.IS_A, g.isNotAValue()));
      return;
    }

    if (!g.concepts().isEmpty()) {
      for (ParsedConcept c : g.concepts()) {
        FhirCodeSystemResolver.FhirToCedarAnswer ans = answers.get(c.queryIndex());
        if (!checkAnswer(ans, c.pointer(), g.explicitVersion() != null || g.usedPinExtension(),
            options, losses, codeMappingsById, diagnostics, flags)) {
          continue;
        }
        targetList.add(toClassOperand(ans, g, c));
      }
      return;
    }

    List<AtomicCodedOperand> atoms = new ArrayList<>();
    if (g.systemQueryIndex() >= 0) {
      FhirCodeSystemResolver.FhirToCedarAnswer ans = answers.get(g.systemQueryIndex());
      if (checkAnswer(ans, g.pointer(), g.explicitVersion() != null || g.usedPinExtension(),
          options, losses, codeMappingsById, diagnostics, flags)) {
        atoms.add(toOntologyOperand(ans, g));
      }
    }
    for (ParsedFilter f : g.filters()) {
      FhirCodeSystemResolver.FhirToCedarAnswer ans = answers.get(f.queryIndex());
      if (checkAnswer(ans, f.pointer(), g.explicitVersion() != null || g.usedPinExtension(),
          options, losses, codeMappingsById, diagnostics, flags)) {
        atoms.add(toBranchOperand(ans, g, f.branchOperator(), f.value()));
      }
    }
    for (ValueConstraintReference ref : g.valueSetRefs()) {
      atoms.add(new CodedOperand.ReferenceOperand(ref));
    }

    if (atoms.size() == 1) {
      targetList.add(atoms.get(0));
    } else if (atoms.size() >= 2) {
      targetList.add(new CodedOperand.IntersectionOperand(atoms));
    }
  }

  private static boolean checkAnswer(
      FhirCodeSystemResolver.FhirToCedarAnswer ans,
      String pointer,
      boolean pinned,
      ImportOptions options,
      List<PinPrecisionLoss> losses,
      Map<String, JsonNode> codeMappingsById,
      List<FhirExchangeDiagnostic> diagnostics,
      boolean[] flags)
  {
    String status = ans.status();
    if ("resolved".equals(status)) {
      if (Boolean.TRUE.equals(ans.versionAmbiguous())) {
        flags[0] = true;
        losses.add(new PinPrecisionLoss(
            pointer, ans.sourceSystem(), ans.sourceAcronym(), ans.canonicalSystem(),
            ans.version() != null ? ans.version().id() : null,
            ans.requestedVersion(),
            PinPrecisionLoss.Reason.AMBIGUOUS_PUBLISHER_VERSION,
            "Publisher version '" + ans.requestedVersion()
                + "' matches multiple held snapshots; supply cedar-source-pin or codeMapping for an exact pin."));
      }
      if (ans.matchedBy() != null && ans.matchedBy().startsWith("derived")) {
        flags[0] = true;
        losses.add(new PinPrecisionLoss(
            pointer, ans.sourceSystem(), ans.sourceAcronym(), ans.canonicalSystem(),
            ans.version() != null ? ans.version().id() : null,
            ans.version() != null ? ans.version().declaredVersion() : null,
            PinPrecisionLoss.Reason.DERIVED_CODE_MAPPING,
            "Code '" + ans.code() + "' was matched by derivation rather than captured notations; keep codeMapping for exact round-trip."));
      }
      if (ans.codeMapping() != null) {
        recordCodeMapping(codeMappingsById, ans.codeMapping());
      }
      return true;
    }

    String reason = ans.reason() != null ? ans.reason() : status;
    String detail = ans.detail() != null ? ans.detail() : ("Resolution failed with status '" + status + "'.");
    boolean liveVerified = "resolvedUnheld".equals(status) && options.verifyUnheldLive() && !pinned
        && Boolean.TRUE.equals(ans.termVerified())
        && ans.sourceSystem() != null && ans.sourceAcronym() != null
        && (ans.code() == null || ans.termIri() != null);
    if (liveVerified
        || (("resolvedUnheld".equals(status) || "unheld".equals(status)) && !options.strictUnheldPins() && !pinned
            && ans.sourceSystem() != null && ans.sourceAcronym() != null
            && (ans.code() == null || ans.termIri() != null))) {
      flags[1] = true;
      diagnostics.add(FhirExchangeDiagnostic.warning(reason, pointer, detail));
      return true;
    }

    if ("versionNotHeld".equals(reason) || "editionNotHeld".equals(reason) || "sourceNotHeld".equals(reason)) {
      losses.add(new PinPrecisionLoss(
          pointer, ans.sourceSystem(), ans.sourceAcronym(), ans.canonicalSystem(),
          null, ans.requestedVersion(),
          PinPrecisionLoss.Reason.UNHELD_VERSION_PIN, detail));
    }
    diagnostics.add(FhirExchangeDiagnostic.error(reason, pointer, detail));
    return false;
  }

  private static CodedOperand.OntologyOperand toOntologyOperand(
      FhirCodeSystemResolver.FhirToCedarAnswer ans, ParsedGroup g)
  {
    String acronym = Objects.requireNonNull(ans.sourceAcronym(), "sourceAcronym");
    Optional<URI> sourceIri = optionalUri(ans.sourceIri());
    Optional<String> sourceSystem = Optional.ofNullable(ans.sourceSystem());
    Optional<VersionSpec> version = buildVersionSpec(ans, g);
    return new CodedOperand.OntologyOperand(new OntologyValueConstraint(
        Optional.empty(), acronym, acronym, Optional.empty(), sourceIri, sourceSystem, version));
  }

  private static CodedOperand.ClassOperand toClassOperand(
      FhirCodeSystemResolver.FhirToCedarAnswer ans, ParsedGroup g, ParsedConcept c)
  {
    String acronym = Objects.requireNonNull(ans.sourceAcronym(), "sourceAcronym");
    URI termUri = URI.create(Objects.requireNonNull(ans.termIri(), "termIri"));
    String label = firstNonBlank(c.display(), ans.termLabel(), c.code());
    String prefLabel = firstNonBlank(ans.termLabel(), c.display(), c.code());
    Optional<URI> sourceIri = optionalUri(ans.sourceIri());
    Optional<String> sourceSystem = Optional.ofNullable(ans.sourceSystem());
    Optional<VersionSpec> version = buildVersionSpec(ans, g);
    return new CodedOperand.ClassOperand(new ClassValueConstraint(
        termUri, acronym, label, prefLabel, ValueType.ONTOLOGY_CLASS, sourceIri, sourceSystem, version));
  }

  private static CodedOperand.BranchOperand toBranchOperand(
      FhirCodeSystemResolver.FhirToCedarAnswer ans, ParsedGroup g, BranchOperator op, @Nullable String code)
  {
    String acronym = Objects.requireNonNull(ans.sourceAcronym(), "sourceAcronym");
    URI termUri = URI.create(Objects.requireNonNull(ans.termIri(), "termIri"));
    String name = firstNonBlank(ans.termLabel(), code, acronym);
    Optional<URI> sourceIri = optionalUri(ans.sourceIri());
    Optional<String> sourceSystem = Optional.ofNullable(ans.sourceSystem());
    Optional<VersionSpec> version = buildVersionSpec(ans, g);
    return new CodedOperand.BranchOperand(new BranchValueConstraint(
        termUri, acronym, acronym, name, 0, sourceIri, sourceSystem, version, Optional.empty(), Optional.of(op)));
  }

  private static Optional<VersionSpec> buildVersionSpec(FhirCodeSystemResolver.FhirToCedarAnswer ans, ParsedGroup g)
  {
    boolean shouldPin = g.explicitVersion() != null || (g.usedPinExtension() && g.pin() != null && g.pin().versionId() != null);
    if (!shouldPin || ans.version() == null) {
      return Optional.empty();
    }
    FhirCodeSystemResolver.VersionTriple triple = ans.version();
    String effDate = triple.effectiveDate() != null ? triple.effectiveDate()
        : (g.usedPinExtension() && g.pin() != null ? g.pin().effectiveDate() : null);
    String declared;
    if (g.usedPinExtension() && g.pin() != null && g.pin().declaredVersion() != null) {
      declared = g.pin().declaredVersion();
    } else if (g.explicitVersion() != null && !HEX64.matcher(g.explicitVersion()).matches()
        && "declaredVersion".equals(ans.versionMatchKind())) {
      declared = g.explicitVersion();
    } else {
      declared = triple.declaredVersion();
    }
    return Optional.of(new VersionSpec(triple.id(), Optional.ofNullable(effDate), Optional.ofNullable(declared)));
  }

  private static ImportResult buildResult(
      Optional<ValueConstraintArtifact> artifact,
      FhirVersion fhirVersion,
      List<PinPrecisionLoss> losses,
      Map<String, JsonNode> codeMappingsById,
      List<String> droppedMetadata,
      List<FhirExchangeDiagnostic> diagnostics,
      boolean needsCodeMapping,
      boolean lossy)
  {
    FhirExchangeFidelity fidelity;
    if (artifact.isEmpty() || hasError(diagnostics)) {
      fidelity = FhirExchangeFidelity.UNSUPPORTED;
      artifact = Optional.empty();
    } else if (lossy) {
      fidelity = FhirExchangeFidelity.LOSSY;
    } else if (needsCodeMapping) {
      fidelity = FhirExchangeFidelity.EXACT_WITH_CODE_MAPPING;
    } else {
      fidelity = FhirExchangeFidelity.EXACT;
    }
    FhirExchangeReport report = new FhirExchangeReport(
        fhirVersion, fidelity, losses, List.copyOf(codeMappingsById.values()), droppedMetadata, diagnostics);
    return new ImportResult(artifact, report);
  }

  private static ImportResult unsupported(FhirVersion fhirVersion, List<FhirExchangeDiagnostic> diagnostics)
  {
    return new ImportResult(Optional.empty(), new FhirExchangeReport(
        fhirVersion, FhirExchangeFidelity.UNSUPPORTED, List.of(), List.of(), List.of(), diagnostics));
  }

  private static List<String> parseConceptFilterCodes(@Nullable String op, @Nullable String value)
  {
    if (value == null || value.isBlank()) {
      return List.of();
    }
    if ("=".equals(op)) {
      return List.of(value.trim());
    }
    List<String> codes = new ArrayList<>();
    for (String part : value.split(",")) {
      String trimmed = part.trim();
      if (!trimmed.isEmpty()) {
        codes.add(trimmed);
      }
    }
    return codes;
  }

  private static @Nullable BranchOperator fromFhirOperator(String fhirOp)
  {
    return switch (fhirOp) {
      case "is-a" -> BranchOperator.IS_A;
      case "descendent-of" -> BranchOperator.DESCENDANT_OF;
      case "descendent-leaf" -> BranchOperator.DESCENDANT_LEAF;
      default -> null;
    };
  }

  private static @Nullable PinExtension readPinExtension(JsonNode group)
  {
    JsonNode exts = group.get("extension");
    if (exts == null || !exts.isArray()) return null;
    for (JsonNode ext : exts) {
      if (FhirCodeSystemResolver.CEDAR_SOURCE_PIN_EXTENSION_URL.equals(text(ext, "url"))) {
        JsonNode subs = ext.get("extension");
        if (subs == null || !subs.isArray()) return null;
        String sourceSystem = null;
        String sourceAcronym = null;
        String versionId = null;
        String effectiveDate = null;
        String declaredVersion = null;
        String codeMappingId = null;
        JsonNode codeMapping = null;
        for (JsonNode sub : subs) {
          String u = text(sub, "url");
          if ("sourceSystem".equals(u)) sourceSystem = firstSubValue(sub);
          else if ("sourceAcronym".equals(u)) sourceAcronym = firstSubValue(sub);
          else if ("versionId".equals(u)) versionId = firstSubValue(sub);
          else if ("effectiveDate".equals(u)) effectiveDate = firstSubValue(sub);
          else if ("declaredVersion".equals(u)) declaredVersion = firstSubValue(sub);
          else if ("codeMappingId".equals(u)) codeMappingId = firstSubValue(sub);
          else if ("codeMapping".equals(u)) {
            String rawCm = firstSubValue(sub);
            if (rawCm != null) {
              try {
                codeMapping = JSON.readTree(rawCm);
              } catch (IOException ignored) {
                codeMapping = null;
              }
            }
          }
        }
        if (codeMapping == null && codeMappingId != null) {
          codeMapping = JSON.getNodeFactory().textNode(codeMappingId);
        }
        return new PinExtension(sourceSystem, sourceAcronym, versionId, effectiveDate, declaredVersion, codeMapping);
      }
    }
    return null;
  }

  private static @Nullable ValueConstraintReference readCedarReferenceExtension(JsonNode group)
  {
    JsonNode exts = group.get("extension");
    if (exts == null || !exts.isArray()) return null;
    for (JsonNode ext : exts) {
      if (FhirCodeSystemResolver.CEDAR_REFERENCE_EXTENSION_URL.equals(text(ext, "url"))) {
        JsonNode subs = ext.get("extension");
        if (subs == null || !subs.isArray()) return null;
        String id = null;
        String version = null;
        for (JsonNode sub : subs) {
          String u = text(sub, "url");
          if ("id".equals(u)) id = firstSubValue(sub);
          else if ("version".equals(u)) version = firstSubValue(sub);
        }
        if (id != null && version != null && Version.isValidVersion(version)) {
          try {
            return new ValueConstraintReference(URI.create(id), Version.fromString(version));
          } catch (IllegalArgumentException ignored) {
            return null;
          }
        }
      }
    }
    return null;
  }

  private static boolean versionsCompatible(@Nullable String system, String composeVersion, String pinDeclared)
  {
    if (composeVersion.equalsIgnoreCase(pinDeclared)) return true;
    if ("http://loinc.org".equals(system)) {
      return FixtureFhirCodeSystemResolver.normalizeLoinc(composeVersion)
          .equalsIgnoreCase(FixtureFhirCodeSystemResolver.normalizeLoinc(pinDeclared));
    }
    return false;
  }

  private static @Nullable String firstSubValue(JsonNode sub)
  {
    for (String k : List.of("valueString", "valueCode", "valueUri", "valueCanonical")) {
      String v = text(sub, k);
      if (v != null) return v;
    }
    return null;
  }

  private static void recordCodeMapping(Map<String, JsonNode> map, JsonNode cm)
  {
    String id = cm.isObject() && cm.hasNonNull("id") ? cm.get("id").asText() : cm.toString();
    map.putIfAbsent(id, cm.deepCopy());
  }

  private static List<CodedOperand> deduplicateOperands(
      List<CodedOperand> operands,
      String section,
      String pointer,
      List<FhirExchangeDiagnostic> diagnostics)
  {
    if (operands.size() <= 1) {
      return operands;
    }
    Set<String> seen = new HashSet<>();
    List<CodedOperand> unique = new ArrayList<>(operands.size());
    int removed = 0;
    for (CodedOperand op : operands) {
      String key = operandKey(op);
      if (seen.add(key)) {
        unique.add(op);
      } else {
        removed++;
      }
    }
    if (removed > 0) {
      diagnostics.add(FhirExchangeDiagnostic.info("duplicateOperandDeduplicated", pointer,
          "Removed " + removed + " duplicate coded operand" + (removed == 1 ? "" : "s")
              + " in compose." + section + " to satisfy CEDAR uniqueItems."));
    }
    return unique;
  }

  private static String operandKey(CodedOperand operand)
  {
    if (operand instanceof CodedOperand.ClassOperand co) {
      ClassValueConstraint c = co.constraint();
      return "class|" + c.sourceSystem().orElse("") + "|" + c.source() + "|" + c.uri() + "|"
          + c.version().map(VersionSpec::id).orElse("");
    }
    if (operand instanceof CodedOperand.BranchOperand bo) {
      BranchValueConstraint b = bo.constraint();
      return "branch|" + b.sourceSystem().orElse("") + "|" + b.acronym() + "|" + b.uri() + "|"
          + b.maxDepth() + "|" + b.effectiveOperator().getText() + "|"
          + b.version().map(VersionSpec::id).orElse("");
    }
    if (operand instanceof CodedOperand.OntologyOperand oo) {
      OntologyValueConstraint o = oo.constraint();
      return "ontology|" + o.sourceSystem().orElse("") + "|" + o.acronym() + "|"
          + o.iri().map(URI::toString).orElse("") + "|"
          + o.version().map(VersionSpec::id).orElse("");
    }
    if (operand instanceof CodedOperand.ReferenceOperand ro) {
      ValueConstraintReference r = ro.reference();
      return "reference|" + r.id() + "|" + r.version();
    }
    if (operand instanceof CodedOperand.IntersectionOperand io) {
      List<String> parts = new ArrayList<>(io.of().size());
      for (AtomicCodedOperand atom : io.of()) {
        parts.add(operandKey(atom));
      }
      parts.sort(String::compareTo);
      return "intersection|[" + String.join(",", parts) + "]";
    }
    return operand.toString();
  }

  private static boolean hasError(List<FhirExchangeDiagnostic> diagnostics)
  {
    return diagnostics.stream().anyMatch(d -> d.severity() == FhirExchangeDiagnostic.Severity.ERROR);
  }

  private static boolean isAbsoluteUri(String raw)
  {
    try {
      URI uri = new URI(raw);
      return uri.isAbsolute() && uri.getScheme() != null && !uri.getScheme().isBlank();
    } catch (URISyntaxException e) {
      return false;
    }
  }

  private static Optional<URI> optionalUri(@Nullable String raw)
  {
    if (raw == null || raw.isBlank()) return Optional.empty();
    try {
      return Optional.of(new URI(raw));
    } catch (URISyntaxException e) {
      return Optional.empty();
    }
  }

  private static String stripInlineVersion(String raw)
  {
    int pipe = raw.indexOf('|');
    return (pipe >= 0 ? raw.substring(0, pipe) : raw).trim();
  }

  private static @Nullable String extractInlineVersion(String raw)
  {
    int pipe = raw.indexOf('|');
    if (pipe < 0) return null;
    String tail = raw.substring(pipe + 1).trim();
    return tail.isEmpty() ? null : tail;
  }

  private static @Nullable String tailSegment(String url)
  {
    String cleaned = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    int slash = cleaned.lastIndexOf('/');
    String tail = slash >= 0 ? cleaned.substring(slash + 1) : cleaned;
    return tail.isBlank() ? null : tail;
  }

  private static @Nullable String text(@Nullable JsonNode node, String field)
  {
    if (node == null || !node.isObject()) return null;
    JsonNode child = node.get(field);
    if (child == null || !child.isTextual()) return null;
    String v = child.asText().trim();
    return v.isEmpty() ? null : v;
  }

  private static String firstNonBlank(@Nullable String... values)
  {
    for (String v : values) {
      if (v != null && !v.isBlank()) return v;
    }
    return "FHIR ValueSet";
  }
}
