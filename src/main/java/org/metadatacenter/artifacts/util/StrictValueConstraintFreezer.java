package org.metadatacenter.artifacts.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.XsdDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;
import org.metadatacenter.model.ModelNodeNames;
import org.metadatacenter.model.validation.TextPolicy;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * Strict freeze-on-publish for standalone {@code ValueConstraint} JSON documents.
 *
 * <p>Unlike {@link TemplateVersionFreezer} (which walks field and template JSON),
 * this freezer operates exclusively on standalone value-constraint JSON ({@code _valueConstraints}
 * with {@code datatype}, typed {@code values} operands and optional {@code exclude} operands) and
 * enforces strict publication reproducibility:
 * <ul>
 *   <li>Every unpinned {@code ontology} and {@code branch} operand is resolved
 *       and pinned to its current release triple, whether it appears in {@code values}, in
 *       {@code exclude} or among an {@code intersection}'s {@code of} operands.</li>
 *   <li>A {@code reference} operand already names one immutable published revision by its
 *       {@code id} and {@code version}, so it is checked for that shape and left unchanged. Whether
 *       the revision exists, is published and forms no cycle is for the caller's lifecycle to
 *       establish.</li>
 *   <li>An {@code intersection} lists at least two operands, none of them an intersection.</li>
 *   <li>An {@code ontology} operand states no per-source {@code exclusions}; {@code exclude}
 *       replaces them on a standalone definition.</li>
 *   <li>Every pre-existing pin is preserved and verified via {@code pinExists(sourceAcronym, versionId)}.</li>
 *   <li>Explicit {@code class} operands without a pin are preserved as-is; if pinned, their pin is
 *       verified.</li>
 *   <li>A coded definition may state a Boolean {@code includeInactive}, and a {@code branch}
 *       operand may state an {@code operator} of {@code is-a}, {@code descendant-of} or
 *       {@code descendant-leaf}. Both are preserved unchanged. Any other value, an {@code operator}
 *       on another operand, or {@code includeInactive} on a non-IRI datatype is refused.</li>
 *   <li>Unsupported source systems, unknown operand types, nested intersections, malformed
 *       references, malformed pins, and unresolvable releases fail atomically with
 *       {@link IllegalStateException}, leaving {@code document} untouched.</li>
 * </ul>
 */
public final class StrictValueConstraintFreezer {

  private static final String AT_TYPE = "@type";
  private static final String BIBO_STATUS = "bibo:status";
  private static final String PAV_VERSION = "pav:version";
  private static final String PAV_LAST_UPDATED_ON = "pav:lastUpdatedOn";
  private static final String OSLC_MODIFIED_BY = "oslc:modifiedBy";
  private static final String VALUE_CONSTRAINTS = "_valueConstraints";

  private static final String VALUES = "values";
  private static final String EXCLUDE = "exclude";
  private static final String TYPE = "type";
  private static final String SOURCE_ACRONYM = "sourceAcronym";
  private static final String SOURCE_SYSTEM = "sourceSystem";
  private static final String VERSION = "version";
  private static final String VERSION_ID = "id";
  private static final String VERSION_EFFECTIVE_DATE = "effectiveDate";
  private static final String VERSION_DECLARED_VERSION = "declaredVersion";
  private static final String LATEST = "latest";
  private static final String INCLUDE_INACTIVE = ModelNodeNames.VALUE_CONSTRAINTS_INCLUDE_INACTIVE;
  private static final String OPERATOR = ModelNodeNames.VALUE_CONSTRAINTS_OPERATOR;

  private static final String TYPE_ONTOLOGY = ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_ONTOLOGY;
  private static final String TYPE_BRANCH = ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_BRANCH;
  private static final String TYPE_CLASS = ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_CLASS;
  private static final String TYPE_REFERENCE = ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_REFERENCE;
  private static final String TYPE_INTERSECTION = ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_INTERSECTION;
  private static final String OF = ModelNodeNames.VALUE_CONSTRAINTS_OF;
  private static final String RESOLVED = ModelNodeNames.VALUE_CONSTRAINTS_RESOLVED;
  private static final String EXCLUSIONS = ModelNodeNames.VALUE_CONSTRAINTS_EXCLUSIONS;
  private static final Set<String> REFERENCE_KEYS = Set.of(TYPE, ValueConstraintModel.REFERENCE_ID,
      ValueConstraintModel.REFERENCE_VERSION);
  private static final Set<String> INTERSECTION_KEYS = Set.of(TYPE, OF);

  private static final String DEFAULT_SOURCE_SYSTEM = "bioportal";

