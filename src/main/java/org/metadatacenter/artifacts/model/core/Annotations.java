package org.metadatacenter.artifacts.model.core;

import org.metadatacenter.model.validation.AnnotationPolicy;

import java.net.URI;
import java.util.LinkedHashMap;

/**
 * Statements about an artifact, each keyed by the absolute IRI of its predicate. A JSON writer nests
 * them into the artifact with {@code "_annotations": "@nest"} in its {@code @context}, so each key is
 * the predicate itself rather than a term some context would have to define.
 */
public record Annotations(LinkedHashMap<String, AnnotationValue> annotations)
{
  public Annotations
  {
    java.util.Objects.requireNonNull(annotations, "annotations must not be null");
    annotations = new LinkedHashMap<>(annotations);
    annotations.forEach((name, value) -> {
      requireAbsoluteIri(name);
      java.util.Objects.requireNonNull(value, "annotation value must not be null");
    });
  }

  public boolean isEmpty() { return annotations.isEmpty(); }

  public LinkedHashMap<String, AnnotationValue> annotations()
  {
    return new LinkedHashMap<>(annotations);
  }

  /**
   * Refuses an annotation key that is not an unambiguous predicate IRI.
   *
   * @throws IllegalArgumentException if the key is null or not an absolute IRI
   */
  public static String requireAbsoluteIri(String annotationName)
  {
    if (!AnnotationPolicy.isValidKey(annotationName))
      throw new IllegalArgumentException("An annotation key must be an absolute IRI: " + annotationName);
    return annotationName;
  }

  public static Builder builder() { return new Builder(); }

  public static final class Builder
  {
    private LinkedHashMap<String, AnnotationValue> annotations = new LinkedHashMap<>();

    private Builder() {}

    public Builder withAnnotation(String annotationName, AnnotationValue annotationValue)
    {
      annotations.put(requireAbsoluteIri(annotationName), annotationValue);

      return this;
    }

    public Builder withLiteralAnnotation(String annotationName, String literalAnnotationValue)
    {
      annotations.put(requireAbsoluteIri(annotationName), new LiteralAnnotationValue(literalAnnotationValue));

      return this;
    }

    public Builder withIriAnnotation(String annotationName, URI iriAnnotationValue)
    {
      annotations.put(requireAbsoluteIri(annotationName), new IriAnnotationValue(iriAnnotationValue));

      return this;
    }

    public Annotations build()
    {
      return new Annotations(this.annotations);
    }
  }
}
