package org.metadatacenter.artifacts.model.reader;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.metadatacenter.artifacts.model.core.BooleanField;
import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.core.DurationField;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.NumericField;
import org.metadatacenter.artifacts.model.core.SchemaArtifact;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemporalField;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.InputTimeFormat;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;

import java.io.IOException;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metadatacenter.model.ModelNodeNames.MODEL_VERSION;

/**
 * Negative-path tests for YamlArtifactReader: hand-authored YAML is common, so malformed
 * documents must surface useful error messages rather than producing wrong artifacts.
 */
public class YamlArtifactReaderNegativePathsTest
{
  private YamlArtifactReader reader;

  @BeforeEach public void setup()
  {
    reader = new YamlArtifactReader();
  }

  private LinkedHashMap<String, Object> minimalTemplate()
  {
    LinkedHashMap<String, Object> node = new LinkedHashMap<>();
    node.put("type", "template");
    node.put("name", "T");
    // YamlArtifactReader requires modelVersion to pass its top-level shape check.
    node.put("modelVersion", MODEL_VERSION);
    return node;
  }

  @Test public void testReadChildSchemasRejectsMapInsteadOfList()
  {
    // `children:` must be a LIST of child maps; a top-level Map under `children:` is illegal.
    LinkedHashMap<String, Object> node = minimalTemplate();
    LinkedHashMap<String, Object> kids = new LinkedHashMap<>();
    LinkedHashMap<String, Object> foo = new LinkedHashMap<>();
    foo.put("type", "text-field");  // non-empty: an empty {} would trip the empty-mapping reject first
    kids.put("foo", foo);
    node.put("children", kids);

    ArtifactParseException ex = assertThrows(ArtifactParseException.class,
      () -> reader.readTemplateSchemaArtifact(node));
    assertTrue(Objects.requireNonNull(ex.getMessage()).toLowerCase().contains("list"));
  }

  @Test public void testReadChildSchemasRejectsNonMapEntryInList()
  {
    LinkedHashMap<String, Object> node = minimalTemplate();
    node.put("children", new ArrayList<>(Arrays.asList("a string, not a map")));

    ArtifactParseException ex = assertThrows(ArtifactParseException.class,
      () -> reader.readTemplateSchemaArtifact(node));
    assertTrue(Objects.requireNonNull(ex.getMessage()).toLowerCase().contains("map"));
  }

  @Test public void testReadChildSchemasRejectsUnknownChildType()
  {
    LinkedHashMap<String, Object> child = new LinkedHashMap<>();
    child.put("key", "x");
    child.put("type", "not-a-real-type");
    child.put("name", "X");

    LinkedHashMap<String, Object> node = minimalTemplate();
    node.put("children", new ArrayList<>(Arrays.asList(child)));

    ArtifactParseException ex = assertThrows(ArtifactParseException.class,
      () -> reader.readTemplateSchemaArtifact(node));
    assertTrue(Objects.requireNonNull(ex.getMessage()).contains("not-a-real-type"),
      "Expected exception to mention the unknown type. Got: " + ex.getMessage());
  }

  @Test public void testReadTemplateRejectsWrongTopLevelType()
  {
    LinkedHashMap<String, Object> node = new LinkedHashMap<>();
    node.put("type", "element");
    node.put("name", "X");
    node.put("modelVersion", MODEL_VERSION);

    ArtifactParseException ex = assertThrows(ArtifactParseException.class,
      () -> reader.readTemplateSchemaArtifact(node));
    assertTrue(Objects.requireNonNull(ex.getMessage()).contains("template"));
  }

  @Test public void testReadElementRejectsWrongTopLevelType()
  {
    // The resource server picks the reader from the endpoint, so a template sent to the element
    // endpoint must be refused rather than read as an element.
    LinkedHashMap<String, Object> node = minimalTemplate();

    ArtifactParseException ex = assertThrows(ArtifactParseException.class,
      () -> reader.readElementSchemaArtifact(node));
    assertTrue(Objects.requireNonNull(ex.getMessage()).contains("should be element"), ex.getMessage());
  }

  @Test public void testReadTemplateInstanceRejectsWrongTopLevelType()
  {
    LinkedHashMap<String, Object> node = new LinkedHashMap<>();
    node.put("type", "element-instance");
    node.put("name", "X");
    node.put("isBasedOn", "https://repo.metadatacenter.org/templates/abc");

    ArtifactParseException ex = assertThrows(ArtifactParseException.class,
      () -> reader.readTemplateInstanceArtifact(node));
    assertTrue(Objects.requireNonNull(ex.getMessage()).contains("should be instance"), ex.getMessage());
  }

  @Test public void testReadVersionRejectsInvalidString()
  {
    // An invalid `version:` must surface a parse error, not silently coerce.
    LinkedHashMap<String, Object> field = new LinkedHashMap<>();
    field.put("type", "text-field");
    field.put("name", "X");
    field.put("modelVersion", MODEL_VERSION);
    field.put("version", "garbage");

    ArtifactParseException ex = assertThrows(ArtifactParseException.class,
      () -> reader.readFieldSchemaArtifact(field));
    assertTrue(Objects.requireNonNull(ex.getMessage()).contains("garbage"));
  }

