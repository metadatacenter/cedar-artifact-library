package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.ArtifactSourceParser;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.JsonValueConstraintReader;
import org.metadatacenter.artifacts.model.reader.Refusals;
import org.metadatacenter.artifacts.model.reader.ValueConstraintParseException;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlValueConstraintReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.JsonValueConstraintRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlValueConstraintRenderer;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedOperand;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedRules;
import org.metadatacenter.model.validation.CedarValidator;
import org.metadatacenter.model.validation.ValidationFinding;
import org.metadatacenter.model.validation.ValueConstraintBindingValidator;
import org.metadatacenter.model.validation.VocabularySystem;
import org.metadatacenter.model.validation.report.ValidationReport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Composed coded rules: references to other definitions, one-level intersections and a top-level exclusion, through
 * every wire form, every refusal, and the projection of a bound field into a self-contained snapshot. The draft
 * vectors are copies of the shared composition contract; the rest are synthetic and stated here.
 */
class CompositionTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static final String PREFIX = "https://repo.metadatacenter.org/value-constraints/";
  private static final String APPROVED_ID = PREFIX + "10000000-0000-4000-8000-000000000004";
  private static final String WITHDRAWN_ID = PREFIX + "10000000-0000-4000-8000-000000000005";
  private static final String COMPOSED_ID = PREFIX + "10000000-0000-4000-8000-000000000010";
  private static final String CHAIN_ID = PREFIX + "10000000-0000-4000-8000-000000000011";
  private static final String TEXT_ID = PREFIX + "10000000-0000-4000-8000-000000000012";
  private static final String CYCLE_A_ID = PREFIX + "10000000-0000-4000-8000-000000000013";
  private static final String CYCLE_B_ID = PREFIX + "10000000-0000-4000-8000-000000000014";
  private static final String FIELD_ID =
    "https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000010";

  /** The contract's minimal draft. */
  private static final String DRAFT_MINIMAL = """
    type: value-constraint
    name: Approved epithelial cells and control
    description: Restrict the branch to approved identifiers and remove withdrawals from the entire selection.
    datatype: iri
    values:
      - type: intersection
        of:
          - type: branch
            vocabulary:
              acronym: CL
              system: bioportal
              name: Cell Ontology
            termBaseIri: http://purl.obolibrary.org/obo/CL_0000066
            termBaseLabel: epithelial cell
            termMaxDepth: 0
          - type: reference
            id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000004
            version: 2.0.0
      - type: term
        vocabulary:
          acronym: CL
          system: bioportal
        termIri: http://purl.obolibrary.org/obo/CL_0000540
        termLabel: neuron
    exclude:
      - type: reference
        id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000005
        version: 1.1.0
    """;

  /** The contract's JSON fragment of the same draft. */
  private static final String DRAFT_FRAGMENT_JSON = """
    {
      "schema:schemaVersion": "1.7.0",
      "_valueConstraints": {
        "datatype": "iri",
        "values": [
          {
            "type": "intersection",
            "of": [
              {
                "type": "branch",
                "sourceSystem": "bioportal",
                "sourceAcronym": "CL",
                "sourceName": "Cell Ontology",
                "termBaseIri": "http://purl.obolibrary.org/obo/CL_0000066",
                "termBaseLabel": "epithelial cell",
                "termMaxDepth": 0
              },
              {
                "type": "reference",
                "id": "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000004",
                "version": "2.0.0"
              }
            ]
          },
          {
            "type": "class",
            "sourceSystem": "bioportal",
            "sourceAcronym": "CL",
            "termIri": "http://purl.obolibrary.org/obo/CL_0000540",
            "termType": "class",
            "termLabel": "neuron"
          }
        ],
        "exclude": [
          {
            "type": "reference",
            "id": "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000005",
            "version": "1.1.0"
          }
        ]
      }
    }
    """;

  /** The draft, published under its own IRI. */
  private static final String COMPOSED = DRAFT_MINIMAL.replace("datatype: iri\n",
    "id: " + COMPOSED_ID + "\nstatus: published\nversion: 1.0.0\nmodelVersion: 1.7.0\ndatatype: iri\n");

  private static final String APPROVED = header(APPROVED_ID, "2.0.0", "published") + """
    datatype: iri
    values:
    """ + classOperand("9000001", "approved cell A") + classOperand("9000002", "approved cell B")
    + classOperand("9000003", "approved cell C");

  /** A definition that admits inactive terms, which every snapshot of it keeps. */
  private static final String WITHDRAWN = header(WITHDRAWN_ID, "1.1.0", "published") + """
    datatype: iri
    values:
    """ + classOperand("9000002", "approved cell B") + "includeInactive: true\n";

  /** A definition that refers to the composed one, which refers to two more. */
  private static final String CHAIN = header(CHAIN_ID, "1.0.0", "published") + """
    datatype: iri
    values:
      - type: reference
        id: %s
        version: 1.0.0
    """.formatted(COMPOSED_ID);

  private static final String TEXT = header(TEXT_ID, "1.0.0", "published") + """
    datatype: xsd:string
    minLength: 2
    """;

  private static final String BOUND = boundField(COMPOSED_ID, "1.0.0");

  // Helpers

  private static String header(String id, String version, String status)
  {
    return """
      type: value-constraint
      name: Synthetic composition
      id: %s
      status: %s
      version: %s
      modelVersion: 1.7.0
      """.formatted(id, status, version);
  }

  private static String classOperand(String code, String label)
  {
    return """
        - type: term
          vocabulary:
            acronym: CL
            system: bioportal
          termIri: http://purl.obolibrary.org/obo/CL_%s
          termLabel: %s
      """.formatted(code, label);
  }

  private static String reference(String id, String version)
  {
    return """
        - type: reference
          id: %s
          version: %s
      """.formatted(id, version);
  }

  private static String boundField(String id, String version)
  {
    return """
      type: controlled-term-field
      name: Cell type
      description: The cell type observed.
      constraint:
        id: %s
        version: %s
      id: %s
      status: draft
      version: 0.0.1
      modelVersion: 1.7.0
      """.formatted(id, version, FIELD_ID);
  }

  private static LinkedHashMap<String, Object> yaml(String source)
  {
    try {
      return ArtifactSourceParser.yaml(source);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static ObjectNode json(String source)
  {
    try {
      return ArtifactSourceParser.json(source);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static JsonNode tree(Object value)
  {
    return MAPPER.valueToTree(value);
  }

  private static ValueConstraintArtifact definition(String source)
  {
    return new YamlValueConstraintReader().readValueConstraintArtifact(yaml(source));
  }

  private static ObjectNode jsonOf(ValueConstraintArtifact definition)
  {
    return new JsonValueConstraintRenderer().renderValueConstraintArtifact(definition);
  }

  private static ObjectNode jsonOf(FieldSchemaArtifact field)
  {
    return new JsonArtifactRenderer().renderFieldSchemaArtifact(field);
  }

  private static FieldSchemaArtifact readYamlField(String source)
  {
    return new YamlArtifactReader().readFieldSchemaArtifact(yaml(source));
  }

  private static FieldSchemaArtifact readJsonField(ObjectNode source)
  {
    return new JsonArtifactReader().readFieldSchemaArtifact(source);
  }

  private static MapValueConstraintResolver resolver(String... sources)
  {
    return MapValueConstraintResolver.of(Stream.of(sources).map(CompositionTest::definition).toList());
  }

  private static MapValueConstraintResolver everyRevision()
  {
    return resolver(COMPOSED, APPROVED, WITHDRAWN, CHAIN, TEXT);
  }

  /** The definitions the binding validator may consult, by exact IRI and version, as JSON. */
  private static ValueConstraintBindingValidator.DefinitionSource definitionSource(String... sources)
  {
    Map<String, JsonNode> byRevision = new HashMap<>();
    for (String source : sources) {
      ValueConstraintArtifact revision = definition(source);
      ValueConstraintReference reference = revision.reference().orElseThrow();
      byRevision.put(reference.id() + "@" + reference.version(), jsonOf(revision));
    }
    return (id, version) -> byRevision.get(id + "@" + version);
  }

  private static ValueConstraintDiagnostic refusal(Runnable action)
  {
    RuntimeException thrown = assertThrows(RuntimeException.class, action::run);
    assertTrue(thrown instanceof ValueConstraintDiagnostic, () -> "not a value-constraint refusal: " + thrown);
    return (ValueConstraintDiagnostic)thrown;
  }

  private static void assertValid(ValidationReport report)
  {
    assertTrue(report.getErrors().isEmpty(), () -> "validator refused: " + report.getErrors());
  }

  private static ValidationReport validateDefinition(JsonNode document)
  {
    try {
      return new CedarValidator().validateValueConstraint(document);
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  private static ValidationReport validateField(JsonNode document)
  {
    try {
      return new CedarValidator().validateTemplateField(document);
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  /** The rules a snapshot's reference carries for a revision: its includeInactive, always, then its operands. */
  private static JsonNode resolvedBlock(ValueConstraintArtifact revision)
  {
    JsonNode rules = jsonOf(revision).get("_valueConstraints");
    ObjectNode resolved = MAPPER.createObjectNode().put("includeInactive", rules.path("includeInactive").asBoolean());
    resolved.set("values", rules.get("values"));
    if (rules.has("exclude"))
      resolved.set("exclude", rules.get("exclude"));
    return resolved;
  }

  // Wire forms

  @Test
  void theContractDraftReadsAsAComposedRule()
  {
    ValueConstraintArtifact draft = new YamlValueConstraintReader(true).readValueConstraintArtifact(
      yaml(DRAFT_MINIMAL));
    CodedRules rules = (CodedRules)draft.rules();

    assertTrue(rules.isComposed());
    assertFalse(rules.includeInactive());
    assertEquals(2, rules.values().size());
    CodedOperand.IntersectionOperand intersection = (CodedOperand.IntersectionOperand)rules.values().get(0);
    assertTrue(intersection.of().get(0) instanceof CodedOperand.BranchOperand);
    CodedOperand.ReferenceOperand approved = (CodedOperand.ReferenceOperand)intersection.of().get(1);
    assertEquals(new ValueConstraintReference(URI.create(APPROVED_ID), Version.fromString("2.0.0")),
      approved.reference());
    assertFalse(approved.isResolved());
    assertTrue(rules.values().get(1) instanceof CodedOperand.ClassOperand);
    CodedOperand.ReferenceOperand withdrawn = (CodedOperand.ReferenceOperand)rules.exclude().get(0);
    assertEquals(URI.create(WITHDRAWN_ID), withdrawn.reference().id());
    assertTrue(rules.isComposed() && !rules.isSelfContained());
    assertEquals(List.of(APPROVED_ID, WITHDRAWN_ID),
      rules.references().map(operand -> operand.reference().id().toString()).toList());

    assertEquals(tree(yaml(DRAFT_MINIMAL)), tree(YamlValueConstraintRenderer.renderMinimal(draft)));
  }

  @Test
  void aComposedDefinitionRoundTripsThroughEveryWireForm()
  {
    ValueConstraintArtifact composed = definition(COMPOSED);

    LinkedHashMap<String, Object> full = new YamlValueConstraintRenderer(false).renderValueConstraintArtifact(
      composed);
    assertEquals(tree(yaml(COMPOSED)), tree(full));
    assertEquals(composed, definition(COMPOSED));

    LinkedHashMap<String, Object> compact = new YamlValueConstraintRenderer(true).renderValueConstraintArtifact(
      composed);
    ValueConstraintArtifact fromCompact = new YamlValueConstraintReader(true).readValueConstraintArtifact(compact);
    assertEquals(composed.rules(), fromCompact.rules());
    assertEquals(composed.jsonLdId(), fromCompact.jsonLdId());

    LinkedHashMap<String, Object> minimal = YamlValueConstraintRenderer.renderMinimal(composed);
    assertEquals(tree(yaml(DRAFT_MINIMAL)), tree(minimal));

    ObjectNode asJson = jsonOf(composed);
    ObjectNode fragment = json(DRAFT_FRAGMENT_JSON);
    assertEquals(fragment.get("schema:schemaVersion"), asJson.get("schema:schemaVersion"));
    assertEquals(fragment.get("_valueConstraints"), asJson.get("_valueConstraints"));
    assertEquals(composed, new JsonValueConstraintReader().readValueConstraintArtifact(asJson));
    assertValid(validateDefinition(asJson));
  }

  @Test
  void includeInactiveComposesWithReferencesAndExclusion()
  {
    String source = COMPOSED + "includeInactive: true\n";
    ValueConstraintArtifact composed = definition(source);
    assertTrue(((CodedRules)composed.rules()).includeInactive());

    assertEquals(tree(yaml(source)),
      tree(new YamlValueConstraintRenderer(false).renderValueConstraintArtifact(composed)));
    ObjectNode asJson = jsonOf(composed);
    assertTrue(asJson.at("/_valueConstraints/includeInactive").asBoolean());
    assertEquals(composed, new JsonValueConstraintReader().readValueConstraintArtifact(asJson));
    assertValid(validateDefinition(asJson));

    // A false flag is the default, which no writer states.
    ValueConstraintArtifact explicitFalse = definition(COMPOSED + "includeInactive: false\n");
    assertEquals(composed.rules().datatype(), explicitFalse.rules().datatype());
    assertFalse(jsonOf(explicitFalse).get("_valueConstraints").has("includeInactive"));
  }

  // Refusals of a definition

  static Stream<Arguments> refusedDefinitions()
  {
    String branch = """
        - type: branch
          vocabulary:
            acronym: CL
            system: bioportal
            name: Cell Ontology
          termBaseIri: http://purl.obolibrary.org/obo/CL_0000066
          termBaseLabel: epithelial cell
          termMaxDepth: 0
      """;
    String cell = classOperand("9000001", "approved cell A");
    String approved = reference(APPROVED_ID, "2.0.0");
    return Stream.of(
      Arguments.of("nested intersection", """
        datatype: iri
        values:
          - type: intersection
            of:
              - type: intersection
                of:
        """ + indent(branch + cell, 8) + indent(approved, 4), ValueConstraintFailure.UNSUPPORTED_OPERATOR),
      Arguments.of("intersection of one operand", """
        datatype: iri
        values:
          - type: intersection
            of:
        """ + indent(branch, 4), ValueConstraintFailure.INVALID_RULE),
      Arguments.of("intersection with a branch key", """
        datatype: iri
        values:
          - type: intersection
            termMaxDepth: 1
            of:
        """ + indent(branch + approved, 4), ValueConstraintFailure.INVALID_RULE),
      Arguments.of("reference without a version", """
        datatype: iri
        values:
          - type: reference
            id: %s
        """.formatted(APPROVED_ID), ValueConstraintFailure.MALFORMED_REFERENCE),
      Arguments.of("reference to the latest version", "datatype: iri\nvalues:\n" + reference(APPROVED_ID, "latest"),
        ValueConstraintFailure.MALFORMED_REFERENCE),
      Arguments.of("reference to a field", "datatype: iri\nvalues:\n" + reference(FIELD_ID, "1.0.0"),
        ValueConstraintFailure.WRONG_REFERENCE_KIND),
      Arguments.of("relative reference", "datatype: iri\nvalues:\n" + reference("10000000-0000-4000-8000-000000000004",
        "2.0.0"), ValueConstraintFailure.MALFORMED_REFERENCE),
      Arguments.of("reference with a label", "datatype: iri\nvalues:\n" + approved + "    label: Approved\n",
        ValueConstraintFailure.INVALID_RULE),
      Arguments.of("reference carrying its rules", "datatype: iri\nvalues:\n" + approved + """
            resolved:
              values:
        """ + indent(cell, 6), ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY),
      Arguments.of("per-source exclusions", "datatype: iri\nvalues:\n" + """
          - type: ontology
            vocabulary:
              acronym: CL
              system: bioportal
              name: Cell Ontology
              serviceUri: https://data.bioontology.org/ontologies/CL
            exclusions:
              - http://purl.obolibrary.org/obo/CL_9000001
        """, ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY),
      Arguments.of("per-source exclusions inside exclude", "datatype: iri\nvalues:\n" + cell + "exclude:\n" + """
          - type: ontology
            vocabulary:
              acronym: CL
              system: bioportal
              name: Cell Ontology
              serviceUri: https://data.bioontology.org/ontologies/CL
            exclusions:
              - http://purl.obolibrary.org/obo/CL_9000001
        """, ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY),
      Arguments.of("empty exclude", "datatype: iri\nvalues:\n" + cell + "exclude: []\n",
        ValueConstraintFailure.INVALID_RULE),
      Arguments.of("exclude without values", "datatype: iri\nexclude:\n" + approved,
        ValueConstraintFailure.INVALID_RULE),
      Arguments.of("unknown operator", "datatype: iri\nvalues:\n  - type: union\n    of:\n" + indent(cell + approved, 4),
        ValueConstraintFailure.UNSUPPORTED_OPERATOR),
      Arguments.of("unknown operator inside an intersection", "datatype: iri\nvalues:\n  - type: intersection\n"
        + "    of:\n" + indent(cell, 4) + "      - type: complement\n" + "        of:\n" + indent(approved, 8),
        ValueConstraintFailure.UNSUPPORTED_OPERATOR),
      Arguments.of("values on a string", "datatype: xsd:string\nvalues:\n" + cell, ValueConstraintFailure.INVALID_RULE),
      Arguments.of("exclude on a string", "datatype: xsd:string\nminLength: 1\nexclude:\n" + cell,
        ValueConstraintFailure.INVALID_RULE));
  }

  private static String indent(String block, int spaces)
  {
    String pad = " ".repeat(spaces);
    return block.lines().map(line -> pad + line + "\n").reduce("", String::concat);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("refusedDefinitions")
  void everyFormRefusesAMalformedComposition(String name, String rules, ValueConstraintFailure expected)
  {
    String source = header(COMPOSED_ID, "1.0.0", "draft") + rules;
    ValueConstraintParseException fromYaml = assertThrows(ValueConstraintParseException.class,
      () -> definition(source));
    assertEquals(expected, fromYaml.failure(), fromYaml::getMessage);

    // Preserve the malformed composition while spelling the individual operands as JSON expects.
    ObjectNode document = jsonOf(definition(COMPOSED));
    document.set("_valueConstraints", tree(yaml(rules.replaceAll("(?m)^( *)vocabulary:\\n  \\1acronym:", "$1sourceAcronym:")
      .replaceAll("(?m)^( *)  system:", "$1sourceSystem:")
      .replaceAll("(?m)^( *)  name:", "$1sourceName:")
      .replaceAll("(?m)^( *)  serviceUri:", "$1sourceUri:")
      .replaceAll("(?m)^( *)- type: term$", "$1- type: class\n$1  termType: class"))));
    document.put("bibo:status", "bibo:draft");
    ValueConstraintParseException fromJson = assertThrows(ValueConstraintParseException.class,
      () -> new JsonValueConstraintReader().readValueConstraintArtifact(document));
    assertEquals(expected, fromJson.failure(), fromJson::getMessage);

    // The schema validator, which the server applies to every write, refuses the same document.
    assertFalse(validateDefinition(document).getErrors().isEmpty(), name);
  }

  /** A branch's root and a term are IRIs written in full, in both forms of a definition and in a write. */
  @Test
  void aBranchRootAndATermAreNotPrefixedNames() throws Exception
  {
    String json = jsonOf(definition(COMPOSED)).toString();
    for (String local : List.of("CL_0000066", "CL_0000540")) {
      String full = "http://purl.obolibrary.org/obo/" + local;
      RuntimeException fromYaml = assertThrows(RuntimeException.class,
        () -> definition(COMPOSED.replace(full, "obo:" + local)));
      assertTrue(String.valueOf(fromYaml.getMessage()).contains("prefixed name"), fromYaml::getMessage);

      ObjectNode document = (ObjectNode)MAPPER.readTree(json.replace(full, "obo:" + local));
      RuntimeException fromJson = assertThrows(RuntimeException.class,
        () -> new JsonValueConstraintReader().readValueConstraintArtifact(document));
      assertTrue(String.valueOf(fromJson.getMessage()).contains("prefixed name"), fromJson::getMessage);
      assertFalse(validateDefinition(document).getErrors().isEmpty(), local);
    }
  }

  /** The pointer of every {@code sourceSystem} in a document's rules. */
  private static List<String> systemPointers(ObjectNode document)
  {
    return systemPointers(document.path("_valueConstraints"), "/_valueConstraints");
  }

  private static List<String> systemPointers(JsonNode node, String at)
  {
    List<String> pointers = new ArrayList<>();
    if (node.isObject()) {
      node.properties().forEach(entry -> {
        String below = at + "/" + entry.getKey();
        if (entry.getKey().equals("sourceSystem"))
          pointers.add(below);
        else
          pointers.addAll(systemPointers(entry.getValue(), below));
      });
    } else if (node.isArray()) {
      for (int i = 0; i < node.size(); i++)
        pointers.addAll(systemPointers(node.get(i), at + "/" + i));
    }
    return pointers;
  }

  private static ObjectNode withSystem(ObjectNode source, String pointer, String system)
  {
    ObjectNode changed = source.deepCopy();
    ((ObjectNode)changed.at(pointer.substring(0, pointer.lastIndexOf('/')))).put("sourceSystem", system);
    return changed;
  }

  /** The rule as a reader states it, which ends its message with a position rather than a period. */
  private static final String SYSTEM_RULE = VocabularySystem.MESSAGE.replaceFirst("\\.$", "");

  private static void assertSystemRefused(ValidationReport report, String pointer)
  {
    assertEquals(List.of(pointer), report.getFindings().stream()
      .filter(finding -> finding.message().equals(VocabularySystem.MESSAGE)).map(ValidationFinding::path).toList());
    assertFalse(report.canSave());
  }

  @Test
  void aVocabularySystemIsATokenWhereverARuleStatesOne()
  {
    String source = COMPOSED.replace("exclude:\n", "exclude:\n" + classOperand("9000004", "withdrawn cell"));
    ObjectNode definition = jsonOf(definition(source));
    List<String> pointers = systemPointers(definition);
    assertEquals(List.of("/_valueConstraints/values/0/of/0/sourceSystem", "/_valueConstraints/values/1/sourceSystem",
      "/_valueConstraints/exclude/0/sourceSystem"), pointers);
    String[] parts = source.split("system: bioportal", -1);
    for (int i = 0; i < pointers.size(); i++) {
      String pointer = pointers.get(i);
      ObjectNode changed = withSystem(definition, pointer, "BioPortal");
      assertSystemRefused(validateDefinition(changed), pointer);
      assertTrue(Refusals.messages(() -> new JsonValueConstraintReader().readValueConstraintArtifact(changed))
        .contains(SYSTEM_RULE), pointer);

      StringBuilder yaml = new StringBuilder(parts[0]);
      for (int part = 1; part < parts.length; part++)
        yaml.append(part == i + 1 ? "system: BioPortal" : "system: bioportal").append(parts[part]);
      assertTrue(Refusals.messages(() -> definition(yaml.toString())).contains(SYSTEM_RULE), pointer);
    }
  }

  @Test
  void aVocabularySystemIsATokenInASnapshotToo()
  {
    ObjectNode field = jsonOf(ValueConstraintProjection.resolve(readYamlField(BOUND), everyRevision()));
    assertValid(validateField(field));
    List<String> pointers = systemPointers(field);
    assertTrue(pointers.stream().anyMatch(pointer -> pointer.contains("/resolved/")), pointers.toString());
    for (String pointer : pointers) {
      ObjectNode changed = withSystem(field, pointer, "BioPortal");
      assertSystemRefused(validateField(changed), pointer);
      assertTrue(Refusals.messages(() -> readJsonField(changed)).contains(SYSTEM_RULE), pointer);
    }
  }

  @Test
  void aDefinitionCannotReferToItself()
  {
    String source = COMPOSED.replace(APPROVED_ID, COMPOSED_ID).replace("version: 2.0.0", "version: 1.0.0");
    ValueConstraintDiagnostic refused = refusal(() -> definition(source));
    assertEquals(ValueConstraintFailure.DEPENDENCY_CYCLE, refused.failure());
    assertTrue(refused.path().matches("/(values/\\d+(/of/\\d+)?|exclude/\\d+)/id"), refused.path());
  }

  @Test
  void theModelRefusesADefinitionHoldingReferencedRules()
  {
    ValueConstraintArtifact composed = definition(COMPOSED);
    CodedRules resolved = (CodedRules)ValueConstraintProjection.resolveRules(composed.rules(), everyRevision());
    assertTrue(resolved.isSelfContained());

    ValueConstraintException thrown = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintArtifact.builder(composed).withRules(resolved).build());
    assertEquals(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY, thrown.failure());
    assertEquals("/values/0/of/1/resolved", thrown.path());

    assertEquals(composed.rules(), resolved.withoutResolvedRules());
  }

  // Inline fields stay flat

  @Test
  void anInlineFieldRefusesComposition()
  {
    String field = """
      type: controlled-term-field
      name: Cell type
      id: https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000011
      status: draft
      version: 0.0.1
      modelVersion: 1.7.0
      datatype: iri
      values:
      """;
    String cell = classOperand("9000001", "approved cell A");
    assertThrows(ArtifactParseException.class, () -> readYamlField(field + cell + "exclude:\n" + cell));
    for (String operand : List.of(reference(APPROVED_ID, "2.0.0"),
      "  - type: intersection\n    of:\n" + indent(cell + classOperand("9000002", "approved cell B"), 4))) {
      ArtifactParseException thrown = assertThrows(ArtifactParseException.class,
        () -> readYamlField(field + operand));
      assertTrue(thrown.getMessage().contains("type"), thrown::getMessage);
    }

    // A JSON field states composed rules only as the snapshot of a binding.
    ObjectNode snapshot = jsonOf(ValueConstraintProjection.resolve(readYamlField(BOUND), everyRevision()));
    snapshot.remove("_valueConstraintRef");
    ValueConstraintParseException unbound = assertThrows(ValueConstraintParseException.class,
      () -> readJsonField(snapshot));
    assertEquals(ValueConstraintFailure.UNSUPPORTED_OPERATOR, unbound.failure());
    assertFalse(validateField(snapshot).getErrors().isEmpty());
  }

  @Test
  void theModelRefusesAnUnboundFieldHoldingComposedRules()
  {
    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(readYamlField(BOUND), everyRevision());
    ValueConstraintException thrown = assertThrows(ValueConstraintException.class,
      () -> resolved.withValueConstraintBinding(Optional.empty(), resolved.valueConstraints()));
    assertEquals(ValueConstraintFailure.UNSUPPORTED_OPERATOR, thrown.failure());
  }

  // Projection

  @Test
  void aBoundFieldProjectsASelfContainedSnapshot()
  {
    MapValueConstraintResolver resolver = everyRevision();
    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(readYamlField(BOUND), resolver);
    ControlledTermValueConstraints constraints = resolved.valueConstraints().orElseThrow()
      .asControlledTermValueConstraints();
    assertTrue(constraints.isComposed());
    assertTrue(constraints.composedRules().orElseThrow().isSelfContained());

    ObjectNode asJson = jsonOf(resolved);
    JsonNode snapshot = asJson.get("_valueConstraints");
    // The grouped arrays stay, empty, beside the composed rule; a false includeInactive is left out.
    for (String grouped : List.of("ontologies", "valueSets", "classes", "branches"))
      assertEquals(MAPPER.createArrayNode(), snapshot.get(grouped), grouped);
    assertFalse(snapshot.has("includeInactive"));
    assertFalse(snapshot.has("actions"));
    assertEquals(COMPOSED_ID, asJson.at("/_valueConstraintRef/id").asText());
    assertEquals("1.0.0", asJson.at("/_valueConstraintRef/version").asText());

    // Every reference carries the rules of the revision it identifies, its includeInactive always stated.
    assertEquals(resolvedBlock(definition(APPROVED)), snapshot.at("/values/0/of/1/resolved"));
    assertFalse(snapshot.at("/values/0/of/1/resolved/includeInactive").asBoolean(true));
    assertFalse(snapshot.at("/values/0/of/1/resolved").has("exclude"));
    JsonNode withdrawn = snapshot.at("/exclude/0/resolved");
    assertEquals(resolvedBlock(definition(WITHDRAWN)), withdrawn);
    assertTrue(withdrawn.get("includeInactive").asBoolean());
    assertEquals(snapshot.at("/values/1"), jsonOf(definition(COMPOSED)).at("/_valueConstraints/values/1"));

    FieldSchemaArtifact fromJson = readJsonField(asJson);
    assertEquals(resolved, fromJson);
    assertSame(fromJson, ValueConstraintProjection.resolve(fromJson, resolver));
    assertEquals(tree(yaml(BOUND)), tree(new YamlArtifactRenderer(false).renderFieldSchemaArtifact(fromJson)));

    // The validation library agrees with the projection, given the same revisions.
    assertValid(validateField(asJson));
    ObjectNode source = jsonOf(definition(COMPOSED));
    assertEquals(List.of(), ValueConstraintBindingValidator.verifyBindingAgainstSource(asJson, source,
      definitionSource(APPROVED, WITHDRAWN), ""));
    List<ValidationFinding> withoutDependencies = ValueConstraintBindingValidator.verifyBindingAgainstSource(asJson,
      source, "");
    assertFalse(withoutDependencies.isEmpty());
    assertTrue(withoutDependencies.stream().allMatch(finding -> finding.code().equals("bindingSourceMissing")),
      withoutDependencies::toString);
  }

  @Test
  void aChainOfReferencesResolvesAtEveryDepth()
  {
    MapValueConstraintResolver resolver = everyRevision();
    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(readYamlField(boundField(CHAIN_ID, "1.0.0")),
      resolver);
    JsonNode snapshot = jsonOf(resolved).get("_valueConstraints");

    JsonNode composed = snapshot.at("/values/0/resolved");
    assertEquals(COMPOSED_ID, snapshot.at("/values/0/id").asText());
    assertEquals(resolvedBlock(definition(APPROVED)), composed.at("/values/0/of/1/resolved"));
    assertEquals(resolvedBlock(definition(WITHDRAWN)), composed.at("/exclude/0/resolved"));

    FieldSchemaArtifact fromJson = readJsonField(jsonOf(resolved));
    assertSame(fromJson, ValueConstraintProjection.resolve(fromJson, resolver));
    assertValid(validateField(jsonOf(resolved)));
    assertEquals(List.of(), ValueConstraintBindingValidator.verifyBindingAgainstSource(jsonOf(resolved),
      jsonOf(definition(CHAIN)), definitionSource(COMPOSED, APPROVED, WITHDRAWN), ""));
  }

  @Test
  void resolveRulesAndRebindProduceTheSameSnapshot()
  {
    MapValueConstraintResolver resolver = everyRevision();
    ValueConstraintArtifact composed = definition(COMPOSED);
    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(readYamlField(BOUND), resolver);

    CodedRules rules = (CodedRules)ValueConstraintProjection.resolveRules(composed.rules(), resolver);
    assertEquals(Optional.of(rules), resolved.valueConstraints().orElseThrow().asControlledTermValueConstraints()
      .composedRules());

    FieldSchemaArtifact other = ValueConstraintProjection.resolve(readYamlField(boundField(CHAIN_ID, "1.0.0")),
      resolver);
    FieldSchemaArtifact rebound = ValueConstraintProjection.rebind(other, composed.reference().orElseThrow(),
      composed, resolver);
    assertEquals(resolved.valueConstraints(), rebound.valueConstraints());
    assertEquals(resolved, ValueConstraintProjection.project(readYamlField(BOUND), composed, resolver));

    // Without a resolver, a composed revision's references cannot be supplied.
    ValueConstraintException missing = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.project(readYamlField(BOUND), composed));
    assertEquals(ValueConstraintFailure.DEPENDENCY_UNAVAILABLE, missing.failure());
  }

  static Stream<Arguments> unresolvableReferences()
  {
    String draftApproved = APPROVED.replace("status: published", "status: draft");
    String laterApproved = APPROVED.replace("version: 2.0.0", "version: 2.1.0");
    String textAsApproved = TEXT.replace(TEXT_ID, APPROVED_ID).replace("version: 1.0.0", "version: 2.0.0");
    return Stream.of(
      Arguments.of("missing", List.of(COMPOSED, WITHDRAWN), ValueConstraintFailure.DEPENDENCY_UNAVAILABLE,
        "/_valueConstraints/values/0/of/1/id"),
      Arguments.of("draft", List.of(COMPOSED, draftApproved, WITHDRAWN), ValueConstraintFailure.NOT_PUBLISHED,
        "/_valueConstraints/values/0/of/1/id"),
      Arguments.of("other version", List.of(COMPOSED, laterApproved, WITHDRAWN),
        ValueConstraintFailure.VERSION_MISMATCH, "/_valueConstraints/values/0/of/1/version"),
      Arguments.of("string datatype", List.of(COMPOSED, textAsApproved, WITHDRAWN),
        ValueConstraintFailure.INCOMPATIBLE_DATATYPE, "/_valueConstraints/values/0/of/1"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("unresolvableReferences")
  void aReferenceResolvesOnlyToTheExactPublishedIriRevision(String name, List<String> revisions,
    ValueConstraintFailure expected, String path)
  {
    Map<URI, ValueConstraintArtifact> byId = new HashMap<>();
    for (String source : revisions) {
      ValueConstraintArtifact revision = definition(source);
      byId.put(revision.jsonLdId().orElseThrow(), revision);
    }
    ValueConstraintResolver resolver = id -> Optional.ofNullable(byId.get(id));
    ValueConstraintException thrown = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.resolve(readYamlField(BOUND), resolver));
    assertEquals(expected, thrown.failure(), thrown::getMessage);
    assertEquals(path, thrown.path());
  }

  @Test
  void aCycleOfReferencesIsRefused()
  {
    String a = header(CYCLE_A_ID, "1.0.0", "published") + "datatype: iri\nvalues:\n" + reference(CYCLE_B_ID, "1.0.0");
    String b = header(CYCLE_B_ID, "1.0.0", "published") + "datatype: iri\nvalues:\n"
      + classOperand("9000001", "approved cell A") + "exclude:\n" + reference(CYCLE_A_ID, "1.0.0");
    ValueConstraintException thrown = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.resolve(readYamlField(boundField(CYCLE_A_ID, "1.0.0")), resolver(a, b)));
    assertEquals(ValueConstraintFailure.DEPENDENCY_CYCLE, thrown.failure());
    assertEquals("/_valueConstraints/values/0/resolved/exclude/0/id", thrown.path());

    ValueConstraintException fromRules = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.resolveRules(definition(b).rules(), resolver(a, b)));
    assertEquals(ValueConstraintFailure.DEPENDENCY_CYCLE, fromRules.failure());
  }

  @Test
  void aReferenceChainStaysWithinTheLimits()
  {
    MapValueConstraintResolver resolver = everyRevision();
    FieldSchemaArtifact chain = readYamlField(boundField(CHAIN_ID, "1.0.0"));

    // References nest two deep below the bound revision.
    ValueConstraintException deep = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.resolve(chain, resolver, new ValueConstraintProjection.Limits(256, 1)));
    assertEquals(ValueConstraintFailure.DEPENDENCY_LIMIT, deep.failure());
    assertEquals("/_valueConstraints/values/0/resolved/values/0/of/1", deep.path());
    ValueConstraintProjection.resolve(chain, resolver, new ValueConstraintProjection.Limits(256, 2));

    // The bound revision and the three it depends on are four distinct revisions.
    ValueConstraintException wide = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.resolve(chain, resolver, new ValueConstraintProjection.Limits(3, 32)));
    assertEquals(ValueConstraintFailure.DEPENDENCY_LIMIT, wide.failure());
    ValueConstraintProjection.resolve(chain, resolver, new ValueConstraintProjection.Limits(4, 32));
  }

  @Test
  void aRevisionReachedAgainDeeperStillRespectsTheDepthLimit()
  {
    // The composed revision is reached directly and again through the chain, one level deeper.
    String both = header(PREFIX + "10000000-0000-4000-8000-000000000015", "1.0.0", "published")
      + "datatype: iri\nvalues:\n" + reference(COMPOSED_ID, "1.0.0") + reference(CHAIN_ID, "1.0.0");
    MapValueConstraintResolver resolver = resolver(both, COMPOSED, APPROVED, WITHDRAWN, CHAIN);
    FieldSchemaArtifact field = readYamlField(boundField(PREFIX + "10000000-0000-4000-8000-000000000015", "1.0.0"));

    ValueConstraintException deep = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.resolve(field, resolver, new ValueConstraintProjection.Limits(256, 2)));
    assertEquals(ValueConstraintFailure.DEPENDENCY_LIMIT, deep.failure());
    assertEquals("/_valueConstraints/values/1/resolved/values/0", deep.path());

    FieldSchemaArtifact resolved = ValueConstraintProjection.resolve(field, resolver,
      new ValueConstraintProjection.Limits(256, 3));
    JsonNode snapshot = jsonOf(resolved).get("_valueConstraints");
    assertEquals(snapshot.at("/values/0/resolved"), snapshot.at("/values/1/resolved/values/0/resolved"));
  }

  // Stored snapshots

  @Test
  void anUpdateKeepsAStoredSnapshotWithoutReadingItsReferences()
  {
    FieldSchemaArtifact stored = ValueConstraintProjection.resolve(readYamlField(BOUND), everyRevision());
    ValueConstraintProjection.requireResolved(stored);

    // A reference to a revision the caller cannot read resolves from the stored snapshot.
    ValueConstraintResolver unreadable = id -> {
      throw new AssertionError("looked up " + id);
    };
    FieldSchemaArtifact submitted = readJsonField(jsonOf(stored));
    assertEquals(stored, ValueConstraintProjection.resolveForUpdate(submitted, stored, unreadable));

    // A snapshot whose referenced rules were altered matches neither the stored snapshot nor the revisions.
    ObjectNode tampered = jsonOf(stored);
    ((ArrayNode)tampered.at("/_valueConstraints/values/0/of/1/resolved/values")).remove(2);
    FieldSchemaArtifact altered = readJsonField(tampered);
    ValueConstraintException fromStored = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.resolveForUpdate(altered, stored, unreadable));
    assertEquals(ValueConstraintFailure.SNAPSHOT_MISMATCH, fromStored.failure());
    ValueConstraintException fromRevisions = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.resolve(altered, everyRevision()));
    assertEquals(ValueConstraintFailure.SNAPSHOT_MISMATCH, fromRevisions.failure());

    List<ValidationFinding> findings = ValueConstraintBindingValidator.verifyBindingAgainstSource(tampered,
      jsonOf(definition(COMPOSED)), definitionSource(APPROVED, WITHDRAWN), "");
    assertTrue(findings.stream().anyMatch(finding -> finding.code().equals("bindingSnapshotMismatch")),
      findings::toString);
  }

  @Test
  void aSnapshotMustCarryEveryReferencedRule()
  {
    ObjectNode asJson = jsonOf(ValueConstraintProjection.resolve(readYamlField(BOUND), everyRevision()));
    ((ObjectNode)asJson.at("/_valueConstraints/exclude/0")).remove("resolved");
    ValueConstraintParseException thrown = assertThrows(ValueConstraintParseException.class,
      () -> readJsonField(asJson));
    assertEquals(ValueConstraintFailure.MALFORMED_SNAPSHOT, thrown.failure());
    assertFalse(validateField(asJson).getErrors().isEmpty());

    // A flat revision projects to the grouped arrays, which a composed snapshot does not hold beside its values.
    JsonNode groupedClass = jsonOf(ValueConstraintProjection.resolve(readYamlField(boundField(APPROVED_ID, "2.0.0")),
      everyRevision())).at("/_valueConstraints/classes/0");
    assertTrue(groupedClass.isObject());
    ObjectNode mixed = jsonOf(ValueConstraintProjection.resolve(readYamlField(BOUND), everyRevision()));
    ((ObjectNode)mixed.get("_valueConstraints")).putArray("classes").add(groupedClass.deepCopy());
    ValueConstraintParseException mixing = assertThrows(ValueConstraintParseException.class,
      () -> readJsonField(mixed));
    assertEquals(ValueConstraintFailure.MALFORMED_SNAPSHOT, mixing.failure());
    assertFalse(validateField(mixed).getErrors().isEmpty());

    ObjectNode nested = jsonOf(ValueConstraintProjection.resolve(readYamlField(BOUND), everyRevision()));
    ((ArrayNode)nested.at("/_valueConstraints/values/0/of")).add(nested.at("/_valueConstraints/values/0").deepCopy());
    ValueConstraintParseException tooDeep = assertThrows(ValueConstraintParseException.class,
      () -> readJsonField(nested));
    assertEquals(ValueConstraintFailure.UNSUPPORTED_OPERATOR, tooDeep.failure());
    assertFalse(validateField(nested).getErrors().isEmpty());
  }

  @Test
  void aSnapshotFollowsTheConventionsBothLibrariesShare()
  {
    ObjectNode resolved = jsonOf(ValueConstraintProjection.resolve(readYamlField(BOUND), everyRevision()));

    // Each reference states its includeInactive, false included.
    ObjectNode noFlag = resolved.deepCopy();
    ((ObjectNode)noFlag.at("/_valueConstraints/values/0/of/1/resolved")).remove("includeInactive");
    ValueConstraintParseException missingFlag = assertThrows(ValueConstraintParseException.class,
      () -> readJsonField(noFlag));
    assertEquals(ValueConstraintFailure.MALFORMED_SNAPSHOT, missingFlag.failure());
    assertEquals("/_valueConstraints/values/0/of/1/resolved/includeInactive", missingFlag.path());
    assertFalse(validateField(noFlag).getErrors().isEmpty());

    // An exclusion that removes nothing is left out, at the top and in every reference.
    ObjectNode emptyExclude = resolved.deepCopy();
    ((ObjectNode)emptyExclude.get("_valueConstraints")).putArray("exclude");
    ObjectNode emptyResolvedExclude = resolved.deepCopy();
    ((ObjectNode)emptyResolvedExclude.at("/_valueConstraints/values/0/of/1/resolved")).putArray("exclude");
    for (ObjectNode empty : List.of(emptyExclude, emptyResolvedExclude)) {
      ValueConstraintParseException thrown = assertThrows(ValueConstraintParseException.class,
        () -> readJsonField(empty));
      assertEquals(ValueConstraintFailure.MALFORMED_SNAPSHOT, thrown.failure());
      assertFalse(validateField(empty).getErrors().isEmpty());
    }

    // The grouped arrays identify a controlled-term field to a validator; without them the field still reads alike.
    ObjectNode bare = resolved.deepCopy();
    for (String grouped : List.of("ontologies", "valueSets", "classes", "branches"))
      ((ObjectNode)bare.get("_valueConstraints")).remove(grouped);
    FieldSchemaArtifact fromBare = readJsonField(bare);
    assertEquals(readJsonField(resolved), fromBare);
    assertEquals(resolved, jsonOf(fromBare));
    assertValid(validateField(bare));
  }

  @Test
  void compositionTypesAreWrittenAsPlainYamlScalars()
  {
    for (boolean compact : List.of(false, true)) {
      String document = YamlSerializer.getYAML(definition(COMPOSED), compact, true);
      assertTrue(document.contains("type: intersection\n"), document);
      assertTrue(document.contains("type: reference\n"), document);
      assertEquals(definition(COMPOSED).rules(),
        new YamlValueConstraintReader(compact).readValueConstraintArtifact(yaml(document)).rules());
    }
  }

  @Test
  void theBoundRevisionMayOnlyBeAPublishedIriDefinition()
  {
    ValueConstraintException draft = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.resolve(readYamlField(BOUND),
        resolver(COMPOSED.replace("status: published", "status: draft"), APPROVED, WITHDRAWN)));
    assertEquals(ValueConstraintFailure.NOT_PUBLISHED, draft.failure());

    ValueConstraintException text = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintProjection.resolve(readYamlField(boundField(TEXT_ID, "1.0.0")), everyRevision()));
    assertEquals(ValueConstraintFailure.INCOMPATIBLE_DATATYPE, text.failure());
  }
}
