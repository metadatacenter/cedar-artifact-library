package org.metadatacenter.artifacts.model.renderer;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TextFieldInstance;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Round-trip contract for the standalone element-instance form: a top-level
 * {@code type: element-instance} YAML document, and the bare JSON-LD object on the JSON
 * side. The nested form (an element instance inside a template instance) predates this
 * and is covered by the template-instance round-trip tests; standalone documents exist
 * so an element instance can travel as a first-class artifact.
 */
public class StandaloneElementInstanceRoundTripTest
{
  @Test public void yamlRoundTripPreservesAStandaloneElementInstance()
  {
    ElementInstanceArtifact original = ElementInstanceArtifact.builder()
      .withName("Address")
      .withDescription("A postal address element instance")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-element-instances/aaaa1111-2222-3333-4444-555566667777"))
      .withSingleInstanceFieldInstance("street", TextFieldInstance.builder().withValue("Main St").build())
      .withMultiInstanceFieldInstances("tags", List.of(
        TextFieldInstance.builder().withValue("home").build(),
        TextFieldInstance.builder().withValue("billing").build()))
      .withSingleInstanceElementInstance("inner", ElementInstanceArtifact.builder()
        .withSingleInstanceFieldInstance("note", TextFieldInstance.builder().withValue("n1").build())
        .build())
      .build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    YamlArtifactReader reader = new YamlArtifactReader();

    LinkedHashMap<String, Object> rendering = renderer.renderElementInstanceArtifact(original);

    assertEquals("element-instance", rendering.get("type"));
    assertEquals("Address", rendering.get("name"));

    // Field instances read back as the generic FieldInstanceArtifactRecord (the per-type
    // record class is a schema-side fact the instance doesn't carry), so the round-trip
    // contract is a rendering fixpoint rather than model equality.
    ElementInstanceArtifact roundTripped = reader.readElementInstanceArtifact(rendering);
    assertEquals(rendering, renderer.renderElementInstanceArtifact(roundTripped));
    assertEquals(original.jsonLdId(), roundTripped.jsonLdId());
    assertEquals(original.name(), roundTripped.name());
    assertEquals(original.description(), roundTripped.description());
    assertEquals(original.childKeys(), roundTripped.childKeys());
    assertEquals("Main St",
      Objects.requireNonNull(roundTripped.singleInstanceFieldInstances().get("street")).jsonLdValue().orElseThrow());
    assertEquals(List.of("home", "billing"),
      Objects.requireNonNull(roundTripped.multiInstanceFieldInstances().get("tags")).stream()
        .map(f -> f.jsonLdValue().orElseThrow()).toList());
    assertEquals("n1",
      Objects.requireNonNull(
          Objects.requireNonNull(roundTripped.singleInstanceElementInstances().get("inner"))
            .singleInstanceFieldInstances().get("note")).jsonLdValue().orElseThrow());
  }

  @Test public void yamlRoundTripPreservesAnEmptySkeleton()
  {
    ElementInstanceArtifact original = ElementInstanceArtifact.builder()
      .withName("Address")
      .build();

    LinkedHashMap<String, Object> rendering =
      new YamlArtifactRenderer(false).renderElementInstanceArtifact(original);

    assertEquals("element-instance", rendering.get("type"),
      "an empty skeleton must still render as a typed document");

    ElementInstanceArtifact roundTripped = new YamlArtifactReader().readElementInstanceArtifact(rendering);
    assertEquals(original, roundTripped);  // no field instances, so model equality holds
  }

  @Test public void emptyEntriesInAMultiInstanceElementListSurviveTheYamlRoundTrip()
  {
    // Entry count is information: an appended-but-not-yet-filled element instance must not vanish.
    // Empty entries render as `type: element-instance` stubs and classify as elements on read.
    ElementInstanceArtifact emptyEntry = ElementInstanceArtifact.builder()
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-element-instances/bbbb1111-2222-3333-4444-555566667777"))
      .build();
    ElementInstanceArtifact filledEntry = ElementInstanceArtifact.builder()
      .withSingleInstanceFieldInstance("street", TextFieldInstance.builder().withValue("Second St").build())
      .build();
    ElementInstanceArtifact original = ElementInstanceArtifact.builder()
      .withName("Outer")
      .withMultiInstanceElementInstances("addresses", List.of(emptyEntry, filledEntry))
      .build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderElementInstanceArtifact(original);

    ElementInstanceArtifact roundTripped = new YamlArtifactReader().readElementInstanceArtifact(rendering);
    List<ElementInstanceArtifact> entries = Objects.requireNonNull(roundTripped.multiInstanceElementInstances().get("addresses"));
    assertEquals(2, entries.size(), "both entries must survive; got: " + rendering);
    assertEquals(emptyEntry.jsonLdId(), entries.get(0).jsonLdId(),
      "the empty entry keeps its position and id; got: " + rendering);
    assertEquals("Second St",
      Objects.requireNonNull(entries.get(1).singleInstanceFieldInstances().get("street")).jsonLdValue().orElseThrow());
    assertEquals(rendering, renderer.renderElementInstanceArtifact(roundTripped), "fixpoint");
  }

