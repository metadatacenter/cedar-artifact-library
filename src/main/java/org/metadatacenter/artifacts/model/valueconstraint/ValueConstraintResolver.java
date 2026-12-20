package org.metadatacenter.artifacts.model.valueconstraint;

import java.net.URI;
import java.util.Optional;

/**
 * Supplies standalone value constraints by revision IRI, from dependencies the caller already holds.
 *
 * <p>Readers, renderers and the projection never fetch an IRI. A service supplies the revisions its caller may
 * read. An offline tool supplies an explicit bundle, such as a {@link MapValueConstraintResolver}. An empty result
 * means the dependency is unavailable. A missing revision and one hidden from the caller are reported the same way.
 */
@FunctionalInterface
public interface ValueConstraintResolver
{
  /** The revision with exactly this IRI, if the caller holds it. */
  Optional<ValueConstraintArtifact> lookup(URI revisionId);

  /** A resolver that holds nothing, under which every binding is unavailable. */
  static ValueConstraintResolver none()
  {
    return id -> Optional.empty();
  }
}
