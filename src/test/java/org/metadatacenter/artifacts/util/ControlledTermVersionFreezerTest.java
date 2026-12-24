package org.metadatacenter.artifacts.util;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueSetValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ControlledTermVersionFreezerTest {

  private static final VersionSpec DOID_V =
      new VersionSpec("63ef56dff672", Optional.of("2026-07-01"), Optional.of("2026-06-30"));

  /**
   * A resolver that resolves a single value space per lookup kind and nothing else. Any of the three
   * keys may be null to mean "resolves nothing of that kind".
   */
  private static ControlledTermVersionFreezer.VersionResolver resolver(@Nullable String acronym,
                                                                        @Nullable URI classUri,
                                                                        @Nullable String vsCollection,
                                                                        VersionSpec v) {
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

  @Test public void freezesUnpinnedOntologyEntryPreservingIdentityFields() {
    OntologyValueConstraint doid = new OntologyValueConstraint(
        Optional.empty(), "DOID", "Human Disease Ontology",
        Optional.of(19578), Optional.of(URI.create("http://purl.obolibrary.org/obo/doid")),
        Optional.of("BioPortal"), Optional.empty());
    ControlledTermValueConstraints vc =
        ControlledTermValueConstraints.builder().withOntologyValueConstraint(doid).build();

    ControlledTermValueConstraints frozen =
        ControlledTermVersionFreezer.freeze(vc, resolver("DOID", null, null, DOID_V));

    OntologyValueConstraint out = frozen.ontologies().get(0);
    assertEquals(Optional.of(DOID_V), out.version());       // frozen to the current triple
    assertEquals(doid.iri(), out.iri());                    // identity fields preserved
    assertEquals(doid.sourceSystem(), out.sourceSystem());
    assertEquals("DOID", out.acronym());
  }

  @Test public void leavesAlreadyPinnedEntryUnchanged() {
    VersionSpec existingPin = new VersionSpec("oldpin", Optional.empty(), Optional.empty());
    OntologyValueConstraint doid = new OntologyValueConstraint(
        Optional.of(URI.create("https://data.bioontology.org/ontologies/DOID")), "DOID", "n", Optional.empty(),
        Optional.empty(), Optional.empty(), Optional.of(existingPin));
    ControlledTermValueConstraints vc =
        ControlledTermValueConstraints.builder().withOntologyValueConstraint(doid).build();

    ControlledTermValueConstraints frozen =
        ControlledTermVersionFreezer.freeze(vc, resolver("DOID", null, null, DOID_V));

    assertEquals(Optional.of(existingPin), frozen.ontologies().get(0).version()); // not re-frozen
  }

  @Test public void leavesUnresolvableEntryUnpinned() {
    OntologyValueConstraint mystery = new OntologyValueConstraint(
        URI.create("https://data.bioontology.org/ontologies/NOPE"), "NOPE", "n", Optional.empty());
    ControlledTermValueConstraints vc =
        ControlledTermValueConstraints.builder().withOntologyValueConstraint(mystery).build();

    // Resolver knows only DOID, so NOPE cannot be resolved and is left unpinned rather than guessed.
    ControlledTermValueConstraints frozen =
        ControlledTermVersionFreezer.freeze(vc, resolver("DOID", null, null, DOID_V));

    assertTrue(frozen.ontologies().get(0).version().isEmpty());
  }

  @Test public void freezesUnpinnedBranchEntry() {
    BranchValueConstraint branch = new BranchValueConstraint(
        URI.create("http://purl.obolibrary.org/obo/DOID_4"), "Human Disease Ontology (DOID)", "DOID", "disease", 0);
    ControlledTermValueConstraints vc =
        ControlledTermValueConstraints.builder().withBranchValueConstraint(branch).build();

    ControlledTermValueConstraints frozen =
        ControlledTermVersionFreezer.freeze(vc, resolver("DOID", null, null, DOID_V));

    assertEquals(Optional.of(DOID_V), frozen.branches().get(0).version());
    assertEquals("disease", frozen.branches().get(0).name()); // other fields preserved
  }

  private static ControlledTermValueConstraints classIn(String source, URI classUri) {
    return ControlledTermValueConstraints.builder().withClassValueConstraint(new ClassValueConstraint(
        classUri, source, "displayed", "preferred", ValueType.ONTOLOGY_CLASS)).build();
  }

  @Test public void freezesUnpinnedClassEntryByItsSourceAndClassUri() {
    URI classUri = URI.create("http://purl.obolibrary.org/obo/DOID_9351"); // diabetes mellitus

    ControlledTermValueConstraints frozen = ControlledTermVersionFreezer.freeze(
        classIn("DOID", classUri), resolver("DOID", classUri, null, DOID_V));

    assertEquals(Optional.of(DOID_V), frozen.classes().get(0).version()); // no longer passes through
    assertEquals("preferred", frozen.classes().get(0).prefLabel());
  }

  @Test public void anImportedClassTakesItsSelectedSourcesReleaseOrNone() {
    URI imported = URI.create("http://purl.obolibrary.org/obo/OGMS_0000024");
    for (String source : List.of("NDDO", "https://data.bioontology.org/ontologies/NDDO",
        "http://data.bioontology.org/ontologies/NDDO")) {
      ClassValueConstraint pinned = ControlledTermVersionFreezer.freeze(
          classIn(source, imported), resolver("NDDO", imported, null, DOID_V)).classes().get(0);
      assertEquals(Optional.of(DOID_V), pinned.version());
      assertEquals(source, pinned.source());
      assertTrue(ControlledTermVersionFreezer.freeze(
          classIn(source, imported), resolver("OGMS", imported, null, DOID_V)).classes().get(0).version().isEmpty());
    }
  }

  @Test public void aClassWithoutASourceIsRefused() {
    URI classUri = URI.create("http://purl.obolibrary.org/obo/OGMS_0000024");
    for (String source : List.of(" ", "https://data.bioontology.org/ontologies/"))
      assertThrows(IllegalStateException.class, () -> ControlledTermVersionFreezer.freeze(
          classIn(source, classUri), resolver("OGMS", classUri, null, DOID_V)));
  }

  @Test public void freezesUnpinnedValueSetEntryByItsCollection() {
    ValueSetValueConstraint valueSet = new ValueSetValueConstraint(
        URI.create("https://purl.humanatlas.io/vocab/hravs#HRAVS_1000161"), "HRAVS", "Area unit",
        Optional.of(40));
    ControlledTermValueConstraints vc =
        ControlledTermValueConstraints.builder().withValueSetValueConstraint(valueSet).build();

    ControlledTermValueConstraints frozen =
        ControlledTermVersionFreezer.freeze(vc, resolver(null, null, "HRAVS", DOID_V));

    assertEquals(Optional.of(DOID_V), frozen.valueSets().get(0).version()); // no longer passes through
    assertEquals("Area unit", frozen.valueSets().get(0).name());
  }
}