  @Test public void testCompactReaderDefaultsAbsentModelVersion()
  {
    // The compact-mode reader fills in modelVersion when the input omits it — that's the
    // round-trip story for YamlArtifactRenderer's compact output, which drops modelVersion.
    YamlArtifactReader compactReader = new YamlArtifactReader(true);

    LinkedHashMap<String, Object> node = new LinkedHashMap<>();
    node.put("type", "template");
    node.put("name", "T");
    // intentionally no modelVersion

    // Should not throw.
    compactReader.readTemplateSchemaArtifact(node);
  }

  @Test public void testCompactReaderStillRejectsWrongModelVersion()
  {
    // Defaulting is only for absent keys; a present-but-wrong modelVersion is still a
    // hard error, otherwise the LLM could silently feed stale-version YAML and have it
    // accepted against the wrong schema.
    YamlArtifactReader compactReader = new YamlArtifactReader(true);

    LinkedHashMap<String, Object> node = new LinkedHashMap<>();
    node.put("type", "template");
    node.put("name", "T");
    node.put("modelVersion", "0.0.1");

    ArtifactParseException ex = assertThrows(ArtifactParseException.class,
      () -> compactReader.readTemplateSchemaArtifact(node));
    assertTrue(Objects.requireNonNull(ex.getMessage()).toLowerCase().contains("model version"),
      "expected message to mention model version; got: " + ex.getMessage());
  }

  @Test public void testStrictReaderStillRequiresModelVersion()
  {
    // Default reader (isCompact=false) must keep the strict contract: missing modelVersion
    // throws. This is the behavior the artifact-library has shipped with; the compact flag
    // is opt-in.
    LinkedHashMap<String, Object> node = new LinkedHashMap<>();
    node.put("type", "template");
    node.put("name", "T");

    assertThrows(ArtifactParseException.class,
      () -> reader.readTemplateSchemaArtifact(node));
  }

  @Test public void testCompactReaderUsesPresentCorrectModelVersion()
  {
    // Defaulting is only for absence; a present-and-correct modelVersion goes through the
    // same parsing path as the strict reader. This pins the spec so a future "be lenient
    // about wrong values too" regression would fail loudly.
    YamlArtifactReader compactReader = new YamlArtifactReader(true);

    LinkedHashMap<String, Object> node = new LinkedHashMap<>();
    node.put("type", "template");
    node.put("name", "T");
    node.put("modelVersion", MODEL_VERSION);

    // No throw; the artifact builds.
    TemplateSchemaArtifact template = compactReader.readTemplateSchemaArtifact(node);
    assertEquals("T", template.name());
  }

  @Test public void testCompactReaderReadsPresentNonCompactFields()
  {
    // The compact flag is about tolerance for *absence* of compact-form-omitted fields,
    // not about ignoring them when present. When standard-form YAML is fed to the
    // compact reader, every populated field still flows through to the artifact.
    YamlArtifactReader compactReader = new YamlArtifactReader(true);

    URI jsonLdId = URI.create("https://repo.metadatacenter.org/templates/77");
    URI createdBy = URI.create("https://repo.metadatacenter.org/users/1");
    URI modifiedBy = URI.create("https://repo.metadatacenter.org/users/2");
    OffsetDateTime createdOn = OffsetDateTime.parse("2026-01-01T00:00:00Z");
    OffsetDateTime lastUpdatedOn = OffsetDateTime.parse("2026-02-01T00:00:00Z");

    LinkedHashMap<String, Object> node = new LinkedHashMap<>();
    node.put("type", "template");
    node.put("name", "Full");
    node.put("id", jsonLdId.toString());
    node.put("modelVersion", MODEL_VERSION);
    node.put("version", "1.2.3");
    node.put("status", "draft");
    node.put("createdBy", createdBy.toString());
    node.put("modifiedBy", modifiedBy.toString());
    node.put("createdOn", createdOn.toString());
    node.put("modifiedOn", lastUpdatedOn.toString());

    TemplateSchemaArtifact template = compactReader.readTemplateSchemaArtifact(node);

    assertEquals(jsonLdId, template.jsonLdId().get());
    assertEquals(Version.fromString("1.2.3"), template.version().get());
    assertEquals(Status.DRAFT, template.status().get());
    assertEquals(createdBy, template.createdBy().get());
    assertEquals(modifiedBy, template.modifiedBy().get());
    assertEquals(createdOn, template.createdOn().get());
    assertEquals(lastUpdatedOn, template.lastUpdatedOn().get());
  }

  @Test public void testCompactReaderAcceptsAllNonCompactFieldsAbsent()
  {
    // Companion to the previous test: when *every* compact-form-omitted field is missing,
    // the compact reader still happily produces the artifact. Provenance fields map to empty
    // Optionals — except version and status, which default to 0.0.1 / draft (matching the
    // builder), so a reader-built and a builder-built artifact agree.
    YamlArtifactReader compactReader = new YamlArtifactReader(true);

    LinkedHashMap<String, Object> node = new LinkedHashMap<>();
    node.put("type", "template");
    node.put("name", "Bare");
    // No modelVersion, version, status, @id, or provenance.

    TemplateSchemaArtifact template = compactReader.readTemplateSchemaArtifact(node);

    assertEquals("Bare", template.name());
    assertTrue(template.jsonLdId().isEmpty());
    assertEquals(Version.DEFAULT, template.version().orElseThrow(),
        "version defaults to 0.0.1 when absent, matching the builder");
    assertEquals(Status.DRAFT, template.status().orElseThrow(),
        "status defaults to draft when absent, matching the builder");
    assertTrue(template.createdBy().isEmpty());
    assertTrue(template.modifiedBy().isEmpty());
    assertTrue(template.createdOn().isEmpty());
    assertTrue(template.lastUpdatedOn().isEmpty());
  }

