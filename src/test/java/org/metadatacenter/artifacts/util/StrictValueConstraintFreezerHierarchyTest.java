package org.metadatacenter.artifacts.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Freeze-on-publish of a standalone coded definition that states a branch's hierarchy operator or the inactive-term
 * flag. Both survive publication unchanged, a publication may not change either, and a malformed or misplaced one
 * is refused before anything is pinned.
 */
class StrictValueConstraintFreezerHierarchyTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final VersionSpec CL_V = new VersionSpec("a".repeat(64), Optional.of("2026-07-01"),
    Optional.of("2026-07-01"));
  private static final ControlledTermVersionFreezer.VersionResolver RESOLVER =
    new ControlledTermVersionFreezer.VersionResolver()
    {
      @Override public Optional<VersionSpec> currentVersionByAcronym(String acronym)
      {
        return "CL".equals(acronym) ? Optional.of(CL_V) : Optional.empty();
      }

      @Override public Optional<VersionSpec> currentVersionByClassUri(URI classUri) { return Optional.empty(); }

      @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String vsCollection)
      {
        return Optional.empty();
      }
    };
  private static final StrictValueConstraintFreezer.PinVerifier PINS = (system, acronym, id) -> true;

  @Test
  void freezingPinsTheBranchAndKeepsItsOperatorAndTheFlag()
  {
    for (String operator : List.of("is-a", "descendant-of", "descendant-leaf")) {
      ObjectNode draft = codedDraft(branch().put("operator", operator));
      rules(draft).put("includeInactive", true);

      StrictValueConstraintFreezer.freeze(draft, RESOLVER, PINS);

      ObjectNode frozen = (ObjectNode)draft.at("/_valueConstraints/values/0");
      assertEquals(CL_V.id(), frozen.at("/version/id").asText(), operator);
      assertEquals(operator, frozen.get("operator").asText());
      assertTrue(rules(draft).get("includeInactive").booleanValue());
    }
  }

  @Test
  void anExplicitFalseFlagIsAcceptedAndKept()
  {
    ObjectNode draft = codedDraft(branch());
    rules(draft).put("includeInactive", false);
    StrictValueConstraintFreezer.freeze(draft, RESOLVER, PINS);
    assertFalse(rules(draft).get("includeInactive").booleanValue());
  }

  @Test
  void aPublicationKeepsTheOperatorAndTheFlagAndMayNotChangeThem()
  {
    ObjectNode draft = codedDraft(branch().put("operator", "descendant-of"));
    rules(draft).put("includeInactive", true);
    ObjectNode frozen = draft.deepCopy();
    StrictValueConstraintFreezer.freeze(frozen, RESOLVER, PINS);
    ObjectNode candidate = publish(frozen);
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));

    List<Consumer<ObjectNode>> alterations = List.of(
      doc -> rules(doc).remove("includeInactive"),
      doc -> rules(doc).put("includeInactive", false),
      doc -> rules(doc).put("includeInactive", "true"),
      doc -> entry(doc).remove("operator"),
      doc -> entry(doc).put("operator", "descendant-leaf"),
      doc -> entry(doc).put("operator", "child-of"));
    for (Consumer<ObjectNode> alteration : alterations) {
      ObjectNode altered = candidate.deepCopy();
      alteration.accept(altered);
      assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, altered), altered::toString);
    }
  }

  @Test
  void aPublicationOfAMalformedDraftIsRefused()
  {
    ObjectNode goodOperator = codedDraft(branch().put("operator", "descendant-of"));
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(goodOperator, pinnedPublication(goodOperator)));
    ObjectNode badOperator = codedDraft(branch().put("operator", "descendent-of"));
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(badOperator, pinnedPublication(badOperator)));
    ObjectNode classOperator = codedDraft(classOperand().put("operator", "is-a"));
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(classOperator, publish(classOperator)));

    ObjectNode badFlag = codedDraft(branch());
    rules(badFlag).put("includeInactive", 1);
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(badFlag, pinnedPublication(badFlag)));

    ObjectNode literal = stringDraft();
    rules(literal).put("includeInactive", false);
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(literal, publish(literal)));
  }

  @Test
  void freezingRefusesAMalformedOrMisplacedOperatorAndLeavesTheDraftUnchanged()
  {
    List<Consumer<ObjectNode>> refused = List.of(
      b -> b.put("operator", "child-of"),
      b -> b.put("operator", "descendent-of"),
      b -> b.put("operator", "descendent-leaf"),
      b -> b.put("operator", ""),
      b -> b.put("operator", 1),
      b -> b.putNull("operator"),
      b -> b.putArray("operator").add("is-a"));
    for (Consumer<ObjectNode> operator : refused) {
      ObjectNode branch = branch();
      operator.accept(branch);
      ObjectNode draft = codedDraft(branch(), branch);
      ObjectNode before = draft.deepCopy();
      assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(draft, RESOLVER, PINS),
        branch::toString);
      assertEquals(before, draft, "a refused freeze pins nothing");
    }

    ObjectNode onClass = codedDraft(classOperand().put("operator", "is-a"));
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(onClass, RESOLVER, PINS));
  }

  @Test
  void freezingRefusesANonBooleanFlag()
  {
    for (Consumer<ObjectNode> flag : List.<Consumer<ObjectNode>>of(
      r -> r.put("includeInactive", "true"), r -> r.put("includeInactive", 1), r -> r.putNull("includeInactive"))) {
      ObjectNode draft = codedDraft(branch());
      flag.accept(rules(draft));
      ObjectNode before = draft.deepCopy();
      assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(draft, RESOLVER, PINS));
      assertEquals(before, draft);
    }
  }

  @Test
  void freezingRefusesTheFlagOnADatatypeWithoutCodedValues()
  {
    for (String datatype : List.of("xsd:string", "xsd:decimal", "xsd:date", "xsd:duration", "xsd:boolean")) {
      for (boolean value : List.of(true, false)) {
        ObjectNode draft = envelope();
        draft.putObject("_valueConstraints").put("datatype", datatype).put("includeInactive", value);
        assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(draft, RESOLVER, PINS),
          datatype);
      }
    }
  }

  // ---- Fixtures ----

  private static ObjectNode envelope()
  {
    ObjectNode doc = MAPPER.createObjectNode();
    doc.put("@id", "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000071");
    doc.put("@type", ValueConstraintModel.JSON_LD_TYPE_IRI);
    doc.putObject("@context").put("schema", "http://schema.org/");
    doc.put("schema:name", "Epithelial cell types");
    doc.put("schema:description", "Standalone value constraint fixture");
    doc.put("pav:createdOn", "2026-12-01T10:00:00-08:00");
    doc.put("pav:createdBy", "https://metadatacenter.org/users/creator");
    doc.putNull("pav:lastUpdatedOn");
    doc.putNull("oslc:modifiedBy");
    doc.put("pav:version", "0.0.1");
    doc.put("bibo:status", "bibo:draft");
    doc.put("schema:schemaVersion", "1.7.0");
    return doc;
  }

  private static ObjectNode codedDraft(ObjectNode... operands)
  {
    ObjectNode doc = envelope();
    ArrayNode values = doc.putObject("_valueConstraints").put("datatype", "iri").putArray("values");
    for (ObjectNode operand : operands)
      values.add(operand);
    return doc;
  }

  private static ObjectNode stringDraft()
  {
    ObjectNode doc = envelope();
    doc.putObject("_valueConstraints").put("datatype", "xsd:string").put("maxLength", 16);
    return doc;
  }

  private static ObjectNode branch()
  {
    ObjectNode branch = MAPPER.createObjectNode();
    branch.put("type", "branch");
    branch.put("sourceAcronym", "CL");
    branch.put("sourceName", "Cell Ontology");
    branch.put("termBaseIri", "http://purl.obolibrary.org/obo/CL_0000066");
    branch.put("termBaseLabel", "epithelial cell");
    branch.put("termMaxDepth", 0);
    return branch;
  }

  private static ObjectNode classOperand()
  {
    ObjectNode cls = MAPPER.createObjectNode();
    cls.put("type", "class");
    cls.put("sourceAcronym", "CL");
    cls.put("termIri", "http://purl.obolibrary.org/obo/CL_0000540");
    cls.put("termType", "class");
    cls.put("termLabel", "neuron");
    return cls;
  }

  private static ObjectNode rules(ObjectNode doc)
  {
    return (ObjectNode)doc.get("_valueConstraints");
  }

  private static ObjectNode entry(ObjectNode doc)
  {
    return (ObjectNode)doc.at("/_valueConstraints/values/0");
  }

  /** The draft published with its first entry pinned by hand, so no check of the freezer's own runs first. */
  private static ObjectNode pinnedPublication(ObjectNode draft)
  {
    ObjectNode published = publish(draft);
    entry(published).putObject("version").put("id", CL_V.id());
    return published;
  }

  private static ObjectNode publish(ObjectNode draft)
  {
    ObjectNode published = draft.deepCopy();
    published.put("bibo:status", "bibo:published");
    published.put("pav:version", "1.0.0");
    published.put("pav:lastUpdatedOn", "2026-12-15T12:00:00-08:00");
    published.put("oslc:modifiedBy", "https://metadatacenter.org/users/publisher");
    return published;
  }
}
