package org.metadatacenter.artifacts.model.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AnnotationsBuilderTest
{
  private static final String SOURCE = "https://example.org/source";
  private static final String DOI = "https://datacite.com/doi";

  @Test public void testLiteralAndIriAnnotationsMixed()
  {
    URI doi = URI.create("https://doi.org/10.82658/8vc1");
    Annotations annotations = Annotations.builder()
      .withLiteralAnnotation(SOURCE, "manual")
      .withIriAnnotation(DOI, doi)
      .build();

    AnnotationValue source = annotations.annotations().get(SOURCE);
    AnnotationValue doiAnn = annotations.annotations().get(DOI);

    assertInstanceOf(LiteralAnnotationValue.class, source);
    assertEquals("manual", ((LiteralAnnotationValue) source).getValue());
    assertInstanceOf(IriAnnotationValue.class, doiAnn);
    assertEquals(doi, ((IriAnnotationValue) doiAnn).getValue());
  }

  @Test public void testWithAnnotationGenericPath()
  {
    // The generic withAnnotation(name, AnnotationValue) overload accepts a pre-built
    // AnnotationValue rather than constructing one from a String / URI.
    LiteralAnnotationValue lit = new LiteralAnnotationValue("preset");
    Annotations annotations = Annotations.builder()
      .withAnnotation("http://www.w3.org/2000/01/rdf-schema#comment", lit)
      .build();

    assertEquals(lit, annotations.annotations().get("http://www.w3.org/2000/01/rdf-schema#comment"));
  }

  @Test public void testAnnotationsPreserveInsertionOrder()
  {
    // Builder uses a LinkedHashMap internally; entries must surface in insertion order.
    List<String> order = List.of("https://example.org/z", "https://example.org/a", "https://example.org/m");
    Annotations annotations = Annotations.builder()
      .withLiteralAnnotation(order.get(0), "1")
      .withLiteralAnnotation(order.get(1), "2")
      .withLiteralAnnotation(order.get(2), "3")
      .build();

    List<String> keys = new ArrayList<>(annotations.annotations().keySet());
    assertEquals(order, keys);
    // And iterating Map.Entry sees the same order.
    List<String> entryKeys = new ArrayList<>();
    for (Map.Entry<String, AnnotationValue> e : annotations.annotations().entrySet())
      entryKeys.add(e.getKey());
    assertEquals(order, entryKeys);
    assertTrue(annotations.annotations() instanceof java.util.LinkedHashMap);
  }

  @ParameterizedTest
  @ValueSource(strings = { "https://example.org/a/b", "https://example.org/a:b", "urn:uuid:7c7a0f4e-0000-4000-8000-000000000000",
    "https://例え.org/名", "urn:note", "mailto:someone@example.org" })
  public void testAbsoluteIriKeysAreAccepted(String key)
  {
    assertEquals(List.of(key),
      new ArrayList<>(Annotations.builder().withLiteralAnnotation(key, "v").build().annotations().keySet()));
  }

  @ParameterizedTest
  @ValueSource(strings = { "", "note", "relative/path", "rdfs:comment", "ex:note", "#fragment", "_:b0", "https://example.org/a b" })
  public void testEveryBuilderMethodRefusesAKeyThatIsNoAbsoluteIri(String key)
  {
    String message = "An annotation key must be an absolute IRI: " + key;
    assertEquals(message, assertThrows(IllegalArgumentException.class,
      () -> Annotations.builder().withLiteralAnnotation(key, "v")).getMessage());
    assertEquals(message, assertThrows(IllegalArgumentException.class,
      () -> Annotations.builder().withIriAnnotation(key, URI.create("https://example.org/v"))).getMessage());
    assertEquals(message, assertThrows(IllegalArgumentException.class,
      () -> Annotations.builder().withAnnotation(key, new LiteralAnnotationValue("v"))).getMessage());
  }

  @ParameterizedTest
  @ValueSource(strings = { "", "note", "relative/path", "rdfs:comment", "ex:note", "_:b0" })
  public void testTheConstructorRefusesAKeyThatIsNoAbsoluteIri(String key)
  {
    LinkedHashMap<String, AnnotationValue> values = new LinkedHashMap<>();
    values.put(SOURCE, new LiteralAnnotationValue("kept"));
    values.put(key, new LiteralAnnotationValue("v"));
    assertEquals("An annotation key must be an absolute IRI: " + key,
      assertThrows(IllegalArgumentException.class, () -> new Annotations(values)).getMessage());
  }

  @Test public void refusesInvalidValuesEvenWhenSuppliedDirectly()
  {
    assertThrows(IllegalArgumentException.class, () -> Annotations.builder().withIriAnnotation(SOURCE, URI.create("relative")));
    assertThrows(NullPointerException.class, () -> Annotations.builder().withAnnotation(SOURCE, null).build());
  }

  @Test public void testTheConstructorRefusesANullKey()
  {
    LinkedHashMap<String, AnnotationValue> values = new LinkedHashMap<>();
    values.put(null, new LiteralAnnotationValue("v"));
    assertThrows(IllegalArgumentException.class, () -> new Annotations(values));
  }
}
