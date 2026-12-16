package org.metadatacenter.artifacts.model.valueconstraint;

import org.metadatacenter.artifacts.model.core.Version;

import java.net.URI;
import java.util.Objects;

/**
 * The exact published revision a field uses: the revision's IRI and its scalar CEDAR version.
 *
 * <p>The IRI identifies one revision. The version restates that revision's version so that a reader can detect a
 * binding whose two halves disagree. Neither is a pattern: there is no latest, no range and no ontology release
 * here. An ontology release is pinned by a coded rule's own {@code version} map, which is a different thing.
 */
public record ValueConstraintReference(URI id, Version version)
{
  public ValueConstraintReference
  {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(version, "version");
    if (!isValueConstraintIri(id))
      throw new ValueConstraintException(ValueConstraintFailure.WRONG_REFERENCE_KIND,
        "a binding must identify a value-constraint revision, not " + id, "/" + ValueConstraintModel.REFERENCE_ID);
  }

  /**
   * Whether the IRI has the shape of a value-constraint revision: an absolute http or https IRI whose path ends in
   * {@code /value-constraints/} and one non-empty segment. No deployment's host is assumed.
   */
  public static boolean isValueConstraintIri(URI id)
  {
    if (id == null || !id.isAbsolute() || id.getRawAuthority() == null
        || id.getRawQuery() != null || id.getRawFragment() != null)
      return false;
    String scheme = id.getScheme();
    if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme))
      return false;
    String path = id.getRawPath();
    if (path == null)
      return false;
    String marker = "/" + ValueConstraintModel.COLLECTION + "/";
    int at = path.lastIndexOf(marker);
    if (at < 0)
      return false;
    String segment = path.substring(at + marker.length());
    return !segment.isEmpty() && !segment.contains("/");
  }

  @Override public String toString()
  {
    return id + "@" + version;
  }
}