  @Test public void fullYamlPreservesIdentifiedEmptySingleElementsAtAnyDepth()
  {
    URI childId = URI.create("https://example.org/occurrences/child");
    ElementInstanceArtifact child = ElementInstanceArtifact.builder()
      .withJsonLdId(childId)
      .withSingleInstanceFieldInstance("note", TextFieldInstance.builder().build())
      .build();
    ElementInstanceArtifact parent = ElementInstanceArtifact.builder()
      .withSingleInstanceElementInstance("child", child)
      .withSingleInstanceElementInstance("unset", ElementInstanceArtifact.builder().build())
      .build();
    TemplateInstanceArtifact instance = TemplateInstanceArtifact.builder()
      .withName("Study")
      .withIsBasedOn(URI.create("https://example.org/templates/study"))
      .withSingleInstanceElementInstance("parent", parent)
      .build();

    YamlArtifactRenderer writer = new YamlArtifactRenderer(false);
    var full = writer.renderTemplateInstanceArtifact(instance);
    var restored = new YamlArtifactReader().readTemplateInstanceArtifact(full);
    var children = Objects.requireNonNull(restored.singleInstanceElementInstances().get("parent"))
      .singleInstanceElementInstances();
    assertEquals(childId, Objects.requireNonNull(children.get("child")).jsonLdId().orElseThrow());
    assertFalse(children.containsKey("unset"));
    assertEquals(full, writer.renderTemplateInstanceArtifact(restored));
    assertFalse(new YamlArtifactRenderer(true).renderTemplateInstanceArtifact(instance).containsKey("children"));
  }

  @Test public void emptyEntriesInATemplateInstanceSurviveTheYamlRoundTrip()
  {
    // Same contract as the element-level test, at the real usage level: a template
    // instance's repeated element keeps its appended-but-empty entries.
    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder()
      .withName("Study record")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/cccc1111-2222-3333-4444-555566667777"))
      .withMultiInstanceElementInstances("addresses", List.of(
        ElementInstanceArtifact.builder().build(),
        ElementInstanceArtifact.builder()
          .withSingleInstanceFieldInstance("street", TextFieldInstance.builder().withValue("Main St").build())
          .build()))
      .build();

    LinkedHashMap<String, Object> rendering =
      new YamlArtifactRenderer(false).renderTemplateInstanceArtifact(original);
    TemplateInstanceArtifact roundTripped =
      new YamlArtifactReader().readTemplateInstanceArtifact(rendering);

    List<ElementInstanceArtifact> entries = Objects.requireNonNull(roundTripped.multiInstanceElementInstances().get("addresses"));
    assertEquals(2, entries.size(),
      "both entries must survive as elements, not collapse to fields; got: " + rendering);
    assertEquals("Main St",
      Objects.requireNonNull(entries.get(1).singleInstanceFieldInstances().get("street")).jsonLdValue().orElseThrow());
  }

  @SuppressWarnings("unchecked")
  @Test public void compactYamlKeepsOnlyTheRootElementInstanceIdentifier()
  {
    URI rootId = URI.create(
      "https://repo.metadatacenter.org/template-element-instances/aaaa1111-2222-3333-4444-555566667777");
    URI childId = URI.create(
      "https://repo.metadatacenter.org/template-element-instances/bbbb1111-2222-3333-4444-555566667777");
    ElementInstanceArtifact original = ElementInstanceArtifact.builder()
      .withName("Outer")
      .withJsonLdId(rootId)
      .withSingleInstanceElementInstance("address", ElementInstanceArtifact.builder()
        .withJsonLdId(childId)
        .withSingleInstanceFieldInstance("street", TextFieldInstance.builder().withValue("Main St").build())
        .build())
      .build();

    LinkedHashMap<String, Object> compact =
      new YamlArtifactRenderer(true).renderElementInstanceArtifact(original);
    LinkedHashMap<String, Object> full =
      new YamlArtifactRenderer(false).renderElementInstanceArtifact(original);
    LinkedHashMap<String, Object> compactChild = Objects.requireNonNull((LinkedHashMap<String, Object>)
      ((LinkedHashMap<String, Object>) Objects.requireNonNull(compact.get("children"))).get("address"));
    LinkedHashMap<String, Object> fullChild = Objects.requireNonNull((LinkedHashMap<String, Object>)
      ((LinkedHashMap<String, Object>) Objects.requireNonNull(full.get("children"))).get("address"));

    assertEquals(rootId.toString(), compact.get("id"));
    assertFalse(compactChild.containsKey("id"));
    assertEquals(childId.toString(), fullChild.get("id"));
  }

