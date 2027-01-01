package org.metadatacenter.artifacts.model.valueconstraint;

import java.net.URI;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A resolver over an explicit, bounded set of revisions. Each revision must have an IRI, and no two may share one.
 * The same revision can be given more than once.
 */
public final class MapValueConstraintResolver implements ValueConstraintResolver
{
  /** The largest number of revisions a resolver holds unless a caller states another bound. */
  public static final int DEFAULT_MAX_ENTRIES = 1024;

  private final Map<URI, ValueConstraintArtifact> revisions;

  private MapValueConstraintResolver(Map<URI, ValueConstraintArtifact> revisions)
  {
    this.revisions = revisions;
  }

  public static MapValueConstraintResolver of(ValueConstraintArtifact... revisions)
  {
    return of(java.util.List.of(revisions), DEFAULT_MAX_ENTRIES);
  }

  public static MapValueConstraintResolver of(Collection<ValueConstraintArtifact> revisions)
  {
    return of(revisions, DEFAULT_MAX_ENTRIES);
  }

  public static MapValueConstraintResolver of(Collection<ValueConstraintArtifact> revisions, int maxEntries)
  {
    if (maxEntries < 0)
      throw new IllegalArgumentException("maxEntries must not be negative");
    if (revisions.size() > maxEntries)
      throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_LIMIT,
        revisions.size() + " revisions exceed the bound of " + maxEntries, "/");
    Map<URI, ValueConstraintArtifact> byId = new LinkedHashMap<>();
    for (ValueConstraintArtifact revision : revisions) {
      URI id = revision.jsonLdId().orElseThrow(
        () -> new IllegalArgumentException("a resolvable value constraint needs an IRI: " + revision.name()));
      ValueConstraintArtifact held = byId.putIfAbsent(id, revision);
      if (held != null && !held.equals(revision))
        throw new IllegalArgumentException("two revisions share the IRI " + id);
    }
    return new MapValueConstraintResolver(Map.copyOf(byId));
  }

  @Override public Optional<ValueConstraintArtifact> lookup(URI revisionId)
  {
    return Optional.ofNullable(revisions.get(revisionId));
  }

  public int size()
  {
    return revisions.size();
  }
}
