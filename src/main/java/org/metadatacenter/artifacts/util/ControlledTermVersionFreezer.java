package org.metadatacenter.artifacts.util;

import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueSetValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.model.validation.TextPolicy;

import java.net.URI;
import java.util.List;
import java.util.Optional;

/**
 * Freeze-on-publish for controlled-term value constraints (VERSIONING-ROADMAP "The Model" §7). Given a resolver
 * that maps a value space to its current version triple, returns a copy of the constraints with every
 * <b>unpinned</b> entry — ontology, branch, class, and value set — stamped with that triple, so a
 * published template resolves to a fixed vocabulary state forever instead of drifting with "latest".
 *
 * The transformation is pure — the resolver is injected — so freezing is testable without a live
 * terminology server. Freezing is deliberately <b>not</b> a terminology-server operation: the server
 * exposes only "resolve current → triple"; a resolver adapts that call, and this walk stamps the
 * result. Entries that already carry a version are left untouched (idempotent), and an entry the
 * resolver cannot resolve is left unpinned rather than guessed.
 *
 * The four entry kinds identify their value space differently, so the resolver takes the identifier
 * natural to each: an <b>acronym</b> for ontology and branch entries, the <b>selected source and class
 * IRI</b> for class entries, and the <b>value-set collection</b> for value-set entries. A class IRI alone
 * does not identify a source, because an ontology can import another's classes. Mapping those to an
 * ontology/collection version is the resolver's job — the terminology-server knowledge lives there, not
 * here.
 */
public final class ControlledTermVersionFreezer {

  /** Separate addressing system for reviewed distributions with no public release history. */
  public static final String CURRENT_SOURCE = "bioportal-current";

  public static boolean reviewedSource(String system, String acronym) {
    return ("bioportal".equalsIgnoreCase(system) || CURRENT_SOURCE.equalsIgnoreCase(system))
        && ("GAZ".equals(acronym) || "HHEARVS".equals(acronym));
  }

  /**
   * The source of an answer that a list defines itself, such as a caDSR permissible value. It belongs to no vocabulary,
   * so it has no release to record. The terminology server's membership check reads the same source.
   */
  public static final String LIST_SOURCE = "LOCAL";

  static boolean definedByTheList(String system, String source, boolean identifiesVocabulary) {
    return LIST_SOURCE.equals(source) && "bioportal".equalsIgnoreCase(system) && !identifiesVocabulary;
  }

  /** Resolves a value space at publication time. */
  public interface VersionResolver {
    /** Publication services can require verification even when the pin already exists. */
    default void verifyExistingPin(String system, String acronym, String id) {}
    /** A positive, source-specific confirmation is required. Missing pins never qualify. */
    default boolean servesUnversioned(String system, String acronym) { return false; }

    /** By ontology acronym (BioPortal default) — ontology and branch entries. */
    Optional<VersionSpec> currentVersionByAcronym(String acronym);

    /**
     * By explicit {@code (sourceSystem, acronym)} pair — ontology and branch entries.
     * Defaults to {@link #currentVersionByAcronym(String)} for single-system resolvers.
     */
    default Optional<VersionSpec> currentVersionByAcronym(String sourceSystem, String acronym) {
      return currentVersionByAcronym(acronym);
    }

    /**
     * By the class IRI alone. No freezer calls this: the source that owns the IRI's namespace need not be
     * the source an entry selects, so its release cannot pin the entry. Existing resolvers may implement it.
     */
    default Optional<VersionSpec> currentVersionByClassUri(URI classUri) {
      return Optional.empty();
    }

    /**
     * By the selected source and the exact class IRI — class entries. A resolver returns the current release
     * of {@code (sourceSystem, acronym)} only when that same release holds {@code classUri}, both read in one
     * lookup. The default resolves nothing, since neither the source nor the IRI alone establishes that.
     */
    default Optional<VersionSpec> currentVersionByClass(String sourceSystem, String acronym, URI classUri) {
      return Optional.empty();
    }

    /** By value-set collection (BioPortal default) — value-set entries. */
    Optional<VersionSpec> currentVersionByValueSetCollection(String vsCollection);

    /**
     * By explicit {@code (sourceSystem, vsCollection)} pair — value-set entries.
     * Defaults to {@link #currentVersionByValueSetCollection(String)} for single-system resolvers.
     */
    default Optional<VersionSpec> currentVersionByValueSetCollection(String sourceSystem, String vsCollection) {
      return currentVersionByValueSetCollection(vsCollection);
    }
  }

  /**
   * A copy of {@code constraints} with each unpinned entry frozen to its current version. Already-pinned
   * entries and entries the resolver cannot resolve are returned unchanged.
   */
  public static ControlledTermValueConstraints freeze(ControlledTermValueConstraints constraints,
                                                      VersionResolver resolver) {
    List<OntologyValueConstraint> ontologies = constraints.ontologies().stream()
        .map(o -> freezeOntology(o, resolver)).toList();
    List<BranchValueConstraint> branches = constraints.branches().stream()
        .map(b -> freezeBranch(b, resolver)).toList();
    List<ClassValueConstraint> classes = constraints.classes().stream()
        .map(c -> freezeClass(c, resolver)).toList();
    List<ValueSetValueConstraint> valueSets = constraints.valueSets().stream()
        .map(v -> freezeValueSet(v, resolver)).toList();

    return (ControlledTermValueConstraints) ControlledTermValueConstraints.create(
        ontologies, valueSets, classes, branches,
        constraints.defaultValue(), constraints.actions(), constraints.requiredValue(),
        constraints.recommendedValue(), constraints.multipleChoice(), constraints.includeInactive());
  }