  /**
   * Verifies that a pre-existing pin exists for a {@code (sourceSystem, sourceAcronym, versionId)} triple.
   */
  @FunctionalInterface
  public interface PinVerifier {
    boolean exists(String sourceSystem, String sourceAcronym, String versionId);
  }

  private record SourceKey(String sourceSystem, String acronym) {}

  private static final Set<String> VERSION_KEYS = Set.of(
      VERSION_ID, VERSION_EFFECTIVE_DATE, VERSION_DECLARED_VERSION);

  private static final Set<String> MUTABLE_PUBLICATION_KEYS = Set.of(
      BIBO_STATUS, PAV_VERSION, PAV_LAST_UPDATED_ON, OSLC_MODIFIED_BY, VALUE_CONSTRAINTS);

  private record PlannedPin(ObjectNode entry, java.util.Optional<ObjectNode> versionNode) {
    void apply() {
      if (versionNode.isPresent()) entry.set(VERSION, versionNode.get());
      else {
        entry.remove(VERSION);
        entry.put(SOURCE_SYSTEM, ControlledTermVersionFreezer.CURRENT_SOURCE);
      }
    }
  }

  private StrictValueConstraintFreezer() {}

  /**
   * Strictly freezes a standalone value-constraint JSON document in place using a BioPortal-only
   * pin verifier (legacy callers that verify pins by acronym alone).
   */
  public static void freeze(ObjectNode document,
                            ControlledTermVersionFreezer.VersionResolver resolver,
                            BiPredicate<String, String> pinExists) {
    Objects.requireNonNull(pinExists, "pinExists");
    freezeInternal(document, resolver, (sourceSystem, acronym, versionId) -> pinExists.test(acronym, versionId), true);
  }

  /**
   * Strictly freezes a standalone value-constraint JSON document in place across any locally
   * resolvable source system.
   *
   * <p>All operands are validated, verified, and resolved before any mutation is applied so that
   * any failure leaves {@code document} completely unchanged.
   *
   * @param document  the standalone value-constraint JSON document
   * @param resolver  resolves unpinned {@code (sourceSystem, sourceAcronym)} sources to their current {@link VersionSpec}
   * @param pinExists verifies pre-existing pins, receiving {@code (sourceSystem, sourceAcronym, versionId)}
   * @throws IllegalStateException if any operand is unsupported, malformed, unresolvable, or fails
   *                               pin verification
   */
  public static void freeze(ObjectNode document,
                            ControlledTermVersionFreezer.VersionResolver resolver,
                            PinVerifier pinExists) {
    freezeInternal(document, resolver, pinExists, false);
  }

  private static void freezeInternal(ObjectNode document,
                                     ControlledTermVersionFreezer.VersionResolver resolver,
                                     PinVerifier pinExists,
                                     boolean bioPortalOnly) {
    Objects.requireNonNull(document, "document");
    Objects.requireNonNull(resolver, "resolver");
    Objects.requireNonNull(pinExists, "pinExists");

    if (!hasValidTypeIfPresent(document)) {
      throw new IllegalStateException(
          "Document @type must be " + ValueConstraintModel.JSON_LD_TYPE_IRI);
    }

    JsonNode vcNode = document.get(VALUE_CONSTRAINTS);
    if (vcNode == null || !vcNode.isObject()) {
      throw new IllegalStateException("Standalone value constraint requires a _valueConstraints object");
    }
    ObjectNode vc = (ObjectNode) vcNode;

    String datatype = requireNonBlankText(vc, ValueConstraintModel.DATATYPE, "/_valueConstraints");

    if (isBooleanDatatype(datatype)) {
      if (vc.size() != 1) throw new IllegalStateException("A Boolean definition states only its datatype");
      return;
    }
    if (isLiteralDatatype(datatype)) {
      for (String coded : List.of(VALUES, EXCLUDE)) {
        if (vc.has(coded)) {
          throw new IllegalStateException(
              "Non-IRI datatype '" + datatype + "' must not contain '" + coded + "'");
        }
      }
      if (vc.has(INCLUDE_INACTIVE)) {
        throw new IllegalStateException(
            "Non-IRI datatype '" + datatype + "' must not contain '" + INCLUDE_INACTIVE + "'");
      }
      return;
    }

    if (!ValueConstraintModel.IRI_DATATYPE.equals(datatype)) {
      throw new IllegalStateException("Unsupported value-constraint datatype '" + datatype + "'");
    }
    if (!hasValidIncludeInactive(vc)) {
      throw new IllegalStateException(
          "'" + INCLUDE_INACTIVE + "' must be a Boolean at /_valueConstraints/" + INCLUDE_INACTIVE);
    }

    JsonNode valuesNode = vc.get(VALUES);
    if (valuesNode == null || !valuesNode.isArray() || valuesNode.isEmpty()) {
      throw new IllegalStateException("Coded value constraint requires a non-empty 'values' array");
    }

    JsonNode excludeNode = vc.get(EXCLUDE);
    if (excludeNode != null && (!excludeNode.isArray() || excludeNode.isEmpty())) {
      throw new IllegalStateException(
          "'exclude' must be a non-empty array of operands at /_valueConstraints/exclude");
    }

    List<PlannedPin> plannedPins = new ArrayList<>();
    // A refresh may activate during publication. Repeated branches of the same source must
    // all see the first release resolved for this document, wherever they appear.
    var ontologies = new java.util.HashMap<SourceKey, Optional<VersionSpec>>();
    OperandPlanner planner = new OperandPlanner(
        key -> ontologies.computeIfAbsent(key, k -> resolver.currentVersionByAcronym(k.sourceSystem(), k.acronym())),
        pinExists, bioPortalOnly, plannedPins, resolver);
    planner.planOperands((ArrayNode) valuesNode, "/_valueConstraints/values");
    if (excludeNode != null) {
      planner.planOperands((ArrayNode) excludeNode, "/_valueConstraints/exclude");
    }

    // Commit phase: all checks and resolutions succeeded; apply pins atomically.
    for (PlannedPin pin : plannedPins) {
      pin.apply();
    }
  }

