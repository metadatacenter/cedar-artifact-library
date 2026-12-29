package org.metadatacenter.artifacts.model.reader;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The binding checks inspect a field without asking for its keys, so the keys asked of an unbound field, which the
 * parity test compares with the TypeScript library's, are unchanged.
 */
class ValueConstraintKeyTrackingTest
{
  private static LinkedHashMap<String, Object> tracked(String source) throws Exception
  {
    return YamlKeyTracking.track(ArtifactSourceParser.yaml(source));
  }

  @Test
  void unboundFieldIsNotAskedForABinding() throws Exception
  {
    LinkedHashMap<String, Object> source = tracked("""
      type: text-field
      name: Name
      modelVersion: 1.6.0
      minLength: 1
      """);

    new YamlArtifactReader().readFieldSchemaArtifact(source);

    Map<String, Set<String>> asked = YamlKeyTracking.askedKeys(source);
    Set<String> rootAsked = Objects.requireNonNull(asked.get(""));
    for (String key : Set.of("constraint", "valueDomain", "value-domain", "constraintIri", "value"))
      assertFalse(rootAsked.contains(key), key);
  }

  @Test
  void boundFieldUsesItsBindingKeys() throws Exception
  {
    LinkedHashMap<String, Object> source = tracked("""
      type: text-field
      name: Specimen ID
      constraint:
        id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001
        version: 1.2.2
      modelVersion: 1.7.0
      """);

    new YamlArtifactReader().readFieldSchemaArtifact(source);

    Map<String, Set<String>> asked = YamlKeyTracking.askedKeys(source);
    assertTrue(Objects.requireNonNull(asked.get("")).contains("constraint"));
    assertEquals(Set.of("id", "version"), asked.get("/constraint"));
  }

  @Test
  void boundTemporalFieldUsesItsBindingKeysAndItsOwnPresentation() throws Exception
  {
    LinkedHashMap<String, Object> source = tracked("""
      type: temporal-field
      name: Collection time
      constraint:
        id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000012
        version: 1.0.0
      modelVersion: 1.7.0
      granularity: minute
      inputTimeFormat: 24h
      timezoneEnabled: true
      default: "12:30Z"
      """);

    new YamlArtifactReader().readFieldSchemaArtifact(source);

    Map<String, Set<String>> asked = YamlKeyTracking.askedKeys(source);
    assertTrue(Objects.requireNonNull(asked.get("")).containsAll(Set.of("constraint", "granularity", "inputTimeFormat", "timezoneEnabled",
      "default")));
    assertEquals(Set.of("id", "version"), asked.get("/constraint"));
  }
}
