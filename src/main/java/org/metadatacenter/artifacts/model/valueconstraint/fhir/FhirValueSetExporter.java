package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchOperator;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintArtifact;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.AtomicCodedOperand;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedOperand;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedRules;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Exports a coded CEDAR model 1.7.0 {@link ValueConstraintArtifact} to a FHIR R4 or R5
 * {@code ValueSet} JSON document alongside an explicit {@link FhirExchangeReport}.
 *
 * <p>Uses a batched {@code cedarToFhir} call plus a batched {@code fhirToCedar} ambiguity probe
 * so every pin-precision loss (missing publisher version, reused ambiguous publisher version,
 * derived code mapping, or dropped extension in strict plain FHIR mode) is reported explicitly.
 */
public final class FhirValueSetExporter
{
  private static final ObjectMapper JSON = new ObjectMapper();

  private final FhirCodeSystemResolver codeSystemResolver;
  private final FhirCodeSystemResolver.ValueSetReferenceResolver referenceResolver;

  public record ExportOptions(
      FhirVersion fhirVersion,
      boolean includePinExtensions,
      boolean embedCodeMapping)
  {
    public ExportOptions
    {
      Objects.requireNonNull(fhirVersion, "fhirVersion");
    }

    public static ExportOptions defaults(FhirVersion fhirVersion)
    {
      return new ExportOptions(fhirVersion, true, true);
    }

    public static ExportOptions strictPlain(FhirVersion fhirVersion)
    {
      return new ExportOptions(fhirVersion, false, false);
    }
  }

  public record ExportResult(
      Optional<ObjectNode> valueSet,
      FhirExchangeReport report)
  {
    public ExportResult
    {
      Objects.requireNonNull(valueSet, "valueSet");
      Objects.requireNonNull(report, "report");
    }
  }

  public FhirValueSetExporter(FhirCodeSystemResolver codeSystemResolver)
  {
    this(codeSystemResolver, FhirCodeSystemResolver.ValueSetReferenceResolver.NONE);
  }

  public FhirValueSetExporter(
      FhirCodeSystemResolver codeSystemResolver,
      FhirCodeSystemResolver.ValueSetReferenceResolver referenceResolver)
  {
    this.codeSystemResolver = Objects.requireNonNull(codeSystemResolver, "codeSystemResolver");
    this.referenceResolver = Objects.requireNonNull(referenceResolver, "referenceResolver");
  }