  /** Validates operands and plans their pins, without changing the document. */
  private record OperandPlanner(java.util.function.Function<SourceKey, Optional<VersionSpec>> current,
                                PinVerifier pinExists, boolean bioPortalOnly, List<PlannedPin> plannedPins,
                                ControlledTermVersionFreezer.VersionResolver resolver) {

    void planOperands(ArrayNode operands, String prefix) {
      for (int i = 0; i < operands.size(); i++) {
        String entryPath = prefix + "/" + i;
        ObjectNode entry = requireOperandObject(operands.get(i), entryPath);
        String operandType = requireNonBlankText(entry, TYPE, entryPath);
        if (TYPE_INTERSECTION.equals(operandType)) {
          planIntersection(entry, entryPath);
        } else {
          planAtom(entry, operandType, entryPath);
        }
      }
    }

    private void planIntersection(ObjectNode intersection, String path) {
      if (!hasOnlyKeys(intersection, INTERSECTION_KEYS)) {
        throw new IllegalStateException("An intersection at " + path + " states only its type and 'of'");
      }
      JsonNode of = intersection.get(OF);
      if (of == null || !of.isArray() || of.size() < 2) {
        throw new IllegalStateException("An intersection at " + path + " lists at least two operands under 'of'");
      }
      for (int j = 0; j < of.size(); j++) {
        String atomPath = path + "/" + OF + "/" + j;
        ObjectNode atom = requireOperandObject(of.get(j), atomPath);
        String atomType = requireNonBlankText(atom, TYPE, atomPath);
        if (TYPE_INTERSECTION.equals(atomType)) {
          throw new IllegalStateException("Unsupported nested intersection at " + atomPath);
        }
        planAtom(atom, atomType, atomPath);
      }
    }

    private void planAtom(ObjectNode entry, String operandType, String entryPath) {
      if (TYPE_REFERENCE.equals(operandType)) {
        requireValidReference(entry, entryPath);
        return;
      }
      validateSourceSystemSyntax(entry, entryPath);
      if (!hasValidOperator(entry, operandType)) {
        throw new IllegalStateException("Invalid '" + OPERATOR + "' at " + entryPath + "/" + OPERATOR
            + "; only a branch states one, as is-a, descendant-of or descendant-leaf");
      }
      if (entry.has(EXCLUSIONS)) {
        throw new IllegalStateException("Per-source '" + EXCLUSIONS + "' at " + entryPath + "/" + EXCLUSIONS
            + " are not part of a standalone definition; state the operands to remove under 'exclude'");
      }
      if (TYPE_ONTOLOGY.equals(operandType) || TYPE_BRANCH.equals(operandType) || TYPE_CLASS.equals(operandType)) {
        String system = normalizedSourceSystem(entry);
        String acronym = entry.path(SOURCE_ACRONYM).asText("");
        if (isUnpinned(entry.get(VERSION)) && !bioPortalOnly
            && ControlledTermVersionFreezer.reviewedSource(system, acronym)
            && resolver.servesUnversioned(system, acronym)) {
          if (entry.has("sourceIri")) throw new IllegalStateException("Unverified source identity at " + entryPath);
          TemplateVersionFreezer.requireSupportedOperator(entry, acronym);
          plannedPins.add(new PlannedPin(entry, Optional.empty()));
          return;
        }
        if (ControlledTermVersionFreezer.CURRENT_SOURCE.equals(system))
          throw new IllegalStateException("Cannot confirm unversioned source at " + entryPath);
      }
      switch (operandType) {
        case TYPE_ONTOLOGY, TYPE_BRANCH ->
            planFreezeOrVerify(entry, operandType, entryPath, true, bioPortalOnly, current, pinExists, plannedPins);
        case TYPE_CLASS ->
            planFreezeOrVerify(entry, operandType, entryPath, false, bioPortalOnly,
                ignored -> Optional.empty(), pinExists, plannedPins);
        default -> throw new IllegalStateException(
            "Unsupported coded operand type '" + operandType + "' at " + entryPath);
      }
    }
  }

