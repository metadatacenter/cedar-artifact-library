package org.metadatacenter.artifacts.model.reader;

import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.core.fields.constraints.ConstraintLinks;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Which keys of a YAML document count as read. A key counts when the reader asks for it, tests for it
 * or iterates the mapping that holds it, and not when it is looked at during an untracked walk. The keys
 * asked for in each mapping are what the TypeScript library's reader is compared with, and a key no one
 * asked for is refused.
 */
public class YamlKeyTrackingTest
{
  private static LinkedHashMap<String, Object> document()
  {
    LinkedHashMap<String, Object> inner = new LinkedHashMap<>();
    inner.put("x", 1);
    inner.put("y", 2);
    LinkedHashMap<String, Object> entry = new LinkedHashMap<>();
    entry.put("z", 3);
    List<Object> list = new ArrayList<>();
    list.add(entry);
    LinkedHashMap<String, Object> root = new LinkedHashMap<>();
    root.put("a", "1");
    root.put("b", "2");
    root.put("c/d~e", inner);
    root.put("list", list);
    return root;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> at(Map<String, Object> map, String key)
  {
    return (Map<String, Object>) Objects.requireNonNull(map.get(key));
  }

  @Test public void trackingATrackedDocumentReturnsItUnchanged()
  {
    LinkedHashMap<String, Object> tracked = YamlKeyTracking.track(document());

    assertSame(tracked, YamlKeyTracking.track(tracked));
  }

  @Test public void eachWayOfAskingForAKeyCountsIt()
  {
    LinkedHashMap<String, Object> tracked = YamlKeyTracking.track(document());
    tracked.get("a");
    tracked.containsKey("b");
    assertEquals(1, at(tracked, "c/d~e").getOrDefault("x", 0));
    assertEquals(0, at(tracked, "c/d~e").getOrDefault("w", 0));
    @SuppressWarnings("unchecked")
    Map<String, Object> entry = (Map<String, Object>) ((List<Object>) Objects.requireNonNull(tracked.get("list"))).get(0);
    entry.containsKey("z");

    assertEquals(Map.of("", Set.of("a", "b", "c/d~e", "list"), "/c~1d~0e", Set.of("x", "w"), "/list/0", Set.of("z")),
      YamlKeyTracking.askedKeys(tracked));
  }

  @Test public void iteratingAMappingCountsEveryKeyItHolds()
  {
    for (int way = 0; way < 4; way++) {
      LinkedHashMap<String, Object> tracked = YamlKeyTracking.track(document());
      Map<String, Object> inner = at(tracked, "c/d~e");
      switch (way) {
        case 0 -> assertEquals(Set.of("x", "y"), inner.keySet());
        case 1 -> assertEquals(List.of(1, 2), List.copyOf(inner.values()));
        case 2 -> assertEquals(2, inner.entrySet().size());
        default -> inner.forEach((key, value) -> {});
      }
      assertEquals(Set.of("x", "y"), YamlKeyTracking.askedKeys(tracked).get("/c~1d~0e"), "way " + way);
    }
  }

  @Test public void anUntrackedWalkCountsNothing()
  {
    LinkedHashMap<String, Object> tracked = YamlKeyTracking.track(document());
    YamlKeyTracking.untracked(() -> {
      tracked.get("a");
      tracked.containsKey("b");
      tracked.getOrDefault("a", null);
      tracked.keySet();
      tracked.values();
      tracked.entrySet();
      tracked.forEach((key, value) -> {});
    });

    assertEquals(Set.of(), YamlKeyTracking.askedKeys(tracked).get(""));
  }

  @Test public void theFirstKeyNoOneAskedForIsRefusedWithItsPath()
  {
    LinkedHashMap<String, Object> tracked = YamlKeyTracking.track(document());
    tracked.keySet();
    at(tracked, "c/d~e").get("x");

    ArtifactParseException refusal = Refusals.parseRefusal(() -> YamlKeyTracking.requireUsed(tracked));

    assertEquals("y at /c/d~e", refusal.getFieldKey() + " at " + refusal.getPath());
  }

  @Test public void aKeyCountedAsUsedIsNotRefused()
  {
    LinkedHashMap<String, Object> tracked = YamlKeyTracking.track(document());
    tracked.keySet();
    at(tracked, "c/d~e").keySet();
    YamlKeyTracking.use(YamlKeyTracking.untracked(() -> {
      @SuppressWarnings("unchecked")
      Map<String, Object> entry = (Map<String, Object>) ((List<Object>) Objects.requireNonNull(tracked.get("list"))).get(0);
      return entry;
    }), "z");

    YamlKeyTracking.requireUsed(tracked);
  }

  // The links vocabulary is two keys, and the reader asks for both whether an entry states one or both,
  // as the TypeScript reader does.
  @Test public void readingConstraintLinksAsksForBothOfTheirKeys()
  {
    OntologyValueConstraint ontology = new OntologyValueConstraint(URI.create("https://data.bioontology.org/ontologies/DOID"),
      "DOID", "Human Disease Ontology", Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
      Optional.of(new ConstraintLinks("https://example.org/doid", null)));
    LinkedHashMap<String, Object> tracked = YamlKeyTracking.track(new YamlArtifactRenderer(false)
      .renderFieldSchemaArtifact(ControlledTermField.builder().withName("Disease").withOntologyValueConstraint(ontology).build()));

    new YamlArtifactReader().readFieldSchemaArtifact(tracked);

    assertEquals(Set.of("landingPage", "icon"), YamlKeyTracking.askedKeys(tracked).get("/values/0/links"));
  }
}
