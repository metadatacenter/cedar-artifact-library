package org.metadatacenter.artifacts.model.core.fields.constraints;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.net.URI;
import java.util.Optional;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateIntegerFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateOptionalFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateStringFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateUriFieldNotNull;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_ACRONYM;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_IRI;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_MAX_DEPTH;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_NAME;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_OPERATOR;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_SOURCE;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_SOURCE_SYSTEM;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_URI;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_VERSION;

/**
 * A branch value space (a subtree of an ontology). {@code source} is the legacy free-text display
 * string (e.g. {@code "Human Disease Ontology (DOID)"}), <b>not</b> a backend. The additive,
 * source-explicit fields (VERSIONING-ROADMAP "The Model" §6) are optional: {@code iri} (canonical identity;
 * derivable from the target uri), {@code sourceSystem} (backend; absent ⇒ BioPortal), and
 * {@code version} (absent ⇒ latest). A legacy constraint omits all three.
 * <p>
 * {@code operator} states which terms of the subtree the branch admits. An absent operator means
 * {@link BranchOperator#IS_A}, and the writers leave it out, so a document that predates it reads and
 * writes unchanged. An explicit operator, {@code is-a} included, is kept as stated.
 */
public record BranchValueConstraint(URI uri, String source, String acronym, String name, Integer maxDepth,
                                    Optional<URI> iri, Optional<String> sourceSystem,
                                    Optional<VersionSpec> version, Optional<ConstraintLinks> links,
                                    Optional<BranchOperator> operator) {

  public BranchValueConstraint
  {
    validateUriFieldNotNull(this, uri, VALUE_CONSTRAINTS_URI);
    validateStringFieldNotNull(this, source, VALUE_CONSTRAINTS_SOURCE);
    validateStringFieldNotNull(this, acronym, VALUE_CONSTRAINTS_ACRONYM);
    validateStringFieldNotNull(this, name, VALUE_CONSTRAINTS_NAME);
    validateIntegerFieldNotNull(this, maxDepth, VALUE_CONSTRAINTS_MAX_DEPTH);
    validateOptionalFieldNotNull(this, iri, VALUE_CONSTRAINTS_IRI);
    validateOptionalFieldNotNull(this, sourceSystem, VALUE_CONSTRAINTS_SOURCE_SYSTEM);
    validateOptionalFieldNotNull(this, version, VALUE_CONSTRAINTS_VERSION);
    validateOptionalFieldNotNull(this, links, "links");
    validateOptionalFieldNotNull(this, operator, VALUE_CONSTRAINTS_OPERATOR);
  }

  /** Backward-compatible constructor: the operator defaults to absent, which means is-a. */
  public BranchValueConstraint(URI uri, String source, String acronym, String name, Integer maxDepth,
                               Optional<URI> iri, Optional<String> sourceSystem,
                               Optional<VersionSpec> version, Optional<ConstraintLinks> links) {
    this(uri, source, acronym, name, maxDepth, iri, sourceSystem, version, links, Optional.empty());
  }

  public BranchValueConstraint(URI uri, String source, String acronym, String name, Integer maxDepth,
                                    Optional<URI> iri, Optional<String> sourceSystem,
                                    Optional<VersionSpec> version) {
    this(uri, source, acronym, name, maxDepth, iri, sourceSystem, version, Optional.empty());
  }

  /** Backward-compatible constructor: the source-explicit fields default to absent. */
  public BranchValueConstraint(URI uri, String source, String acronym, String name, Integer maxDepth) {
    this(uri, source, acronym, name, maxDepth, Optional.empty(), Optional.empty(), Optional.empty());
  }

  /** The operator this branch applies: the stated one, or {@link BranchOperator#IS_A} when none is stated. */
  @JsonIgnore
  public BranchOperator effectiveOperator() {
    return operator.orElse(BranchOperator.IS_A);
  }

  /** This branch with {@code version} in place of its own, and every other component kept. */
  public BranchValueConstraint withVersion(Optional<VersionSpec> version) {
    return new BranchValueConstraint(uri, source, acronym, name, maxDepth, iri, sourceSystem, version, links,
        operator);
  }

  /** This branch with {@code operator} in place of its own, and every other component kept. */
  public BranchValueConstraint withOperator(Optional<BranchOperator> operator) {
    return new BranchValueConstraint(uri, source, acronym, name, maxDepth, iri, sourceSystem, version, links,
        operator);
  }
}