  private static ObjectNode requireOperandObject(@Nullable JsonNode rawEntry, String entryPath) {
    if (rawEntry == null || !rawEntry.isObject()) {
      throw new IllegalStateException("Coded operand at " + entryPath + " must be an object");
    }
    return (ObjectNode) rawEntry;
  }

  /**
   * A reference names one published revision exactly: its type, an absolute value-constraint IRI
   * and a full version, and nothing else. Resolved rules belong to a bound field's snapshot.
   */
  private static void requireValidReference(ObjectNode reference, String path) {
    if (reference.has(RESOLVED)) {
      throw new IllegalStateException("A definition's reference at " + path
          + " states no resolved rules; only a bound field's snapshot carries them");
    }
    if (!isValidReference(reference)) {
      throw new IllegalStateException("Malformed reference at " + path
          + "; a reference states exactly a value-constraint id and a version such as 1.2.2");
    }
  }

  private static boolean isValidReference(ObjectNode reference) {
    if (!hasOnlyKeys(reference, REFERENCE_KEYS)) {
      return false;
    }
    JsonNode id = reference.get(ValueConstraintModel.REFERENCE_ID);
    JsonNode version = reference.get(ValueConstraintModel.REFERENCE_VERSION);
    if (id == null || !id.isTextual() || version == null || !version.isTextual()
        || !Version.isValidVersion(version.asText())) {
      return false;
    }
    try {
      return ValueConstraintReference.isValueConstraintIri(new java.net.URI(id.asText()));
    } catch (java.net.URISyntaxException e) {
      return false;
    }
  }

  private static boolean hasOnlyKeys(ObjectNode node, Set<String> allowed) {
    Iterator<String> names = node.fieldNames();
    while (names.hasNext()) {
      if (!allowed.contains(names.next())) {
        return false;
      }
    }
    return true;
  }

  /**
   * Returns {@code true} if {@code candidate} is a valid frozen publication of {@code currentDraft},
   * meaning all immutable document contents match except:
   * <ul>
   *   <li>publication lifecycle ({@code bibo:status} transitioning from {@code bibo:draft} to
   *       {@code bibo:published}, and {@code pav:version} set to a valid version),</li>
   *   <li>last-modified provenance ({@code pav:lastUpdatedOn} and {@code oslc:modifiedBy}), and</li>
   *   <li>permitted new version pins added to previously unpinned {@code ontology} and {@code branch}
   *       operands, in {@code values}, {@code exclude} and every intersection (with all such operands
   *       pinned in {@code candidate} and all pre-existing pins unchanged). References are
   *       unchanged.</li>
   * </ul>
   */
  public static boolean isFrozenPublication(@Nullable JsonNode currentDraft,
                                            @Nullable JsonNode candidate) {
    if (currentDraft == null || candidate == null
        || !currentDraft.isObject() || !candidate.isObject()) {
      return false;
    }
    ObjectNode draftObj = (ObjectNode) currentDraft;
    ObjectNode candidateObj = (ObjectNode) candidate;

    if (!hasValidTypeIfPresent(draftObj) || !hasValidTypeIfPresent(candidateObj)) {
      return false;
    }

    // Publication lifecycle: must transition from draft to published with a valid candidate version.
    if (!isTextEqual(draftObj.get(BIBO_STATUS), Status.DRAFT.getText())
        || !isTextEqual(candidateObj.get(BIBO_STATUS), Status.PUBLISHED.getText())) {
      return false;
    }
    if (!isValidCandidateVersion(candidateObj.get(PAV_VERSION))
        || !isValidOptionalDraftVersion(draftObj.get(PAV_VERSION))) {
      return false;
    }

    // Last-modified provenance may change, but if present must be null or a string.
    if (!isNullOrTextualIfPresent(candidateObj, PAV_LAST_UPDATED_ON)
        || !isNullOrTextualIfPresent(candidateObj, OSLC_MODIFIED_BY)) {
      return false;
    }

    // Every other top-level key must match identically.
    if (!equalExceptKeys(draftObj, candidateObj, MUTABLE_PUBLICATION_KEYS)) {
      return false;
    }

    return isFrozenValueConstraints(draftObj.get(VALUE_CONSTRAINTS),
        candidateObj.get(VALUE_CONSTRAINTS));
  }