  public ExportResult export(ValueConstraintArtifact artifact, ExportOptions options)
  {
    Objects.requireNonNull(artifact, "artifact");
    Objects.requireNonNull(options, "options");

    List<FhirExchangeDiagnostic> diagnostics = new ArrayList<>();
    List<PinPrecisionLoss> losses = new ArrayList<>();
    Map<String, JsonNode> codeMappingsById = new LinkedHashMap<>();

    if (!(artifact.rules() instanceof CodedRules coded)) {
      diagnostics.add(FhirExchangeDiagnostic.error("nonCodedValueConstraint", "/_valueConstraints/datatype",
          "FHIR ValueSet export applies only to coded (iri) value constraints, not '" + artifact.datatype() + "'."));
      return new ExportResult(Optional.empty(), new FhirExchangeReport(
          options.fhirVersion(), FhirExchangeFidelity.UNSUPPORTED, List.of(), List.of(), List.of(), diagnostics));
    }

    // 1. Collect all cedarToFhir queries and validate R4/R5 structural compatibility upfront.
    List<FhirCodeSystemResolver.CedarToFhirQuery> c2fQueries = new ArrayList<>();
    List<PlannedItem> includeItems = planOperandList(coded.values(), "/values", options, c2fQueries, diagnostics);
    List<PlannedItem> excludeItems = planOperandList(coded.exclude(), "/exclude", options, c2fQueries, diagnostics);

    if (hasError(diagnostics)) {
      return new ExportResult(Optional.empty(), new FhirExchangeReport(
          options.fhirVersion(), FhirExchangeFidelity.UNSUPPORTED, losses, List.of(), List.of(), diagnostics));
    }

    // 2. Resolve all CEDAR operands -> FHIR canonical system, version, code, display, codeMapping.
    List<FhirCodeSystemResolver.CedarToFhirAnswer> c2fAnswers = c2fQueries.isEmpty()
        ? List.of()
        : codeSystemResolver.resolveBatch(FhirCodeSystemResolver.BatchRequest.ofCedarToFhir(c2fQueries))
            .cedarToFhirOrEmpty();
    if (c2fAnswers.size() != c2fQueries.size()) {
      diagnostics.add(FhirExchangeDiagnostic.error("resolverProtocolError", "/_valueConstraints",
          "Terminology resolver returned " + c2fAnswers.size() + " answers for " + c2fQueries.size() + " queries."));
      return new ExportResult(Optional.empty(), new FhirExchangeReport(
          options.fhirVersion(), FhirExchangeFidelity.UNSUPPORTED, losses, List.of(), List.of(), diagnostics));
    }

    // 3. Collect unique (canonicalSystem, exportedFhirVersion) pairs on pinned items to probe ambiguity.
    Map<String, FhirCodeSystemResolver.FhirToCedarQuery> probeQueries = new LinkedHashMap<>();
    collectAmbiguityProbes(includeItems, c2fAnswers, probeQueries);
    collectAmbiguityProbes(excludeItems, c2fAnswers, probeQueries);

    Map<String, FhirCodeSystemResolver.FhirToCedarAnswer> probeAnswers = new LinkedHashMap<>();
    if (!probeQueries.isEmpty()) {
      List<String> keys = new ArrayList<>(probeQueries.keySet());
      List<FhirCodeSystemResolver.FhirToCedarAnswer> resp = codeSystemResolver
          .resolveBatch(FhirCodeSystemResolver.BatchRequest.ofFhirToCedar(new ArrayList<>(probeQueries.values())))
          .fhirToCedarOrEmpty();
      for (int i = 0; i < Math.min(keys.size(), resp.size()); i++) {
        probeAnswers.put(keys.get(i), resp.get(i));
      }
    }

    // 4. Materialize FHIR compose.include and compose.exclude arrays.
    boolean[] flags = new boolean[2]; // [0]=needsCodeMapping, [1]=lossy
    ObjectNode vs = JSON.createObjectNode();
    vs.put("resourceType", "ValueSet");

    String url = selectUrl(artifact);
    if (url != null) {
      vs.put("url", url);
    }
    artifact.version().ifPresent(v -> vs.put("version", v.toString()));
    String machineName = sanitizeMachineName(artifact.name());
    if (machineName != null) {
      vs.put("name", machineName);
    }
    vs.put("title", artifact.name());
    vs.put("status", artifact.status().map(s -> s == Status.PUBLISHED ? "active" : "draft").orElse("draft"));
    if (!artifact.description().isBlank()) {
      vs.put("description", artifact.description());
    }
    artifact.language().ifPresent(lang -> vs.put("language", lang));

    ObjectNode compose = vs.putObject("compose");
    if (coded.includeInactive()) {
      compose.put("inactive", true);
    }
    ArrayNode includeArr = compose.putArray("include");
    materializeGroups(includeItems, c2fAnswers, probeAnswers, options, includeArr, losses, codeMappingsById, diagnostics, flags);

    if (!excludeItems.isEmpty()) {
      ArrayNode excludeArr = compose.putArray("exclude");
      materializeGroups(excludeItems, c2fAnswers, probeAnswers, options, excludeArr, losses, codeMappingsById, diagnostics, flags);
    }

    if (hasError(diagnostics) || includeArr.isEmpty()) {
      return new ExportResult(Optional.empty(), new FhirExchangeReport(
          options.fhirVersion(), FhirExchangeFidelity.UNSUPPORTED, losses,
          List.copyOf(codeMappingsById.values()), List.of(), diagnostics));
    }

    FhirExchangeFidelity fidelity = flags[1]
        ? FhirExchangeFidelity.LOSSY
        : (flags[0] ? FhirExchangeFidelity.EXACT_WITH_CODE_MAPPING : FhirExchangeFidelity.EXACT);

    return new ExportResult(Optional.of(vs), new FhirExchangeReport(
        options.fhirVersion(), fidelity, losses, List.copyOf(codeMappingsById.values()), List.of(), diagnostics));
  }

