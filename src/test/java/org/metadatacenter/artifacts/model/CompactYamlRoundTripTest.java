package org.metadatacenter.artifacts.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.yaml.snakeyaml.Yaml;

import java.net.URI;
import java.net.URL;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The compact YAML form names only the artifact at the document root. It leaves out repository-owned
 * identities below that root together with the model version, version, status and provenance. A read
 * and second compact render must reach a fixpoint over the same template battery the full-form round
 * trip uses.
 *
 * <p>The round trip is
 *
 * <pre>{@code
 *   fullYamlMap
 *     -> YamlArtifactReader                    -> TemplateSchemaArtifact
 *     -> YamlArtifactRenderer(compact)         -> compactYamlMap
 *     -> YamlArtifactReader(isCompact = true)  -> TemplateSchemaArtifact
 *     -> YamlArtifactRenderer(compact)         -> regeneratedCompactYamlMap
 * }</pre>
 *
 * and the two compact maps must be structurally equal. Reading compact input needs the compact
 * reader: the ordinary one rejects it over the absent model version, which is what the CLI's
 * {@code -cy} flag selects on the way in as well as on the way out.
 *
 * <p>A fixpoint cannot see what the compact writer leaves out, since a key missing from the first
 * compact map is missing from the second as well. The compact form is therefore also compared with
 * the full form of the same artifact: with the documented keys removed from the full form, the two
 * must be equal.
 *
 * <p>Sister test: {@link TemplateBatteryYamlRoundTripTest}, which closes the same loop through the
 * full form and the JSON pair.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class CompactYamlRoundTripTest
{
  private static final String FIXTURES_RESOURCE = "templates-yaml";

  /** What the compact form drops, and what must therefore not appear in it. */
  private static final List<String> SYSTEM_RECORDED_KEYS =
    List.of("modelVersion", "version", "status", "createdOn", "createdBy", "modifiedOn", "modifiedBy");

  /** Keys of each artifact in the full form that the compact form leaves out at every depth. */
  private static final List<String> KEYS_COMPACT_FORM_DROPS =
    List.of("modelVersion", "version", "status", "previousVersion", "derivedFrom", "createdOn", "createdBy",
      "modifiedOn", "modifiedBy");

  private YamlArtifactReader fullReader;
  private YamlArtifactReader compactReader;
  private YamlArtifactRenderer compactRenderer;
  private YamlArtifactRenderer fullRenderer;

  @BeforeEach public void setUp()
  {
    fullReader = new YamlArtifactReader();
    compactReader = new YamlArtifactReader(true);
    compactRenderer = new YamlArtifactRenderer(true);
    fullRenderer = new YamlArtifactRenderer(false);
  }

  @ParameterizedTest(name = "{0}") @MethodSource("templates")
  public void compactFormReachesARenderingFixpoint(String displayName, Path yamlFile) throws Exception
  {
    TemplateSchemaArtifact fromFull = fullReader.readTemplateSchemaArtifact(parse(yamlFile));

    LinkedHashMap<String, Object> compact = compactRenderer.renderTemplateSchemaArtifact(fromFull);
    TemplateSchemaArtifact fromCompact = compactReader.readTemplateSchemaArtifact(compact);
    LinkedHashMap<String, Object> regenerated = compactRenderer.renderTemplateSchemaArtifact(fromCompact);

    assertEquals(compact, regenerated,
      "the compact form did not reach a rendering fixpoint: " + displayName);
  }

  @ParameterizedTest(name = "{0}") @MethodSource("templates")
  public void compactFormKeepsTheIdentifierAndDropsWhatTheSystemRecords(String displayName, Path yamlFile)
    throws Exception
  {
    TemplateSchemaArtifact artifact = fullReader.readTemplateSchemaArtifact(parse(yamlFile));

    LinkedHashMap<String, Object> compact = compactRenderer.renderTemplateSchemaArtifact(artifact);
    LinkedHashMap<String, Object> full = fullRenderer.renderTemplateSchemaArtifact(artifact);

    if (full.containsKey("id")) {
      assertEquals(full.get("id"), compact.get("id"), "the compact form lost the identifier: " + displayName);
    }

    for (String key : SYSTEM_RECORDED_KEYS) {
      assertFalse(compact.containsKey(key),
        "the compact form carries " + key + ", which the system records: " + displayName);
    }
  }

  @ParameterizedTest(name = "{0}") @MethodSource("templates")
  public void compactFormSaysWhatTheFullFormSaysLessTheDocumentedKeys(String displayName, Path yamlFile)
    throws Exception
  {
    TemplateSchemaArtifact artifact = fullReader.readTemplateSchemaArtifact(parse(yamlFile));

    LinkedHashMap<String, Object> compact = compactRenderer.renderTemplateSchemaArtifact(artifact);
    LinkedHashMap<String, Object> full = fullRenderer.renderTemplateSchemaArtifact(artifact);

    assertEquals(withoutCompactlessKeys(full, true), compact,
      "the compact form differs from the full form in more than the keys it documents as dropped: " + displayName);
  }

  /**
   * The battery's templates bound repeated fields but no repeated element, so this template states every
   * setting a parent gives a child, at the root and inside a repeated element, with the values written
   * out here rather than taken from another rendering.
   */
  @Test public void compactFormStatesEverySettingAParentGivesAChild() throws Exception
  {
    TextField line = TextField.builder().withName("Line")
      .withPropertyUri(URI.create("https://example.org/properties/line"))
      .withIsMultiple(true).withMinItems(1).withMaxItems(3).build();
    ElementSchemaArtifact address = ElementSchemaArtifact.builder().withName("Address")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/address"))
      .withPropertyUri(URI.create("https://example.org/properties/address"))
      .withIsMultiple(true).withMinItems(2).withMaxItems(4)
      .withFieldSchema(line).build();
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("Settings")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/settings"))
      .withFieldSchema(TextField.builder().withName("Title").withRequiredValue(true).build(), "Heading")
      .withFieldSchema(TextField.builder().withName("Notes").withRecommendedValue(true).build())
      .withFieldSchema(TextField.builder().withName("Secret").withHidden(true).build())
      .withElementSchema(address, "Postal Address", "Where to write")
      .build();

    LinkedHashMap<String, Object> compact = compactRenderer.renderTemplateSchemaArtifact(template);
    LinkedHashMap<String, Object> full = fullRenderer.renderTemplateSchemaArtifact(template);
    assertEquals(withoutCompactlessKeys(full, true), compact,
      "the compact form differs from the full form in more than the keys it documents as dropped");

    assertEquals(Map.of("required", true, "overrideLabel", "Heading"), configurationOf(compact, "Title"));
    assertEquals(Map.of("recommended", true), configurationOf(compact, "Notes"));
    assertEquals(Map.of("hidden", true), configurationOf(compact, "Secret"));
    assertEquals(Map.of("overrideLabel", "Postal Address", "overrideDescription", "Where to write",
      "multiple", true, "minItems", 2, "maxItems", 4), configurationOf(compact, "Address"));
    assertEquals(Map.of("multiple", true, "minItems", 1, "maxItems", 3),
      configurationOf(childOf(compact, "Address"), "Line"));

    ElementSchemaArtifact reread =
      compactReader.readTemplateSchemaArtifact(compact).getElementSchemaArtifact("Address");
    assertEquals(Optional.of(2), reread.minItems());
    assertEquals(Optional.of(4), reread.maxItems());
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> childOf(Map<String, Object> rendering, String key)
  {
    for (Object child : (List<Object>) requireNonNull(rendering.get("children"))) {
      Map<String, Object> childMap = (Map<String, Object>) child;
      if (key.equals(childMap.get("key")))
        return childMap;
    }
    throw new AssertionError("no child " + key + " in " + rendering);
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> configurationOf(Map<String, Object> rendering, String key)
  {
    return (Map<String, Object>) requireNonNull(childOf(rendering, key).get("configuration"));
  }

  /**
   * A copy of a full-form artifact rendering without the keys the compact form documents as dropped: the
   * system-recorded keys at every depth, the identifier of every artifact below the root and every
   * child's property IRI.
   */
  @SuppressWarnings("unchecked")
  private static LinkedHashMap<String, Object> withoutCompactlessKeys(Map<String, Object> artifact, boolean isRoot)
  {
    LinkedHashMap<String, Object> copy = new LinkedHashMap<>();
    for (Map.Entry<String, Object> entry : artifact.entrySet()) {
      String key = entry.getKey();
      Object value = entry.getValue();
      if (KEYS_COMPACT_FORM_DROPS.contains(key) || (!isRoot && key.equals("id")))
        continue;
      if (key.equals("children") && value instanceof List<?> children) {
        List<Object> childCopies = new ArrayList<>();
        for (Object child : children)
          childCopies.add(withoutCompactlessKeys((Map<String, Object>) child, false));
        copy.put(key, childCopies);
      } else if (key.equals("configuration") && value instanceof Map<?, ?> configuration) {
        LinkedHashMap<String, Object> configurationCopy = new LinkedHashMap<>((Map<String, Object>) configuration);
        configurationCopy.remove("propertyIri");
        if (!configurationCopy.isEmpty())
          copy.put(key, configurationCopy);
      } else
        copy.put(key, value);
    }
    return copy;
  }

  @ParameterizedTest(name = "{0}") @MethodSource("templates")
  public void compactFormOmitsTheIdentifiersOfChildren(String displayName, Path yamlFile) throws Exception
  {
    TemplateSchemaArtifact artifact = fullReader.readTemplateSchemaArtifact(parse(yamlFile));

    LinkedHashMap<String, Object> compact = compactRenderer.renderTemplateSchemaArtifact(artifact);
    assertTrue(childIdentifiers(compact).stream().allMatch(identifier -> identifier == null),
      "the compact form carries a child's repository identifier: " + displayName);
  }

  @SuppressWarnings("unchecked")
  private static List<Object> childIdentifiers(LinkedHashMap<String, Object> rendering)
  {
    List<Object> identifiers = new ArrayList<>();
    Object children = rendering.get("children");
    if (children instanceof List<?> childList) {
      for (Object child : childList) {
        if (child instanceof LinkedHashMap<?, ?> childMap) {
          identifiers.add(childMap.get("id"));
          identifiers.addAll(childIdentifiers((LinkedHashMap<String, Object>) childMap));
        }
      }
    }
    return identifiers;
  }

  @Test public void theOrdinaryReaderRejectsCompactInput() throws Exception
  {
    Path first = templates().findFirst().map(arguments -> (Path) arguments.get()[1]).orElseThrow();
    LinkedHashMap<String, Object> compact =
      compactRenderer.renderTemplateSchemaArtifact(fullReader.readTemplateSchemaArtifact(parse(first)));

    Exception thrown = org.junit.jupiter.api.Assertions.assertThrows(Exception.class,
      () -> fullReader.readTemplateSchemaArtifact(compact),
      "the ordinary reader accepted compact input, so the compact reader is not what distinguishes them");
    assertTrue(requireNonNull(thrown.getMessage()).contains("modelVersion"),
      "expected the absent model version to be what the ordinary reader rejects, got: " + thrown.getMessage());
  }

  @SuppressWarnings("unchecked") private LinkedHashMap<String, Object> parse(Path yamlFile) throws Exception
  {
    LinkedHashMap<String, Object> map = (LinkedHashMap<String, Object>) new Yaml().load(Files.readString(yamlFile));
    assertNotNull(map, "fixture parsed to null: " + yamlFile);
    return map;
  }

  public Stream<Arguments> templates() throws Exception
  {
    URL resource = getClass().getClassLoader().getResource(FIXTURES_RESOURCE);
    assertNotNull(resource, "fixtures folder not on classpath: src/test/resources/" + FIXTURES_RESOURCE);
    Path dir = Paths.get(resource.toURI());
    assertTrue(Files.isDirectory(dir), "fixtures path is not a directory: " + dir);

    List<Arguments> args = new ArrayList<>();
    try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.yaml")) {
      for (Path yaml : ds) {
        String stem = yaml.getFileName().toString();
        args.add(Arguments.of(stem.substring(0, stem.length() - ".yaml".length()), yaml));
      }
    }
    args.sort((a, b) -> ((String) a.get()[0]).compareTo((String) b.get()[0]));
    return args.stream();
  }
}