  private static void planFreezeOrVerify(
      ObjectNode entry,
      String operandType,
      String entryPath,
      boolean mustPin,
      boolean bioPortalOnly,
      java.util.function.Function<SourceKey, Optional<VersionSpec>> resolverFn,
      PinVerifier pinExists,
      List<PlannedPin> plannedPins) {
    JsonNode versionNode = entry.get(VERSION);
    if (isUnpinned(versionNode)) {
      if (!mustPin) {
        // Explicit class term without a pin: preserve untouched.
        return;
      }
      if (bioPortalOnly) {
        requireBioPortalSourceSystem(entry, entryPath);
      }
      String sourceSystem = normalizedSourceSystem(entry);
      String acronym = requireNonBlankText(entry, SOURCE_ACRONYM, entryPath);
      VersionSpec resolved = resolverFn.apply(new SourceKey(sourceSystem, acronym))
          .orElseThrow(() -> new IllegalStateException(
              "Unable to resolve current version for " + operandType + " '" + sourceSystem + ":" + acronym
                  + "' at " + entryPath));
      ObjectNode pin = versionNode(entry, resolved);
      if (!isValidNewPin(pin)) {
        throw new IllegalStateException(
            "Invalid release metadata for " + operandType + " '" + acronym + "' at " + entryPath);
      }
      plannedPins.add(new PlannedPin(entry, Optional.of(pin)));
      return;
    }

    // Pre-existing pin: validate shape, source system, and verify via predicate.
    String versionId = requireValidExistingPinId(versionNode, entryPath);
    if (bioPortalOnly) {
      requireBioPortalSourceSystem(entry, entryPath);
    }
    String sourceSystem = normalizedSourceSystem(entry);
    String acronym = requireNonBlankText(entry, SOURCE_ACRONYM, entryPath);
    if (!pinExists.exists(sourceSystem, acronym, versionId)) {
      throw new IllegalStateException(
          "Pinned version '" + versionId + "' for " + operandType + " '" + sourceSystem + ":" + acronym
              + "' at " + entryPath + " does not exist");
    }
  }

  private static boolean isFrozenValueConstraints(@Nullable JsonNode draftVcNode,
                                                  @Nullable JsonNode candidateVcNode) {
    if (draftVcNode == null || candidateVcNode == null
        || !draftVcNode.isObject() || !candidateVcNode.isObject()) {
      return false;
    }
    ObjectNode draftVc = (ObjectNode) draftVcNode;
    ObjectNode candidateVc = (ObjectNode) candidateVcNode;

    Optional<String> datatypeOpt = nonBlankText(draftVc, ValueConstraintModel.DATATYPE);
    if (datatypeOpt.isEmpty()
        || !isTextEqual(candidateVc.get(ValueConstraintModel.DATATYPE), datatypeOpt.get())) {
      return false;
    }
    String datatype = datatypeOpt.get();

    if (isBooleanDatatype(datatype))
      return draftVc.size() == 1 && draftVc.equals(candidateVc);
    if (isLiteralDatatype(datatype)) {
      return !draftVc.has(VALUES) && !candidateVc.has(VALUES)
          && !draftVc.has(EXCLUDE) && !candidateVc.has(EXCLUDE)
          && !draftVc.has(INCLUDE_INACTIVE) && !candidateVc.has(INCLUDE_INACTIVE)
          && draftVc.equals(candidateVc);
    }

    if (!ValueConstraintModel.IRI_DATATYPE.equals(datatype)) {
      return false;
    }
    if (!hasValidIncludeInactive(draftVc) || !hasValidIncludeInactive(candidateVc)) {
      return false;
    }

    if (!equalExceptKeys(draftVc, candidateVc, Set.of(VALUES, EXCLUDE))) {
      return false;
    }

    // Match the ontology resolver cache in freeze. Existing pins remain independent.
    var ontologyPins = new java.util.HashMap<SourceKey, JsonNode>();
    if (!isFrozenOperandList(draftVc.get(VALUES), candidateVc.get(VALUES), ontologyPins)) {
      return false;
    }
    JsonNode draftExclude = draftVc.get(EXCLUDE);
    JsonNode candidateExclude = candidateVc.get(EXCLUDE);
    if (draftExclude == null || candidateExclude == null) {
      return draftExclude == null && candidateExclude == null;
    }
    return isFrozenOperandList(draftExclude, candidateExclude, ontologyPins);
  }