  private record PlannedAtom(
      String pointer,
      AtomicCodedOperand operand,
      int queryIndex,
      @Nullable VersionSpec versionSpec,
      @Nullable String sourceSystem,
      @Nullable String sourceAcronym,
      @Nullable String sourceIri) {}

  private record PlannedItem(String pointer, boolean intersection, List<PlannedAtom> atoms) {}

  private List<PlannedItem> planOperandList(
      List<CodedOperand> operands,
      String basePointer,
      ExportOptions options,
      List<FhirCodeSystemResolver.CedarToFhirQuery> queries,
      List<FhirExchangeDiagnostic> diagnostics)
  {
    List<PlannedItem> planned = new ArrayList<>();
    for (int i = 0; i < operands.size(); i++) {
      String ptr = basePointer + "/" + i;
      CodedOperand op = operands.get(i);
      if (op instanceof CodedOperand.IntersectionOperand inter) {
        List<PlannedAtom> atoms = new ArrayList<>();
        String systemKey = null;
        for (int j = 0; j < inter.of().size(); j++) {
          String atomPtr = ptr + "/of/" + j;
          AtomicCodedOperand atom = inter.of().get(j);
          if (atom instanceof CodedOperand.ClassOperand) {
            diagnostics.add(FhirExchangeDiagnostic.error("unsupportedCrossSystemIntersection", atomPtr,
                "FHIR compose groups cannot intersect an explicit concept list with another operand."));
            continue;
          }
          PlannedAtom pa = planAtom(atom, atomPtr, options, queries, diagnostics);
          if (pa != null) {
            if (!(atom instanceof CodedOperand.ReferenceOperand)) {
              String k = (pa.sourceSystem() == null ? "bioportal" : pa.sourceSystem()) + "\u0000"
                  + (pa.sourceAcronym() == null ? "" : pa.sourceAcronym()) + "\u0000"
                  + (pa.versionSpec() == null ? "" : pa.versionSpec().id());
              if (systemKey != null && !systemKey.equals(k)) {
                diagnostics.add(FhirExchangeDiagnostic.error("unsupportedCrossSystemIntersection", atomPtr,
                    "FHIR compose groups can reference at most one CodeSystem and version per intersection."));
                continue;
              }
              systemKey = k;
            }
            atoms.add(pa);
          }
        }
        planned.add(new PlannedItem(ptr, true, atoms));
      } else {
        PlannedAtom pa = planAtom((AtomicCodedOperand) op, ptr, options, queries, diagnostics);
        if (pa != null) {
          planned.add(new PlannedItem(ptr, false, List.of(pa)));
        }
      }
    }
    return planned;
  }

