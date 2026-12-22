package org.metadatacenter.artifacts.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Freezing a composed coded definition: every unpinned ontology and branch, in {@code values}, in each intersection
 * and in {@code exclude}, is pinned together or not at all; references are checked for shape and left unchanged.
 */
class StrictValueConstraintFreezerCompositionTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static final String PREFIX = "https://repo.metadatacenter.org/value-constraints/";
  private static final String APPROVED_ID = PREFIX + "10000000-0000-4000-8000-000000000004";
  private static final String WITHDRAWN_ID = PREFIX + "10000000-0000-4000-8000-000000000005";

  private static final VersionSpec CL_V =
    new VersionSpec("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", Optional.of("2026-07-01"),
      Optional.of("2026-07-01"));
  private static final VersionSpec DOID_V =
    new VersionSpec("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb", Optional.of("2026-08-01"),
      Optional.empty());

  private static ControlledTermVersionFreezer.VersionResolver resolverOf(Map<String, VersionSpec> acronyms)
  {
    return new ControlledTermVersionFreezer.VersionResolver()
    {
      @Override public Optional<VersionSpec> currentVersionByAcronym(String acronym)
      {
        return Optional.ofNullable(acronyms.get(acronym));
      }

      @Override public Optional<VersionSpec> currentVersionByClassUri(URI classUri)
      {
        return Optional.empty();
      }

      @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String collection)
      {
        return Optional.empty();
      }
    };
  }

  private static final ControlledTermVersionFreezer.VersionResolver EVERY_SOURCE =
    resolverOf(Map.of("CL", CL_V, "DOID", DOID_V));

  private static ObjectNode branch()
  {
    ObjectNode branch = MAPPER.createObjectNode();
    branch.put("type", "branch");
    branch.put("sourceAcronym", "CL");
    branch.put("sourceName", "Cell Ontology");
    branch.put("sourceSystem", "bioportal");
    branch.put("termBaseIri", "http://purl.obolibrary.org/obo/CL_0000066");
    branch.put("termBaseLabel", "epithelial cell");
    branch.put("termMaxDepth", 0);
    return branch;
  }

  private static ObjectNode ontology(String acronym)
  {
    ObjectNode ontology = MAPPER.createObjectNode();
    ontology.put("type", "ontology");
    ontology.put("sourceAcronym", acronym);
    ontology.put("sourceName", "Synthetic ontology " + acronym);
    ontology.put("sourceSystem", "bioportal");
    return ontology;
  }

  private static ObjectNode neuron()
  {
    ObjectNode cls = MAPPER.createObjectNode();
    cls.put("type", "class");
    cls.put("sourceAcronym", "CL");
    cls.put("termIri", "http://purl.obolibrary.org/obo/CL_0000540");
    cls.put("termType", "class");
    cls.put("termLabel", "neuron");
    return cls;
  }

  private static ObjectNode reference(String id, String version)
  {
    ObjectNode reference = MAPPER.createObjectNode();
    reference.put("type", "reference");
    reference.put("id", id);
    reference.put("version", version);
    return reference;
  }

  private static ObjectNode intersection(ObjectNode... operands)
  {
    ObjectNode intersection = MAPPER.createObjectNode();
    intersection.put("type", "intersection");
    ArrayNode of = intersection.putArray("of");
    for (ObjectNode operand : operands)
      of.add(operand);
    return intersection;
  }

  private static ObjectNode pinned(ObjectNode operand, VersionSpec version)
  {
    ObjectNode pin = operand.putObject("version");
    pin.put("id", version.id());
    version.effectiveDate().ifPresent(date -> pin.put("effectiveDate", date));
    version.declaredVersion().ifPresent(declared -> pin.put("declaredVersion", declared));
    return operand;
  }

  private static ObjectNode envelope()
  {
    ObjectNode doc = MAPPER.createObjectNode();
    doc.put("@id", PREFIX + "10000000-0000-4000-8000-000000000010");
    doc.put("@type", ValueConstraintModel.JSON_LD_TYPE_IRI);
    doc.putObject("@context").put("schema", "http://schema.org/");
    doc.put("schema:name", "Approved epithelial cells and control");
    doc.put("schema:description", "Restrict the branch to approved identifiers and remove withdrawals.");
    doc.put("pav:createdOn", "2026-12-01T10:00:00-08:00");
    doc.put("pav:createdBy", "https://metadatacenter.org/users/creator");
    doc.putNull("pav:lastUpdatedOn");
    doc.putNull("oslc:modifiedBy");
    doc.put("pav:version", "0.0.1");
    doc.put("bibo:status", "bibo:draft");
    doc.put("schema:schemaVersion", "1.7.0");
    return doc;
  }

  /**
   * A composed draft: an intersection of an unpinned branch and a reference, an explicit class, and an exclusion of
   * an unpinned ontology and a second reference.
   */
  private static ObjectNode composedDraft()
  {
    ObjectNode doc = envelope();
    ObjectNode rules = doc.putObject("_valueConstraints");
    rules.put("datatype", "iri");
    rules.putArray("values").add(intersection(branch(), reference(APPROVED_ID, "2.0.0"))).add(neuron());
    rules.putArray("exclude").add(ontology("DOID")).add(reference(WITHDRAWN_ID, "1.1.0"));
    return doc;
  }

  private static ObjectNode rules(ObjectNode doc)
  {
    return (ObjectNode)doc.get("_valueConstraints");
  }

  private static ObjectNode at(ObjectNode doc, String pointer)
  {
    return (ObjectNode)doc.at("/_valueConstraints" + pointer);
  }

  private static ArrayNode array(ObjectNode doc, String pointer)
  {
    return (ArrayNode)doc.at("/_valueConstraints" + pointer);
  }

  private static ObjectNode published(ObjectNode draft)
  {
    ObjectNode published = draft.deepCopy();
    published.put("bibo:status", "bibo:published");
    published.put("pav:version", "1.0.0");
    published.put("pav:lastUpdatedOn", "2026-12-15T12:00:00-08:00");
    published.put("oslc:modifiedBy", "https://metadatacenter.org/users/publisher");
    return published;
  }

  private static void freeze(ObjectNode doc, ControlledTermVersionFreezer.VersionResolver resolver)
  {
    StrictValueConstraintFreezer.freeze(doc, resolver, (system, acronym, version) -> true);
  }

  // Freezing

  @Test
  void definitionReferencesExplainWhyAFieldSnapshotIsRejected()
  {
    ObjectNode draft = composedDraft();
    at(draft, "/exclude/1").putObject("resolved").putArray("values").add(neuron());
    var error = assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(draft,
        resolverOf(Map.of("CL", CL_V, "DOID", DOID_V)), (source, pin) -> true));
    assertTrue(error.getMessage().contains("bound field"), error.getMessage());
  }

  @Test
  void freezesEverySourceInsideIntersectionsAndExcludeAndLeavesReferences()
  {
    ObjectNode doc = composedDraft();
    ObjectNode draft = doc.deepCopy();

    freeze(doc, EVERY_SOURCE);

    assertEquals(CL_V.id(), doc.at("/_valueConstraints/values/0/of/0/version/id").asText());
    assertEquals("2026-07-01", doc.at("/_valueConstraints/values/0/of/0/version/declaredVersion").asText());
    assertEquals(DOID_V.id(), doc.at("/_valueConstraints/exclude/0/version/id").asText());
    assertEquals(reference(APPROVED_ID, "2.0.0"), at(doc, "/values/0/of/1"));
    assertEquals(reference(WITHDRAWN_ID, "1.1.0"), at(doc, "/exclude/1"));
    assertEquals(neuron(), at(doc, "/values/1"));

    // Apart from the pins, the frozen document is the draft.
    ObjectNode unpinned = doc.deepCopy();
    at(unpinned, "/values/0/of/0").remove("version");
    at(unpinned, "/exclude/0").remove("version");
    assertEquals(draft, unpinned);

    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, published(doc)));
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(doc, published(doc)));

    // Freezing a frozen document verifies its pins and changes nothing.
    ObjectNode frozen = doc.deepCopy();
    List<String> verified = new ArrayList<>();
    StrictValueConstraintFreezer.freeze(doc, resolverOf(Map.of()), (system, acronym, version) -> {
      verified.add(acronym + ":" + version);
      return true;
    });
    assertEquals(frozen, doc);
    assertEquals(List.of("CL:" + CL_V.id(), "DOID:" + DOID_V.id()), verified);
  }

  @Test
  void aSourceInValuesAndExcludeSharesOneRelease()
  {
    ObjectNode doc = composedDraft();
    ArrayNode exclude = (ArrayNode)rules(doc).get("exclude");
    exclude.set(0, ontology("CL"));
    List<String> lookups = new ArrayList<>();
    StrictValueConstraintFreezer.freeze(doc, new ControlledTermVersionFreezer.VersionResolver()
    {
      @Override public Optional<VersionSpec> currentVersionByAcronym(String acronym)
      {
        lookups.add(acronym);
        return Optional.of(lookups.size() == 1 ? CL_V : DOID_V);
      }

      @Override public Optional<VersionSpec> currentVersionByClassUri(URI classUri)
      {
        return Optional.empty();
      }

      @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String collection)
      {
        return Optional.empty();
      }
    }, (system, acronym, version) -> true);

    assertEquals(List.of("CL"), lookups);
    assertEquals(CL_V.id(), doc.at("/_valueConstraints/values/0/of/0/version/id").asText());
    assertEquals(CL_V.id(), doc.at("/_valueConstraints/exclude/0/version/id").asText());
  }

  @Test
  void anUnresolvableSourceAnywhereLeavesTheDocumentUnchanged()
  {
    for (Map<String, VersionSpec> partial : List.of(Map.of("CL", CL_V), Map.of("DOID", DOID_V))) {
      ObjectNode doc = composedDraft();
      ObjectNode before = doc.deepCopy();
      assertThrows(IllegalStateException.class, () -> freeze(doc, resolverOf(partial)));
      assertEquals(before, doc);
    }

    // A pin that fails verification in exclude stops the intersection's branch from being pinned.
    ObjectNode doc = composedDraft();
    pinned(at(doc, "/exclude/0"), DOID_V);
    ObjectNode before = doc.deepCopy();
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(doc, EVERY_SOURCE,
      (system, acronym, version) -> !acronym.equals("DOID")));
    assertEquals(before, doc);
  }

  // Refusals

  @Test
  void refusesAMalformedCompositionAndLeavesTheDocumentUnchanged()
  {
    List<Consumer<ObjectNode>> malformed = List.of(
      // Intersections are one level deep and combine at least two operands.
      d -> ((ArrayNode)at(d, "/values/0").get("of")).add(intersection(neuron(), branch())),
      d -> array(d, "/exclude").add(intersection(intersection(neuron(), branch()), neuron())),
      d -> ((ArrayNode)at(d, "/values/0").get("of")).remove(1),
      d -> at(d, "/values/0").put("of", "branch"),
      d -> at(d, "/values/0").put("termMaxDepth", 1),
      d -> at(d, "/values/0").remove("of"),
      // A reference identifies one published revision by its absolute IRI and exact version, and nothing else.
      d -> at(d, "/values/0/of/1").remove("version"),
      d -> at(d, "/values/0/of/1").put("version", "latest"),
      d -> at(d, "/exclude/1").put("version", "1.1"),
      d -> at(d, "/exclude/1").put("id", "https://repo.metadatacenter.org/templates/" + "x"),
      d -> at(d, "/exclude/1").put("id", "10000000-0000-4000-8000-000000000005"),
      d -> at(d, "/exclude/1").put("id", "https://example.org/invalid iri"),
      d -> at(d, "/exclude/1").put("label", "Withdrawn"),
      d -> at(d, "/exclude/1").putObject("resolved").putArray("values").add(neuron()),
      d -> at(d, "/values/0/of/1").put("id", 4),
      // Per-source exclusions are retired on a definition, wherever the source appears.
      d -> at(d, "/exclude/0").putArray("exclusions").add("http://purl.obolibrary.org/obo/DOID_4"),
      d -> at(d, "/values/0/of/0").putArray("exclusions").add("http://purl.obolibrary.org/obo/CL_1"),
      // An exclusion is a non-empty list of operands beside values.
      d -> rules(d).putArray("exclude"),
      d -> rules(d).put("exclude", "withdrawn"),
      d -> rules(d).remove("values"),
      d -> array(d, "/exclude").add(MAPPER.createObjectNode().put("type", "complement")),
      d -> array(d, "/exclude").add(MAPPER.createObjectNode().put("type", "valueSet")));
    for (int i = 0; i < malformed.size(); i++) {
      ObjectNode doc = composedDraft();
      malformed.get(i).accept(doc);
      ObjectNode before = doc.deepCopy();
      int index = i;
      assertThrows(IllegalStateException.class, () -> freeze(doc, EVERY_SOURCE), () -> "case " + index);
      assertEquals(before, doc, "case " + i);
    }
  }

  @Test
  void aLiteralDefinitionHasNoValuesOrExclude()
  {
    for (String key : List.of("values", "exclude")) {
      ObjectNode doc = envelope();
      ObjectNode rules = doc.putObject("_valueConstraints");
      rules.put("datatype", "xsd:string").put("minLength", 1);
      rules.putArray(key).add(neuron());
      ObjectNode before = doc.deepCopy();
      assertThrows(IllegalStateException.class, () -> freeze(doc, EVERY_SOURCE), key);
      assertEquals(before, doc);
      assertFalse(StrictValueConstraintFreezer.isFrozenPublication(doc, published(doc)), key);
    }
  }

  // Publication

  @Test
  void malformedRulesAndOperandsOnEitherSideAreRejectedWithoutThrowing()
  {
    ObjectNode draft = composedDraft();
    ObjectNode frozen = draft.deepCopy();
    freeze(frozen, EVERY_SOURCE);
    ObjectNode candidate = published(frozen);
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft.deepCopy().put("_valueConstraints", "invalid"),
      candidate));
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft,
      candidate.deepCopy().put("_valueConstraints", "invalid")));
    for (String key : List.of("/values", "/exclude")) {
      ObjectNode malformedDraft = draft.deepCopy();
      array(malformedDraft, key).set(0, MAPPER.nullNode());
      assertFalse(StrictValueConstraintFreezer.isFrozenPublication(malformedDraft, candidate), key);
      ObjectNode malformedCandidate = candidate.deepCopy();
      array(malformedCandidate, key).set(0, MAPPER.nullNode());
      assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, malformedCandidate), key);
    }
  }

  @Test
  void aPublicationMayOnlyAddPinsToAComposition()
  {
    ObjectNode draft = composedDraft();
    ObjectNode frozen = draft.deepCopy();
    freeze(frozen, EVERY_SOURCE);
    ObjectNode candidate = published(frozen);
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));

    List<Consumer<ObjectNode>> changed = List.of(
      // A reference is published exactly as the draft states it.
      c -> at(c, "/values/0/of/1").put("version", "2.1.0"),
      c -> at(c, "/exclude/1").put("id", APPROVED_ID),
      c -> at(c, "/exclude/1").putObject("resolved").putArray("values").add(neuron()),
      c -> array(c, "/exclude").add(reference(APPROVED_ID, "2.0.0")),
      c -> array(c, "/exclude").remove(1),
      // The structure of the composition is unchanged.
      c -> ((ArrayNode)at(c, "/values/0").get("of")).insert(0, at(c, "/values/0/of/1").deepCopy()).remove(2),
      c -> ((ArrayNode)rules(c).get("values")).insert(0, at(c, "/exclude/1").deepCopy()),
      c -> rules(c).set("exclude", rules(c).get("values").deepCopy()),
      c -> rules(c).put("includeInactive", true),
      // Do not change the operator or its arity, even if every operand is independently valid.
      c -> at(c, "/values/0").put("type", "union"),
      c -> at(c, "/values/0").put("includeInactive", true),
      c -> at(c, "/values/0").remove("of"),
      c -> at(c, "/values/0").putObject("of"),
      c -> array(c, "/values/0/of").add(reference(WITHDRAWN_ID, "1.1.0")),
      c -> array(c, "/values/0/of").remove(1),
      c -> array(c, "/values/0/of").set(1, reference(WITHDRAWN_ID, "1.1.0")),
      // An unpinned explicit class must stay unpinned, even for the same ontology as the branch.
      c -> pinned(at(c, "/values/1"), CL_V),
      c -> pinned(at(c, "/values/0"), CL_V),
      // Pins are complete and one source has one release throughout.
      c -> at(c, "/exclude/0").remove("version"),
      c -> at(c, "/values/0/of/0").remove("version"),
      c -> at(c, "/exclude/0").putArray("exclusions").add("http://purl.obolibrary.org/obo/DOID_4"));
    for (int i = 0; i < changed.size(); i++) {
      ObjectNode altered = candidate.deepCopy();
      changed.get(i).accept(altered);
      assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, altered), "case " + i);
    }

    // The same source pinned to two releases, once in values and once in exclude, is inconsistent.
    ObjectNode shared = composedDraft();
    ((ArrayNode)rules(shared).get("exclude")).set(0, ontology("CL"));
    ObjectNode inconsistent = published(shared);
    pinned(at(inconsistent, "/values/0/of/0"), CL_V);
    pinned(at(inconsistent, "/exclude/0"), DOID_V);
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(shared, inconsistent));
    ObjectNode consistent = published(shared);
    pinned(at(consistent, "/values/0/of/0"), CL_V);
    pinned(at(consistent, "/exclude/0"), CL_V);
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(shared, consistent));
  }

  @Test
  void aDraftWithAMalformedCompositionIsNeverAFrozenPublication()
  {
    for (Consumer<ObjectNode> change : List.<Consumer<ObjectNode>>of(
      d -> at(d, "/values/0/of/1").put("version", "latest"),
      d -> ((ArrayNode)at(d, "/values/0").get("of")).remove(1),
      d -> ((ArrayNode)at(d, "/values/0").get("of")).add(intersection(neuron(), branch())),
      d -> at(d, "/exclude/0").putArray("exclusions").add("http://purl.obolibrary.org/obo/DOID_4"))) {
      ObjectNode draft = composedDraft();
      change.accept(draft);
      ObjectNode candidate = published(draft);
      JsonNode branch = candidate.at("/_valueConstraints/values/0/of/0");
      if (branch.isObject())
        pinned((ObjectNode)branch, CL_V);
      pinned(at(candidate, "/exclude/0"), DOID_V);
      assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));
    }
  }
}