  private static boolean isFrozenOperandList(@Nullable JsonNode draftNode, @Nullable JsonNode candidateNode,
                                             java.util.Map<SourceKey, JsonNode> ontologyPins) {
    if (draftNode == null || candidateNode == null || !draftNode.isArray() || !candidateNode.isArray()
        || draftNode.isEmpty() || draftNode.size() != candidateNode.size()) {
      return false;
    }
    for (int i = 0; i < draftNode.size(); i++) {
      JsonNode draftEntryNode = draftNode.get(i);
      JsonNode candidateEntryNode = candidateNode.get(i);
      if (draftEntryNode == null || candidateEntryNode == null
          || !draftEntryNode.isObject() || !candidateEntryNode.isObject()) {
        return false;
      }
      ObjectNode draft = (ObjectNode) draftEntryNode;
      ObjectNode candidate = (ObjectNode) candidateEntryNode;
      if (TYPE_INTERSECTION.equals(nonBlankText(draft, TYPE).orElse(""))) {
        if (!isFrozenIntersection(draft, candidate, ontologyPins)) {
          return false;
        }
      } else if (!isFrozenAtom(draft, candidate, ontologyPins)) {
        return false;
      }
    }
    return true;
  }

  private static boolean isFrozenIntersection(ObjectNode draft, ObjectNode candidate,
                                              java.util.Map<SourceKey, JsonNode> ontologyPins) {
    if (!hasOnlyKeys(draft, INTERSECTION_KEYS) || !equalExceptKeys(draft, candidate, Set.of(OF))) {
      return false;
    }
    JsonNode draftOf = draft.get(OF);
    JsonNode candidateOf = candidate.get(OF);
    if (draftOf == null || candidateOf == null || !draftOf.isArray() || !candidateOf.isArray()
        || draftOf.size() < 2 || draftOf.size() != candidateOf.size()) {
      return false;
    }
    for (int j = 0; j < draftOf.size(); j++) {
      JsonNode draftAtom = draftOf.get(j);
      JsonNode candidateAtom = candidateOf.get(j);
      if (draftAtom == null || candidateAtom == null || !draftAtom.isObject() || !candidateAtom.isObject()
          || TYPE_INTERSECTION.equals(draftAtom.path(TYPE).asText())
          || !isFrozenAtom((ObjectNode) draftAtom, (ObjectNode) candidateAtom, ontologyPins)) {
        return false;
      }
    }
    return true;
  }

  private static boolean isFrozenAtom(ObjectNode draft, ObjectNode candidate,
                                      java.util.Map<SourceKey, JsonNode> ontologyPins) {
    if (TYPE_REFERENCE.equals(nonBlankText(draft, TYPE).orElse(""))) {
      return isValidReference(draft) && draft.equals(candidate);
    }
    if (draft.has(EXCLUSIONS) || !isFrozenOperand(draft, candidate)) {
      return false;
    }
    if (isUnpinned(draft.get(VERSION)) && !isUnpinned(candidate.get(VERSION))) {
      JsonNode pin = candidate.path(VERSION);
      SourceKey key = new SourceKey(normalizedSourceSystem(draft), draft.path(SOURCE_ACRONYM).asText());
      JsonNode prior = ontologyPins.putIfAbsent(key, pin);
      return prior == null || prior.equals(pin);
    }
    return true;
  }