  private @Nullable PlannedAtom planAtom(
      AtomicCodedOperand atom,
      String pointer,
      ExportOptions options,
      List<FhirCodeSystemResolver.CedarToFhirQuery> queries,
      List<FhirExchangeDiagnostic> diagnostics)
  {
    if (atom instanceof CodedOperand.OntologyOperand ont) {
      OntologyValueConstraint c = ont.constraint();
      int idx = queries.size();
      queries.add(new FhirCodeSystemResolver.CedarToFhirQuery(
          c.sourceSystem().orElse("bioportal"), c.acronym(), c.iri().map(URI::toString).orElse(null),
          c.version().map(VersionSpec::id).orElse(null), null));
      return new PlannedAtom(pointer, atom, idx, c.version().orElse(null),
          c.sourceSystem().orElse("bioportal"), c.acronym(), c.iri().map(URI::toString).orElse(null));
    }
    if (atom instanceof CodedOperand.ClassOperand cls) {
      ClassValueConstraint c = cls.constraint();
      int idx = queries.size();
      queries.add(new FhirCodeSystemResolver.CedarToFhirQuery(
          c.sourceSystem().orElse("bioportal"), c.source(), c.iri().map(URI::toString).orElse(null),
          c.version().map(VersionSpec::id).orElse(null), c.uri().toString()));
      return new PlannedAtom(pointer, atom, idx, c.version().orElse(null),
          c.sourceSystem().orElse("bioportal"), c.source(), c.iri().map(URI::toString).orElse(null));
    }
    if (atom instanceof CodedOperand.BranchOperand br) {
      BranchValueConstraint c = br.constraint();
      if (c.effectiveOperator() == BranchOperator.DESCENDANT_LEAF && !options.fhirVersion().supportsDescendantLeaf()) {
        diagnostics.add(FhirExchangeDiagnostic.error("unsupportedOperatorInFhirR4", pointer + "/operator",
            "Branch operator 'descendant-leaf' has no FHIR R4 equivalent; export as FHIR R5 instead."));
        return null;
      }
      int idx = queries.size();
      queries.add(new FhirCodeSystemResolver.CedarToFhirQuery(
          c.sourceSystem().orElse("bioportal"), c.acronym(), c.iri().map(URI::toString).orElse(null),
          c.version().map(VersionSpec::id).orElse(null), c.uri().toString()));
      return new PlannedAtom(pointer, atom, idx, c.version().orElse(null),
          c.sourceSystem().orElse("bioportal"), c.acronym(), c.iri().map(URI::toString).orElse(null));
    }
    // ReferenceOperand needs no terminology code-system query.
    return new PlannedAtom(pointer, atom, -1, null, null, null, null);
  }

  private void collectAmbiguityProbes(
      List<PlannedItem> items,
      List<FhirCodeSystemResolver.CedarToFhirAnswer> answers,
      Map<String, FhirCodeSystemResolver.FhirToCedarQuery> probeQueries)
  {
    for (PlannedItem item : items) {
      for (PlannedAtom atom : item.atoms()) {
        if (atom.queryIndex() < 0 || atom.versionSpec() == null) continue;
        FhirCodeSystemResolver.CedarToFhirAnswer ans = answers.get(atom.queryIndex());
        if (!"resolved".equals(ans.status()) || ans.canonicalSystem() == null) continue;
        String exportedVer = selectExportedFhirVersion(ans.canonicalSystem(), ans.version(), atom.versionSpec());
        if (exportedVer != null) {
          String key = probeKey(ans.canonicalSystem(), exportedVer);
          probeQueries.putIfAbsent(key, new FhirCodeSystemResolver.FhirToCedarQuery(ans.canonicalSystem(), exportedVer, null));
        }
      }
    }
  }

