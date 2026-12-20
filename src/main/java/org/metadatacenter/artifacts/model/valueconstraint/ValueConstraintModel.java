package org.metadatacenter.artifacts.model.valueconstraint;

import org.metadatacenter.artifacts.model.core.Version;

import java.net.URI;

/**
 * The names and model versions of the standalone value-constraint artifact and of a field's binding to one.
 *
 * <p>A value constraint defines the values admissible for one answer. A standalone value constraint is an
 * artifact of its own, with a revision IRI, a version and a status. A field binds to an exact published revision
 * by that IRI and version. Ordinary documents keep the legacy model version. A document that holds a standalone
 * value constraint or a binding, at any depth, uses the extended model version.
 */
public final class ValueConstraintModel
{
  private ValueConstraintModel() {}

  /** The resource type and the YAML {@code type} of a standalone value constraint. */
  public static final String TYPE = "value-constraint";

  /** The path segment of a value-constraint revision IRI, and the name of its collection. */
  public static final String COLLECTION = "value-constraints";

  /** The JSON-LD {@code @type} of a standalone value constraint. */
  public static final String JSON_LD_TYPE_IRI = "https://schema.metadatacenter.org/core/ValueConstraint";

  public static final URI JSON_LD_TYPE_URI = URI.create(JSON_LD_TYPE_IRI);

  /** The model version of a document that holds no standalone value constraint and no binding. */
  public static final Version LEGACY_MODEL_VERSION = Version.fromString("1.6.0");

  /** The model version of a standalone value constraint, of a bound field and of every schema enclosing one. */
  public static final Version EXTENDED_MODEL_VERSION = Version.fromString("1.7.0");

  /** The YAML key of a field's binding. */
  public static final String YAML_CONSTRAINT = "constraint";

  /** The JSON key, beside {@code _valueConstraints}, of a field's binding. */
  public static final String JSON_VALUE_CONSTRAINT_REF = "_valueConstraintRef";

  /** The keys of a binding, in YAML and in JSON. */
  public static final String REFERENCE_ID = "id";
  public static final String REFERENCE_VERSION = "version";

  /** The key, in YAML and inside a standalone JSON {@code _valueConstraints}, that states the datatype. */
  public static final String DATATYPE = "datatype";

  public static final String STRING_DATATYPE = "xsd:string";
  public static final String IRI_DATATYPE = "iri";
}
