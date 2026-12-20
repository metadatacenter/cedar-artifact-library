package org.metadatacenter.artifacts.model.core.fields.constraints;

import java.net.URI;
import java.util.List;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateListFieldDoesNotHaveDuplicates;

/**
 * Validation of the per-source {@code exclusions} list carried by ontology and value-set entries. The list holds
 * absolute term URIs, each at most once, in document order.
 */
final class SourceExclusions {

  static final String EXCLUSIONS = "exclusions";

  private SourceExclusions() {}

  static List<URI> validate(Object owner, List<URI> exclusions) {
    validateListFieldDoesNotHaveDuplicates(owner, exclusions, EXCLUSIONS);
    for (URI exclusion : exclusions) {
      if (!exclusion.isAbsolute())
        throw new IllegalStateException(
          "List field " + EXCLUSIONS + " must contain absolute URIs, got " + exclusion + " in " + owner);
    }
    return List.copyOf(exclusions);
  }
}
