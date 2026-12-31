package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.NumericValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.TextValueConstraints;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.ValueConstraintParseException;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlValueConstraintReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.JsonValueConstraintRenderer;
import org.metadatacenter.artifacts.model.renderer.ValueConstraintRenderException;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlValueConstraintRenderer;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.*;

/**
 * Standalone value constraints and bound fields through every wire form: JSON, and full, compact and minimal YAML.
 */
class ValueConstraintRoundTripTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static JsonNode tree(Object value)
  {
    return MAPPER.valueToTree(value);
  }

  private static LinkedHashMap<String, Object> without(LinkedHashMap<String, Object> source, String... keys)
  {
    LinkedHashMap<String, Object> copy = new LinkedHashMap<>(source);
    for (String key : keys)
      copy.remove(key);
    return copy;
  }

  // Standalone definitions

  @ParameterizedTest
  @ValueSource(strings = { "text", "numeric", "branch" })
  void genericSerializerPreservesTheDefinitionInBothRepresentations(String family)
  {
    var artifact = definition(definitionSource(family));
    for (boolean compact : List.of(false, true)) {
      var expected = new YamlValueConstraintRenderer(compact).renderValueConstraintArtifact(artifact);
      for (boolean quoted : List.of(false, true))
        assertEquals(tree(expected), tree(yaml(YamlSerializer.getYAML(artifact, compact, quoted))));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = { "text", "numeric", "branch" })
  void definitionRoundTripsThroughFullYaml(String family)
  {
    String source = definitionSource(family);
    ValueConstraintArtifact artifact = definition(source);

    LinkedHashMap<String, Object> rendered = new YamlValueConstraintRenderer(false).renderValueConstraintArtifact(
      artifact);

    assertEquals(tree(yaml(source)), tree(rendered));
    assertEquals(artifact, new YamlValueConstraintReader().readValueConstraintArtifact(rendered));
  }

  @ParameterizedTest
  @ValueSource(strings = { "text", "numeric", "branch" })
  void definitionRoundTripsThroughJson(String family)
  {
    ValueConstraintArtifact artifact = definition(definitionSource(family));

    ObjectNode rendered = new JsonValueConstraintRenderer().renderValueConstraintArtifact(artifact);

    assertEquals("1.7.0", rendered.get("schema:schemaVersion").asText());
    assertEquals(artifact.datatype(), rendered.get("_valueConstraints").get("datatype").asText());
    assertFalse(rendered.has("properties"));
    assertFalse(rendered.has("_ui"));
    assertEquals(artifact, jsonDefinition(rendered));
  }

  @Test
  void textDefinitionJsonMatchesExpectedForm()
  {
    ObjectNode rendered = new JsonValueConstraintRenderer().renderValueConstraintArtifact(
      definition(TEXT_DEFINITION));

    assertEquals(json(TEXT_DEFINITION_JSON), rendered);
    assertEquals(definition(TEXT_DEFINITION), jsonDefinition(json(TEXT_DEFINITION_JSON)));
  }

  @ParameterizedTest
  @ValueSource(strings = { "text", "numeric", "branch" })
  void definitionCompactAndMinimalFormsDropLifecycle(String family)
  {
    String source = definitionSource(family);
    ValueConstraintArtifact artifact = definition(source);

    LinkedHashMap<String, Object> compact = new YamlValueConstraintRenderer(true).renderValueConstraintArtifact(
      artifact);
    LinkedHashMap<String, Object> minimal = YamlValueConstraintRenderer.renderMinimal(artifact);

    assertEquals(tree(without(yaml(source), "status", "version", "modelVersion")), tree(compact));
    assertEquals(tree(without(yaml(source), "id", "status", "version", "modelVersion")), tree(minimal));

    ValueConstraintArtifact fromCompact = new YamlValueConstraintReader(true).readValueConstraintArtifact(compact);
    assertEquals(artifact.jsonLdId(), fromCompact.jsonLdId());
    assertEquals(artifact.rules(), fromCompact.rules());
    ValueConstraintArtifact fromMinimal = new YamlValueConstraintReader(true).readValueConstraintArtifact(minimal);
    assertTrue(fromMinimal.jsonLdId().isEmpty());
    assertEquals(artifact.rules(), fromMinimal.rules());
    assertEquals(Optional.of(Version.DEFAULT), fromMinimal.version());
    assertEquals(Optional.of(Status.DRAFT), fromMinimal.status());
  }

  @Test
  void fullReaderRequiresModelVersion()
  {
    LinkedHashMap<String, Object> minimal = YamlValueConstraintRenderer.renderMinimal(definition(TEXT_DEFINITION));

    assertThrows(org.metadatacenter.artifacts.model.reader.ArtifactParseException.class,
      () -> new YamlValueConstraintReader().readValueConstraintArtifact(minimal));
  }

  @Test
  void definitionsExposeExactReferenceAndTypedRules()
  {
    ValueConstraintArtifact text = definition(TEXT_DEFINITION);
    ValueConstraintArtifact numeric = definition(NUMERIC_DEFINITION);
    ValueConstraintArtifact branch = definition(BRANCH_DEFINITION);

    assertEquals(TEXT_ID + "@1.2.2", text.reference().orElseThrow().toString());
    assertEquals(new ValueConstraintRules.StringRules(Optional.of(6), Optional.of(16), Optional.of("^SP-[A-Z0-9]+$")),
      text.rules());
    ValueConstraintRules.NumericRules numericRules = (ValueConstraintRules.NumericRules)numeric.rules();
    assertEquals(XsdNumericDatatype.DECIMAL, numericRules.numberType());
    assertEquals(Optional.of("%"), numericRules.unit());
    assertEquals(Optional.of(1), numericRules.decimalPlaces());
    ValueConstraintRules.CodedRules codedRules = (ValueConstraintRules.CodedRules)branch.rules();
    assertEquals(1, codedRules.values().size());
    assertTrue(codedRules.values().get(0) instanceof ValueConstraintRules.CodedOperand.BranchOperand);
    assertEquals("iri", branch.datatype());
  }

  @Test
  void codedEntriesKeepTheirOrder()
  {
    String source = """
      type: value-constraint
      name: Mixed sources
      modelVersion: 1.7.0
      datatype: iri
      values:
        - type: term
          vocabulary:
            acronym: CL
            system: bioportal
          termIri: http://purl.obolibrary.org/obo/CL_0000066
          termLabel: epithelial cell
        - type: ontology
          vocabulary:
            acronym: UBERON
            system: bioportal
            name: Uber Anatomy Ontology
        - type: branch
          vocabulary:
            acronym: CL
            system: bioportal
            name: Cell Ontology
          termBaseIri: http://purl.obolibrary.org/obo/CL_0000000
          termBaseLabel: cell
          termMaxDepth: 2
      """;
    ValueConstraintArtifact artifact = definition(source);

    List<ValueConstraintRules.CodedOperand> values = ((ValueConstraintRules.CodedRules)artifact.rules()).values();
    assertTrue(values.get(0) instanceof ValueConstraintRules.CodedOperand.ClassOperand);
    assertTrue(values.get(1) instanceof ValueConstraintRules.CodedOperand.OntologyOperand);
    assertTrue(values.get(2) instanceof ValueConstraintRules.CodedOperand.BranchOperand);

    LinkedHashMap<String, Object> rendered = new YamlValueConstraintRenderer(false).renderValueConstraintArtifact(
      artifact);
    assertEquals(artifact, new YamlValueConstraintReader().readValueConstraintArtifact(rendered));
    assertEquals(artifact, jsonDefinition(new JsonValueConstraintRenderer().renderValueConstraintArtifact(artifact)));
  }

  @Test
  void rejectsValueSetCodedEntryInStandaloneDefinition()
  {
    String source = """
      type: value-constraint
      name: Unsupported value set
      modelVersion: 1.7.0
      datatype: iri
      values:
        - type: value-set
          sourceAcronym: HRAVS
          termBaseIri: https://purl.humanatlas.io/vocab/hravs#HRAVS_1000161
          termBaseLabel: Area unit
      """;
    ValueConstraintParseException thrown = assertThrows(ValueConstraintParseException.class, () -> definition(source));
    assertEquals(ValueConstraintFailure.UNSUPPORTED_OPERATOR, thrown.failure());
  }

  // Bound fields in YAML

  @ParameterizedTest
  @ValueSource(strings = { "text", "receipt", "numeric", "branch" })
  void boundFieldReadsAsUnresolvedAndRoundTripsThroughEveryYamlForm(String name)
  {
    String source = boundSource(name);
    FieldSchemaArtifact field = field(source);

    ValueConstraintBinding binding = field.valueConstraintBinding().orElseThrow();
    assertEquals(ValueConstraintBinding.State.UNRESOLVED, binding.state());
    assertEquals(ValueConstraintModel.EXTENDED_MODEL_VERSION, ModelVersions.requiredFor(field));

    LinkedHashMap<String, Object> full = new YamlArtifactRenderer(false).renderFieldSchemaArtifact(field);
    LinkedHashMap<String, Object> compact = new YamlArtifactRenderer(true).renderFieldSchemaArtifact(field);
    assertEquals(tree(yaml(source)), tree(full));
    assertEquals(tree(without(yaml(source), "status", "version", "modelVersion")), tree(compact));
    assertEquals(field, new YamlArtifactReader().readFieldSchemaArtifact(full));

    LinkedHashMap<String, Object> minimal = without(compact, "id");
    FieldSchemaArtifact fromMinimal = new YamlArtifactReader(true).readFieldSchemaArtifact(minimal);
    assertEquals(binding, fromMinimal.valueConstraintBinding().orElseThrow());
    assertEquals(field.valueConstraints(), fromMinimal.valueConstraints());
  }

  @Test
  void receiptKeepsItsOwnDefault()
  {
    FieldSchemaArtifact receipt = field(BOUND_RECEIPT);

    assertEquals("SP-A12", receipt.valueConstraints().orElseThrow().defaultValue().orElseThrow()
      .asTextDefaultValue().value());
  }

  @Test
  void unresolvedFieldIsNotWrittenAsJson()
  {
    FieldSchemaArtifact unresolved = field(BOUND_TEXT);

    ValueConstraintRenderException refusal = assertThrows(ValueConstraintRenderException.class,
      () -> new JsonArtifactRenderer().renderFieldSchemaArtifact(unresolved));
    assertEquals(ValueConstraintFailure.UNRESOLVED_REFERENCE, refusal.failure());
    assertThrows(ValueConstraintException.class, () -> ValueConstraintProjection.requireResolved(unresolved));
  }

  // Resolution and the JSON projection

  @Test
  void resolvedReceiptMatchesExpectedJson()
  {
    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(field(BOUND_RECEIPT), resolver());

    ObjectNode rendered = new JsonArtifactRenderer().renderFieldSchemaArtifact(resolved);

    assertEquals(json(RESOLVED_RECEIPT_JSON), rendered);
  }

  @ParameterizedTest
  @ValueSource(strings = { "text", "receipt", "numeric", "branch" })
  void resolvedProjectionEqualsTheInlineFieldsValueConstraints(String name)
  {
    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(field(boundSource(name)), resolver());
    FieldSchemaArtifact inline = inlineField(name);

    ObjectNode boundJson = new JsonArtifactRenderer().renderFieldSchemaArtifact(resolved);
    ObjectNode inlineJson = new JsonArtifactRenderer().renderFieldSchemaArtifact(inline);

    assertEquals(inlineJson.get("_valueConstraints"), boundJson.get("_valueConstraints"));
    assertEquals("1.7.0", boundJson.get("schema:schemaVersion").asText());
    assertEquals("1.6.0", inlineJson.get("schema:schemaVersion").asText());
    ObjectNode expectedWithoutReference = inlineJson.deepCopy();
    expectedWithoutReference.put("schema:schemaVersion", "1.7.0");
    ObjectNode boundWithoutReference = boundJson.deepCopy();
    boundWithoutReference.remove(ValueConstraintModel.JSON_VALUE_CONSTRAINT_REF);
    assertEquals(expectedWithoutReference, boundWithoutReference);
  }

  @ParameterizedTest
  @ValueSource(strings = { "text", "receipt", "numeric", "branch" })
  void resolvedFieldRoundTripsThroughJsonAsASnapshot(String name)
  {
    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(field(boundSource(name)), resolver());

    ObjectNode rendered = new JsonArtifactRenderer().renderFieldSchemaArtifact(resolved);
    FieldSchemaArtifact read = new JsonArtifactReader().readFieldSchemaArtifact(rendered);

    assertEquals(resolved, read);
    assertEquals(ValueConstraintBinding.State.SNAPSHOT, read.valueConstraintBinding().orElseThrow().state());
    assertSame(read, ValueConstraintProjection.resolve(read, resolver()));
    // YAML holds only the reference, so the snapshot writes as the source did.
    assertEquals(tree(yaml(boundSource(name))), tree(new YamlArtifactRenderer(false).renderFieldSchemaArtifact(read)));
  }

  @Test
  void numericProjectionUsesTheNumericFieldVocabulary()
  {
    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(field(BOUND_NUMERIC), resolver());

    NumericValueConstraints constraints = resolved.valueConstraints().orElseThrow().asNumericValueConstraints();
    assertEquals(XsdNumericDatatype.DECIMAL, constraints.numberType());
    assertEquals(Optional.of("%"), constraints.unitOfMeasure());
    assertEquals(0, new BigDecimal(constraints.minValue().orElseThrow().toString()).compareTo(BigDecimal.ZERO));
    assertEquals(Optional.of(1), constraints.decimalPlace());
  }

  @Test
  void branchProjectionUsesLegacyGroupedArraysAndKeepsThePin()
  {
    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(field(BOUND_BRANCH), resolver());

    ObjectNode constraints = (ObjectNode)new JsonArtifactRenderer().renderFieldSchemaArtifact(resolved)
      .get("_valueConstraints");
    assertTrue(constraints.get("ontologies").isEmpty());
    assertTrue(constraints.get("classes").isEmpty());
    assertTrue(constraints.get("valueSets").isEmpty());
    JsonNode branch = constraints.get("branches").get(0);
    assertEquals("http://purl.obolibrary.org/obo/CL_0000066", branch.get("uri").asText());
    assertEquals(0, branch.get("maxDepth").asInt());
    assertEquals("a".repeat(64), branch.get("version").get("id").asText());
    ControlledTermValueConstraints model = resolved.valueConstraints().orElseThrow()
      .asControlledTermValueConstraints();
    assertTrue(model.actions().isEmpty());
  }

  // Nested and repeated bindings

  @Test
  void nestedBindingsRaiseOnlyTheirAncestorsToTheNewModelVersion()
  {
    TemplateSchemaArtifact template = template(NESTED_TEMPLATE);

    assertEquals(tree(yaml(NESTED_TEMPLATE)), tree(new YamlArtifactRenderer(false).renderTemplateSchemaArtifact(
      template)));
    ElementSchemaArtifact specimen = requireNonNull(template.elementSchemas().get("specimen"));
    assertTrue(specimen.isMultiple());
    assertEquals(Optional.of(5), specimen.maxItems());
    FieldSchemaArtifact tumor = requireNonNull(specimen.fieldSchemas().get("tumor-content"));
    assertTrue(tumor.isMultiple());
    assertTrue(requireNonNull(specimen.fieldSchemas().get("specimen-id")).valueConstraints().orElseThrow().requiredValue());
    assertEquals(2, ValueConstraintProjection.references(template).size());

    TemplateSchemaArtifact resolved = ValueConstraintProjection.resolve(template, resolver());
    ObjectNode json = new JsonArtifactRenderer().renderTemplateSchemaArtifact(resolved);
    assertEquals("1.7.0", json.get("schema:schemaVersion").asText());
    JsonNode specimenJson = json.get("properties").get("specimen").get("items");
    assertEquals("1.7.0", specimenJson.get("schema:schemaVersion").asText());
    JsonNode specimenId = specimenJson.get("properties").get("specimen-id");
    assertEquals("1.7.0", specimenId.get("schema:schemaVersion").asText());
    assertTrue(specimenJson.get("properties").get("tumor-content").get("items").has("_valueConstraintRef"));
    assertTrue(specimenId.get("_valueConstraints").get("requiredValue").asBoolean());
    assertEquals(6, specimenId.get("_valueConstraints").get("minLength").asInt());
    assertEquals("1.6.0", specimenJson.get("properties").get("note").get("schema:schemaVersion").asText());
    assertEquals("1.6.0", json.get("properties").get("site").get("schema:schemaVersion").asText());
    assertEquals("1.6.0", json.get("properties").get("study").get("schema:schemaVersion").asText());

    TemplateSchemaArtifact read = new JsonArtifactReader().readTemplateSchemaArtifact(json);
    assertEquals(json, new JsonArtifactRenderer().renderTemplateSchemaArtifact(read));
    assertEquals(ValueConstraintProjection.references(resolved), ValueConstraintProjection.references(read));
    assertSame(read, ValueConstraintProjection.resolve(read, resolver()));
    assertEquals(tree(yaml(NESTED_TEMPLATE)), tree(new YamlArtifactRenderer(false).renderTemplateSchemaArtifact(read)));
  }

  @Test
  void ordinaryDocumentsStayAtTheLongStandingModelVersion()
  {
    String ordinary = """
      type: template
      name: Ordinary
      modelVersion: 1.6.0
      children:
        - key: name
          type: text-field
          name: Name
          minLength: 1
          configuration:
            propertyIri: https://example.org/properties/name
      """;
    TemplateSchemaArtifact template = template(ordinary);

    assertEquals(ValueConstraintModel.LEGACY_MODEL_VERSION, ModelVersions.requiredFor(template));
    assertEquals("1.6.0", new YamlArtifactRenderer(false).renderTemplateSchemaArtifact(template).get("modelVersion"));
    ObjectNode json = new JsonArtifactRenderer().renderTemplateSchemaArtifact(template);
    assertEquals("1.6.0", json.get("schema:schemaVersion").asText());
    assertFalse(json.toString().contains("_valueConstraintRef"));
    assertEquals(template, new JsonArtifactReader().readTemplateSchemaArtifact(json));
    assertTrue(ValueConstraintProjection.references(template).isEmpty());
    assertSame(template, ValueConstraintProjection.resolve(template, ValueConstraintResolver.none()));
  }

  // Builders

  @Test
  void builderBindsAndCopiesPreserveTheBinding()
  {
    ValueConstraintReference reference = definition(TEXT_DEFINITION).reference().orElseThrow();
    FieldSchemaArtifact built = org.metadatacenter.artifacts.model.core.TextField.builder()
      .withName("Specimen ID")
      .withValueConstraintBinding(reference)
      .build();

    assertEquals(ValueConstraintBinding.unresolved(reference), built.valueConstraintBinding().orElseThrow());
    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(built, resolver());
    TextValueConstraints projected = resolved.valueConstraints().orElseThrow().asTextValueConstraints();
    assertEquals(Optional.of(6), projected.minLength());

    FieldSchemaArtifact edited = org.metadatacenter.artifacts.model.core.TextField.builder(
        (org.metadatacenter.artifacts.model.core.TextField)resolved)
      .withDescription("Edited description")
      .build();
    assertEquals(resolved.valueConstraintBinding(), edited.valueConstraintBinding());
    assertEquals(resolved.valueConstraints(), edited.valueConstraints());
    assertTrue(ValueConstraintProjection.requireRetainedBindings(resolved, edited).isEmpty());
  }

  @Test
  void localizedQuestionsKeepTheirOwnMetadataWhenSharingOneRevision()
  {
    ValueConstraintReference reference = definition(TEXT_DEFINITION).reference().orElseThrow();
    TextField question = TextField.builder()
      .withName("Collection code").withDescription("Read the specimen label.")
      .withLanguage("en").withPreferredLabel("Collection").withAlternateLabels(List.of("Sample code"))
      .withValueConstraintBinding(reference).build();
    TextField translated = TextField.builder(question)
      .withName("Code de réception").withDescription("Recopier le code à la réception.")
      .withLanguage("fr").withPreferredLabel("Réception").withAlternateLabels(List.of("Code reçu"))
      .build();

    for (TextField source : List.of(question, translated)) {
      var resolved = ValueConstraintProjection.resolve(source, resolver());
      var json = new JsonArtifactRenderer().renderFieldSchemaArtifact(resolved);
      var snapshot = new JsonArtifactReader().readFieldSchemaArtifact(json);
      var rendered = new YamlArtifactRenderer(false).renderFieldSchemaArtifact(snapshot);
      var reread = new YamlArtifactReader().readFieldSchemaArtifact(rendered);
      for (var result : List.of(snapshot, reread)) {
        assertEquals(reference, result.valueConstraintBinding().orElseThrow().reference());
        assertEquals(source.name(), result.name());
        assertEquals(source.description(), result.description());
        assertEquals(source.language(), result.language());
        assertEquals(source.preferredLabel(), result.preferredLabel());
        assertEquals(source.alternateLabels(), result.alternateLabels());
      }
    }
  }

  @Test
  void numericAndControlledTermBuildersBind()
  {
    ValueConstraintReference numericReference = definition(NUMERIC_DEFINITION).reference().orElseThrow();
    ValueConstraintReference branchReference = definition(BRANCH_DEFINITION).reference().orElseThrow();

    FieldSchemaArtifact numeric = org.metadatacenter.artifacts.model.core.NumericField.builder()
      .withName("Tumor content").withValueConstraintBinding(numericReference).build();
    FieldSchemaArtifact branch = org.metadatacenter.artifacts.model.core.ControlledTermField.builder()
      .withName("Cell type").withValueConstraintBinding(branchReference).build();

    assertEquals(numericReference, numeric.valueConstraintBinding().orElseThrow().reference());
    assertEquals(branchReference, branch.valueConstraintBinding().orElseThrow().reference());
    assertEquals(Optional.of("%"), ValueConstraintProjection.resolve(numeric, resolver()).valueConstraints()
      .orElseThrow().asNumericValueConstraints().unitOfMeasure());
    assertEquals(1, ValueConstraintProjection.resolve(branch, resolver()).valueConstraints().orElseThrow()
      .asControlledTermValueConstraints().branches().size());
  }

  private static String definitionSource(String family)
  {
    return switch (family) {
      case "text" -> TEXT_DEFINITION;
      case "numeric" -> NUMERIC_DEFINITION;
      case "branch" -> BRANCH_DEFINITION;
      default -> throw new IllegalArgumentException(family);
    };
  }

  private static String boundSource(String name)
  {
    return switch (name) {
      case "text" -> BOUND_TEXT;
      case "receipt" -> BOUND_RECEIPT;
      case "numeric" -> BOUND_NUMERIC;
      case "branch" -> BOUND_BRANCH;
      default -> throw new IllegalArgumentException(name);
    };
  }

  /** The ordinary field stating the same rules inline, with the bound field's own metadata. */
  private static FieldSchemaArtifact inlineField(String name)
  {
    Map<String, Object> bound = yaml(boundSource(name));
    LinkedHashMap<String, Object> inline = new LinkedHashMap<>(bound);
    inline.remove("constraint");
    inline.put("modelVersion", "1.6.0");
    Map<String, Object> rules = switch (name) {
      case "text", "receipt" -> without(yaml(TEXT_DEFINITION), "type", "name", "description", "id", "status",
        "version", "modelVersion", "datatype");
      case "numeric" -> without(yaml(NUMERIC_DEFINITION), "type", "name", "description", "id", "status", "version",
        "modelVersion");
      case "branch" -> without(yaml(BRANCH_DEFINITION), "type", "name", "description", "id", "status", "version",
        "modelVersion");
      default -> throw new IllegalArgumentException(name);
    };
    inline.putAll(rules);
    return new YamlArtifactReader().readFieldSchemaArtifact(inline);
  }
}
