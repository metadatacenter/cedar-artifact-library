package org.metadatacenter.artifacts.model.reader;

import org.metadatacenter.artifacts.model.core.DurationFieldInstance;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TermProvenance;
import org.metadatacenter.model.validation.DurationPolicy;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Builds the field value a document states, for the JSON and the YAML reader alike. */
final class FieldInstanceFactory
{
  private FieldInstanceFactory() {}

  /**
   * The field value a document states. {@link DurationFieldInstance} holds only a well-formed duration, so a
   * malformed one is held as an ordinary typed literal. It keeps its spelling, and validating the instance
   * refuses it, as with a malformed literal of any other datatype.
   */
  static FieldInstanceArtifact create(List<URI> types, Optional<String> id, Optional<String> value,
    Optional<String> label, Optional<String> notation, Optional<String> preferredLabel, Optional<String> language,
    boolean carriesValueKey, Set<String> statedNulls, TermProvenance provenance)
  {
    boolean malformedDuration = DurationFieldInstance.hasDurationType(types)
      && value.isPresent() && !DurationPolicy.isValidLiteral(value.get());
    if (malformedDuration && id.isEmpty() && statedNulls.isEmpty() && provenance.isEmpty())
      return FieldInstanceArtifact.create(types, Optional.empty(), value, label, notation, preferredLabel, language,
        carriesValueKey);
    return FieldInstanceArtifact.createWithIri(types, id, value, label, notation, preferredLabel, language,
      carriesValueKey, statedNulls, provenance);
  }
}
