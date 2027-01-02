package org.metadatacenter.artifacts.model.core;

import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.model.validation.IdentifierPolicy;
import org.metadatacenter.model.validation.TermProvenancePolicy;

import java.net.URISyntaxException;
import java.util.Objects;
import java.util.Optional;

/**
 * Where a filled term came from: the system that served it, the vocabulary it belongs to, and the release
 * of that vocabulary it was picked from.
 *
 * <p>A controlled-term or authority value records it beside its IRI and label, in the JSON keys
 * {@code sourceSystem}, {@code sourceIri} and {@code version}. The version is the triple a value
 * constraint pins, so a value stays reproducible when its constraint said {@code latest}. A value from an
 * unversioned authority, such as ORCID or ROR, has a source and no version. Every part is optional, and an
 * instance filled before provenance was recorded has none.
 *
 * <p>The keys belong only on a value that holds an IRI; {@link #requireTerm} enforces that in each field
 * instance that can carry them.
 */
public record TermProvenance(Optional<String> sourceSystem, Optional<String> sourceIri, Optional<VersionSpec> version)
{
  /** No recorded provenance. */
  public static final TermProvenance NONE = new TermProvenance(Optional.empty(), Optional.empty(), Optional.empty());

  public TermProvenance
  {
    Objects.requireNonNull(sourceSystem, TermProvenancePolicy.SOURCE_SYSTEM);
    Objects.requireNonNull(sourceIri, TermProvenancePolicy.SOURCE_IRI);
    Objects.requireNonNull(version, TermProvenancePolicy.VERSION);
    if (sourceSystem.isPresent() && sourceSystem.get().isEmpty())
      throw new IllegalArgumentException("A term's sourceSystem must not be empty");
    if (sourceIri.isPresent()) {
      if (sourceIri.get().isEmpty())
        throw new IllegalArgumentException("A term's sourceIri must not be empty");
      try {
        IdentifierPolicy.standalone(sourceIri.get());
      } catch (URISyntaxException | IllegalArgumentException e) {
        throw new IllegalArgumentException("A term's sourceIri " + IdentifierPolicy.standaloneRequirement(sourceIri.get()), e);
      }
    }
  }

  /** Provenance with the given parts, each of which may be null for absent. */
  public static TermProvenance of(@Nullable String sourceSystem, @Nullable String sourceIri,
                                  @Nullable VersionSpec version)
  {
    TermProvenance provenance = new TermProvenance(Optional.ofNullable(sourceSystem), Optional.ofNullable(sourceIri),
        Optional.ofNullable(version));
    return provenance.isEmpty() ? NONE : provenance;
  }

  /** Whether nothing is recorded. */
  public boolean isEmpty()
  {
    return sourceSystem.isEmpty() && sourceIri.isEmpty() && version.isEmpty();
  }

  /** Refuses provenance on a value with no IRI, which records no term for it to describe. */
  static void requireTerm(Object value, TermProvenance provenance, Optional<?> iri)
  {
    Objects.requireNonNull(provenance, "provenance");
    if (!provenance.isEmpty() && iri.isEmpty())
      throw new IllegalStateException("Vocabulary provenance requires a term IRI in " + value);
  }
}