  private void materializeGroups(
      List<PlannedItem> items,
      List<FhirCodeSystemResolver.CedarToFhirAnswer> answers,
      Map<String, FhirCodeSystemResolver.FhirToCedarAnswer> probeAnswers,
      ExportOptions options,
      ArrayNode targetArray,
      List<PinPrecisionLoss> losses,
      Map<String, JsonNode> codeMappingsById,
      List<FhirExchangeDiagnostic> diagnostics,
      boolean[] flags)
  {
    int i = 0;
    while (i < items.size()) {
      PlannedItem item = items.get(i);
      // Group consecutive same-system/same-version ClassOperands into one FHIR concept[] array.
      if (!item.intersection() && item.atoms().size() == 1
          && item.atoms().get(0).operand() instanceof CodedOperand.ClassOperand) {
        PlannedAtom first = item.atoms().get(0);
        FhirCodeSystemResolver.CedarToFhirAnswer firstAns = answers.get(first.queryIndex());
        if (!checkExportAnswer(firstAns, first.pointer(), true, diagnostics)) {
          i++;
          continue;
        }
        String groupSystem = Objects.requireNonNull(firstAns.canonicalSystem(), "canonicalSystem");
        String groupVer = first.versionSpec() == null ? null
            : selectExportedFhirVersion(groupSystem, firstAns.version(), first.versionSpec());
        String groupKey = classGroupKey(groupSystem, groupVer, first.versionSpec());

        ObjectNode group = targetArray.addObject();
        group.put("system", groupSystem);
        if (groupVer != null) {
          group.put("version", groupVer);
        }
        ArrayNode concepts = group.putArray("concept");

        boolean groupNeedsCm = false;
        JsonNode groupCm = null;

        int j = i;
        while (j < items.size()) {
          PlannedItem cand = items.get(j);
          if (cand.intersection() || cand.atoms().size() != 1
              || !(cand.atoms().get(0).operand() instanceof CodedOperand.ClassOperand clsOp)) {
            break;
          }
          PlannedAtom pa = cand.atoms().get(0);
          FhirCodeSystemResolver.CedarToFhirAnswer ans = answers.get(pa.queryIndex());
          if (!"resolved".equals(ans.status()) || ans.canonicalSystem() == null || ans.code() == null) {
            if (j == i) break;
            break;
          }
          String ver = pa.versionSpec() == null ? null
              : selectExportedFhirVersion(ans.canonicalSystem(), ans.version(), pa.versionSpec());
          if (!groupKey.equals(classGroupKey(ans.canonicalSystem(), ver, pa.versionSpec()))) {
            break;
          }
          ObjectNode cn = concepts.addObject();
          cn.put("code", ans.code());
          String display = clsOp.constraint().label().isBlank() ? ans.display() : clsOp.constraint().label();
          if (display != null && !display.isBlank()) {
            cn.put("display", display);
          }
          if (Boolean.FALSE.equals(ans.codeFromNotation())) {
            groupNeedsCm = true;
            if (ans.codeMapping() != null) {
              groupCm = ans.codeMapping();
              recordCodeMapping(codeMappingsById, ans.codeMapping());
            }
          }
          j++;
        }

        evaluatePinPrecision(first, firstAns, groupSystem, groupVer, groupNeedsCm, groupCm,
            probeAnswers, options, group, losses, codeMappingsById, flags);
        i = j;
        continue;
      }

      // Non-class single operand or intersection group.
      ObjectNode group = JSON.createObjectNode();
      PlannedAtom systemAtom = null;
      FhirCodeSystemResolver.CedarToFhirAnswer systemAns = null;
      String groupSystem = null;
      String groupVer = null;
      boolean groupNeedsCm = false;
      JsonNode groupCm = null;
      ArrayNode filters = null;
      ArrayNode valueSets = null;
      ValueConstraintReference singleRef = null;
      boolean groupFailed = false;

      for (PlannedAtom pa : item.atoms()) {
        AtomicCodedOperand op = pa.operand();
        if (op instanceof CodedOperand.ReferenceOperand refOp) {
          if (valueSets == null) valueSets = JSON.createArrayNode();
          String canonical = referenceResolver.resolveCedarReference(refOp.reference())
              .orElse(refOp.reference().id().toString());
          valueSets.add(canonical);
          if (singleRef == null) singleRef = refOp.reference();
        } else {
          FhirCodeSystemResolver.CedarToFhirAnswer ans = answers.get(pa.queryIndex());
          boolean needsCode = op instanceof CodedOperand.BranchOperand;
          if (!checkExportAnswer(ans, pa.pointer(), needsCode, diagnostics)) {
            groupFailed = true;
            break;
          }
          if (systemAtom == null) {
            systemAtom = pa;
            systemAns = ans;
            groupSystem = Objects.requireNonNull(ans.canonicalSystem(), "canonicalSystem");
            groupVer = pa.versionSpec() == null ? null
                : selectExportedFhirVersion(groupSystem, ans.version(), pa.versionSpec());
          }
          if (Boolean.FALSE.equals(ans.codeFromNotation())) {
            groupNeedsCm = true;
            if (ans.codeMapping() != null) {
              groupCm = ans.codeMapping();
              recordCodeMapping(codeMappingsById, ans.codeMapping());
            }
          }
          if (op instanceof CodedOperand.BranchOperand brOp) {
            if (brOp.constraint().maxDepth() > 0) {
              flags[1] = true;
              diagnostics.add(FhirExchangeDiagnostic.warning("droppedMaxDepth", pa.pointer() + "/maxDepth",
                  "Branch maxDepth=" + brOp.constraint().maxDepth()
                      + " has no portable FHIR filter equivalent and was omitted."));
            }
            if (filters == null) filters = JSON.createArrayNode();
            ObjectNode f = filters.addObject();
            f.put("property", "concept");
            f.put("op", toFhirOperator(brOp.constraint().effectiveOperator()));
            f.put("value", Objects.requireNonNull(ans.code(), "code"));
          }
        }
      }

      if (!groupFailed) {
        if (groupSystem != null) {
          group.put("system", groupSystem);
          if (groupVer != null) {
            group.put("version", groupVer);
          }
        }
        if (filters != null) {
          group.set("filter", filters);
        }
        if (valueSets != null) {
          group.set("valueSet", valueSets);
        }
        if (systemAtom != null && systemAns != null && groupSystem != null) {
          evaluatePinPrecision(systemAtom, systemAns, groupSystem, groupVer, groupNeedsCm, groupCm,
              probeAnswers, options, group, losses, codeMappingsById, flags);
        }
        if (options.includePinExtensions() && singleRef != null && valueSets != null && valueSets.size() == 1) {
          addCedarReferenceExtension(group, singleRef);
        }
        targetArray.add(group);
      }
      i++;
    }
  }