  @Test public void anEmptyIdentifierIsRefusedRatherThanReadAsAbsent()
  {
    // What a document writes where an identifier has not been assigned. Reading it as though the key
    // were absent hides that from whoever wrote it; in YAML, an unassigned optional key must be omitted.
    LinkedHashMap<String, Object> node = new LinkedHashMap<>();
    node.put("type", "template");
    node.put("name", "Blank identity");
    node.put("id", "");
    node.put("modelVersion", MODEL_VERSION);

    ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
      () -> new YamlArtifactReader(true).readTemplateSchemaArtifact(node));
    assertTrue(Objects.requireNonNull(thrown.getMessage()).contains("empty string is not a URI"), thrown.getMessage());
  }

  @Test public void anEmptyIdentifierOnAnInstanceIsRefusedToo()
  {
    LinkedHashMap<String, Object> node = new LinkedHashMap<>();
    node.put("type", "instance");
    node.put("name", "Blank identity");
    node.put("id", "");
    node.put("isBasedOn", "https://repo.metadatacenter.org/templates/t1");

    ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
      () -> new YamlArtifactReader().readTemplateInstanceArtifact(node));
    assertTrue(Objects.requireNonNull(thrown.getMessage()).contains("empty string is not a URI"), thrown.getMessage());
  }

  @Test public void anEmptyVersionIdIsRefusedWithItsExistingMessage()
  {
    LinkedHashMap<String, Object> field = controlledTermFieldPinnedTo("");

    ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
      () -> reader.readFieldSchemaArtifact(field));
    assertEquals("Expected a nonempty string", thrown.getParseErrorMessage());
  }

  @Test public void aBlankVersionIdIsRefusedAsAParseError()
  {
    // VersionSpec refuses a blank id too, but with no path; the reader says where the id is.
    LinkedHashMap<String, Object> field = controlledTermFieldPinnedTo("   ");

    ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
      () -> reader.readFieldSchemaArtifact(field));
    assertEquals("A version id must not be blank", thrown.getParseErrorMessage());
  }

  private static final String INSTANCE =
    "type: instance\nname: X\nisBasedOn: \"https://repo.metadatacenter.org/templates/abc\"\n";

  private ArtifactParseException refusalOf(String children)
  {
    return assertThrows(ArtifactParseException.class,
      () -> reader.readTemplateInstanceArtifact(ArtifactSourceParser.yaml(INSTANCE + children)));
  }

  @Test public void aRepeatedChildMixingElementAndFieldEntriesIsRefused() throws Exception
  {
    // Reading the list by its first entry reads every later entry of the other kind as the wrong one.
    // A field read as an element loses its value, and an element read as a field loses its children.
    // An entry is an element when it carries `children:` or `type: element-instance`.
    String element = "    - children:\n        f:\n          value: a\n";
    String field = "    - value: b\n";
    String stub = "    - type: element-instance\n";
    Map<String, String> cases = new LinkedHashMap<>();
    cases.put("children:\n  R:\n" + element + field, "/children/R/1");
    cases.put("children:\n  R:\n" + field + element, "/children/R/1");
    cases.put("children:\n  R:\n" + field + stub, "/children/R/1");
    cases.put("children:\n  R:\n" + element + stub + field, "/children/R/2");
    cases.put("children:\n  E:\n    children:\n      R:\n        - value: b\n"
      + "        - children:\n            f:\n              value: a\n", "/children/E/children/R/1");

    for (Map.Entry<String, String> mixed : cases.entrySet()) {
      ArtifactParseException thrown = refusalOf(mixed.getKey());
      assertEquals("A repeated child mixes element and field entries", thrown.getParseErrorMessage(),
        mixed.getKey());
      assertEquals(mixed.getValue(), thrown.getPath() + "/" + thrown.getFieldKey(), mixed.getKey());
    }

    // A list of one kind still reads, the stub among elements included.
    TemplateInstanceArtifact elements = reader.readTemplateInstanceArtifact(
      ArtifactSourceParser.yaml(INSTANCE + "children:\n  R:\n" + element + stub));
    assertEquals(2, Objects.requireNonNull(elements.multiInstanceElementInstances().get("R")).size());
    TemplateInstanceArtifact fields = reader.readTemplateInstanceArtifact(
      ArtifactSourceParser.yaml(INSTANCE + "children:\n  R:\n" + field + field));
    assertEquals(2, Objects.requireNonNull(fields.multiInstanceFieldInstances().get("R")).size());
  }

  @Test public void aNonMappingEntryInARepeatedChildIsAParseError()
  {
    // Each entry is checked before any is cast, so a later one cannot throw ClassCastException.
    Map<String, String> cases = new LinkedHashMap<>();
    cases.put("children:\n  R:\n    - value: b\n    - plain\n", "/children/R/1 a string");
    cases.put("children:\n  R:\n    - children:\n        f:\n          value: a\n    - 5\n", "/children/R/1 a number");
    cases.put("children:\n  R:\n    - value: a\n    - value: b\n    - [c]\n", "/children/R/2 a list");
    cases.put("children:\n  R:\n    - plain\n    - value: b\n", "/children/R/0 a string");

    for (Map.Entry<String, String> entry : cases.entrySet()) {
      ArtifactParseException thrown = refusalOf(entry.getKey());
      String[] expected = entry.getValue().split(" ", 2);
      assertEquals("Expected a mapping, not " + expected[1], thrown.getParseErrorMessage(), entry.getKey());
      assertEquals(expected[0], thrown.getPath() + "/" + thrown.getFieldKey(), entry.getKey());
    }
  }

  @Test public void anEmptyDatatypeIsRefusedAsAnInvalidDatatype()
  {
    // Read as the empty relative IRI, it would be written to JSON as "@type": "".
    for (String children : List.of("children:\n  F:\n    value: x\n    datatype: \"\"\n",
      "children:\n  R:\n    - value: x\n      datatype: \"\"\n")) {
      ArtifactParseException thrown = refusalOf(children);
      assertEquals("Invalid datatype \"\"", thrown.getParseErrorMessage(), children);
      assertEquals("datatype", thrown.getFieldKey(), children);
    }
  }

  @Test public void aDatatypeThatIsNotAnIriIsRefusedTheSameWay()
  {
    // The refusal names the key and the path, where java.net.URI's IllegalArgumentException named neither.
    ArtifactParseException thrown = refusalOf("children:\n  F:\n    value: x\n    datatype: \"a b\"\n");
    assertEquals("Invalid datatype \"a b\"", thrown.getParseErrorMessage());
    assertEquals("datatype", thrown.getFieldKey());
    assertTrue(thrown.getPath().endsWith("/F"), thrown.getMessage());
  }

  /** A controlled-term field's YAML, its one ontology constraint pinned to {@code versionId}. */
  private static LinkedHashMap<String, Object> controlledTermFieldPinnedTo(String versionId)
  {
    OntologyValueConstraint pinned = new OntologyValueConstraint(
      Optional.empty(), "DOID", "Human Disease Ontology",
      Optional.empty(), Optional.empty(), Optional.empty(),
      Optional.of(new VersionSpec("63ef56dff672", Optional.empty(), Optional.empty())));
    ControlledTermField field = ControlledTermField.builder().withName("Disease")
      .withOntologyValueConstraint(pinned).build();
    LinkedHashMap<String, Object> rendering = new YamlArtifactRenderer(false).renderFieldSchemaArtifact(field);
    assertTrue(setVersionId(rendering, versionId), "the rendering states the constraint's version");
    return rendering;
  }

  // ---- A controlled term's term type and action: exactly the spellings the renderer writes ----

  /** A controlled-term field with one class and one action, rendered with the spellings given. */
  private static ControlledTermField termField(ValueType classType, ValueConstraintsActionType action,
    ValueType actionType)
  {
    return ControlledTermField.builder().withName("Disease")
      .withPropertyUri(URI.create("https://example.org/properties/disease"))
      .withClassValueConstraint(new ClassValueConstraint(URI.create("http://purl.obolibrary.org/obo/DOID_530"), "DOID", "eyelid disease",
        "eyelid disease", classType, Optional.empty(),
        classType == ValueType.VALUE ? Optional.empty() : Optional.of("bioportal"), Optional.empty()))
      .withValueConstraintsAction(URI.create("http://purl.obolibrary.org/obo/DOID_162"), "DOID", actionType, action,
        URI.create("https://data.bioontology.org/ontologies/DOID"), 0)
      .build();
  }

  /** The YAML of {@code field}, standalone or as the only child of a template, read back as a map. */
  private static LinkedHashMap<String, Object> termFieldYaml(ControlledTermField field, boolean child,
    boolean compact) throws Exception
  {
    SchemaArtifact artifact = child
      ? TemplateSchemaArtifact.builder().withName("T").withFieldSchema(field).build()
      : field;
    return ArtifactSourceParser.yaml(YamlSerializer.getYAML(artifact, compact, true));
  }

  private static SchemaArtifact readTermFieldYaml(LinkedHashMap<String, Object> yaml, boolean child, boolean compact)
  {
    YamlArtifactReader reader = new YamlArtifactReader(compact);
    return child ? reader.readTemplateSchemaArtifact(yaml) : reader.readFieldSchemaArtifact(yaml);
  }

  /** Sets {@code key} on every map under {@code node} that also carries {@code marker}; returns how many. */
  @SuppressWarnings("unchecked")
  private static int respell(Object node, String marker, String key, String spelling)
  {
    int count = 0;
    if (node instanceof Map<?, ?> map) {
      if (map.containsKey(marker)) {
        ((Map<String, Object>) map).put(key, spelling);
        count++;
      }
      for (Object child : map.values())
        count += respell(child, marker, key, spelling);
    } else if (node instanceof List<?> list) {
      for (Object child : list)
        count += respell(child, marker, key, spelling);
    }
    return count;
  }

  static Stream<Arguments> termSpellingPositions()
  {
    List<Arguments> positions = new ArrayList<>();
    for (boolean child : new boolean[] { false, true })
      for (boolean compact : new boolean[] { false, true })
        positions.add(Arguments.of((child ? "child" : "standalone") + ", " + (compact ? "compact" : "full"), child,
          compact));
    return positions.stream();
  }

  @ParameterizedTest(name = "{0}") @MethodSource("termSpellingPositions")
  public void theRenderersSpellingsReadBackAsWritten(String position, boolean child, boolean compact) throws Exception
  {
    for (ValueType type : ValueType.values())
      for (ValueConstraintsActionType action : ValueConstraintsActionType.values()) {
        ControlledTermField field = termField(type, action, type);
        SchemaArtifact read = readTermFieldYaml(termFieldYaml(field, child, compact), child, compact);
        FieldSchemaArtifact readField = child
          ? ((TemplateSchemaArtifact) read).getFieldSchemaArtifact("Disease")
          : (FieldSchemaArtifact) read;
        assertEquals(field.valueConstraints(), readField.valueConstraints(), type + " " + action);
      }
  }

  @ParameterizedTest(name = "{0}") @MethodSource("termSpellingPositions")
  public void aTermTypeOrActionTheRendererDoesNotWriteIsRefused(String position, boolean child, boolean compact)
    throws Exception
  {
    ControlledTermField field = termField(ValueType.ONTOLOGY_CLASS, ValueConstraintsActionType.DELETE,
      ValueType.ONTOLOGY_CLASS);
    // marker, key, the spelling written in its place, and the refusal
    List<String[]> cases = List.of(
      new String[] { "action", "action", "Delete", "Invalid action \"Delete\"; should be delete or move" },
      new String[] { "action", "action", "MOVE", "Invalid action \"MOVE\"; should be delete or move" },
      new String[] { "action", "action", "remove", "Invalid action \"remove\"; should be delete or move" });
    for (String[] c : cases) {
      String label = c[1] + " " + c[2];
      LinkedHashMap<String, Object> yaml = termFieldYaml(field, child, compact);
      assertEquals(1, respell(yaml, c[0], c[1], c[2]), label);

      ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
        () -> readTermFieldYaml(yaml, child, compact), label);
      assertEquals(c[3], thrown.getParseErrorMessage(), label);
      assertEquals(c[1], thrown.getFieldKey(), label);
      assertEquals((child ? "/children/Disease" : "") + "/actions/0", thrown.getPath(), label);
    }
  }

  @ParameterizedTest(name = "{0}") @MethodSource("termSpellingPositions")
  public void termTypeIsRetiredOnBothTermsAndActions(String position, boolean child, boolean compact) throws Exception
  {
    for (String marker : List.of("termLabel", "action")) {
      var field = termField(ValueType.ONTOLOGY_CLASS, ValueConstraintsActionType.DELETE, ValueType.ONTOLOGY_CLASS);
      var yaml = termFieldYaml(field, child, compact);
      assertEquals(1, respell(yaml, marker, "termType", "class"));
      assertThrows(ArtifactParseException.class, () -> readTermFieldYaml(yaml, child, compact));
    }
  }

  // ---- An entry under values: takes exactly the type spellings the renderer writes ----

  /** A controlled-term field with one constraint of each kind the YAML writes under {@code values:}. */
  private static ControlledTermField everyKindField()
  {
    return ControlledTermField.builder().withName("Disease")
      .withPropertyUri(URI.create("https://example.org/properties/disease"))
      .withOntologyValueConstraint(new OntologyValueConstraint(Optional.empty(), "DOID", "Human Disease Ontology",
          Optional.empty(), Optional.empty(), Optional.of("bioportal"), Optional.empty()))
      .withClassValueConstraint(new ClassValueConstraint(URI.create("http://purl.obolibrary.org/obo/DOID_530"), "DOID", "eyelid disease",
        "eyelid disease", ValueType.ONTOLOGY_CLASS, Optional.empty(), Optional.of("bioportal"), Optional.empty()))
      .withBranchValueConstraint(new BranchValueConstraint(URI.create("http://purl.obolibrary.org/obo/DOID_4"), "Human Disease Ontology", "DOID",
        "disease", 3, Optional.empty(), Optional.of("bioportal"), Optional.empty()))
      .build();
  }

  /** Sets the type of every entry under a {@code values:} list whose type is {@code from}; returns how many. */
  @SuppressWarnings("unchecked")
  private static int retype(Object node, String from, Object to)
  {
    int count = 0;
    if (node instanceof Map<?, ?> map) {
      if (map.get("values") instanceof List<?> values)
        for (Object entry : values)
          if (entry instanceof Map<?, ?> e && from.equals(e.get("type"))) {
            ((Map<String, Object>) e).put("type", to);
            count++;
          }
      for (Object child : map.values())
        count += retype(child, from, to);
    } else if (node instanceof List<?> list) {
      for (Object child : list)
        count += retype(child, from, to);
    }
    return count;
  }

  @ParameterizedTest(name = "{0}") @MethodSource("termSpellingPositions")
  public void everyValueConstraintTypeTheRendererWritesReadsBack(String position, boolean child, boolean compact)
    throws Exception
  {
    ControlledTermField field = everyKindField();
    LinkedHashMap<String, Object> yaml = termFieldYaml(field, child, compact);
    for (String type : List.of("ontology", "term", "branch"))
      assertEquals(1, retype(yaml, type, type), type);

    SchemaArtifact read = readTermFieldYaml(yaml, child, compact);
    FieldSchemaArtifact readField = child
      ? ((TemplateSchemaArtifact) read).getFieldSchemaArtifact("Disease")
      : (FieldSchemaArtifact) read;
    assertEquals(field.valueConstraints(), readField.valueConstraints());
  }

  @ParameterizedTest(name = "{0}") @MethodSource("termSpellingPositions")
  public void aValueConstraintTypeTheRendererDoesNotWriteIsRefused(String position, boolean child, boolean compact)
    throws Exception
  {
    // the type the renderer writes, and a spelling written in its place
    List<Object[]> cases = List.of(
      new Object[] { "ontology", "Ontology" }, new Object[] { "ontology", "ONTOLOGY" },
      new Object[] { "ontology", "ontologies" }, new Object[] { "term", "Class" },
      new Object[] { "term", "CLASS" }, new Object[] { "term", "class" }, new Object[] { "branch", "Branch" },
      new Object[] { "branch", "tree" }, new Object[] { "term", "value-set" },
      new Object[] { "term", "ValueSet" }, new Object[] { "term", "valueSet" },
      new Object[] { "term", "literal" }, new Object[] { "term", "" }, new Object[] { "branch", 1 });
    for (Object[] c : cases) {
      String label = c[0] + " as " + c[1];
      LinkedHashMap<String, Object> yaml = termFieldYaml(everyKindField(), child, compact);
      assertEquals(1, retype(yaml, (String) c[0], c[1]), label);

      ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
        () -> readTermFieldYaml(yaml, child, compact), label);
      assertEquals("Invalid value constraint type \"" + c[1] + "\"; should be ontology, term or branch",
        thrown.getParseErrorMessage(), label);
      assertEquals("type", thrown.getFieldKey(), label);
      assertEquals((child ? "/children/Disease" : "") + "/values/" + List.of("ontology", "term", "branch").indexOf(c[0]),
        thrown.getPath(), label);
    }
  }

  // ---- A numeric or temporal datatype is refused by the reader, naming the key and the path ----

  private static final NumericField NUMERIC_FIELD = NumericField.builder().withName("N")
    .withPropertyUri(URI.create("https://example.org/properties/n")).withNumericType(XsdNumericDatatype.INT).build();
  private static final TemporalField TEMPORAL_FIELD = TemporalField.builder().withName("W")
    .withPropertyUri(URI.create("https://example.org/properties/w"))
    .withTemporalType(XsdTemporalDatatype.DATE).withTemporalGranularity(TemporalGranularity.DAY).build();

  /** Reads the YAML of {@code field}, standalone or as a template's only child, with its datatype respelled. */
  private static void readWithDatatype(FieldSchemaArtifact field, boolean child, boolean compact, String spelling)
    throws Exception
  {
    readRespelled(field, child, compact, "datatype", spelling);
  }

  /** Reads the YAML of {@code field}, standalone or as a template's only child, with {@code key} respelled. */
  private static void readRespelled(FieldSchemaArtifact field, boolean child, boolean compact, String key,
    String spelling) throws Exception
  {
    SchemaArtifact artifact = child
      ? TemplateSchemaArtifact.builder().withName("T").withFieldSchema(field).build()
      : field;
    LinkedHashMap<String, Object> yaml = ArtifactSourceParser.yaml(YamlSerializer.getYAML(artifact, compact, true));
    assertEquals(1, respell(yaml, key, key, spelling), key + " " + spelling);
    readTermFieldYaml(yaml, child, compact);
  }

  @ParameterizedTest(name = "{0}") @MethodSource("termSpellingPositions")
  public void aDatatypeIsSpelledExactlyAsItsName(String position, boolean child, boolean compact)
  {
    Map<FieldSchemaArtifact, String> names = Map.of(NUMERIC_FIELD, "int", TEMPORAL_FIELD, "date",
      BooleanField.builder().withName("B").withPropertyUri(URI.create("https://example.org/properties/b")).build(), "boolean",
      DurationField.builder().withName("D").withPropertyUri(URI.create("https://example.org/properties/d")).build(), "duration");
    names.forEach((field, name) -> {
      assertDoesNotThrow(() -> readWithDatatype(field, child, compact, "xsd:" + name), name);
      for (String spelling : List.of("XSD:" + name, "xsd:" + name.toUpperCase(Locale.ROOT),
        "http://www.w3.org/2001/XMLSchema#" + name)) {
        ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
          () -> readWithDatatype(field, child, compact, spelling), spelling);
        assertEquals("datatype", thrown.getFieldKey(), spelling);
        assertTrue(thrown.getPath().endsWith(child ? "/" + field.name() : "/"), spelling + ": " + thrown.getMessage());
      }
    });
  }

  @Test public void aStandaloneDatatypeIsSpelledExactlyAsItsName()
  {
    for (String name : List.of("string", "int", "date", "boolean", "duration")) {
      assertDoesNotThrow(() -> readConstraint("xsd:" + name), name);
      for (String spelling : List.of("XSD:" + name, "http://www.w3.org/2001/XMLSchema#" + name)) {
        ArtifactParseException thrown = assertThrows(ArtifactParseException.class, () -> readConstraint(spelling), spelling);
        assertEquals("datatype", thrown.getFieldKey(), spelling);
      }
    }
  }

  private void readConstraint(String datatype) throws IOException
  {
    new YamlValueConstraintReader().readValueConstraintArtifact(ArtifactSourceParser.yaml(
      "type: value-constraint\nname: C\nmodelVersion: 1.7.0\ndatatype: " + datatype + "\n"));
  }

  @Test public void twoChildrenWithOneKeyAreRefusedWithTheKeyAndItsPath() throws Exception
  {
    String child = "  - {key: a, type: text-field, name: A}\n";
    String nested = "  - key: e\n    type: element\n    name: E\n    children:\n";
    for (String type : List.of("template", "element")) {
      String root = "type: " + type + "\nname: T\nchildren:\n";
      assertDuplicateKey("/children/a", type, root + child + child);
      assertDuplicateKey("/children/e/children/a", type, root + nested + ("    " + child).repeat(2));
    }
  }

  private static void assertDuplicateKey(String path, String type, String yaml) throws IOException
  {
    YamlArtifactReader compact = new YamlArtifactReader(true);
    LinkedHashMap<String, Object> source = ArtifactSourceParser.yaml(yaml);
    ArtifactParseException thrown = assertThrows(ArtifactParseException.class, () -> {
      if (type.equals("template")) compact.readTemplateSchemaArtifact(source);
      else compact.readElementSchemaArtifact(source);
    });
    assertEquals("Duplicate child key \"a\"", thrown.getParseErrorMessage());
    assertEquals("key", thrown.getFieldKey());
    assertEquals(path, thrown.getPath());
  }

  @Test public void anAttributeValueGroupNamedAsAChildIsRefusedWithItsNameAndPath()
  {
    ArtifactParseException thrown = refusalOf("children:\n  G: {value: x}\nG:\n  colour: {value: red}\n");
    assertEquals("G", thrown.getFieldKey());
    assertEquals("/", thrown.getPath());
    thrown = refusalOf("children:\n  e:\n    children:\n      G: {value: x}\n    G:\n      colour: {value: red}\n");
    assertEquals("G", thrown.getFieldKey());
    assertEquals("/children/e", thrown.getPath());
  }

  @Test public void anEmptyLanguageIsRefusedWhereverItAppears() throws Exception
  {
    YamlArtifactReader compact = new YamlArtifactReader(true);
    for (String yaml : List.of("type: template\nname: T\nlanguage: \"\"\n",
      "type: template\nname: T\nchildren:\n  - {key: a, type: text-field, name: A, language: \"\"}\n")) {
      LinkedHashMap<String, Object> source = ArtifactSourceParser.yaml(yaml);
      assertLanguageRefused(yaml.contains("key:") ? "/children/a" : "/",
        assertThrows(ArtifactParseException.class, () -> compact.readTemplateSchemaArtifact(source)));
    }
    LinkedHashMap<String, Object> element = ArtifactSourceParser.yaml("type: element\nname: E\nlanguage: \"\"\n");
    assertLanguageRefused("/", assertThrows(ArtifactParseException.class, () -> compact.readElementSchemaArtifact(element)));
    LinkedHashMap<String, Object> constraint = ArtifactSourceParser.yaml(
      "type: value-constraint\nname: C\nlanguage: \"\"\ndatatype: xsd:string\n");
    assertLanguageRefused("/",
      assertThrows(ArtifactParseException.class, () -> new YamlValueConstraintReader(true).readValueConstraintArtifact(constraint)));
    assertLanguageRefused("/children/a", refusalOf("children:\n  a: {value: x, language: \"\"}\n"));
  }

  private static void assertLanguageRefused(String path, ArtifactParseException thrown)
  {
    assertEquals("language", thrown.getFieldKey());
    assertEquals(path, thrown.getPath());
  }

  @Test public void anAnswerThatContradictsItselfIsRefusedWithItsKeyAndPath()
  {
    String iri = "id: \"https://example.org/1\"";
    Map<String, String> refusals = Map.of(
      "{value: x, language: en, datatype: xsd:string}", "language",
      "{" + iri + ", language: en}", "language",
      "{value: x, datatype: iri}", "datatype",
      "{" + iri + ", instanceType: [\"https://example.org/T\", \"https://example.org/T\"]}", "instanceType",
      "{value: x, vocabulary: {system: bioportal}}", "vocabulary");
    refusals.forEach((answer, key) -> {
      for (String at : List.of("children:\n  a: " + answer + "\n", "children:\n  a: {value: x}\n  G:\n    b: " + answer + "\n")) {
        ArtifactParseException thrown = refusalOf(at);
        // An attribute takes no IRI, which is refused before anything stated beside one.
        assertEquals(at.contains("G:") && answer.contains("id:") ? "id" : key, thrown.getFieldKey(), at);
        assertEquals(at.contains("G:") ? "/children/G/b" : "/children/a", thrown.getPath(), at);
      }
    });
  }

  @Test public void theWritersOmitAnEmptyLanguage()
  {
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("T").withLanguage("")
      .withFieldSchema(TextField.builder().withName("A").withLanguage("").build()).build();
    for (boolean compact : List.of(true, false))
      assertFalse(new YamlArtifactRenderer(compact).renderTemplateSchemaArtifact(template).toString().contains("language"));
    FieldInstanceArtifact answer = FieldInstanceArtifact.create(List.of(), Optional.empty(), Optional.of("x"),
      Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(""));
    TemplateInstanceArtifact instance = TemplateInstanceArtifact.builder().withName("I")
      .withIsBasedOn(URI.create("https://example.org/t")).withSingleInstanceFieldInstance("a", answer).build();
    assertFalse(new YamlArtifactRenderer(false).renderTemplateInstanceArtifact(instance).toString().contains("language"));
  }

  @ParameterizedTest(name = "{0}") @MethodSource("termSpellingPositions")
  public void anUnknownNumericOrTemporalDatatypeIsRefusedWithItsKeyAndPath(String position, boolean child,
    boolean compact)
  {
    for (String type : List.of("xsd:integer", "int", "xsd:date", "")) {
      ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
        () -> readWithDatatype(NUMERIC_FIELD, child, compact, type), type);
      assertEquals("Invalid number type \"" + type + "\"; should be xsd:decimal, xsd:long, xsd:byte, xsd:short, "
        + "xsd:int, xsd:float or xsd:double", thrown.getParseErrorMessage(), type);
      assertEquals("datatype", thrown.getFieldKey(), type);
      assertTrue(thrown.getPath().endsWith(child ? "/N" : "/"), type + ": " + thrown.getMessage());
    }
    for (String type : List.of("xsd:dateTimeStamp", "date", "xsd:int", "")) {
      ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
        () -> readWithDatatype(TEMPORAL_FIELD, child, compact, type), type);
      assertEquals("Invalid temporal type \"" + type + "\"; should be xsd:date, xsd:dateTime or xsd:time",
        thrown.getParseErrorMessage(), type);
      assertEquals("datatype", thrown.getFieldKey(), type);
      assertTrue(thrown.getPath().endsWith(child ? "/W" : "/"), type + ": " + thrown.getMessage());
    }
  }

  // ---- A temporal field's granularity and input time format: the renderer's spellings, refused by key ----

  private static final TemporalField TIMED_FIELD = TemporalField.builder().withName("W")
    .withPropertyUri(URI.create("https://example.org/properties/w"))
    .withTemporalType(XsdTemporalDatatype.TIME).withTemporalGranularity(TemporalGranularity.SECOND)
    .withInputTimeFormat(InputTimeFormat.TWELVE_HOUR).build();

  @ParameterizedTest(name = "{0}") @MethodSource("termSpellingPositions")
  public void theRenderersGranularityAndInputTimeFormatReadBack(String position, boolean child, boolean compact)
  {
    assertDoesNotThrow(() -> readRespelled(TIMED_FIELD, child, compact, "granularity", "second"));
    assertDoesNotThrow(() -> readRespelled(TIMED_FIELD, child, compact, "inputTimeFormat", "12h"));
    assertDoesNotThrow(() -> readRespelled(TIMED_FIELD, child, compact, "inputTimeFormat", "24h"));
  }

  @ParameterizedTest(name = "{0}") @MethodSource("termSpellingPositions")
  public void anUnknownGranularityOrInputTimeFormatIsRefusedWithItsKeyAndPath(String position, boolean child,
    boolean compact)
  {
    for (String granularity : List.of("week", "Second", "SECOND", "decimalSecond", "decimal-second", "")) {
      ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
        () -> readRespelled(TIMED_FIELD, child, compact, "granularity", granularity), granularity);
      assertEquals("granularity", thrown.getFieldKey(), granularity);
      assertEquals("Invalid granularity \"" + granularity + "\"; should be year, month, day, hour, minute, second "
        + "or fractional-second", thrown.getParseErrorMessage(), granularity);
      assertTrue(thrown.getPath().endsWith(child ? "/W" : "/"), granularity + ": " + thrown.getMessage());
    }
    for (String format : List.of("36h", "12H", "12-hour", "")) {
      ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
        () -> readRespelled(TIMED_FIELD, child, compact, "inputTimeFormat", format), format);
      assertEquals("inputTimeFormat", thrown.getFieldKey(), format);
      assertEquals("Invalid input time format \"" + format + "\"; should be 12h or 24h", thrown.getParseErrorMessage(),
        format);
      assertTrue(thrown.getPath().endsWith(child ? "/W" : "/"), format + ": " + thrown.getMessage());
    }
  }

  /** Replaces the id of the first version map under {@code node}; false when there is none. */
  @SuppressWarnings("unchecked")
  private static boolean setVersionId(Object node, String versionId)
  {
    if (node instanceof Map<?, ?> map) {
      if (map.get("version") instanceof Map<?, ?> version && version.containsKey("id")) {
        ((Map<String, Object>) version).put("id", versionId);
        return true;
      }
      for (Object child : map.values())
        if (setVersionId(child, versionId))
          return true;
    } else if (node instanceof List<?> list) {
      for (Object child : list)
        if (setVersionId(child, versionId))
          return true;
    }
    return false;
  }
}