  @SuppressWarnings("unchecked")
  @Test public void compactYamlOmitsTheIdentifierFromAnEmptyRepeatedElementStub()
  {
    URI childId = URI.create(
      "https://repo.metadatacenter.org/template-element-instances/bbbb1111-2222-3333-4444-555566667777");
    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder()
      .withName("Study record")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/cccc1111-2222-3333-4444-555566667777"))
      .withMultiInstanceElementInstances("addresses", List.of(
        ElementInstanceArtifact.builder().withJsonLdId(childId).build()))
      .build();

    LinkedHashMap<String, Object> compact =
      new YamlArtifactRenderer(true).renderTemplateInstanceArtifact(original);
    LinkedHashMap<String, Object> full =
      new YamlArtifactRenderer(false).renderTemplateInstanceArtifact(original);
    List<LinkedHashMap<String, Object>> compactEntries = Objects.requireNonNull((List<LinkedHashMap<String, Object>>)
      ((LinkedHashMap<String, Object>) Objects.requireNonNull(compact.get("children"))).get("addresses"));
    List<LinkedHashMap<String, Object>> fullEntries = Objects.requireNonNull((List<LinkedHashMap<String, Object>>)
      ((LinkedHashMap<String, Object>) Objects.requireNonNull(full.get("children"))).get("addresses"));

    assertEquals("element-instance", compactEntries.get(0).get("type"));
    assertFalse(compactEntries.get(0).containsKey("id"));
    assertEquals(childId.toString(), fullEntries.get(0).get("id"));
  }

  @Test public void childlessElementInstancesStayElementsAcrossTheJsonRoundTrip()
  {
    // The JSON reader classifies a nested object as an element by the presence of @context;
    // the renderer must therefore emit one even when there are no children to map, or an
    // all-empty element instance reads back as an IRI field value.
    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder()
      .withName("Study record")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/cccc1111-2222-3333-4444-555566667777"))
      .withMultiInstanceElementInstances("addresses", List.of(
        ElementInstanceArtifact.builder()
          .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-element-instances/dddd1111-2222-3333-4444-555566667777"))
          .build()))
      .build();

    ObjectNode rendering = new JsonArtifactRenderer().renderTemplateInstanceArtifact(original);
    assertTrue(rendering.path("addresses").get(0).has("@context"),
      "a childless element instance must still carry @context; got: " + rendering.path("addresses"));

    TemplateInstanceArtifact roundTripped = new JsonArtifactReader().readTemplateInstanceArtifact(rendering);
    assertTrue(roundTripped.multiInstanceElementInstances().containsKey("addresses"),
      "the entry must read back as an element, not a field; got: " + roundTripped.multiInstanceFieldInstances());
    assertEquals(1, roundTripped.multiInstanceElementInstances().get("addresses").size());
  }

  @Test public void yamlReaderRejectsAWrongDocumentType()
  {
    LinkedHashMap<String, Object> templateInstanceDocument = new LinkedHashMap<>();
    templateInstanceDocument.put("type", "instance");
    templateInstanceDocument.put("name", "Not an element instance");

    assertThrows(ArtifactParseException.class,
      () -> new YamlArtifactReader().readElementInstanceArtifact(templateInstanceDocument));
  }

  @Test public void jsonRenderReadRenderReachesAFixpoint()
  {
    // Strict model equality doesn't hold across the JSON boundary for a context-less
    // instance (the renderer mints the deterministic default @context, which the reader
    // then carries). The contract is a fixpoint instead: after one render+read, a second
    // render+read changes nothing.
    ElementInstanceArtifact original = ElementInstanceArtifact.builder()
      .withName("Address")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-element-instances/aaaa1111-2222-3333-4444-555566667777"))
      .withSingleInstanceFieldInstance("street", TextFieldInstance.builder().withValue("Main St").build())
      .build();

    JsonArtifactRenderer renderer = new JsonArtifactRenderer();
    JsonArtifactReader reader = new JsonArtifactReader();

    ObjectNode firstRendering = renderer.renderElementInstanceArtifact(original);
    ElementInstanceArtifact firstRead = reader.readElementInstanceArtifact(firstRendering);
    ObjectNode secondRendering = renderer.renderElementInstanceArtifact(firstRead);
    ElementInstanceArtifact secondRead = reader.readElementInstanceArtifact(secondRendering);

    assertEquals(firstRead, secondRead);
    assertEquals(firstRendering, secondRendering);
    assertEquals("Main St", secondRendering.path("street").path("@value").asText(),
      "the field value must survive the JSON boundary; got: " + secondRendering);
    // The child property mapping is not the renderer's to invent: an element instance built without
    // a context has none, and the IRI belongs to the template, which InstanceInflater applies. What
    // has to survive is the @context itself, since its presence is what marks a nested object as an
    // element instance rather than an IRI field value.
    assertTrue(secondRendering.has("@context"),
      "an element instance must carry an @context; got: " + secondRendering);
    assertFalse(secondRendering.path("@context").has("street"),
      "a child mapping must not be invented from the child's name; got: " + secondRendering);
  }
}