  private static void evaluatePinPrecision(
      PlannedAtom atom,
      FhirCodeSystemResolver.CedarToFhirAnswer ans,
      String canonicalSystem,
      @Nullable String exportedVer,
      boolean derivedCodeMapping,
      @Nullable JsonNode cm,
      Map<String, FhirCodeSystemResolver.FhirToCedarAnswer> probeAnswers,
      ExportOptions options,
      ObjectNode group,
      List<PinPrecisionLoss> losses,
      Map<String, JsonNode> codeMappingsById,
      boolean[] flags)
  {
    VersionSpec pin = atom.versionSpec();
    boolean missingPublisherVer = false;
    boolean ambiguousPublisherVer = false;

    if (pin != null) {
      if (exportedVer == null) {
        missingPublisherVer = true;
        flags[0] = true;
        losses.add(new PinPrecisionLoss(
            atom.pointer(), atom.sourceSystem(), atom.sourceAcronym(), canonicalSystem,
            pin.id(), pin.declaredVersion().orElse(null),
            PinPrecisionLoss.Reason.MISSING_PUBLISHER_VERSION,
            "Pinned snapshot '" + pin.id() + "' has no publisher version; plain FHIR omits compose.include.version."));
      } else {
        FhirCodeSystemResolver.FhirToCedarAnswer probe = probeAnswers.get(probeKey(canonicalSystem, exportedVer));
        if (probe != null && (Boolean.TRUE.equals(probe.versionAmbiguous())
            || (probe.version() != null && !pin.id().equals(probe.version().id())))) {
          ambiguousPublisherVer = true;
          flags[0] = true;
          losses.add(new PinPrecisionLoss(
              atom.pointer(), atom.sourceSystem(), atom.sourceAcronym(), canonicalSystem,
              pin.id(), exportedVer,
              PinPrecisionLoss.Reason.AMBIGUOUS_PUBLISHER_VERSION,
              "Publisher version '" + exportedVer + "' matches multiple held snapshots; plain FHIR loses exact snapshot precision."));
        }
      }
    }

    if (derivedCodeMapping) {
      flags[0] = true;
      losses.add(new PinPrecisionLoss(
          atom.pointer(), atom.sourceSystem(), atom.sourceAcronym(), canonicalSystem,
          pin != null ? pin.id() : null, exportedVer,
          PinPrecisionLoss.Reason.DERIVED_CODE_MAPPING,
          "Codes were derived rather than read from captured notations; accompany FHIR ValueSet with codeMapping for exact round-trip."));
      if (cm != null) {
        recordCodeMapping(codeMappingsById, cm);
      }
    }

    if (ans.codeMapping() != null && (ambiguousPublisherVer || missingPublisherVer || derivedCodeMapping)) {
      cm = ans.codeMapping();
      recordCodeMapping(codeMappingsById, ans.codeMapping());
    }

    if (!options.includePinExtensions()) {
      if (missingPublisherVer || ambiguousPublisherVer) {
        flags[1] = true;
        losses.add(new PinPrecisionLoss(
            atom.pointer(), atom.sourceSystem(), atom.sourceAcronym(), canonicalSystem,
            pin != null ? pin.id() : null, exportedVer,
            PinPrecisionLoss.Reason.PIN_DROPPED_WITHOUT_EXTENSION,
            "Strict plain FHIR export omitted cedar-source-pin; re-importing will lose the exact snapshot pin."));
      }
      return;
    }

    if (pin != null || derivedCodeMapping) {
      addCedarSourcePinExtension(group, atom, pin,
          (ambiguousPublisherVer || missingPublisherVer || derivedCodeMapping) && options.embedCodeMapping() ? cm : null);
    }
  }

