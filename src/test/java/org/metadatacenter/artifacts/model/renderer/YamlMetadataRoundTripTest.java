package org.metadatacenter.artifacts.model.renderer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.SchemaExtensions;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The metadata an instance and a standalone element carry survive a YAML round trip. The full form
 * writes every piece of it, and the reader keeps every piece it reads. The compact form leaves out what
 * the repository records, its provenance, and keeps what identifies the artifact.
 */
public class YamlMetadataRoundTripTest
{
  private static final URI CREATOR = URI.create("https://metadatacenter.org/users/creator");
  private static final URI MODIFIER = URI.create("https://metadatacenter.org/users/modifier");
  private static final OffsetDateTime CREATED = OffsetDateTime.parse("2024-01-02T03:04:05Z");
  private static final OffsetDateTime MODIFIED = OffsetDateTime.parse("2024-02-03T04:05:06Z");
  private static final URI STUDY = URI.create("https://example.org/Study");
  private static final URI COHORT = URI.create("https://example.org/Cohort");

  private static TemplateInstanceArtifact templateInstance()
  {
    return TemplateInstanceArtifact.builder().withName("Study 1").withDescription("The first study")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-instances/study-1"))
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/study"))
      .withDerivedFrom(URI.create("https://repo.metadatacenter.org/template-instances/study-0"))
      .withJsonLdType(STUDY).withJsonLdType(COHORT)
      .withCreatedBy(CREATOR).withModifiedBy(MODIFIER).withCreatedOn(CREATED).withLastUpdatedOn(MODIFIED)
      .build();
  }

  private static ElementInstanceArtifact elementInstance()
  {
    return ElementInstanceArtifact.builder().withName("Address 1").withDescription("A postal address")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-element-instances/address-1"))
      .withJsonLdType(STUDY).withJsonLdType(COHORT)
      .withCreatedBy(CREATOR).withModifiedBy(MODIFIER).withCreatedOn(CREATED).withLastUpdatedOn(MODIFIED)
      .build();
  }

  @Test public void aTemplateInstanceKeepsItsMetadataThroughTheFullYamlForm()
  {
    TemplateInstanceArtifact original = templateInstance();
    LinkedHashMap<String, Object> yaml = new YamlArtifactRenderer(false).renderTemplateInstanceArtifact(original);

    assertEquals(original, new YamlArtifactReader().readTemplateInstanceArtifact(yaml));
  }

  @Test public void anElementInstanceKeepsItsMetadataThroughTheFullYamlForm()
  {
    ElementInstanceArtifact original = elementInstance();
    LinkedHashMap<String, Object> yaml = new YamlArtifactRenderer(false).renderElementInstanceArtifact(original);

    assertEquals("2024-01-02T03:04:05Z", yaml.get("createdOn"));
    assertEquals(CREATOR.toString(), yaml.get("createdBy"));
    assertEquals("2024-02-03T04:05:06Z", yaml.get("modifiedOn"));
    assertEquals(MODIFIER.toString(), yaml.get("modifiedBy"));
    assertEquals(List.of(STUDY.toString(), COHORT.toString()), yaml.get("instanceType"));
    assertEquals(original, new YamlArtifactReader().readElementInstanceArtifact(yaml));
  }

  @Test public void anElementInstanceWithOneClassWritesItAsAString()
  {
    ElementInstanceArtifact original = ElementInstanceArtifact.builder().withName("Address 1").withJsonLdType(STUDY)
      .build();
    LinkedHashMap<String, Object> yaml = new YamlArtifactRenderer(false).renderElementInstanceArtifact(original);

    assertEquals(STUDY.toString(), yaml.get("instanceType"));
    assertEquals(original, new YamlArtifactReader().readElementInstanceArtifact(yaml));
  }

  @Test public void theCompactFormOfAnElementInstanceKeepsItsIdentityAndLeavesOutItsProvenance()
  {
    LinkedHashMap<String, Object> yaml = new YamlArtifactRenderer(true).renderElementInstanceArtifact(elementInstance());

    assertEquals(List.of("type", "name", "description", "id", "instanceType"), List.copyOf(yaml.keySet()));
  }

  @Test public void aStandaloneElementKeepsItsProvenanceAndExtensionsThroughTheFullYamlForm() throws Exception
  {
    SchemaExtensions extensions = new SchemaExtensions(
      new LinkedHashMap<>(Map.of("openminds", URI.create("https://openminds.om-i.org/vocab/"))),
      (ObjectNode) new ObjectMapper().readTree("{\"openminds:schemaVersion\":\"latest\"}"));
    ElementSchemaArtifact original = ElementSchemaArtifact.builder().withName("Address")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/address"))
      .withCreatedBy(CREATOR).withModifiedBy(MODIFIER).withCreatedOn(CREATED).withLastUpdatedOn(MODIFIED)
      .withFieldSchema(TextField.builder().withName("Street").build())
      .withExtensions(extensions)
      .build();
    LinkedHashMap<String, Object> yaml = new YamlArtifactRenderer(false).renderElementSchemaArtifact(original);

    assertEquals(CREATOR.toString(), yaml.get("createdBy"));
    ElementSchemaArtifact read = new YamlArtifactReader().readElementSchemaArtifact(yaml);
    assertEquals(original.createdBy(), read.createdBy());
    assertEquals(original.modifiedBy(), read.modifiedBy());
    assertEquals(original.createdOn(), read.createdOn());
    assertEquals(original.lastUpdatedOn(), read.lastUpdatedOn());
    assertEquals(extensions, read.extensions());
  }

  /**
   * The YAML form leaves out an empty description, so an instance read from it has none. A template
   * instance requires one, and the same instance read from JSON states it, empty, with its name. Both are
   * written as the same JSON document, with an empty description beside the name.
   */
  @Test public void aTemplateInstanceWithAnEmptyDescriptionIsWrittenAlikeFromJsonAndYaml()
  {
    TemplateInstanceArtifact original = TemplateInstanceArtifact.builder().withName("Study 1").withDescription("")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/study")).build();
    JsonArtifactRenderer json = new JsonArtifactRenderer();
    ObjectNode fromJson = json.renderTemplateInstanceArtifact(new JsonArtifactReader().readTemplateInstanceArtifact(
      json.renderTemplateInstanceArtifact(original)));
    LinkedHashMap<String, Object> yaml = new YamlArtifactRenderer(false).renderTemplateInstanceArtifact(original);
    ObjectNode fromYaml = json.renderTemplateInstanceArtifact(new YamlArtifactReader().readTemplateInstanceArtifact(yaml));

    assertEquals(fromJson.toString(), fromYaml.toString());
    List<String> keys = new java.util.ArrayList<>();
    fromYaml.fieldNames().forEachRemaining(keys::add);
    assertEquals(keys.indexOf("schema:name") + 1, keys.indexOf("schema:description"));
    assertEquals("", fromYaml.get("schema:description").asText());
  }
}
