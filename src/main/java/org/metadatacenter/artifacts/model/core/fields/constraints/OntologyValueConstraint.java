package org.metadatacenter.artifacts.model.core.fields.constraints;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateOptionalFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateStringFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateUriFieldNotNull;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_ACRONYM;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_IRI;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_NAME;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_NUM_TERMS;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_SOURCE_SYSTEM;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_URI;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_VERSION;

/**
 * An ontology value space. {@code uri}/{@code acronym}/{@code name}/{@code numTerms} are the legacy,
 * BioPortal-shaped fields. The source-explicit fields are additive and optional (VERSIONING-ROADMAP "The Model"
 * §6): {@code iri} is the canonical cross-source identity, {@code sourceSystem} names the backend
 * (absent ⇒ BioPortal), and {@code version} pins a state (absent ⇒ latest). A legacy constraint
 * omits all three and is read/rendered exactly as before.
 *
 * <p>{@code exclusions} lists the terms of this ontology that the entry leaves out, in the order the document
 * states them. An exclusion applies to this entry's source only, never to the field as a whole. An entry without
 * exclusions writes none, so an ordinary document is unchanged.
 */
public record OntologyValueConstraint(URI uri, String acronym, String name, Optional<Integer> numTerms,
                                      Optional<URI> iri, Optional<String> sourceSystem,
                                      Optional<VersionSpec> version, Optional<ConstraintLinks> links,
                                      @JsonInclude(JsonInclude.Include.NON_EMPTY) List<URI> exclusions) {

  public OntologyValueConstraint {
    validateUriFieldNotNull(this, uri, VALUE_CONSTRAINTS_URI);
    validateStringFieldNotNull(this, acronym, VALUE_CONSTRAINTS_ACRONYM);
    validateStringFieldNotNull(this, name, VALUE_CONSTRAINTS_NAME);
    validateOptionalFieldNotNull(this, numTerms, VALUE_CONSTRAINTS_NUM_TERMS);
    validateOptionalFieldNotNull(this, iri, VALUE_CONSTRAINTS_IRI);
    validateOptionalFieldNotNull(this, sourceSystem, VALUE_CONSTRAINTS_SOURCE_SYSTEM);
    validateOptionalFieldNotNull(this, version, VALUE_CONSTRAINTS_VERSION);
    validateOptionalFieldNotNull(this, links, "links");
    exclusions = SourceExclusions.validate(this, exclusions);
  }

  public OntologyValueConstraint(URI uri, String acronym, String name, Optional<Integer> numTerms,
                                      Optional<URI> iri, Optional<String> sourceSystem,
                                      Optional<VersionSpec> version, Optional<ConstraintLinks> links) {
    this(uri, acronym, name, numTerms, iri, sourceSystem, version, links, List.of());
  }

  /** This entry with the given exclusions in place of its own. */
  public OntologyValueConstraint withExclusions(List<URI> exclusions) {
    return new OntologyValueConstraint(uri, acronym, name, numTerms, iri, sourceSystem, version, links, exclusions);
  }

  public OntologyValueConstraint(URI uri, String acronym, String name, Optional<Integer> numTerms,
                                      Optional<URI> iri, Optional<String> sourceSystem,
                                      Optional<VersionSpec> version) {
    this(uri, acronym, name, numTerms, iri, sourceSystem, version, Optional.empty());
  }

  /** Backward-compatible constructor: the source-explicit fields default to absent (BioPortal source,
   *  latest version, acronym-derived iri). */
  public OntologyValueConstraint(URI uri, String acronym, String name, Optional<Integer> numTerms) {
    this(uri, acronym, name, numTerms, Optional.empty(), Optional.empty(), Optional.empty());
  }
}