  private static OntologyValueConstraint freezeOntology(OntologyValueConstraint o, VersionResolver resolver) {
    if (o.version().isPresent()) {
      if (CURRENT_SOURCE.equalsIgnoreCase(o.sourceSystem().orElse("").trim()))
        throw new IllegalStateException("An unversioned source cannot have a pin");
      resolver.verifyExistingPin(o.sourceSystem().orElse("bioportal"), o.acronym(), o.version().get().id());
      return o;
    }
    if (currentOnly(o.sourceSystem().orElse("bioportal"), o.acronym(), o.iri(), resolver))
      return new OntologyValueConstraint(o.uri(), o.acronym(), o.name(), o.numTerms(), o.iri(),
          Optional.of(CURRENT_SOURCE), Optional.empty(), o.links(), o.exclusions());
    String sourceSystem = o.sourceSystem().orElse("bioportal");
    return resolver.currentVersionByAcronym(sourceSystem, o.acronym())
        .map(v -> new OntologyValueConstraint(o.uri(), o.acronym(), o.name(), o.numTerms(),
            o.iri(), o.sourceSystem(), Optional.of(v), o.links(), o.exclusions()))
        .orElse(o); // cannot resolve — leave unpinned
  }

  private static BranchValueConstraint freezeBranch(BranchValueConstraint b, VersionResolver resolver) {
    if (b.version().isPresent()) {
      if (CURRENT_SOURCE.equalsIgnoreCase(b.sourceSystem().orElse("").trim()))
        throw new IllegalStateException("An unversioned source cannot have a pin");
      resolver.verifyExistingPin(b.sourceSystem().orElse("bioportal"), b.acronym(), b.version().get().id());
      return b;
    }
    if (currentOnly(b.sourceSystem().orElse("bioportal"), b.acronym(), b.iri(), resolver))
      return new BranchValueConstraint(b.uri(), b.source(), b.acronym(), b.name(), b.maxDepth(), b.iri(),
          Optional.of(CURRENT_SOURCE), Optional.empty(), b.links(), b.operator());
    String sourceSystem = b.sourceSystem().orElse("bioportal");
    return resolver.currentVersionByAcronym(sourceSystem, b.acronym())
        .map(v -> b.withVersion(Optional.of(v)))
        .orElse(b);
  }

  private static ClassValueConstraint freezeClass(ClassValueConstraint c, VersionResolver resolver) {
    if (c.version().isPresent()) {
      if (CURRENT_SOURCE.equalsIgnoreCase(c.sourceSystem().orElse("").trim()))
        throw new IllegalStateException("An unversioned source cannot have a pin");
      resolver.verifyExistingPin(c.sourceSystem().orElse("bioportal"), classAcronym(c.source()), c.version().get().id());
      return c;
    }
    if (definedByTheList(c.sourceSystem().orElse("bioportal"), c.source(), c.iri().isPresent())) return c;
    if (currentOnly(c.sourceSystem().orElse("bioportal"), classAcronym(c.source()), c.iri(), resolver))
      return new ClassValueConstraint(c.uri(), c.source(), c.label(), c.prefLabel(), c.type(), c.iri(),
          Optional.of(CURRENT_SOURCE), Optional.empty(), c.links());
    return currentClassVersion(c.sourceSystem().orElse("bioportal"), c.source(), c.uri(), resolver)
        .map(v -> new ClassValueConstraint(c.uri(), c.source(), c.label(), c.prefLabel(), c.type(),
            c.iri(), c.sourceSystem(), Optional.of(v), c.links()))
        .orElse(c);
  }

  private static ValueSetValueConstraint freezeValueSet(ValueSetValueConstraint vs, VersionResolver resolver) {
    if (CURRENT_SOURCE.equalsIgnoreCase(vs.sourceSystem().orElse("").trim()))
      throw new IllegalStateException("Unversioned value-set collections are unsupported");
    if (vs.version().isPresent()) {
      resolver.verifyExistingPin(vs.sourceSystem().orElse("bioportal"), classAcronym(vs.vsCollection()), vs.version().get().id());
      return vs;
    }
    String sourceSystem = vs.sourceSystem().orElse("bioportal");
    return resolver.currentVersionByValueSetCollection(sourceSystem, vs.vsCollection())
        .map(v -> new ValueSetValueConstraint(vs.uri(), vs.vsCollection(), vs.name(), vs.numTerms(),
            vs.iri(), vs.sourceSystem(), Optional.of(v), vs.links(), vs.exclusions()))
        .orElse(vs);
  }

  /**
   * The current release of the source a class entry selects, when that release holds the class. An entry
   * that names no source is refused, because its IRI cannot supply one.
   */
  static Optional<VersionSpec> currentClassVersion(String system, String source, URI classUri,
                                                   VersionResolver resolver) {
    String acronym = classAcronym(source);
    if (TextPolicy.isBlank(acronym))
      throw new IllegalStateException("No source is selected for class " + classUri);
    return resolver.currentVersionByClass(system, acronym, classUri);
  }

  /** The acronym a class entry's source states, given directly or as a BioPortal ontology URL. */
  static String classAcronym(String source) {
    for (String prefix : List.of("https://data.bioontology.org/ontologies/", "http://data.bioontology.org/ontologies/")) {
      if (source.startsWith(prefix)) return source.substring(prefix.length());
    }
    return source;
  }

  private static boolean currentOnly(String system, String acronym, Optional<URI> iri, VersionResolver resolver) {
    if (reviewedSource(system, acronym) && resolver.servesUnversioned(system, acronym)) {
      if (iri.isPresent()) throw new IllegalStateException("Unverified source identity for " + acronym);
      return true;
    }
    if (CURRENT_SOURCE.equalsIgnoreCase(system.trim()))
      throw new IllegalStateException("Cannot confirm unversioned source " + acronym);
    return false;
  }

  private ControlledTermVersionFreezer() {}
}