  private static boolean isFrozenOperand(ObjectNode draftEntry, ObjectNode candidateEntry) {
    if (ControlledTermVersionFreezer.CURRENT_SOURCE.equals(normalizedSourceSystem(candidateEntry))) {
      return hasValidSourceSystemSyntax(draftEntry)
          && ControlledTermVersionFreezer.reviewedSource(normalizedSourceSystem(draftEntry),
              draftEntry.path(SOURCE_ACRONYM).asText(""))
          && Set.of(TYPE_CLASS, TYPE_ONTOLOGY, TYPE_BRANCH).contains(draftEntry.path(TYPE).asText(""))
          && hasValidOperator(draftEntry, draftEntry.path(TYPE).asText(""))
          && !draftEntry.has("sourceIri") && isUnpinned(draftEntry.get(VERSION))
          && !candidateEntry.has(VERSION)
          && ControlledTermVersionFreezer.CURRENT_SOURCE.equals(candidateEntry.path(SOURCE_SYSTEM).asText())
          && equalExceptKeys(draftEntry, candidateEntry, Set.of(VERSION, SOURCE_SYSTEM));
    }
    if (ControlledTermVersionFreezer.CURRENT_SOURCE.equals(normalizedSourceSystem(draftEntry))) return false;
    if (!equalExceptKeys(draftEntry, candidateEntry, Set.of(VERSION))) {
      return false;
    }

    Optional<String> typeOpt = nonBlankText(draftEntry, TYPE);
    if (typeOpt.isEmpty()) {
      return false;
    }
    String operandType = typeOpt.get();
    if (!hasValidSourceSystemSyntax(draftEntry) || !hasValidOperator(draftEntry, operandType)) {
      return false;
    }

    JsonNode draftVersion = draftEntry.get(VERSION);
    JsonNode candidateVersion = candidateEntry.get(VERSION);

    switch (operandType) {
      case TYPE_ONTOLOGY, TYPE_BRANCH -> {
        if (nonBlankText(draftEntry, SOURCE_ACRONYM).isEmpty()) {
          return false;
        }
        if (isUnpinned(draftVersion)) {
          return isValidNewPin(candidateVersion);
        }
        return isValidExistingPin(draftVersion) && Objects.equals(draftVersion, candidateVersion);
      }
      case TYPE_CLASS -> {
        if (isUnpinned(draftVersion)) {
          return Objects.equals(draftVersion, candidateVersion);
        }
        if (nonBlankText(draftEntry, SOURCE_ACRONYM).isEmpty()) {
          return false;
        }
        return isValidExistingPin(draftVersion) && Objects.equals(draftVersion, candidateVersion);
      }
      default -> {
        return false;
      }
    }
  }

  private static boolean equalExceptKeys(ObjectNode left, ObjectNode right, Set<String> ignoredKeys) {
    Iterator<String> leftNames = left.fieldNames();
    while (leftNames.hasNext()) {
      String key = leftNames.next();
      if (ignoredKeys.contains(key)) {
        continue;
      }
      if (!right.has(key) || !Objects.equals(left.get(key), right.get(key))) {
        return false;
      }
    }
    Iterator<String> rightNames = right.fieldNames();
    while (rightNames.hasNext()) {
      String key = rightNames.next();
      if (ignoredKeys.contains(key)) {
        continue;
      }
      if (!left.has(key)) {
        return false;
      }
    }
    return true;
  }

  /** An absent flag means false. A present one must be a Boolean. */
  private static boolean hasValidIncludeInactive(ObjectNode vc) {
    JsonNode flag = vc.get(INCLUDE_INACTIVE);
    return flag == null || flag.isBoolean();
  }

  /** Only a branch states an operator, and an absent one means is-a. A present one must be a defined token. */
  private static boolean hasValidOperator(ObjectNode entry, String operandType) {
    JsonNode operator = entry.get(OPERATOR);
    if (operator == null) {
      return true;
    }
    return TYPE_BRANCH.equals(operandType) && operator.isTextual()
        && ModelNodeNames.VALUE_CONSTRAINTS_OPERATORS.contains(operator.asText());
  }

  private static boolean hasValidTypeIfPresent(ObjectNode document) {
    JsonNode type = document.get(AT_TYPE);
    if (type == null) {
      return true;
    }
    if (type.isTextual()) {
      return ValueConstraintModel.JSON_LD_TYPE_IRI.equals(type.asText());
    }
    if (type.isArray() && type.size() == 1) {
      JsonNode first = type.get(0);
      return first != null && first.isTextual()
          && ValueConstraintModel.JSON_LD_TYPE_IRI.equals(first.asText());
    }
    return false;
  }

  private static boolean isBooleanDatatype(String datatype) {
    return XsdDatatype.BOOLEAN.getText().equals(datatype) || XsdDatatype.BOOLEAN.toUri().toString().equals(datatype);
  }

  private static boolean isDurationDatatype(String datatype) {
    return XsdDatatype.DURATION.getText().equals(datatype) || XsdDatatype.DURATION.toUri().toString().equals(datatype);
  }

  private static boolean isLiteralDatatype(String datatype) {
    if (ValueConstraintModel.STRING_DATATYPE.equals(datatype)) {
      return true;
    }
    for (XsdNumericDatatype numeric : XsdNumericDatatype.values()) {
      if (numeric.getText().equals(datatype)) {
        return true;
      }
    }
    if (isDurationDatatype(datatype)) return true;
    // A temporal rule names no terminology either, so it has nothing to freeze.
    for (XsdTemporalDatatype temporal : XsdTemporalDatatype.values()) {
      if (temporal.getText().equals(datatype)) {
        return true;
      }
    }
    return false;
  }

  private static boolean isUnpinned(@Nullable JsonNode version) {
    return version == null || version.isNull()
        || (version.isTextual() && LATEST.equalsIgnoreCase(version.asText()));
  }

