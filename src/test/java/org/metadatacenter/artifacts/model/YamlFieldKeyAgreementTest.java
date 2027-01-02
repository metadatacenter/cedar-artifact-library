package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.reader.ArtifactSourceParser;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Stored JSON can carry a setting its field type has no use for. Whatever the JSON reader accepts, the YAML the library
 * writes of it is YAML the library reads.
 */
class YamlFieldKeyAgreementTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();

  @ParameterizedTest
  @ValueSource(strings = {"text-field", "text-area-field", "email-field", "phone-number-field", "link-field", "ext-orcid-field",
    "ext-ror-field", "ext-pfas-field", "ext-rrid-field", "ext-pubmed-field", "ext-nih-grant-id-field", "ext-doi-field", "attribute-value-field",
    "boolean-field", "duration-field", "static-page-break", "static-section-break", "static-rich-text, content: a",
    "static-image, content: 'https://e.org/a.png'", "static-youtube-video, content: 'https://youtu.be/abcdefghijk'",
    "numeric-field, datatype: 'xsd:int'", "temporal-field, datatype: 'xsd:date', granularity: day",
    "radio-field, values: [{label: a}]", "checkbox-field, values: [{label: a}]",
    "single-select-list-field, values: [{label: a}]", "multi-select-list-field, values: [{label: a}]",
    "controlled-term-field, datatype: iri, values: [{type: term, termIri: 'https://e.org/t', termLabel: t}]"})
  void everySettingStoredJsonCarriesIsWrittenOnlyWhereItIsRead(String type) throws Exception
  {
    TemplateSchemaArtifact template = new YamlArtifactReader(true).readTemplateSchemaArtifact(ArtifactSourceParser.yaml(
      "type: template\nname: T\nchildren:\n- {key: F, name: F, type: " + type
        + (type.startsWith("static-") ? "" : ", configuration: {propertyIri: 'https://e.org/p'}") + "}\n"));
    ObjectNode json = new JsonArtifactRenderer().renderTemplateSchemaArtifact(template);
    ObjectNode stored = (ObjectNode) json.at("/properties/F");
    if (stored.has("items"))
      stored = (ObjectNode) json.at("/properties/F/items");
    ObjectNode ui = (ObjectNode) stored.get("_ui");
    for (Map.Entry<String, Object> setting : Map.<String, Object>of("valueRecommendationEnabled", true, "hidden", true,
      "continuePreviousLine", true, "_size", Map.of("width", 10, "height", 20)).entrySet())
      ui.set(setting.getKey(), MAPPER.valueToTree(setting.getValue()));
    TemplateSchemaArtifact read = new JsonArtifactReader().readTemplateSchemaArtifact(json);
    for (boolean compact : List.of(false, true)) {
      var yaml = new YamlArtifactRenderer(compact).renderTemplateSchemaArtifact(read);
      var again = assertDoesNotThrow(() -> new YamlArtifactReader(compact).readTemplateSchemaArtifact(yaml), yaml.toString());
      assertEquals(yaml, new YamlArtifactRenderer(compact).renderTemplateSchemaArtifact(again));
    }
  }
}
