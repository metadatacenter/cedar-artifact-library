package org.metadatacenter.artifacts.model.core;

public record LiteralAnnotationValue(String value) implements AnnotationValue<String>
{
  public LiteralAnnotationValue
  {
    java.util.Objects.requireNonNull(value, "value must not be null");
  }

  public String getValue()
  {
    return value;
  }
}
