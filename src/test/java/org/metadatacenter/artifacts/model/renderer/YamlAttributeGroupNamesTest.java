package org.metadatacenter.artifacts.model.renderer;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.*;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class YamlAttributeGroupNamesTest
{
  private LinkedHashMap<String, FieldInstanceArtifact> values()
  {
    var values = new LinkedHashMap<String, FieldInstanceArtifact>();
    values.put("answer", TextFieldInstance.builder().withValue("kept").build());
    return values;
  }

  /** A group sits under {@code children}, so its key may be a metadata key of the mapping that holds it. */
  @ParameterizedTest
  @ValueSource(strings = {"type", "id", "children", "name", "annotations", "isBasedOn", "value"})
  void aGroupKeyedAsAYamlKeySurvivesARoundTrip(String key)
  {
    var element = ElementInstanceArtifact.builder().withJsonLdId(URI.create("urn:element"))
      .withAttributeValueFieldGroup(key, values()).build();
    var instance = TemplateInstanceArtifact.builder().withName("Instance")
      .withIsBasedOn(URI.create("urn:template"))
      .withSingleInstanceElementInstance("Element", element).withAttributeValueFieldGroup(key, values()).build();
    for (boolean compact : List.of(false, true)) {
      var renderer = new YamlArtifactRenderer(compact);
      var read = new YamlArtifactReader().readTemplateInstanceArtifact(renderer.renderTemplateInstanceArtifact(instance));
      var nested = Objects.requireNonNull(read.singleInstanceElementInstances().get("Element"));
      var standalone = new YamlArtifactReader().readElementInstanceArtifact(renderer.renderElementInstanceArtifact(element));
      for (ParentInstanceArtifact parent : List.of(read, nested, standalone)) {
        assertEquals(Set.of(key), parent.attributeValueFieldInstanceGroups().keySet());
        var group = Objects.requireNonNull(parent.attributeValueFieldInstanceGroups().get(key));
        assertEquals(values().keySet(), group.keySet());
        assertEquals("kept", Objects.requireNonNull(group.get("answer")).jsonLdValue().orElseThrow());
      }
      if (!compact) assertEquals(element.jsonLdId(), nested.jsonLdId());
    }
  }
}