  private static String requireValidExistingPinId(@Nullable JsonNode version, String entryPath) {
    if (version == null || !isValidExistingPin(version)) {
      throw new IllegalStateException(
          "Malformed version pin at " + entryPath + "/version");
    }
    JsonNode idNode = version.get(VERSION_ID);
    if (idNode == null || !idNode.isTextual()) {
      throw new IllegalStateException(
          "Malformed version pin at " + entryPath + "/version");
    }
    return idNode.asText();
  }

  private static boolean isValidExistingPin(@Nullable JsonNode version) {
    return isValidPinObject(version, true);
  }

  private static boolean isValidNewPin(@Nullable JsonNode version) {
    return isValidPinObject(version, false);
  }

  private static boolean isValidPinObject(@Nullable JsonNode version, boolean allowNullOptionalFields) {
    if (version == null || !version.isObject()) {
      return false;
    }
    ObjectNode obj = (ObjectNode) version;
    Iterator<String> names = obj.fieldNames();
    while (names.hasNext()) {
      if (!VERSION_KEYS.contains(names.next())) {
        return false;
      }
    }
    if (nonBlankText(obj, VERSION_ID).isEmpty()) {
      return false;
    }
    return isValidOptionalVersionField(obj.get(VERSION_EFFECTIVE_DATE), allowNullOptionalFields)
        && isValidOptionalVersionField(obj.get(VERSION_DECLARED_VERSION), allowNullOptionalFields);
  }

  private static boolean isValidOptionalVersionField(@Nullable JsonNode node, boolean allowNull) {
    if (node == null) {
      return true;
    }
    if (node.isNull()) {
      return allowNull;
    }
    return node.isTextual() && !TextPolicy.isBlank(node.asText());
  }

  private static void validateSourceSystemSyntax(ObjectNode entry, String entryPath) {
    if (!hasValidSourceSystemSyntax(entry)) {
      throw new IllegalStateException(
          "Invalid sourceSystem at " + entryPath + "/" + SOURCE_SYSTEM);
    }
  }

  private static boolean hasValidSourceSystemSyntax(ObjectNode entry) {
    JsonNode node = entry.get(SOURCE_SYSTEM);
    if (node == null) {
      return true;
    }
    return node.isTextual() && !TextPolicy.isBlank(node.asText());
  }

  private static String normalizedSourceSystem(ObjectNode entry) {
    JsonNode node = entry.get(SOURCE_SYSTEM);
    if (node == null || !node.isTextual() || TextPolicy.isBlank(node.asText())) {
      return DEFAULT_SOURCE_SYSTEM;
    }
    return node.asText().trim().toLowerCase(java.util.Locale.ROOT);
  }

  private static void requireBioPortalSourceSystem(ObjectNode entry, String entryPath) {
    JsonNode node = entry.get(SOURCE_SYSTEM);
    if (node != null && (!node.isTextual() || !DEFAULT_SOURCE_SYSTEM.equalsIgnoreCase(node.asText()))) {
      throw new IllegalStateException(
          "Unsupported sourceSystem '" + node.asText() + "' at " + entryPath + "/" + SOURCE_SYSTEM);
    }
  }

  private static ObjectNode versionNode(ObjectNode parent, VersionSpec spec) {
    ObjectNode version = parent.objectNode();
    version.put(VERSION_ID, spec.id());
    spec.effectiveDate().ifPresent(d -> version.put(VERSION_EFFECTIVE_DATE, d));
    spec.declaredVersion().ifPresent(d -> version.put(VERSION_DECLARED_VERSION, d));
    return version;
  }

  private static String requireNonBlankText(ObjectNode node, String field, String path) {
    return nonBlankText(node, field).orElseThrow(() ->
        new IllegalStateException("Missing or blank '" + field + "' at " + path));
  }

  private static Optional<String> nonBlankText(ObjectNode node, String field) {
    JsonNode value = node.get(field);
    return value != null && value.isTextual() && !TextPolicy.isBlank(value.asText())
        ? Optional.of(value.asText())
        : Optional.empty();
  }

  private static boolean isTextEqual(@Nullable JsonNode node, String expected) {
    return node != null && node.isTextual() && expected.equals(node.asText());
  }

  private static boolean isValidCandidateVersion(@Nullable JsonNode node) {
    return node != null && node.isTextual() && Version.isValidVersion(node.asText());
  }

  private static boolean isValidOptionalDraftVersion(@Nullable JsonNode node) {
    return node == null || node.isNull()
        || (node.isTextual() && Version.isValidVersion(node.asText()));
  }

  private static boolean isNullOrTextualIfPresent(ObjectNode node, String key) {
    JsonNode value = node.get(key);
    return value == null || value.isNull() || value.isTextual();
  }
}