  private static void addCedarSourcePinExtension(
      ObjectNode group,
      PlannedAtom atom,
      @Nullable VersionSpec pin,
      @Nullable JsonNode embeddedCodeMapping)
  {
    ArrayNode exts = group.has("extension") && group.get("extension").isArray()
        ? (ArrayNode) group.get("extension") : group.putArray("extension");
    ObjectNode ext = exts.addObject();
    ext.put("url", FhirCodeSystemResolver.CEDAR_SOURCE_PIN_EXTENSION_URL);
    ArrayNode subs = ext.putArray("extension");
    if (atom.sourceSystem() != null) {
      subs.addObject().put("url", "sourceSystem").put("valueCode", atom.sourceSystem());
    }
    if (atom.sourceAcronym() != null) {
      subs.addObject().put("url", "sourceAcronym").put("valueCode", atom.sourceAcronym());
    }
    if (atom.sourceIri() != null) {
      subs.addObject().put("url", "sourceIri").put("valueUri", atom.sourceIri());
    }
    if (pin != null) {
      subs.addObject().put("url", "versionId").put("valueString", pin.id());
      pin.effectiveDate().ifPresent(d -> subs.addObject().put("url", "effectiveDate").put("valueString", d));
      pin.declaredVersion().ifPresent(d -> subs.addObject().put("url", "declaredVersion").put("valueString", d));
    }
    if (embeddedCodeMapping != null) {
      if (embeddedCodeMapping.isObject() && embeddedCodeMapping.hasNonNull("id")) {
        subs.addObject().put("url", "codeMappingId").put("valueString", embeddedCodeMapping.get("id").asText());
      }
      subs.addObject().put("url", "codeMapping").put("valueString", embeddedCodeMapping.toString());
    }
  }

  private static void addCedarReferenceExtension(ObjectNode group, ValueConstraintReference ref)
  {
    ArrayNode exts = group.has("extension") && group.get("extension").isArray()
        ? (ArrayNode) group.get("extension") : group.putArray("extension");
    ObjectNode ext = exts.addObject();
    ext.put("url", FhirCodeSystemResolver.CEDAR_REFERENCE_EXTENSION_URL);
    ArrayNode subs = ext.putArray("extension");
    subs.addObject().put("url", "id").put("valueUri", ref.id().toString());
    subs.addObject().put("url", "version").put("valueString", ref.version().toString());
  }

