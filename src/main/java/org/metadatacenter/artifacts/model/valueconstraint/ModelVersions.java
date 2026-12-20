package org.metadatacenter.artifacts.model.valueconstraint;

import org.metadatacenter.artifacts.model.core.ChildSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.ParentSchemaArtifact;
import org.metadatacenter.artifacts.model.core.SchemaArtifact;
import org.metadatacenter.artifacts.model.core.Version;

/**
 * The model version a schema artifact's content requires.
 *
 * <p>A field with a binding requires the extended model, and so does every element and template that holds one at
 * any depth, including through repeated children. Every other schema artifact, a new one included, keeps the
 * legacy model. The model version is derived from content rather than stored, so a reader can refuse a document
 * whose declaration contradicts it and a renderer cannot declare the wrong one.
 */
public final class ModelVersions
{
  private ModelVersions() {}

  public static Version requiredFor(SchemaArtifact artifact)
  {
    return holdsBinding(artifact) ? ValueConstraintModel.EXTENDED_MODEL_VERSION
      : ValueConstraintModel.LEGACY_MODEL_VERSION;
  }

  /** The model versions a reader recognizes before it has read the content that selects one. */
  public static boolean isKnown(Version version)
  {
    return ValueConstraintModel.LEGACY_MODEL_VERSION.equals(version)
      || ValueConstraintModel.EXTENDED_MODEL_VERSION.equals(version);
  }

  /** Whether the artifact is, or holds at any depth, a field with a binding. */
  public static boolean holdsBinding(SchemaArtifact artifact)
  {
    if (artifact instanceof FieldSchemaArtifact field)
      return field.valueConstraintBinding().isPresent();
    if (artifact instanceof ParentSchemaArtifact parent) {
      for (ChildSchemaArtifact child : parent.getChildSchemas().values())
        if (holdsBinding(child))
          return true;
    }
    return false;
  }
}
