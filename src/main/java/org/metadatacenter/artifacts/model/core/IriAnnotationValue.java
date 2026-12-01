package org.metadatacenter.artifacts.model.core;

import java.net.URI;

public record IriAnnotationValue(URI value) implements AnnotationValue<URI>
{
  public IriAnnotationValue
  {
    java.util.Objects.requireNonNull(value, "value must not be null");
  }

  public URI getValue()
  {
    return value;
  }
}
