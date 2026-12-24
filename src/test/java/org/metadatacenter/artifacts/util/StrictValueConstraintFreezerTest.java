package org.metadatacenter.artifacts.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class StrictValueConstraintFreezerTest {

  private final ObjectMapper mapper = new ObjectMapper();

  private static final VersionSpec CL_V =
      new VersionSpec("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
          Optional.of("2026-07-01"), Optional.of("2026-07-01"));
  private static final VersionSpec DOID_V =
      new VersionSpec("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
          Optional.of("2026-08-01"), Optional.empty());
  private static final VersionSpec HRAVS_V =
      new VersionSpec("cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc",
          Optional.empty(), Optional.empty());

  private static ControlledTermVersionFreezer.VersionResolver resolverOf(
      Map<String, VersionSpec> acronyms, Map<String, VersionSpec> valueSets) {
    return new ControlledTermVersionFreezer.VersionResolver() {
      @Override public Optional<VersionSpec> currentVersionByAcronym(String acronym) {
        return Optional.ofNullable(acronyms.get(acronym));
      }
      @Override public Optional<VersionSpec> currentVersionByClassUri(URI classUri) {
        return Optional.empty();
      }
      @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String vsCollection) {
        return Optional.ofNullable(valueSets.get(vsCollection));
      }
    };
  }

  private ObjectNode draftEnvelope(String idSuffix, String name) {
    ObjectNode doc = mapper.createObjectNode();
    doc.put("@id", "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-" + idSuffix);
    doc.put("@type", ValueConstraintModel.JSON_LD_TYPE_IRI);
    doc.putObject("@context").put("schema", "http://schema.org/");
    doc.put("schema:name", name);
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

  private ObjectNode branchOperand(String acronym, @Nullable String sourceSystem) {
    ObjectNode branch = mapper.createObjectNode();
    branch.put("type", "branch");
    branch.put("sourceAcronym", acronym);
    branch.put("sourceName", "Cell Ontology");
    if (sourceSystem != null) {
      branch.put("sourceSystem", sourceSystem);
    }
    branch.put("termBaseIri", "http://purl.obolibrary.org/obo/CL_0000066");
    branch.put("termBaseLabel", "epithelial cell");
    branch.put("termMaxDepth", 0);
    return branch;
  }

  private ObjectNode ontologyOperand(String acronym) {
    ObjectNode ontology = mapper.createObjectNode();
    ontology.put("type", "ontology");
    ontology.put("sourceAcronym", acronym);
    ontology.put("sourceName", "Human Disease Ontology");
    ontology.put("sourceIri", "http://purl.obolibrary.org/obo/doid");
    return ontology;
  }

  private ObjectNode valueSetOperand(String acronym) {
    ObjectNode vs = mapper.createObjectNode();
    vs.put("type", "valueSet");
    vs.put("sourceAcronym", acronym);
    vs.put("termBaseIri", "https://purl.humanatlas.io/vocab/hravs#HRAVS_1000161");
    vs.put("termBaseLabel", "Area unit");
    vs.put("termCount", 40);
    return vs;
  }

  private ObjectNode classOperand(String acronym, String sourceSystem) {
    ObjectNode cls = mapper.createObjectNode();
    cls.put("type", "class");
    cls.put("sourceAcronym", acronym);
    if (sourceSystem != null) {
      cls.put("sourceSystem", sourceSystem);
    }
    cls.put("termIri", "http://purl.obolibrary.org/obo/CL_0000540");
    cls.put("termType", "class");
    cls.put("termLabel", "neuron");
    return cls;
  }

  private ObjectNode codedDraft(ObjectNode... operands) {
    ObjectNode doc = draftEnvelope("000000000003", "Epithelial cell types");
    ObjectNode vc = doc.putObject("_valueConstraints");
    vc.put("datatype", "iri");
    ArrayNode values = vc.putArray("values");
    for (ObjectNode operand : operands) {
      values.add(operand);
    }
    return doc;
  }

  @Test void reviewedCurrentSourcesAreDurableAndDoNotRelaxOtherPins() throws Exception {
    var resolver = new ControlledTermVersionFreezer.VersionResolver() {
      public boolean servesUnversioned(String system, String acronym) { return true; }
      public Optional<VersionSpec> currentVersionByAcronym(String acronym) { return Optional.of(CL_V); }
      public Optional<VersionSpec> currentVersionByClassUri(URI uri) { return Optional.empty(); }
      public Optional<VersionSpec> currentVersionByValueSetCollection(String collection) { return Optional.empty(); }
    };
    var draft = codedDraft(branchOperand("GAZ", null), branchOperand("CL", null));
    var doc = draft.deepCopy();
    StrictValueConstraintFreezer.freeze(doc, resolver, (system, acronym, pin) -> false);
    doc.put("bibo:status", "bibo:published").put("pav:version", "1.0.0");
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, doc));
    var gaz = (ObjectNode)doc.at("/_valueConstraints/values/0");
    assertEquals("bioportal-current", gaz.path("sourceSystem").asText());
    assertFalse(gaz.has("version"));
    assertEquals(CL_V.id(), doc.at("/_valueConstraints/values/1/version/id").asText());
    gaz.put("sourceAcronym", "OTHER");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, doc));
    var leaves = codedDraft(branchOperand("HHEARVS", "bioportal-current").put("operator", "descendant-leaf"));
    assertThrows(IllegalStateException.class,
        () -> StrictValueConstraintFreezer.freeze(leaves, resolver, (system, acronym, pin) -> true));
    var pinned = branchOperand("HHEARVS", "bioportal-current");
    pinned.putObject("version").put("id", "missing");
    var invalid = codedDraft(branchOperand("GAZ", null), pinned);
    var before = invalid.deepCopy();
    assertThrows(IllegalStateException.class,
        () -> StrictValueConstraintFreezer.freeze(invalid, resolver, (system, acronym, pin) -> true));
    assertEquals(before, invalid);
    var template = mapper.readTree("""
        {"properties":{"field":{"_valueConstraints":{"branches":[{"acronym":"HHEARVS"}],
         "ontologies":[{"acronym":"GAZ","version":{"id":"original"}}]}}}}
        """);
    TemplateVersionFreezer.freeze(template, resolver);
    TemplateVersionFreezer.freeze(template, resolver);
    assertEquals("bioportal-current", template.at("/properties/field/_valueConstraints/branches/0/sourceSystem").asText());
    assertEquals("original", template.at("/properties/field/_valueConstraints/ontologies/0/version/id").asText());
  }

  private ObjectNode stringDraft() {
    ObjectNode doc = draftEnvelope("000000000001", "Specimen identifier");
    ObjectNode vc = doc.putObject("_valueConstraints");
    vc.put("datatype", "xsd:string");
    vc.put("minLength", 6);
    vc.put("maxLength", 16);
    vc.put("regex", "^SP-[A-Z0-9]+$");
    return doc;
  }

  private ObjectNode numericDraft() {
    ObjectNode doc = draftEnvelope("000000000002", "Percentage to one decimal place");
    ObjectNode vc = doc.putObject("_valueConstraints");
    vc.put("datatype", "xsd:decimal");
    vc.put("unit", "%");
    vc.put("minValue", 0);
    vc.put("maxValue", 100);
    vc.put("decimalPlaces", 1);
    return doc;
  }

  private ObjectNode temporalDraft(String datatype) {
    ObjectNode doc = draftEnvelope("000000000011", "Calendar value");
    doc.putObject("_valueConstraints").put("datatype", datatype);
    return doc;
  }

  @Test public void booleanPublicationIsDatatypeOnly() {
    for (String datatype : List.of("xsd:boolean", "http://www.w3.org/2001/XMLSchema#boolean")) {
      ObjectNode draft = draftEnvelope("000000000042", "Observation");
      ObjectNode rules = draft.putObject("_valueConstraints").put("datatype", datatype);
      StrictValueConstraintFreezer.freeze(draft, resolverOf(Map.of(), Map.of()), (a, v) -> {
        throw new AssertionError("A Boolean definition has no terminology source");
      });
      assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, publishCopy(draft, "1.0.0")));
      rules.put("defaultValue", false);
      assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        draft, resolverOf(Map.of(), Map.of()), (a, v) -> true));
      assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, publishCopy(draft, "1.0.0")));
    }
  }

  @Test public void temporalDraftsHaveNothingToFreezeAndPublishUnchanged() {
    for (String datatype : List.of("xsd:date", "xsd:time", "xsd:dateTime")) {
      ObjectNode draft = temporalDraft(datatype);
      ObjectNode before = draft.deepCopy();
      StrictValueConstraintFreezer.freeze(draft, resolverOf(Map.of(), Map.of()), (a, v) -> {
        throw new AssertionError("a temporal rule names no source");
      });
      assertEquals(before, draft);

      ObjectNode candidate = publishCopy(draft, "1.0.0");
      assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));
      ObjectNode retyped = candidate.deepCopy();
      ((ObjectNode) retyped.get("_valueConstraints")).put("datatype",
          datatype.equals("xsd:date") ? "xsd:time" : "xsd:date");
      assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, retyped));
    }
  }

  @Test public void temporalDraftsRefuseMisspelledDatatypesAndValues() {
    for (String datatype : List.of("xsd:Date", "XSD:TIME", "xsd:datetime", "date")) {
      ObjectNode misspelled = temporalDraft(datatype);
      assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
          misspelled, resolverOf(Map.of(), Map.of()), (a, v) -> true));
    }
    ObjectNode withValues = temporalDraft("xsd:date");
    ((ObjectNode) withValues.get("_valueConstraints")).putArray("values");
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        withValues, resolverOf(Map.of(), Map.of()), (a, v) -> true));
  }

  private ObjectNode publishCopy(ObjectNode draft, String newVersion) {
    ObjectNode published = draft.deepCopy();
    published.put("bibo:status", "bibo:published");
    published.put("pav:version", newVersion);
    published.put("pav:lastUpdatedOn", "2026-12-15T12:00:00-08:00");
    published.put("oslc:modifiedBy", "https://metadatacenter.org/users/publisher");
    return published;
  }

  // --- freeze: happy paths ---

  @Test public void repeatedBranchesShareOneReleaseEvenIfTheCatalogueChanges() {
    AtomicInteger calls = new AtomicInteger();
    var changing = new ControlledTermVersionFreezer.VersionResolver() {
      @Override public Optional<VersionSpec> currentVersionByAcronym(String acronym) {
        return Optional.of(calls.incrementAndGet() == 1 ? CL_V : DOID_V);
      }
      @Override public Optional<VersionSpec> currentVersionByClassUri(URI uri) { return Optional.empty(); }
      @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String key) { return Optional.empty(); }
    };
    var doc = codedDraft(branchOperand("CL", "bioportal"), ontologyOperand("CL"));
    StrictValueConstraintFreezer.freeze(doc, changing, (source, id) -> false);
    assertEquals(1, calls.get());
    for (var operand : doc.at("/_valueConstraints/values")) {
      assertEquals(CL_V.id(), operand.at("/version/id").asText());
    }
  }

  @Test public void freezesUnpinnedBranchAndOntologyPreservingAllData() {
    ObjectNode branch = branchOperand("CL", "bioportal");
    ObjectNode ontology = ontologyOperand("DOID");
    ObjectNode doc = codedDraft(branch, ontology);

    StrictValueConstraintFreezer.freeze(
        doc,
        resolverOf(Map.of("CL", CL_V, "DOID", DOID_V), Map.of()),
        (acronym, id) -> false);

    ArrayNode values = (ArrayNode) doc.get("_valueConstraints").get("values");
    ObjectNode frozenBranch = (ObjectNode) values.get(0);
    assertEquals(CL_V.id(), frozenBranch.get("version").get("id").asText());
    assertEquals("2026-07-01", frozenBranch.get("version").get("effectiveDate").asText());
    assertEquals("2026-07-01", frozenBranch.get("version").get("declaredVersion").asText());
    assertEquals("http://purl.obolibrary.org/obo/CL_0000066", frozenBranch.get("termBaseIri").asText());
    assertEquals(0, frozenBranch.get("termMaxDepth").asInt());

    ObjectNode frozenOntology = (ObjectNode) values.get(1);
    assertEquals(DOID_V.id(), frozenOntology.get("version").get("id").asText());
    assertEquals("2026-08-01", frozenOntology.get("version").get("effectiveDate").asText());
    assertFalse(frozenOntology.get("version").has("declaredVersion"));
    assertEquals("http://purl.obolibrary.org/obo/doid", frozenOntology.get("sourceIri").asText());
  }

  @Test public void rejectsValueSetOperand() {
    ObjectNode doc = codedDraft(valueSetOperand("HRAVS"));
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        doc,
        resolverOf(Map.of(), Map.of("HRAVS", HRAVS_V)),
        (acronym, id) -> true));
  }

  @Test public void freezesEveryUnpinnedRepresentation() {
    ObjectNode missing = codedDraft(branchOperand("CL", null));
    ObjectNode explicitNull = codedDraft(branchOperand("CL", "BioPortal"));
    ((ObjectNode) explicitNull.get("_valueConstraints").get("values").get(0)).putNull("version");
    ObjectNode latestSentinel = codedDraft(branchOperand("CL", "bioportal"));
    ((ObjectNode) latestSentinel.get("_valueConstraints").get("values").get(0)).put("version", "LATEST");

    ControlledTermVersionFreezer.VersionResolver resolver = resolverOf(Map.of("CL", CL_V), Map.of());
    for (ObjectNode doc : new ObjectNode[]{missing, explicitNull, latestSentinel}) {
      StrictValueConstraintFreezer.freeze(doc, resolver, (a, v) -> false);
      JsonNode version = doc.get("_valueConstraints").get("values").get(0).get("version");
      assertEquals(CL_V.id(), version.get("id").asText());
    }
  }

  @Test public void verifiesAndPreservesExistingPinsWithoutReResolving() {
    ObjectNode pinnedBranch = branchOperand("CL", "bioportal");
    pinnedBranch.putObject("version").put("id", "existing-pin-1");
    ObjectNode doc = codedDraft(pinnedBranch);
    ObjectNode before = doc.deepCopy();

    List<String> verified = new ArrayList<>();
    BiPredicate<String, String> pinExists = (acronym, versionId) -> {
      verified.add(acronym + ":" + versionId);
      return true;
    };

    StrictValueConstraintFreezer.freeze(doc, resolverOf(Map.of(), Map.of()), pinExists);

    assertEquals(List.of("CL:existing-pin-1"), verified);
    assertEquals(before, doc);
  }

  @Test public void preservesUnpinnedExplicitClassAndVerifiesPinnedClass() {
    ObjectNode unpinnedExternalClass = classOperand("CL", "ols");
    ObjectNode pinnedBioportalClass = classOperand("CL", "bioportal");
    pinnedBioportalClass.putObject("version").put("id", "pin-class-1");
    ObjectNode doc = codedDraft(unpinnedExternalClass, pinnedBioportalClass);
    ObjectNode before = doc.deepCopy();

    List<String> verified = new ArrayList<>();
    StrictValueConstraintFreezer.freeze(doc, resolverOf(Map.of(), Map.of()), (a, v) -> {
      verified.add(a + ":" + v);
      return true;
    });

    assertEquals(List.of("CL:pin-class-1"), verified);
    assertEquals(before, doc);
  }

  @Test public void anUnpinnedStandaloneClassIsNeverResolvedAndAForeignPinIsRefused() {
    var resolver = new ControlledTermVersionFreezer.VersionResolver() {
      @Override public Optional<VersionSpec> currentVersionByAcronym(String acronym) { throw new AssertionError(acronym); }
      @Override public Optional<VersionSpec> currentVersionByClassUri(URI uri) { throw new AssertionError(uri); }
      @Override public Optional<VersionSpec> currentVersionByClass(String system, String acronym, URI uri) {
        throw new AssertionError(uri);
      }
      @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String key) { throw new AssertionError(key); }
    };
    StrictValueConstraintFreezer.PinVerifier ccontOnly =
        (system, acronym, id) -> system.equals("bioportal") && acronym.equals("CCONT") && id.equals("ccont-release");
    ObjectNode unpinned = classOperand("CCONT", "bioportal").put("termIri", "http://www.ebi.ac.uk/efo/EFO_0001794");
    ObjectNode pinned = unpinned.deepCopy();
    pinned.putObject("version").put("id", "ccont-release");
    ObjectNode doc = codedDraft(unpinned, pinned);
    ObjectNode before = doc.deepCopy();
    StrictValueConstraintFreezer.freeze(doc, resolver, ccontOnly);
    assertEquals(before, doc);

    ObjectNode foreign = unpinned.deepCopy();
    foreign.putObject("version").put("id", "efo-release");
    ObjectNode refused = codedDraft(foreign);
    ObjectNode refusedBefore = refused.deepCopy();
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(refused, resolver, ccontOnly));
    assertEquals(refusedBefore, refused);
  }

  @Test public void stringAndNumericValueConstraintsAreNoOpsWithoutTerminologyCalls() {
    AtomicInteger calls = new AtomicInteger();
    ControlledTermVersionFreezer.VersionResolver countingResolver =
        new ControlledTermVersionFreezer.VersionResolver() {
          @Override public Optional<VersionSpec> currentVersionByAcronym(String a) {
            calls.incrementAndGet();
            return Optional.empty();
          }
          @Override public Optional<VersionSpec> currentVersionByClassUri(URI u) {
            calls.incrementAndGet();
            return Optional.empty();
          }
          @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String c) {
            calls.incrementAndGet();
            return Optional.empty();
          }
        };
    BiPredicate<String, String> countingPin = (a, v) -> {
      calls.incrementAndGet();
      return false;
    };

    ObjectNode textDoc = stringDraft();
    ObjectNode textBefore = textDoc.deepCopy();
    StrictValueConstraintFreezer.freeze(textDoc, countingResolver, countingPin);
    assertEquals(textBefore, textDoc);

    ObjectNode numDoc = numericDraft();
    ObjectNode numBefore = numDoc.deepCopy();
    StrictValueConstraintFreezer.freeze(numDoc, countingResolver, countingPin);
    assertEquals(numBefore, numDoc);

    for (String datatype : List.of("xsd:duration", "http://www.w3.org/2001/XMLSchema#duration")) {
      ObjectNode durDoc = stringDraft();
      ObjectNode rules = durDoc.putObject("_valueConstraints");
      rules.put("datatype", datatype);
      ObjectNode durBefore = durDoc.deepCopy();
      StrictValueConstraintFreezer.freeze(durDoc, countingResolver, countingPin);
      assertEquals(durBefore, durDoc);
      ObjectNode publishedDur = durDoc.deepCopy();
      publishedDur.put("bibo:status", "bibo:published");
      publishedDur.put("pav:version", "1.0.0");
      assertTrue(StrictValueConstraintFreezer.isFrozenPublication(durBefore, publishedDur));
    }

    String vcUuid = "10000000-0000-4000-8000-000000000042";
    String vcIri = "https://repo.metadatacenter.org/value-constraints/" + vcUuid;
    assertEquals("value-constraints/" + vcUuid, CedarResourceAddress.selector(vcIri));
    assertEquals(vcUuid, CedarResourceAddress.pathId(vcIri));

    assertEquals(0, calls.get());
  }

  // --- freeze: atomicity and failure cases ---

  @Test public void failsAtomicallyWhenOneOfMultipleFloatingSourcesCannotResolveAndRetriesCleanly() {
    // VC16: one fixed pin and two floating sources; second floating source fails, then recovers.
    ObjectNode fixedBranch = branchOperand("CL", "bioportal");
    fixedBranch.putObject("version").put("id", "fixed-cl-pin");
    ObjectNode floatingOntology1 = ontologyOperand("DOID");
    ObjectNode floatingOntology2 = ontologyOperand("GO");
    ObjectNode doc = codedDraft(fixedBranch, floatingOntology1, floatingOntology2);
    ObjectNode before = doc.deepCopy();

    // First attempt: DOID resolves, GO does not -> must throw and leave DOID unmutated.
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        doc,
        resolverOf(Map.of("DOID", DOID_V), Map.of()),
        (a, v) -> "CL".equals(a) && "fixed-cl-pin".equals(v)));
    assertEquals(before, doc, "Failed freeze must not partially mutate document");

    // Retry after GO becomes available: fixed pin preserved, both floating sources frozen.
    VersionSpec goV = new VersionSpec("dddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddd",
        Optional.of("2026-09-01"), Optional.empty());
    StrictValueConstraintFreezer.freeze(
        doc,
        resolverOf(Map.of("DOID", DOID_V, "GO", goV), Map.of()),
        (a, v) -> "CL".equals(a) && "fixed-cl-pin".equals(v));

    ArrayNode values = (ArrayNode) doc.get("_valueConstraints").get("values");
    assertEquals("fixed-cl-pin", values.get(0).get("version").get("id").asText());
    assertEquals(DOID_V.id(), values.get(1).get("version").get("id").asText());
    assertEquals(goV.id(), values.get(2).get("version").get("id").asText());
  }

  @Test public void failsAtomicallyWhenExistingPinVerificationReturnsFalse() {
    ObjectNode floating = branchOperand("CL", "bioportal");
    ObjectNode stalePinned = ontologyOperand("DOID");
    stalePinned.putObject("version").put("id", "nonexistent-pin");
    ObjectNode doc = codedDraft(floating, stalePinned);
    ObjectNode before = doc.deepCopy();

    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        doc,
        resolverOf(Map.of("CL", CL_V), Map.of()),
        (a, v) -> false));
    assertEquals(before, doc);
  }

  @Test public void rejectsUnsupportedSourceSystemsAndMalformedSourceSystem() {
    ObjectNode olsBranch = codedDraft(branchOperand("CL", "ols"));
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        olsBranch, resolverOf(Map.of("CL", CL_V), Map.of()), (a, v) -> true));

    ObjectNode pinnedOlsClass = classOperand("CL", "ols");
    pinnedOlsClass.putObject("version").put("id", "pin-1");
    ObjectNode pinnedOlsDoc = codedDraft(pinnedOlsClass);
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        pinnedOlsDoc, resolverOf(Map.of(), Map.of()), (a, v) -> true));

    ObjectNode blankSystem = codedDraft(branchOperand("CL", "   "));
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        blankSystem, resolverOf(Map.of("CL", CL_V), Map.of()), (a, v) -> true));
  }

  @Test public void freezesAndVerifiesMultipleSourceSystemsIndependently() {
    VersionSpec agroCl = new VersionSpec("eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee",
        Optional.of("2026-10-01"), Optional.of("2026-10-01"));
    ObjectNode bpBranch = branchOperand("CL", "bioportal");
    ObjectNode agroBranch = branchOperand("CL", "agroportal");
    ObjectNode pinnedFhir = ontologyOperand("v2-0006");
    pinnedFhir.put("sourceSystem", "fhir");
    pinnedFhir.putObject("version").put("id", "fhir-pin-1");

    ObjectNode draft = codedDraft(bpBranch, agroBranch, pinnedFhir);
    ObjectNode candidate = publishCopy(draft, "1.0.0");

    ControlledTermVersionFreezer.VersionResolver multiResolver = new ControlledTermVersionFreezer.VersionResolver() {
      @Override public Optional<VersionSpec> currentVersionByAcronym(String acronym) {
        return Optional.empty();
      }
      @Override public Optional<VersionSpec> currentVersionByAcronym(String sourceSystem, String acronym) {
        if ("bioportal".equals(sourceSystem) && "CL".equals(acronym)) return Optional.of(CL_V);
        if ("agroportal".equals(sourceSystem) && "CL".equals(acronym)) return Optional.of(agroCl);
        return Optional.empty();
      }
      @Override public Optional<VersionSpec> currentVersionByClassUri(java.net.URI classUri) {
        return Optional.empty();
      }
      @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String vsCollection) {
        return Optional.empty();
      }
    };

    StrictValueConstraintFreezer.freeze(candidate, multiResolver,
        (system, acronym, versionId) -> "fhir".equals(system) && "v2-0006".equals(acronym) && "fhir-pin-1".equals(versionId));

    ArrayNode values = (ArrayNode) candidate.get("_valueConstraints").get("values");
    assertEquals(CL_V.id(), values.get(0).get("version").get("id").asText());
    assertEquals(agroCl.id(), values.get(1).get("version").get("id").asText());
    assertEquals("fhir-pin-1", values.get(2).get("version").get("id").asText());
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));
  }

  @Test public void rejectsUnknownOperandsAndMalformedCompositions() {
    ObjectNode futureOperand = mapper.createObjectNode();
    futureOperand.put("type", "future");
    futureOperand.put("sourceAcronym", "CL");
    ObjectNode unknownDoc = codedDraft(branchOperand("CL", "bioportal"), futureOperand);
    ObjectNode before = unknownDoc.deepCopy();

    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        unknownDoc, resolverOf(Map.of("CL", CL_V), Map.of()), (a, v) -> true));
    assertEquals(before, unknownDoc);

    ObjectNode intersectionOperand = mapper.createObjectNode();
    intersectionOperand.put("type", "intersection");
    intersectionOperand.putArray("of");
    ObjectNode compositeDoc = codedDraft(intersectionOperand);
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        compositeDoc, resolverOf(Map.of("CL", CL_V), Map.of()), (a, v) -> true));

    ObjectNode excludeDoc = codedDraft(branchOperand("CL", "bioportal"));
    ((ObjectNode) excludeDoc.get("_valueConstraints")).putArray("exclude").addObject().put("type", "reference");
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        excludeDoc, resolverOf(Map.of("CL", CL_V), Map.of()), (a, v) -> true));
  }

  @Test public void rejectsMalformedPinsAndInvalidDocumentShapes() {
    ObjectNode blankPin = branchOperand("CL", "bioportal");
    blankPin.putObject("version").put("id", "   ");
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        codedDraft(blankPin), resolverOf(Map.of("CL", CL_V), Map.of()), (a, v) -> true));

    ObjectNode nonLatestStringPin = branchOperand("CL", "bioportal");
    nonLatestStringPin.put("version", "1.0.0");
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        codedDraft(nonLatestStringPin), resolverOf(Map.of("CL", CL_V), Map.of()), (a, v) -> true));

    ObjectNode extraKeyPin = branchOperand("CL", "bioportal");
    extraKeyPin.putObject("version").put("id", "pin-1").put("unexpected", "x");
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        codedDraft(extraKeyPin), resolverOf(Map.of("CL", CL_V), Map.of()), (a, v) -> true));

    ObjectNode fieldDoc = codedDraft(branchOperand("CL", "bioportal"));
    fieldDoc.put("@type", "https://schema.metadatacenter.org/core/TemplateField");
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        fieldDoc, resolverOf(Map.of("CL", CL_V), Map.of()), (a, v) -> true));

    ObjectNode emptyValues = codedDraft();
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        emptyValues, resolverOf(Map.of("CL", CL_V), Map.of()), (a, v) -> true));

    ObjectNode textWithValues = stringDraft();
    ((ObjectNode) textWithValues.get("_valueConstraints")).putArray("values");
    assertThrows(IllegalStateException.class, () -> StrictValueConstraintFreezer.freeze(
        textWithValues, resolverOf(Map.of(), Map.of()), (a, v) -> true));
  }

  // --- isFrozenPublication ---

  @Test public void isFrozenPublicationAcceptsValidCodedPublication() {
    ObjectNode existingPinned = ontologyOperand("DOID");
    existingPinned.putObject("version").put("id", "existing-doid-pin");
    ObjectNode unpinnedBranch = branchOperand("CL", "bioportal");
    ObjectNode explicitClass = classOperand("CL", "ols");
    ObjectNode draft = codedDraft(existingPinned, unpinnedBranch, explicitClass);

    ObjectNode candidate = publishCopy(draft, "1.0.0");
    StrictValueConstraintFreezer.freeze(
        candidate,
        resolverOf(Map.of("CL", CL_V), Map.of()),
        (a, v) -> "DOID".equals(a) && "existing-doid-pin".equals(v));

    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, candidate));
  }

  @Test public void isFrozenPublicationAcceptsValidStringAndNumericPublications() {
    ObjectNode textDraft = stringDraft();
    ObjectNode textCandidate = publishCopy(textDraft, "1.2.2");
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(textDraft, textCandidate));

    ObjectNode numDraft = numericDraft();
    ObjectNode numCandidate = publishCopy(numDraft, "1.3.3");
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(numDraft, numCandidate));
  }

  @Test public void isFrozenPublicationRejectsInvalidLifecycleTransitions() {
    ObjectNode draft = stringDraft();
    ObjectNode candidate = publishCopy(draft, "1.0.0");

    // Draft already published.
    ObjectNode alreadyPublished = draft.deepCopy();
    alreadyPublished.put("bibo:status", "bibo:published");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(alreadyPublished, candidate));

    // Candidate still draft.
    ObjectNode stillDraft = candidate.deepCopy();
    stillDraft.put("bibo:status", "bibo:draft");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, stillDraft));

    // Candidate has invalid version.
    ObjectNode badVersion = candidate.deepCopy();
    badVersion.put("pav:version", "0.0.0");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, badVersion));

    ObjectNode missingVersion = candidate.deepCopy();
    missingVersion.remove("pav:version");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, missingVersion));

    // Null / non-object inputs.
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(null, candidate));
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, null));
  }

  @Test public void isFrozenPublicationRejectsImmutableMetadataOrRuleTampering() {
    ObjectNode draft = stringDraft();
    ObjectNode candidate = publishCopy(draft, "1.2.2");

    ObjectNode renamed = candidate.deepCopy();
    renamed.put("schema:name", "Tampered name");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, renamed));

    ObjectNode alteredCreator = candidate.deepCopy();
    alteredCreator.put("pav:createdBy", "https://metadatacenter.org/users/other");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, alteredCreator));

    ObjectNode alteredRule = candidate.deepCopy();
    ((ObjectNode) alteredRule.get("_valueConstraints")).put("minLength", 5);
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, alteredRule));

    ObjectNode addedField = candidate.deepCopy();
    addedField.put("extraKey", "unexpected");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, addedField));

    ObjectNode wrongType = candidate.deepCopy();
    wrongType.put("@type", "https://schema.metadatacenter.org/core/TemplateField");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, wrongType));
  }

  @Test public void isFrozenPublicationRejectsUnpinnedChangedOrTamperedCodedOperands() {
    ObjectNode pinnedOntology = ontologyOperand("DOID");
    pinnedOntology.putObject("version").put("id", "existing-pin");
    ObjectNode unpinnedBranch = branchOperand("CL", "bioportal");
    ObjectNode explicitClass = classOperand("CL", "bioportal");
    ObjectNode draft = codedDraft(pinnedOntology, unpinnedBranch, explicitClass);

    ObjectNode validCandidate = publishCopy(draft, "1.0.0");
    StrictValueConstraintFreezer.freeze(
        validCandidate,
        resolverOf(Map.of("CL", CL_V), Map.of()),
        (a, v) -> "DOID".equals(a) && "existing-pin".equals(v));
    assertTrue(StrictValueConstraintFreezer.isFrozenPublication(draft, validCandidate));

    // Leaving unpinned branch unpinned must be rejected.
    ObjectNode stillUnpinned = publishCopy(draft, "1.0.0");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, stillUnpinned));

    // Changing a pre-existing pin must be rejected.
    ObjectNode repinned = validCandidate.deepCopy();
    ((ObjectNode) repinned.get("_valueConstraints").get("values").get(0).get("version"))
        .put("id", "different-pin");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, repinned));

    // Tampering with a non-version operand property must be rejected.
    ObjectNode alteredDepth = validCandidate.deepCopy();
    ((ObjectNode) alteredDepth.get("_valueConstraints").get("values").get(1))
        .put("termMaxDepth", 2);
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, alteredDepth));

    // Adding an unauthorized pin to an unpinned explicit class must be rejected.
    ObjectNode pinnedClass = validCandidate.deepCopy();
    ((ObjectNode) pinnedClass.get("_valueConstraints").get("values").get(2))
        .putObject("version").put("id", "unrequested-pin");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, pinnedClass));

    // Malformed new pin (unknown field) must be rejected.
    ObjectNode badNewPin = validCandidate.deepCopy();
    ((ObjectNode) badNewPin.get("_valueConstraints").get("values").get(1).get("version"))
        .put("extra", "nope");
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, badNewPin));

    // Reordering or removing operands must be rejected.
    ObjectNode removedOperand = validCandidate.deepCopy();
    ((ArrayNode) removedOperand.get("_valueConstraints").get("values")).remove(2);
    assertFalse(StrictValueConstraintFreezer.isFrozenPublication(draft, removedOperand));
  }
}
