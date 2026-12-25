package org.metadatacenter.artifacts.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TemplateVersionFreezerTest {

  private final ObjectMapper mapper = new ObjectMapper();

  private static final VersionSpec DOID_V =
      new VersionSpec("63ef56dff672", Optional.of("2026-07-01"), Optional.of("2026-06-30"));

  private ControlledTermVersionFreezer.VersionResolver resolver(@Nullable String acronym, @Nullable URI classUri,
                                                                @Nullable String vsCollection, VersionSpec v) {
    return new ControlledTermVersionFreezer.VersionResolver() {
      @Override public Optional<VersionSpec> currentVersionByAcronym(String a) {
        return a.equals(acronym) ? Optional.of(v) : Optional.empty();
      }
      @Override public Optional<VersionSpec> currentVersionByClassUri(URI u) {
        throw new AssertionError("A class IRI does not identify the selected source");
      }
      @Override public Optional<VersionSpec> currentVersionByClass(String system, String a, URI u) {
        return system.equals("bioportal") && a.equals(acronym) && u.equals(classUri) ? Optional.of(v) : Optional.empty();
      }
      @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String c) {
        return c.equals(vsCollection) ? Optional.of(v) : Optional.empty();
      }
    };
  }

  private ObjectNode fieldWithClass(@Nullable String source, @Nullable String uri) {
    ObjectNode field = mapper.createObjectNode();
    ObjectNode entry = field.putObject("_valueConstraints").putArray("classes").addObject();
    if (source != null) entry.put("source", source);
    if (uri != null) entry.put("uri", uri);
    return field;
  }

  @ParameterizedTest
  @CsvSource({
      "CCONT, http://www.ebi.ac.uk/efo/EFO_0001794",
      "https://data.bioontology.org/ontologies/CCONT, http://www.ebi.ac.uk/efo/EFO_0001794",
      "http://data.bioontology.org/ontologies/CCONT, http://www.ebi.ac.uk/efo/EFO_0001794",
      "NDDO, http://purl.obolibrary.org/obo/OGMS_0000024"})
  public void anImportedClassTakesTheReleaseOfItsSelectedSource(String source, String term) {
    String acronym = source.substring(source.lastIndexOf('/') + 1);
    ObjectNode field = fieldWithClass(source, term);
    ObjectNode before = field.deepCopy();

    TemplateVersionFreezer.freeze(field, resolver(acronym, URI.create(term), null, DOID_V));

    ObjectNode entry = (ObjectNode) field.at("/_valueConstraints/classes/0");
    assertEquals(DOID_V.id(), entry.at("/version/id").asText());
    entry.remove("version");
    assertEquals(before, field, "only the pin is added");
  }

  @Test public void aClassItsSelectedSourceDoesNotHoldIsNeverPinnedFromAnotherSource() {
    URI term = URI.create("http://www.ebi.ac.uk/efo/EFO_0001794");
    ObjectNode field = fieldWithClass("CCONT", term.toString());

    TemplateVersionFreezer.freeze(field, resolver("EFO", term, null, DOID_V));

    assertFalse(field.at("/_valueConstraints/classes/0").has("version"));
  }

  @Test public void aClassIsResolvedInItsStatedSourceSystem() {
    URI term = URI.create("https://example.org/crop");
    ObjectNode field = fieldWithClass("EX", term.toString());
    ObjectNode entry = (ObjectNode) field.at("/_valueConstraints/classes/0");
    entry.put("sourceSystem", "agroportal");

    TemplateVersionFreezer.freeze(field, resolver("EX", term, null, DOID_V));

    assertFalse(entry.has("version"), "a BioPortal release cannot pin an AgroPortal class");
  }

  @Test public void anAnswerItsOwnListDefinesIsNeverLookedUp() {
    List<String> asked = new ArrayList<>();
    ControlledTermVersionFreezer.VersionResolver lookups = new ControlledTermVersionFreezer.VersionResolver() {
      @Override public void verifyExistingPin(String system, String acronym, String id) { asked.add("pin " + acronym); }
      @Override public Optional<VersionSpec> currentVersionByAcronym(String a) { throw new AssertionError(a); }
      @Override public Optional<VersionSpec> currentVersionByClass(String s, String a, URI u) {
        asked.add(s + ":" + a);
        return Optional.empty();
      }
      @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String c) { throw new AssertionError(c); }
    };
    ObjectNode field = fieldWithClass("LOCAL", "https://repo.metadatacenter.org/cadsr/value-domains/1/codes/Yes");
    ObjectNode before = field.deepCopy();
    TemplateVersionFreezer.freeze(field, lookups);
    assertEquals(before, field);
    assertEquals(List.of(), asked);

    ObjectNode entry = (ObjectNode) field.at("/_valueConstraints/classes/0");
    entry.put("sourceSystem", "fhir");
    TemplateVersionFreezer.freeze(field, lookups);
    entry.remove("sourceSystem");
    entry.put("iri", "https://example.org/vocabulary");
    TemplateVersionFreezer.freeze(field, lookups);
    entry.remove("iri");
    entry.putObject("version").put("id", "1");
    TemplateVersionFreezer.freeze(field, lookups);
    assertEquals(List.of("fhir:LOCAL", "bioportal:LOCAL", "pin LOCAL"), asked);
  }

  @Test public void aClassWithoutAUsableSourceOrIriIsRefused() {
    String term = "http://www.ebi.ac.uk/efo/EFO_0001794";
    ObjectNode malformedSystem = fieldWithClass("CCONT", term);
    ((ObjectNode) malformedSystem.at("/_valueConstraints/classes/0")).put("sourceSystem", 7);
    for (ObjectNode field : List.of(fieldWithClass(null, term), fieldWithClass(" ", term),
        fieldWithClass("https://data.bioontology.org/ontologies/", term), fieldWithClass("CCONT", null),
        fieldWithClass("CCONT", " "), fieldWithClass("CCONT", "EFO_0001794"),
        fieldWithClass("CCONT", "http://example.org/not an IRI"), malformedSystem)) {
      ObjectNode before = field.deepCopy();
      assertThrows(IllegalStateException.class, () -> TemplateVersionFreezer.freeze(field,
          resolver("CCONT", URI.create(term), null, DOID_V)), before.toString());
      assertEquals(before, field);
    }
  }

  @Test public void anExistingClassPinIsVerifiedInItsSourceAndNeverResolvedAgain() {
    List<String> verified = new ArrayList<>();
    ControlledTermVersionFreezer.VersionResolver pins = new ControlledTermVersionFreezer.VersionResolver() {
      @Override public void verifyExistingPin(String system, String acronym, String id) {
        verified.add(system + ":" + acronym + ":" + id);
        if (id.equals("efo-release")) throw new IllegalStateException("Not a release of " + acronym);
      }
      @Override public Optional<VersionSpec> currentVersionByAcronym(String a) { throw new AssertionError(a); }
      @Override public Optional<VersionSpec> currentVersionByClass(String s, String a, URI u) { throw new AssertionError(a); }
      @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String c) { throw new AssertionError(c); }
    };
    for (String id : List.of("ccont-historical", "efo-release")) {
      ObjectNode field = fieldWithClass("https://data.bioontology.org/ontologies/CCONT",
          "http://www.ebi.ac.uk/efo/EFO_0001794");
      ((ObjectNode) field.at("/_valueConstraints/classes/0")).putObject("version").put("id", id);
      ObjectNode before = field.deepCopy();
      if (id.equals("efo-release"))
        assertThrows(IllegalStateException.class, () -> TemplateVersionFreezer.freeze(field, pins));
      else TemplateVersionFreezer.freeze(field, pins);
      assertEquals(before, field);
    }
    assertEquals(List.of("bioportal:CCONT:ccont-historical", "bioportal:CCONT:efo-release"), verified);
  }

  /** A minimal template shape: one field, nested under "properties", with an ontology constraint. */
  private ObjectNode templateWithOntologyField() {
    ObjectNode template = mapper.createObjectNode();
    ObjectNode properties = template.putObject("properties");
    ObjectNode field = properties.putObject("diseaseField");
    ObjectNode vc = field.putObject("_valueConstraints");
    ObjectNode ontology = vc.putArray("ontologies").addObject();
    ontology.put("uri", "https://data.bioontology.org/ontologies/DOID");
    ontology.put("acronym", "DOID");
    ontology.put("name", "Human Disease Ontology");
    return template;
  }

  private ObjectNode firstOntology(ObjectNode template) {
    return (ObjectNode) template.get("properties").get("diseaseField").get("_valueConstraints")
        .get("ontologies").get(0);
  }

  @Test public void mixedTemplatePublicationNeverChangesABoundSnapshot() {
    ObjectNode template = templateWithOntologyField();
    var properties = (ObjectNode) template.get("properties");
    ObjectNode field = properties.putObject("bound");
    field.putObject("_valueConstraintRef").put("id",
        "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001").put("version", "1.0.0");
    URI term = URI.create("https://example.org/class");
    field.putObject("_valueConstraints").putArray("classes").addObject().put("uri", term.toString());
    ObjectNode snapshot = field.deepCopy();
    TemplateVersionFreezer.freeze(template, resolver("DOID", term, null, DOID_V));
    assertEquals(snapshot, field);
    assertEquals(DOID_V.id(), firstOntology(template).at("/version/id").asText());
  }

  @Test public void freezesUnpinnedOntologyEntryInPlace() {
    ObjectNode template = templateWithOntologyField();

    TemplateVersionFreezer.freeze(template, resolver("DOID", null, null, DOID_V));

    ObjectNode version = (ObjectNode) firstOntology(template).get("version");
    assertEquals("63ef56dff672", version.get("id").asText());
    assertEquals("2026-07-01", version.get("effectiveDate").asText());
    assertEquals("2026-06-30", version.get("declaredVersion").asText());
    // Surgical: the original fields are untouched.
    assertEquals("DOID", firstOntology(template).get("acronym").asText());
  }

  @Test public void freezesEveryRepresentationOfLatest() {
    ObjectNode missing = templateWithOntologyField();
    ObjectNode explicitNull = templateWithOntologyField();
    firstOntology(explicitNull).putNull("version");
    ObjectNode latestSentinel = templateWithOntologyField();
    firstOntology(latestSentinel).put("version", "LATEST");

    for (ObjectNode template : new ObjectNode[]{missing, explicitNull, latestSentinel}) {
      TemplateVersionFreezer.freeze(template, resolver("DOID", null, null, DOID_V));
      assertEquals("63ef56dff672", firstOntology(template).get("version").get("id").asText());
    }
  }

  @Test public void leavesAnAlreadyPinnedEntryUntouched() {
    ObjectNode template = templateWithOntologyField();
    ObjectNode existing = firstOntology(template).putObject("version");
    existing.put("id", "already-pinned");

    TemplateVersionFreezer.freeze(template, resolver("DOID", null, null, DOID_V));

    assertEquals("already-pinned", firstOntology(template).get("version").get("id").asText());
  }

  @Test public void leavesAnUnresolvableEntryUnpinned() {
    ObjectNode template = templateWithOntologyField();
    firstOntology(template).put("acronym", "NOPE"); // resolver knows only DOID

    TemplateVersionFreezer.freeze(template, resolver("DOID", null, null, DOID_V));

    assertFalse(firstOntology(template).has("version"));
  }

  @Test public void freezesClassAndBranchEntriesByTheirOwnKeys() {
    // A class entry (frozen by its source and class IRI) and a branch entry (by acronym) in one field.
    ObjectNode template = mapper.createObjectNode();
    ObjectNode vc = template.putObject("properties").putObject("f").putObject("_valueConstraints");
    ObjectNode klass = vc.putArray("classes").addObject();
    klass.put("source", "DOID");
    klass.put("uri", "http://purl.obolibrary.org/obo/DOID_9351");
    klass.put("prefLabel", "diabetes mellitus");
    ObjectNode branch = vc.putArray("branches").addObject();
    branch.put("acronym", "DOID");
    branch.put("uri", "http://purl.obolibrary.org/obo/DOID_4");

    TemplateVersionFreezer.freeze(template,
        resolver("DOID", URI.create("http://purl.obolibrary.org/obo/DOID_9351"), null, DOID_V));

    assertTrue(klass.has("version"));
    assertEquals("63ef56dff672", klass.get("version").get("id").asText());
    assertTrue(branch.has("version"));
  }

  @Test public void aResolverThatServesNothingLeavesTheTemplateUnchanged() {
    // The prod-default case: the terminology local store is off, so nothing resolves and publish is
    // a no-op on the template's constraints.
    ObjectNode template = templateWithOntologyField();
    String before = template.toString();

    TemplateVersionFreezer.freeze(template, resolver("NOTHING", null, null, DOID_V));

    assertEquals(before, template.toString());
  }

  @Test public void everyUnpinnedEntryKeepsItsFormWhenTheResolverYieldsNothing() {
    // The publish path's resolver yields nothing for an answer it cannot use, an empty or blank id
    // among them. Every kind of entry, in each form that means latest, must come through as it went in.
    Map<String, String[]> keyOfKind = Map.of(
        "ontologies", new String[]{"acronym", "DOID"},
        "branches", new String[]{"acronym", "DOID"},
        "classes", new String[]{"uri", "http://purl.obolibrary.org/obo/DOID_9351"},
        "valueSets", new String[]{"vsCollection", "CEDARVS"});
    ObjectNode template = mapper.createObjectNode();
    ObjectNode vc = template.putObject("properties").putObject("f").putObject("_valueConstraints");
    keyOfKind.forEach((kind, key) -> {
      ArrayNode entries = vc.putArray(kind);
      entries.addObject().put(key[0], key[1]);
      entries.addObject().put(key[0], key[1]).putNull("version");
      entries.addObject().put(key[0], key[1]).put("version", "latest");
    });
    vc.get("classes").forEach(entry -> ((ObjectNode) entry).put("source", "DOID"));
    ObjectNode before = template.deepCopy();
    AtomicInteger asked = new AtomicInteger();
    ControlledTermVersionFreezer.VersionResolver nothing = new ControlledTermVersionFreezer.VersionResolver() {
      @Override public Optional<VersionSpec> currentVersionByAcronym(String a) {
        asked.incrementAndGet();
        return Optional.empty();
      }
      @Override public Optional<VersionSpec> currentVersionByClass(String system, String a, URI u) {
        asked.incrementAndGet();
        return Optional.empty();
      }
      @Override public Optional<VersionSpec> currentVersionByValueSetCollection(String c) {
        asked.incrementAndGet();
        return Optional.empty();
      }
    };

    TemplateVersionFreezer.freeze(template, nothing);

    assertEquals(12, asked.get(), "every entry is unpinned, so each one is looked up");
    assertEquals(before, template);
  }

  private static final String ELEMENT_TYPE = "https://schema.metadatacenter.org/core/TemplateElement";
  private static final String FIELD_TYPE = "https://schema.metadatacenter.org/core/TemplateField";

  @Test public void freezesConstraintsInsideAnElementArtifact() {
    // An element publishes independently; the freeze hook runs for it too. Its field's constraint sits
    // under "properties" exactly as in a template, so the same walk pins it.
    ObjectNode element = mapper.createObjectNode();
    element.put("@type", ELEMENT_TYPE);
    ObjectNode vc = element.putObject("properties").putObject("diseaseField").putObject("_valueConstraints");
    vc.putArray("ontologies").addObject().put("acronym", "DOID");

    TemplateVersionFreezer.freeze(element, resolver("DOID", null, null, DOID_V));

    ObjectNode ontology = (ObjectNode) element.get("properties").get("diseaseField")
        .get("_valueConstraints").get("ontologies").get(0);
    assertEquals("63ef56dff672", ontology.get("version").get("id").asText());
  }

  @Test public void freezesConstraintsInAnElementNestedInsideAnElement() {
    // Elements nest arbitrarily deep — a constraint two elements down still freezes.
    ObjectNode outer = mapper.createObjectNode();
    outer.put("@type", ELEMENT_TYPE);
    ObjectNode inner = outer.putObject("properties").putObject("innerElement");
    inner.put("@type", ELEMENT_TYPE);
    ObjectNode vc = inner.putObject("properties").putObject("f").putObject("_valueConstraints");
    vc.putArray("branches").addObject().put("acronym", "DOID");

    TemplateVersionFreezer.freeze(outer, resolver("DOID", null, null, DOID_V));

    ObjectNode branch = (ObjectNode) outer.get("properties").get("innerElement").get("properties")
        .get("f").get("_valueConstraints").get("branches").get(0);
    assertEquals("63ef56dff672", branch.get("version").get("id").asText());
  }

  @Test public void freezesAStandaloneFieldArtifact() {
    // A field published on its own: its _valueConstraints sit at the artifact root, with no
    // "properties" wrapper. The walk finds them there just the same.
    ObjectNode field = mapper.createObjectNode();
    field.put("@type", FIELD_TYPE);
    ObjectNode vc = field.putObject("_valueConstraints");
    vc.putArray("valueSets").addObject().put("vsCollection", "CEDARVS");

    TemplateVersionFreezer.freeze(field, resolver(null, null, "CEDARVS", DOID_V));

    ObjectNode valueSet = (ObjectNode) field.get("_valueConstraints").get("valueSets").get(0);
    assertEquals("63ef56dff672", valueSet.get("version").get("id").asText());
  }
}
