package org.metadatacenter.artifacts.model.core.fields.constraints;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateOptionalFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateStringFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateUriFieldNotNull;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_IRI;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_NAME;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_NUM_TERMS;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_SOURCE_SYSTEM;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_URI;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_VERSION;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_VS_COLLECTION;

/**
 * A value-set value space. The additive, source-explicit fields (VERSIONING-ROADMAP "The Model" §6) are optional:
 * {@code iri} (canonical identity), {@code sourceSystem} (backend; absent ⇒ BioPortal), and
 * {@code version} (absent ⇒ latest). A legacy constraint omits all three.
 *
 * <p>{@code exclusions} lists the terms of this value set that the entry leaves out, in the order the document
 * states them. An exclusion applies to this entry's value set only, never to the field as a whole. An entry
 * without exclusions writes none, so an ordinary document is unchanged.
 */
public record ValueSetValueConstraint(URI uri, String vsCollection, String name, Optional<Integer> numTerms,
                                      Optional<URI> iri, Optional<String> sourceSystem,
                                      Optional<VersionSpec> version, Optional<ConstraintLinks> links,
                                      @JsonInclude(JsonInclude.Include.NON_EMPTY) List<URI> exclusions) {

  public ValueSetValueConstraint {
    validateStringFieldNotNull(this, name, VALUE_CONSTRAINTS_NAME);
    validateStringFieldNotNull(this, vsCollection, VALUE_CONSTRAINTS_VS_COLLECTION);
    validateUriFieldNotNull(this, uri, VALUE_CONSTRAINTS_URI);
    validateOptionalFieldNotNull(this, numTerms, VALUE_CONSTRAINTS_NUM_TERMS);
    validateOptionalFieldNotNull(this, iri, VALUE_CONSTRAINTS_IRI);
    validateOptionalFieldNotNull(this, sourceSystem, VALUE_CONSTRAINTS_SOURCE_SYSTEM);
    validateOptionalFieldNotNull(this, version, VALUE_CONSTRAINTS_VERSION);
    validateOptionalFieldNotNull(this, links, "links");
    exclusions = SourceExclusions.validate(this, exclusions);
  }

  public ValueSetValueConstraint(URI uri, String vsCollection, String name, Optional<Integer> numTerms,
                                      Optional<URI> iri, Optional<String> sourceSystem,
                                      Optional<VersionSpec> version, Optional<ConstraintLinks> links) {
    this(uri, vsCollection, name, numTerms, iri, sourceSystem, version, links, List.of());
  }

  /** This entry with the given exclusions in place of its own. */
  public ValueSetValueConstraint withExclusions(List<URI> exclusions) {
    return new ValueSetValueConstraint(uri, vsCollection, name, numTerms, iri, sourceSystem, version, links,
      exclusions);
  }

  public ValueSetValueConstraint(URI uri, String vsCollection, String name, Optional<Integer> numTerms,
                                      Optional<URI> iri, Optional<String> sourceSystem,
                                      Optional<VersionSpec> version) {
    this(uri, vsCollection, name, numTerms, iri, sourceSystem, version, Optional.empty());
  }

  /** Backward-compatible constructor: the source-explicit fields default to absent. */
  public ValueSetValueConstraint(URI uri, String vsCollection, String name, Optional<Integer> numTerms) {
    this(uri, vsCollection, name, numTerms, Optional.empty(), Optional.empty(), Optional.empty());
  }
}