  private static boolean checkExportAnswer(
      FhirCodeSystemResolver.CedarToFhirAnswer ans,
      String pointer,
      boolean requiresCode,
      List<FhirExchangeDiagnostic> diagnostics)
  {
    if (!"resolved".equals(ans.status()) || ans.canonicalSystem() == null) {
      String code = ans.reason() != null ? ans.reason() : ans.status();
      String detail = ans.detail() != null ? ans.detail() : ("Could not map CEDAR source to FHIR: " + ans.status());
      diagnostics.add(FhirExchangeDiagnostic.error(code, pointer, detail));
      return false;
    }
    if (requiresCode && (ans.code() == null || ans.code().isBlank())) {
      diagnostics.add(FhirExchangeDiagnostic.error("termCodeUnmapped", pointer,
          "Could not derive a FHIR code for term in " + ans.canonicalSystem() + "."));
      return false;
    }
    return true;
  }

  private static @Nullable String selectExportedFhirVersion(
      String canonicalSystem, @Nullable String resolverFhirVersion, VersionSpec pin)
  {
    String decl = pin.declaredVersion().orElse(null);
    if (decl != null && !decl.isBlank()) {
      if ("http://loinc.org".equals(canonicalSystem)) {
        return FixtureFhirCodeSystemResolver.normalizeLoinc(decl);
      }
      if (resolverFhirVersion != null && !resolverFhirVersion.isBlank()
          && decl.contains(resolverFhirVersion) && !decl.equals(resolverFhirVersion)) {
        return resolverFhirVersion;
      }
      return decl;
    }
    return resolverFhirVersion != null && !resolverFhirVersion.isBlank() ? resolverFhirVersion : null;
  }

  private static String toFhirOperator(BranchOperator op)
  {
    return switch (op) {
      case IS_A -> "is-a";
      case DESCENDANT_OF -> "descendent-of";
      case DESCENDANT_LEAF -> "descendent-leaf";
    };
  }

  private static @Nullable String selectUrl(ValueConstraintArtifact artifact)
  {
    if (artifact.identifier().isPresent()) {
      String id = artifact.identifier().get().trim();
      try {
        URI u = new URI(id);
        if (u.isAbsolute()) return id;
      } catch (URISyntaxException ignored) {
        // Fall through to jsonLdId
      }
    }
    return artifact.jsonLdId().map(URI::toString).orElse(null);
  }

  private static @Nullable String sanitizeMachineName(String title)
  {
    StringBuilder sb = new StringBuilder();
    boolean capNext = true;
    for (int i = 0; i < title.length() && sb.length() < 255; i++) {
      char c = title.charAt(i);
      if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_') {
        if (sb.isEmpty() && !((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z'))) {
          sb.append('V');
        }
        sb.append(capNext && c >= 'a' && c <= 'z' ? Character.toUpperCase(c) : c);
        capNext = false;
      } else {
        capNext = true;
      }
    }
    return sb.isEmpty() ? null : sb.toString();
  }

  private static String classGroupKey(String system, @Nullable String version, @Nullable VersionSpec pin)
  {
    return system + "\u0000" + (version == null ? "" : version) + "\u0000" + (pin == null ? "" : pin.id());
  }

  private static String probeKey(String system, String version)
  {
    return system + "\u0000" + version;
  }

  private static void recordCodeMapping(Map<String, JsonNode> map, JsonNode cm)
  {
    String id = cm.isObject() && cm.hasNonNull("id") ? cm.get("id").asText() : cm.toString();
    map.putIfAbsent(id, cm.deepCopy());
  }

  private static boolean hasError(List<FhirExchangeDiagnostic> diagnostics)
  {
    return diagnostics.stream().anyMatch(d -> d.severity() == FhirExchangeDiagnostic.Severity.ERROR);
  }
}
