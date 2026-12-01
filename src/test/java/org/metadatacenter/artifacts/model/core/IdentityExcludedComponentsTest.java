package org.metadatacenter.artifacts.model.core;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Which nulls a document stated, and which keys a stored value schema required, are kept beside an
 * artifact but are no part of its identity. Any two of a kind are equal, so artifacts that differ only
 * there are equal; neither is equal to anything else.
 */
public class IdentityExcludedComponentsTest
{
  @Test public void anyTwoStatedNullsAreEqualAndEqualToNothingElse()
  {
    StatedNulls some = StatedNulls.of(Set.of("rdfs:label"));

    assertEquals(StatedNulls.NONE, some);
    assertEquals(StatedNulls.NONE.hashCode(), some.hashCode());
    assertNotEquals(some, Set.of("rdfs:label"));
    assertNotEquals(some, null);
  }

  @Test public void anyTwoStoredValueRequirementsAreEqualAndEqualToNothingElse()
  {
    StoredValueRequirements some = new StoredValueRequirements(Map.of("Title", List.of("@value")));

    assertEquals(new StoredValueRequirements(Map.of()), some);
    assertEquals(new StoredValueRequirements(Map.of()).hashCode(), some.hashCode());
    assertEquals(List.of("@value"), some.of("Title"));
    assertNotEquals(some, Map.of("Title", List.of("@value")));
    assertNotEquals(some, null);
  }
}
