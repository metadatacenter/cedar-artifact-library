package org.metadatacenter.artifacts.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Documents that {@link StrictValueConstraintFreezer#freeze} must refuse without mutation, and candidates that
 * {@link StrictValueConstraintFreezer#isFrozenPublication} must not accept as a frozen publication.
 */
class StrictValueConstraintFreezerRefusalTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final String CL_RELEASE = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
  private static final String TERM = "http://purl.obolibrary.org/obo/CL_0000066";

  private static final ControlledTermVersionFreezer.VersionResolver CL_ONLY =
      new ControlledTermVersionFreezer.VersionResolver() {
        @Override public Optional<VersionSpec> currentVersionByAcronym(String acronym) {
          return "CL".equals(acronym)
              ? Optional.of(new VersionSpec(CL_RELEASE, Optional.of("2026-07-01"), Optional.empty()))
              : Optional.empty();
        }
        @Override public Optional<VersionSpec> currentVersionByClassUri(URI classUri) {
          return Optional.empty();
        }
        @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String collection) {
          return Optional.empty();
        }
      };

  private static ObjectNode envelope() {
    ObjectNode doc = MAPPER.createObjectNode();
    doc.put("@id", "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000003");
    doc.put("@type", ValueConstraintModel.JSON_LD_TYPE_IRI);
    doc.put("schema:name", "Epithelial cell types");
    doc.putNull("pav:lastUpdatedOn");
    doc.putNull("oslc:modifiedBy");
    doc.put("pav:version", "0.0.1");
    doc.put("bibo:status", "bibo:draft");
    doc.put("schema:schemaVersion", "1.7.0");
    return doc;
  }

  private static ObjectNode codedDraft(ObjectNode... operands) {
    ObjectNode doc = envelope();
    ObjectNode vc = doc.putObject("_valueConstraints");
    vc.put("datatype", "iri");
    ArrayNode values = vc.putArray("values");
    for (ObjectNode operand : operands) {
      values.add(operand);
    }
    return doc;
  }

  private static ObjectNode stringDraft() {
    ObjectNode doc = envelope();
    doc.putObject("_valueConstraints").put("datatype", "xsd:string").put("minLength", 6);
    return doc;
  }

  private static ObjectNode operand(String type, @Nullable String acronym, @Nullable String sourceSystem) {
    ObjectNode operand = MAPPER.createObjectNode();
    operand.put("type", type);
    if (acronym != null) {
      operand.put("sourceAcronym", acronym);
    }
    if (sourceSystem != null) {
      operand.put("sourceSystem", sourceSystem);
    }
    operand.put(type.equals("class") ? "termIri" : "termBaseIri", TERM);
    return operand;
  }

  private static ObjectNode branch() {
    return operand("branch", "CL", "bioportal");
  }

  private static ObjectNode pinned(ObjectNode operand, String id) {
    operand.putObject("version").put("id", id);
    return operand;
  }

  private static ObjectNode published(ObjectNode draft) {
    ObjectNode candidate = draft.deepCopy();
    candidate.put("bibo:status", "bibo:published");
    candidate.put("pav:version", "1.0.0");
    candidate.put("pav:lastUpdatedOn", "2026-12-15T12:00:00-08:00");
    candidate.put("oslc:modifiedBy", "https://metadatacenter.org/users/publisher");
    return candidate;
  }

  private static ObjectNode rules(ObjectNode doc) {
    return (ObjectNode) doc.get("_valueConstraints");
  }

  private static ArrayNode values(ObjectNode doc) {
    return (ArrayNode) rules(doc).get("values");
  }

  private static ObjectNode entry(ObjectNode doc, int index) {
    return (ObjectNode) values(doc).get(index);
  }

  private static ObjectNode version(ObjectNode operand) {
    return (ObjectNode) operand.get("version");
  }

  private static void assertRefusedUntouched(ObjectNode doc) {
    ObjectNode before = doc.deepCopy();
    assertThrows(IllegalStateException.class,
        () -> StrictValueConstraintFreezer.freeze(doc, CL_ONLY, (a, v) -> true));
    assertEquals(before, doc);
  }

  /** Whether a pinned-branch draft, altered by {@code change}, accepts its otherwise unchanged publication. */
  private static boolean acceptsPublicationOf(Consumer<ObjectNode> change) {
    ObjectNode draft = codedDraft(pinned(branch(), "existing-pin"));
    change.accept(draft);
    return StrictValueConstraintFreezer.isFrozenPublication(draft, published(draft));
  }

  // --- freeze ---

  @Test void substitutesTheCurrentReleaseWhenTypeIsAbsentOrASingletonArray() {
    ObjectNode untyped = codedDraft(branch());
    untyped.remove("@type");
    ObjectNode singleton = codedDraft(branch());
    singleton.putArray("@type").add(ValueConstraintModel.JSON_LD_TYPE_IRI);

    for (ObjectNode doc : List.of(untyped, singleton)) {
      StrictValueConstraintFreezer.freeze(doc, CL_ONLY, (a, v) -> false);
      assertEquals(CL_RELEASE, entry(doc, 0).at("/version/id").asText());
    }
  }

  @Test void refusesOtherDocumentTypes() {
    List<Consumer<ObjectNode>> types = List.of(
        d -> d.putArray("@type").add(ValueConstraintModel.JSON_LD_TYPE_IRI).add(ValueConstraintModel.JSON_LD_TYPE_IRI),
        d -> d.putArray("@type").add("https://schema.metadatacenter.org/core/TemplateField"),
        d -> d.putArray("@type").add(5),
        d -> d.put("@type", 5));
    for (Consumer<ObjectNode> type : types) {
      ObjectNode doc = codedDraft(branch());
      type.accept(doc);
      assertRefusedUntouched(doc);
    }
  }

  @Test void refusesMalformedRulesAndOperandsWithoutMutation() {
    List<Consumer<ObjectNode>> malformed = List.of(
        d -> d.remove("_valueConstraints"),
        d -> d.put("_valueConstraints", "iri"),
        d -> rules(d).remove("datatype"),
        d -> rules(d).put("datatype", "xsd:anyURI"),
        d -> values(d).add(TERM),
        d -> entry(d, 0).remove("sourceAcronym"));
    for (Consumer<ObjectNode> change : malformed) {
      ObjectNode doc = codedDraft(branch());
      change.accept(doc);
      assertRefusedUntouched(doc);
    }
  }

  @Test void refusesAMalformedSourceSystemEvenOnAnUnpinnedClass() {
    assertRefusedUntouched(codedDraft(branch(), operand("class", "CL", "  ")));
    ObjectNode numericSystem = operand("class", "CL", null);
    numericSystem.put("sourceSystem", 7);
    assertRefusedUntouched(codedDraft(numericSystem));
  }

  @Test void verifiesAnExistingPinWhoseOptionalFieldsAreNullAndPublishesItUnchanged() {
    ObjectNode pin = pinned(operand("ontology", "DOID", null), "doid-pin");
    version(pin).putNull("effectiveDate").putNull("declaredVersion");
    ObjectNode draft = codedDraft(pin);

    ObjectNode candidate = published(draft);
    List<String> verified = new ArrayList<>();
    StrictValueConstraintFreezer.freeze(candidate, CL_ONLY, (a, v) -> verified.add(a + ":" + v));

    assertEquals(List.of("DOID:doid-pin"), verified);
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));
  }

  // --- isFrozenPublication: envelope ---

  @Test void rejectsNonObjectDocuments() {
    ObjectNode draft = stringDraft();
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(TextNode.valueOf("draft"), published(draft)));
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, MAPPER.createArrayNode()));
  }

  @Test void allowsAnAbsentOrNullDraftVersionButNotAMalformedOne() {
    List<Consumer<ObjectNode>> accepted = List.of(d -> d.remove("pav:version"), d -> d.putNull("pav:version"));
    List<Consumer<ObjectNode>> rejected = List.of(d -> d.put("pav:version", "draft"), d -> d.put("pav:version", 1));
    ObjectNode candidate = published(stringDraft());
    for (Consumer<ObjectNode> change : accepted) {
      ObjectNode draft = stringDraft();
      change.accept(draft);
      assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));
    }
    for (Consumer<ObjectNode> change : rejected) {
      ObjectNode draft = stringDraft();
      change.accept(draft);
      assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));
    }
  }

  @Test void allowsAbsentOrNullProvenanceButNotStructuredProvenance() {
    ObjectNode draft = stringDraft();
    ObjectNode sparse = published(draft);
    sparse.remove("pav:lastUpdatedOn");
    sparse.putNull("oslc:modifiedBy");
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, sparse));

    ObjectNode numericModifier = published(draft);
    numericModifier.put("oslc:modifiedBy", 42);
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, numericModifier));

    ObjectNode structuredDate = published(draft);
    structuredDate.putObject("pav:lastUpdatedOn").put("@value", "2026-12-15");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, structuredDate));
  }

  // --- isFrozenPublication: rules ---

  @Test void acceptsAnExcludeThatThePublicationLeavesUnchanged() {
    ObjectNode draft = codedDraft(branch());
    rules(draft).putArray("exclude").add(operand("class", "CL", "bioportal"));
    ObjectNode candidate = published(draft);
    pinned(entry(candidate, 0), CL_RELEASE);
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));

    ObjectNode dropped = candidate.deepCopy();
    rules(dropped).remove("exclude");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, dropped));

    ObjectNode added = candidate.deepCopy();
    ((ArrayNode) rules(added).get("exclude")).add(pinned(operand("class", "CL", "bioportal"), "class-pin"));
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, added));

    ObjectNode emptied = draft.deepCopy();
    rules(emptied).putArray("exclude");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(emptied, published(emptied)));
  }

  @Test void rejectsRulesAndOperandsThatCannotBeComparedSoundly() {
    assertTrue(acceptsPublicationOf(d -> {}));
    List<Consumer<ObjectNode>> unsound = List.of(
        d -> d.remove("_valueConstraints"),
        d -> d.put("_valueConstraints", "iri"),
        d -> rules(d).remove("datatype"),
        d -> rules(d).put("datatype", "xsd:anyURI"),
        d -> rules(d).remove("values"),
        d -> rules(d).putArray("values"),
        d -> rules(d).putArray("values").add(TERM),
        d -> entry(d, 0).remove("type"),
        d -> entry(d, 0).put("type", "future"),
        d -> entry(d, 0).remove("sourceAcronym"),
        d -> entry(d, 0).put("sourceSystem", " "));
    for (Consumer<ObjectNode> change : unsound) {
      assertFalse(acceptsPublicationOf(change));
    }
  }

  @Test void rejectsACandidateThatChangesRulesOrAddsAnOperand() {
    ObjectNode draft = codedDraft(pinned(branch(), "existing-pin"));

    ObjectNode changedRule = published(draft);
    rules(changedRule).put("requiredValue", true);
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, changedRule));

    ObjectNode extraOperand = published(draft);
    values(extraOperand).add(pinned(operand("ontology", "DOID", null), "doid-pin"));
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, extraOperand));
  }

  // --- isFrozenPublication: operands ---

  @Test void rejectsANewPinWithAbsentOrMalformedOptionalFields() {
    List<Consumer<ObjectNode>> malformed = List.of(
        v -> v.putNull("effectiveDate"),
        v -> v.put("declaredVersion", " "),
        v -> v.put("effectiveDate", 20260701));
    for (Consumer<ObjectNode> change : malformed) {
      ObjectNode draft = codedDraft(branch());
      ObjectNode candidate = published(draft);
      change.accept(version(pinned(entry(candidate, 0), CL_RELEASE)));
      assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));
    }
  }

  @Test void acceptsAnUnchangedValidClassPinAndRejectsEveryOtherClassPin() {
    ObjectNode pinnedClass = codedDraft(pinned(operand("class", "CL", "bioportal"), "class-pin"));
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(pinnedClass, published(pinnedClass)));

    ObjectNode repinned = published(pinnedClass);
    pinned(entry(repinned, 0), "other-pin");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(pinnedClass, repinned));

    ObjectNode extraKeyPin = pinned(operand("class", "CL", null), "class-pin");
    version(extraKeyPin).put("source", "bioportal");
    List<ObjectNode> invalid = List.of(
        pinned(operand("class", "CL", "   "), "class-pin"),
        pinned(operand("class", null, "bioportal"), "class-pin"),
        extraKeyPin,
        operand("class", "CL", "  "));
    for (ObjectNode cls : invalid) {
      ObjectNode draft = codedDraft(cls);
      assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, published(draft)));
    }
  }

  @Test void aPublicationCannotResolveOneOntologyToTwoDifferentReleases() {
    ObjectNode draft = codedDraft(branch(), operand("ontology", "CL", "bioportal"));
    ObjectNode candidate = published(draft);
    ArrayNode values = (ArrayNode) rules(candidate).get("values");
    pinned((ObjectNode) values.get(0), CL_RELEASE);
    pinned((ObjectNode) values.get(1), "other");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));
    pinned((ObjectNode) values.get(1), CL_RELEASE);
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));

    // An explicit user pin is independent of the release resolved for an unpinned operand.
    draft = codedDraft(branch(), pinned(branch(), "earlier"));
    candidate = published(draft);
    values = (ArrayNode) rules(candidate).get("values");
    pinned((ObjectNode) values.get(0), CL_RELEASE);
    pinned((ObjectNode) values.get(1), "earlier");
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));

    // A valueSet operand is not supported on standalone value constraints.
    ObjectNode vsDraft = codedDraft(operand("valueSet", "CL", "bioportal"));
    ObjectNode vsCandidate = published(vsDraft);
    pinned((ObjectNode) rules(vsCandidate).get("values").get(0), CL_RELEASE);
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(vsDraft, vsCandidate));
  }

  @Test void malformedReleaseMetadataCannotLeaveAPartiallyFrozenDocument() {
    for (VersionSpec invalid : List.of(
        new VersionSpec("other", Optional.of(" "), Optional.empty()),
        new VersionSpec("other", Optional.empty(), Optional.of("")))) {
      var resolver = new ControlledTermVersionFreezer.VersionResolver() {
        @Override public Optional<VersionSpec> currentVersionByAcronym(String acronym) {
          return "CL".equals(acronym) ? CL_ONLY.currentVersionByAcronym(acronym) : Optional.of(invalid);
        }
        @Override public Optional<VersionSpec> currentVersionByClassUri(URI uri) { return Optional.empty(); }
        @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String name) { return Optional.empty(); }
      };
      ObjectNode draft = codedDraft(branch(), operand("ontology", "DOID", "bioportal"));
      ObjectNode before = draft.deepCopy();
      assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(draft, resolver, (a, v) -> true));
      assertEquals(before, draft);
    }
  }
}
