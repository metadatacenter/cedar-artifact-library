package org.metadatacenter.artifacts.model.valueconstraint;

import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.Version;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.NUMERIC_DEFINITION;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.NUMERIC_ID;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.TEXT_DEFINITION;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.TEXT_ID;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.definition;

/** The bounds and identity rules of a resolver over an explicit set of revisions. */
class MapValueConstraintResolverTest
{
  private final ValueConstraintArtifact text = definition(TEXT_DEFINITION);
  private final ValueConstraintArtifact numeric = definition(NUMERIC_DEFINITION);

  @Test
  void looksUpEachRevisionByItsIri()
  {
    MapValueConstraintResolver resolver = MapValueConstraintResolver.of(List.of(text, numeric));

    assertEquals(2, resolver.size());
    assertEquals(Optional.of(text), resolver.lookup(URI.create(TEXT_ID)));
    assertEquals(Optional.of(numeric), resolver.lookup(URI.create(NUMERIC_ID)));
    assertEquals(Optional.empty(),
      resolver.lookup(URI.create("https://repo.metadatacenter.org/value-constraints/unknown")));
  }

  @Test
  void acceptsExactlyTheStatedBoundAndRefusesANegativeOne()
  {
    assertEquals(0, MapValueConstraintResolver.of(List.of(), 0).size());
    assertEquals(1, MapValueConstraintResolver.of(List.of(text), 1).size());
    assertThrows(IllegalArgumentException.class, () -> MapValueConstraintResolver.of(List.of(), -1));
  }

  @Test
  void refusesARevisionWithoutAnIriAndTwoRevisionsSharingOne()
  {
    ValueConstraintArtifact anonymous = ValueConstraintArtifact.builder(text).withoutJsonLdId().build();
    assertThrows(IllegalArgumentException.class, () -> MapValueConstraintResolver.of(anonymous));

    ValueConstraintArtifact renamed = ValueConstraintArtifact.builder(text).withName("Specimen code").build();
    assertThrows(IllegalArgumentException.class, () -> MapValueConstraintResolver.of(text, renamed));
    ValueConstraintArtifact later = ValueConstraintArtifact.builder(text).withVersion(new Version(9, 0, 0)).build();
    assertThrows(IllegalArgumentException.class, () -> MapValueConstraintResolver.of(text, later));
  }

  @Test
  void holdsARevisionGivenTwiceOnce()
  {
    assertEquals(1, MapValueConstraintResolver.of(text, ValueConstraintArtifact.builder(text).build()).size());
  }
}
