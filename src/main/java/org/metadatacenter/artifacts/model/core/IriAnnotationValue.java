package org.metadatacenter.artifacts.model.core;

import org.metadatacenter.model.validation.IdentifierPolicy;

import java.net.URI;

public record IriAnnotationValue(URI value) implements AnnotationValue<URI>
{
  public IriAnnotationValue
  {
    java.util.Objects.requireNonNull(value, "value must not be null");
    if (!IdentifierPolicy.isValid(value.toString()))
      throw new IllegalArgumentException("An annotation's @id must be an absolute IRI");
  }

  public URI getValue()
  {
    return value;
  }
}
