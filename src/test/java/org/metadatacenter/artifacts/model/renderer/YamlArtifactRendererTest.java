package org.metadatacenter.artifacts.model.renderer;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.dataformat.yaml.YAMLGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.*;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.reader.ArtifactSourceParser;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReaderTest;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.*;

public class YamlArtifactRendererTest {

  private JsonArtifactReader artifactReader = new JsonArtifactReader();
  private YAMLFactory yamlFactory;
  private ObjectMapper mapper;

  @BeforeEach
  public void setUp() {
    yamlFactory = new YAMLFactory().
        disable(YAMLGenerator.Feature.WRITE_DOC_START_MARKER).
        enable(YAMLGenerator.Feature.MINIMIZE_QUOTES).
            enable(YAMLGenerator.Feature.INDENT_ARRAYS_WITH_INDICATOR);

    mapper = new ObjectMapper(yamlFactory);
    mapper.configure(JsonParser.Feature.ALLOW_SINGLE_QUOTES, false);
  }

  @Test
  public void testRenderTemplateSchemaArtifact() {
    String name = "Study";
    String description = "Study template";
    String header = "Study header";
    String footer = "Study footer";

    TemplateSchemaArtifact templateSchemaArtifact = TemplateSchemaArtifact.builder()
        .withJsonLdId(java.net.URI.create("https://repo.metadatacenter.org/templates/123")).withName(name)
        .withDescription(description).withHeader(header).withFooter(footer).build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderTemplateSchemaArtifact(
        templateSchemaArtifact);

    LinkedHashMap<String, Object> expectedRendering = new LinkedHashMap<>();
    expectedRendering.put(NAME, name);
    expectedRendering.put(TYPE, TEMPLATE);
    expectedRendering.put(DESCRIPTION, description);
    expectedRendering.put(ID, "https://repo.metadatacenter.org/templates/123");
    expectedRendering.put(HEADER, header);
    expectedRendering.put(FOOTER, footer);

    assertEquals(expectedRendering, actualRendering);
  }

  @Test
  public void testRenderTemplateSchemaArtifactWithMapper() throws JsonProcessingException {
    String name = "Study";
    String description = "Study template";
    String header = "Study header";
    String footer = "Study footer";

    TemplateSchemaArtifact templateSchemaArtifact = TemplateSchemaArtifact.builder()
        .withJsonLdId(java.net.URI.create("https://repo.metadatacenter.org/templates/123")).withName(name)
        .withDescription(description).withHeader(header).withFooter(footer).build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderTemplateSchemaArtifact(
        templateSchemaArtifact);

    String actualStringRendering = mapper.writeValueAsString(actualRendering);

    String expectedStringRendering = """
        type: template
        name: ${name}
        description: ${description}
        id: https://repo.metadatacenter.org/templates/123
        header: ${header}
        footer: ${footer}
        """
        .replace("${name}", name)
        .replace("${description}", description)
        .replace("${header}", header)
        .replace("${footer}", footer);

    assertEquals(expectedStringRendering, actualStringRendering);
  }

  @Test
  public void testRenderElementSchemaArtifact() {

    String name = "Address";
    String description = "Address element";

    ElementSchemaArtifact elementSchemaArtifact = ElementSchemaArtifact.builder().
        withJsonLdId(java.net.URI.create("https://repo.metadatacenter.org/template_elements/123")).
        withName(name).
        withDescription(description).
        build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering =
        yamlArtifactRenderer.renderElementSchemaArtifact(elementSchemaArtifact);

    LinkedHashMap<String, Object> expectedRendering = new LinkedHashMap<>();
    expectedRendering.put(NAME, name);
    expectedRendering.put(TYPE, ELEMENT);
    expectedRendering.put(DESCRIPTION, description);
    expectedRendering.put(ID, "https://repo.metadatacenter.org/template_elements/123");

    assertEquals(expectedRendering, actualRendering);
  }

  @Test
  public void testRenderElementSchemaArtifactWithAnnotations() {
    // A standalone element's annotations must render. The single-arg
    // renderElementSchemaArtifact overload (used for top-level elements) previously omitted the
    // annotations block that the keyed (nested) overload emits.
    Annotations annotations = Annotations.builder().
        withLiteralAnnotation("http://www.w3.org/2000/01/rdf-schema#comment", "a postal address").
        build();

    ElementSchemaArtifact elementSchemaArtifact = ElementSchemaArtifact.builder().
        withJsonLdId(java.net.URI.create("https://repo.metadatacenter.org/template_elements/123")).
        withName("Address").
        withDescription("Address element").
        withAnnotations(annotations).
        build();

    LinkedHashMap<String, Object> actualRendering =
        new YamlArtifactRenderer(true).renderElementSchemaArtifact(elementSchemaArtifact);

    Object renderedAnnotations = actualRendering.get(ANNOTATIONS);
    assertTrue(renderedAnnotations instanceof java.util.Map,
        "standalone element rendering must include the annotations block; got: " + actualRendering);
    assertTrue(((java.util.Map<?, ?>) renderedAnnotations).containsKey("http://www.w3.org/2000/01/rdf-schema#comment"),
        "rendered annotations must carry the rdfs:comment property; got: " + renderedAnnotations);
  }

  @Test
  public void testRenderTextFieldCompact() throws JsonProcessingException {

    String name = "Study Name";
    String description = "Study name field";

    TextField textField = TextField.builder().
        withJsonLdId(java.net.URI.create("https://repo.metadatacenter.org/template_fields/123")).
        withName(name).
        withDescription(description).
        build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(textField);

    String expectedYamlRendering = """
        type: text-field
        name: ${name}
        description: ${description}
        id: https://repo.metadatacenter.org/template_fields/123
        """
        .replace("${name}", name)
        .replace("${description}", description);

    LinkedHashMap<String, Object> expectedRendering = mapper.readValue(expectedYamlRendering, LinkedHashMap.class);

    assertEquals(expectedRendering, actualRendering);
  }

  @Test
  public void testRenderTextField() throws JsonProcessingException {
    String name = "Study Name";
    String description = "Study name field";

    TextField textField = TextField.builder().
        withName(name).
        withDescription(description).
        build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(textField);

    String expectedYamlRendering = """
        type: text-field
        name: ${name}
        description: ${description}
        """
        .replace("${name}", name)
        .replace("${description}", description);

    LinkedHashMap<String, Object> expectedRendering = mapper.readValue(expectedYamlRendering, LinkedHashMap.class);

    assertEquals(expectedRendering, actualRendering);
  }

  @Test
  public void testRenderNestedFieldWithoutIdOmitsId() {
    // A nested child is not required to have an id.
    String name = "Study Name";
    String description = "Study name field";

    TextField textField = TextField.builder().
        withName(name).
        withDescription(description).
        build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(name, textField);

    LinkedHashMap<String, Object> expectedRendering = new LinkedHashMap<>();
    expectedRendering.put(KEY, name);
    expectedRendering.put(TYPE, TEXT_FIELD);
    expectedRendering.put(NAME, name);
    expectedRendering.put(DESCRIPTION, description);

    assertEquals(expectedRendering.toString(), actualRendering.toString());
    assertFalse(actualRendering.containsKey(ID));
  }

  @Test
  public void testRenderControlledTermField() {

    String name = "Disease";
    String description = "Disease field";
    URI fieldId = java.net.URI.create("https://repo.metadatacenter.org/template_fields/123");
    URI doidDiseaseBranchIri = java.net.URI.create("http://purl.obolibrary.org/obo/DOID_4");
    String doidSource = "DOID";
    String doidSourceAcronym = "DOID";
    String doidDiseaseBranchName = "Disease";
    Integer doidDiseaseBranchDepth = 0;
    URI pmrDiseaseBranchIri = java.net.URI.create("http://purl.bioontology.org/ontology/PMR.owl#Disease");
    String pmrSource = "Physical Medicine and Rehabilitation (PMR)";
    String pmrSourceAcronym = "PMR";
    String pmrDiseaseBranchName = "Disease";
    Integer pmrDiseaseBranchDepth = 0;
    ValueConstraintsActionType actionType = ValueConstraintsActionType.MOVE;
    URI actionTermUri = java.net.URI.create("http://purl.obolibrary.org/obo/DOID_0040022");
    String actionSourceAcronym = "DOID";
    ValueType actionValueType = ValueType.ONTOLOGY_CLASS;
    URI actionSourceIri = java.net.URI.create("http://purl.obolibrary.org/obo/DOID_4");
    Integer actionTo = 2;

    ControlledTermField controlledTermField = ControlledTermField.builder().
        withJsonLdId(fieldId).
        withName(name).
        withDescription(description).
        withBranchValueConstraint(doidDiseaseBranchIri, doidSource, doidSourceAcronym, doidDiseaseBranchName, 0).
        withBranchValueConstraint(pmrDiseaseBranchIri, pmrSource, pmrSourceAcronym, pmrDiseaseBranchName, 0).
        withValueConstraintsAction(actionTermUri, actionSourceAcronym, actionValueType, actionType, actionSourceIri,
            actionTo).
        build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(name,
        controlledTermField);

    LinkedHashMap<String, Object> expectedBaseFieldRendering = new LinkedHashMap<>();
    expectedBaseFieldRendering.put(KEY, name);
    expectedBaseFieldRendering.put(TYPE, CONTROLLED_TERM_FIELD);
    expectedBaseFieldRendering.put(NAME, name);
    expectedBaseFieldRendering.put(DESCRIPTION, description);
    expectedBaseFieldRendering.put(DATATYPE, IRI);

    List<LinkedHashMap<String, Object>> expectedValueConstraintsRendering = new ArrayList<>();

    LinkedHashMap<String, Object> doidDiseaseBranchRendering = new LinkedHashMap<>();
    doidDiseaseBranchRendering.put(TYPE, BRANCH);
    doidDiseaseBranchRendering.put(SOURCE_ACRONYM, doidSourceAcronym);
    doidDiseaseBranchRendering.put(SOURCE_NAME, doidSource);
    doidDiseaseBranchRendering.put(TERM_BASE_IRI, doidDiseaseBranchIri);
    doidDiseaseBranchRendering.put(TERM_BASE_LABEL, doidDiseaseBranchName);
    doidDiseaseBranchRendering.put(TERM_MAX_DEPTH, doidDiseaseBranchDepth);

    expectedValueConstraintsRendering.add(doidDiseaseBranchRendering);

    LinkedHashMap<String, Object> pmrDiseaseBranchRendering = new LinkedHashMap<>();
    pmrDiseaseBranchRendering.put(TYPE, BRANCH);
    pmrDiseaseBranchRendering.put(SOURCE_ACRONYM, pmrSourceAcronym);
    pmrDiseaseBranchRendering.put(SOURCE_NAME, pmrSource);
    pmrDiseaseBranchRendering.put(TERM_BASE_IRI, pmrDiseaseBranchIri);
    pmrDiseaseBranchRendering.put(TERM_BASE_LABEL, pmrDiseaseBranchName);
    pmrDiseaseBranchRendering.put(TERM_MAX_DEPTH, pmrDiseaseBranchDepth);

    expectedValueConstraintsRendering.add(pmrDiseaseBranchRendering);

    expectedBaseFieldRendering.put(VALUES, expectedValueConstraintsRendering);

    List<LinkedHashMap<String, Object>> expectedActionsRendering = new ArrayList<>();

    LinkedHashMap<String, Object> actionRendering = new LinkedHashMap<>();
    actionRendering.put(ACTION, actionType.toString());
    actionRendering.put(ACTION_TO, actionTo);
    actionRendering.put(TERM_IRI, actionTermUri);
    actionRendering.put(SOURCE_URI, actionSourceIri);
    actionRendering.put(SOURCE_ACRONYM, actionSourceAcronym);
    actionRendering.put(TERM_TYPE, "class");

    expectedActionsRendering.add(actionRendering);

    expectedBaseFieldRendering.put(ACTIONS, expectedActionsRendering);

    assertEquals(expectedBaseFieldRendering.toString(), actualRendering.toString());
  }

  @Test
  public void testRenderLinkField() {

    String name = "Disease";
    String description = "Disease field";
    URI fieldId = java.net.URI.create("https://repo.metadatacenter.org/template_fields/123");

    LinkField linkField = LinkField.builder().
            withJsonLdId(fieldId).
            withName(name).
            withDescription(description).
            build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(name,
            linkField);

    LinkedHashMap<String, Object> expectedRendering = new LinkedHashMap<>();
    expectedRendering.put(KEY, name);
    expectedRendering.put(TYPE, LINK_FIELD);
    expectedRendering.put(NAME, name);
    expectedRendering.put(DESCRIPTION, description);

    assertEquals(expectedRendering.toString(), actualRendering.toString());
  }

  @Test
  public void testRenderRorField() {

    String name = "ROR";
    String description = "ROR field";
    URI fieldId = java.net.URI.create("https://repo.metadatacenter.org/template_fields/123");

    RorField rorField = RorField.builder().
            withJsonLdId(fieldId).
            withName(name).
            withDescription(description).
            build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(name,
            rorField);

    LinkedHashMap<String, Object> expectedRendering = new LinkedHashMap<>();
    expectedRendering.put(KEY, name);
    expectedRendering.put(TYPE, ROR_FIELD);
    expectedRendering.put(NAME, name);
    expectedRendering.put(DESCRIPTION, description);

    assertEquals(expectedRendering.toString(), actualRendering.toString());
  }

  @Test
  public void testRenderOrcidField() {

    String name = "ORCID";
    String description = "ORCID field";
    URI fieldId = java.net.URI.create("https://repo.metadatacenter.org/template_fields/123");

    OrcidField orcidField = OrcidField.builder().
            withJsonLdId(fieldId).
            withName(name).
            withDescription(description).
            build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(name,
            orcidField);

    LinkedHashMap<String, Object> expectedRendering = new LinkedHashMap<>();
    expectedRendering.put(KEY, name);
    expectedRendering.put(TYPE, ORCID_FIELD);
    expectedRendering.put(NAME, name);
    expectedRendering.put(DESCRIPTION, description);

    assertEquals(expectedRendering.toString(), actualRendering.toString());
  }

  @Test
  public void testRenderPfasField() {

    String name = "PFAS";
    String description = "PFAS field";
    URI fieldId = java.net.URI.create("https://repo.metadatacenter.org/template_fields/123");

    PfasField pfasField = PfasField.builder().
        withJsonLdId(fieldId).
        withName(name).
        withDescription(description).
        build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(name,
        pfasField);

    LinkedHashMap<String, Object> expectedRendering = new LinkedHashMap<>();
    expectedRendering.put(KEY, name);
    expectedRendering.put(TYPE, PFAS_FIELD);
    expectedRendering.put(NAME, name);
    expectedRendering.put(DESCRIPTION, description);

    assertEquals(expectedRendering.toString(), actualRendering.toString());
  }

  @Test
  public void testRenderRridField() {

    String name = "RRID";
    String description = "RRID field";
    URI fieldId = java.net.URI.create("https://repo.metadatacenter.org/template_fields/123");

    RridField rridField = RridField.builder().
        withJsonLdId(fieldId).
        withName(name).
        withDescription(description).
        build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(name,
        rridField);

    LinkedHashMap<String, Object> expectedRendering = new LinkedHashMap<>();
    expectedRendering.put(KEY, name);
    expectedRendering.put(TYPE, RRID_FIELD);
    expectedRendering.put(NAME, name);
    expectedRendering.put(DESCRIPTION, description);

    assertEquals(expectedRendering.toString(), actualRendering.toString());
  }

  @Test
  public void testRenderNihGrantIdField() {

    String name = "NIH Grant ID";
    String description = "NIH Grant ID field";
    URI fieldId = java.net.URI.create("https://repo.metadatacenter.org/template_fields/123");

    NihGrantIdField nihGrantIdField = NihGrantIdField.builder().
        withJsonLdId(fieldId).
        withName(name).
        withDescription(description).
        build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(name,
        nihGrantIdField);

    LinkedHashMap<String, Object> expectedRendering = new LinkedHashMap<>();
    expectedRendering.put(KEY, name);
    expectedRendering.put(TYPE, NIH_GRANT_ID_FIELD);
    expectedRendering.put(NAME, name);
    expectedRendering.put(DESCRIPTION, description);

    assertEquals(expectedRendering.toString(), actualRendering.toString());
  }

  @Test
  public void testRenderPubMedField() {

    String name = "PubMed";
    String description = "PubMed field";
    URI fieldId = java.net.URI.create("https://repo.metadatacenter.org/template_fields/123");

    PubMedField pubMedField = PubMedField.builder().
        withJsonLdId(fieldId).
        withName(name).
        withDescription(description).
        build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(name,
        pubMedField);

    LinkedHashMap<String, Object> expectedRendering = new LinkedHashMap<>();
    expectedRendering.put(KEY, name);
    expectedRendering.put(TYPE, PUBMED_FIELD);
    expectedRendering.put(NAME, name);
    expectedRendering.put(DESCRIPTION, description);

    assertEquals(expectedRendering.toString(), actualRendering.toString());
  }

  @Test
  public void testRenderDoiField() {

    String name = "DOI";
    String description = "DOI field";
    URI fieldId = java.net.URI.create("https://doi.org/10.5281/zenodo.1000");

    DoiField rridField = DoiField.builder().
        withJsonLdId(fieldId).
        withName(name).
        withDescription(description).
        build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(name,
        rridField);

    LinkedHashMap<String, Object> expectedRendering = new LinkedHashMap<>();
    expectedRendering.put(KEY, name);
    expectedRendering.put(TYPE, DOI_FIELD);
    expectedRendering.put(NAME, name);
    expectedRendering.put(DESCRIPTION, description);

    assertEquals(expectedRendering.toString(), actualRendering.toString());
  }

  @Test
  public void testRenderAnnotations() {

    String name = "Study";
    String description = "Study template";

    TemplateSchemaArtifact templateSchemaArtifact = TemplateSchemaArtifact.builder().
        withJsonLdId(java.net.URI.create("https://repo.metadatacenter.org/templates/123")).
        withName(name).
        withDescription(description).
        build();
  }

  @Test
  public void testCreateControlledTermFieldWithClassValueConstraint() throws JsonProcessingException {
    String fieldKey = "Field key";
    String description = "Field description";
    URI classUri = java.net.URI.create("http://purl.bioontology.org/ontology/LNC/LA19711-3");
    String classSource = "LOINC";
    String classLabel = "Human";
    String classPrefLabel = "Homo Sapiens";
    ValueType classValueType = ValueType.ONTOLOGY_CLASS;
    String expectedYaml = """
            type: controlled-term-field
            name: ${fieldName}
            description: ${description}
            datatype: iri
            values:
              - type: class
                sourceAcronym: ${classSource}
                termIri: ${classUri}
                termType: class
                termLabel: ${classPrefLabel}
                termDisplayLabel: ${classLabel}
        """
        .replace("${fieldName}", fieldKey)
        .replace("${description}", description)
        .replace("${classValueType}", classValueType.toString())
        .replace("${classLabel}", classLabel)
        .replace("${classSource}", classSource)
        .replace("${classPrefLabel}", classPrefLabel)
        .replace("${classUri}", classUri.toString());

    ControlledTermField controlledTermField =
        ControlledTermField.builder().withName(fieldKey).withDescription(description)
            .withClassValueConstraint(classUri, classSource, classLabel, classPrefLabel, classValueType).build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering = yamlArtifactRenderer.renderFieldSchemaArtifact(controlledTermField);

    LinkedHashMap<String, Object> expectedRendering = mapper.readValue(expectedYaml, LinkedHashMap.class);

    assertEquals(expectedRendering, actualRendering);
  }

  @Test
  public void testRenderSimpleInstance() throws JsonProcessingException {
    String expectedYaml = """
        type: instance
        name: Simple instance
        id: https://repo.metadatacenter.org/template-instances/2123be29-d114-4849-8a5e-7a68022b8bfd
        isBasedOn: https://repo.metadatacenter.org/templates/5c48700a-4163-436d-8daa-95af7311cded
        children:
          Controlled Terms:
            id: http://www.semanticweb.org/dimitrios/ontologies/2013/2/untitled-ontology-2#BrainActivity
            label: BrainActivity
          Size:
            datatype: xsd:int
            value: 33
          Name:
            value: Bobby
            language: en
        """;

    ObjectNode objectNode = getFileContentAsObjectNode("instances/SimpleInstance.json");

    TemplateInstanceArtifact templateInstanceArtifact = artifactReader.readTemplateInstanceArtifact(objectNode);

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> actualRendering =
        yamlArtifactRenderer.renderTemplateInstanceArtifact(templateInstanceArtifact);

    String actualYaml = mapper.writeValueAsString(actualRendering);

    assertEquals(expectedYaml, actualYaml);
  }

  @Test
  public void testRenderTemplateInstanceWithSingleInstanceTextField() throws JsonProcessingException {
    String instanceName = "Instance 1";
    URI instanceUri = java.net.URI.create("https://repo.metadatacenter.org/template-instances/4343");
    URI isBasedOnTemplateUri = java.net.URI.create("https://repo.metadatacenter.org/templates/3232");
    String textField1Name = "Text Field 1";
    String value1 = "Value 1";

    String expectedYaml = """
        type: instance
        name: {instanceName}
        id: {instanceUri}
        isBasedOn: {isBasedOn}
        children:
          {textField1Name}:
            value: {value1}
        """
        .replace("{isBasedOn}", isBasedOnTemplateUri.toString())
        .replace("{instanceName}", instanceName)
        .replace("{instanceUri}", instanceUri.toString())
        .replace("{textField1Name}", textField1Name)
        .replace("{value1}", value1);

    FieldInstanceArtifact textField1Instance = TextFieldInstance.builder().withValue(value1).build();

    TemplateInstanceArtifact templateInstanceArtifact = TemplateInstanceArtifact.builder()
        .withName(instanceName)
        .withJsonLdId(instanceUri)
        .withIsBasedOn(isBasedOnTemplateUri)
        .withSingleInstanceFieldInstance(textField1Name, textField1Instance)
        .build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(false);

    LinkedHashMap<String, Object> actualRendering =
        yamlArtifactRenderer.renderTemplateInstanceArtifact(templateInstanceArtifact);

    String actualYaml = mapper.writeValueAsString(actualRendering);
    assertEquals(expectedYaml, actualYaml);
  }

  @Test
  public void testRenderTemplateInstanceWithMultiInstanceTextField() throws JsonProcessingException {
    String instanceName = "Instance 1";
    URI instanceUri = java.net.URI.create("https://repo.metadatacenter.org/template-instances/4343");
    URI isBasedOnTemplateUri = java.net.URI.create("https://repo.metadatacenter.org/templates/3232");
    String textField1Name = "Text Field 1";
    String value1 = "Value 1";
    String value2 = "Value 2";

    String expectedYaml = """
        type: instance
        name: {instanceName}
        id: {instanceUri}
        isBasedOn: {isBasedOn}
        children:
          {textField1Name}:
            - value: {value1}
            - value: {value2}
        """
        .replace("{isBasedOn}", isBasedOnTemplateUri.toString())
        .replace("{instanceName}", instanceName)
        .replace("{instanceUri}", instanceUri.toString())
        .replace("{textField1Name}", textField1Name)
        .replace("{value1}", value1)
        .replace("{value2}", value2);

    FieldInstanceArtifact textField1Instance1 = TextFieldInstance.builder().withValue(value1).build();
    FieldInstanceArtifact textField1Instance2 = TextFieldInstance.builder().withValue(value2).build();
    List<FieldInstanceArtifact> textField1Instances = new ArrayList<>();
    textField1Instances.add(textField1Instance1);
    textField1Instances.add(textField1Instance2);

    TemplateInstanceArtifact templateInstanceArtifact = TemplateInstanceArtifact.builder()
        .withName(instanceName)
        .withJsonLdId(instanceUri)
        .withIsBasedOn(isBasedOnTemplateUri)
        .withMultiInstanceFieldInstances(textField1Name, textField1Instances)
        .build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(false);

    LinkedHashMap<String, Object> actualRendering =
        yamlArtifactRenderer.renderTemplateInstanceArtifact(templateInstanceArtifact);

    String actualYaml = mapper.writeValueAsString(actualRendering);
    assertEquals(expectedYaml, actualYaml);
  }


  @Test
  public void testRenderTemplateInstanceWithSingleInstanceControlledTermField() throws JsonProcessingException {
    String instanceName = "Instance 1";
    URI instanceUri = java.net.URI.create("https://repo.metadatacenter.org/template-instances/4343");
    URI isBasedOnTemplateUri = java.net.URI.create("https://repo.metadatacenter.org/templates/3232");
    String controledTermField1Name = "Controlled Term Field 1";
    URI field1IriValue = java.net.URI.create("http://ncicb.nci.nih.gov/xml/owl/EVS/Thesaurus.owl#C3224");
    String field1LabelValue = "Melanoma";

    String expectedYaml = """
        type: instance
        name: {instanceName}
        id: {instanceUri}
        isBasedOn: {isBasedOn}
        children:
          {controlledTermField1Name}:
            id: {field1IriValue}
            label: {field1LabelValue}
        """
        .replace("{isBasedOn}", isBasedOnTemplateUri.toString())
        .replace("{instanceName}", instanceName)
        .replace("{instanceUri}", instanceUri.toString())
        .replace("{controlledTermField1Name}", controledTermField1Name)
        .replace("{field1IriValue}", field1IriValue.toString())
        .replace("{field1LabelValue}", field1LabelValue);

    FieldInstanceArtifact controlledTermField1Instance =
        ControlledTermFieldInstance.builder().withValue(field1IriValue).withLabel(field1LabelValue).build();

    TemplateInstanceArtifact templateInstanceArtifact = TemplateInstanceArtifact.builder()
        .withName(instanceName)
        .withJsonLdId(instanceUri)
        .withIsBasedOn(isBasedOnTemplateUri)
        .withSingleInstanceFieldInstance(controledTermField1Name, controlledTermField1Instance)
        .build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(false);

    LinkedHashMap<String, Object> actualRendering =
        yamlArtifactRenderer.renderTemplateInstanceArtifact(templateInstanceArtifact);

    String actualYaml = mapper.writeValueAsString(actualRendering);
    assertEquals(expectedYaml, actualYaml);
  }

  @Test
  public void testRenderTemplateInstanceWithMultiInstanceControlledTermField() throws JsonProcessingException {
    String instanceName = "Instance 1";
    URI instanceUri = java.net.URI.create("https://repo.metadatacenter.org/template-instances/4343");
    URI isBasedOnTemplateUri = java.net.URI.create("https://repo.metadatacenter.org/templates/3232");
    String controledTermField1Name = "Controlled Term Field 1";
    URI field1IriValue1 = java.net.URI.create("http://ncicb.nci.nih.gov/xml/owl/EVS/Thesaurus.owl#C3224");
    String field1LabelValue1 = "Melanoma";
    URI field1IriValue2 = java.net.URI.create("http://ncicb.nci.nih.gov/xml/owl/EVS/Thesaurus.owl#C3262");
    String field1LabelValue2 = "Neoplasm";

    String expectedYaml = """
        type: instance
        name: {instanceName}
        id: {instanceUri}
        isBasedOn: {isBasedOn}
        children:
          {controlledTermField1Name}:
            - id: {field1IriValue1}
              label: {field1LabelValue1}
            - id: {field1IriValue2}
              label: {field1LabelValue2}
        """
        .replace("{isBasedOn}", isBasedOnTemplateUri.toString())
        .replace("{instanceName}", instanceName)
        .replace("{instanceUri}", instanceUri.toString())
        .replace("{controlledTermField1Name}", controledTermField1Name)
        .replace("{field1IriValue1}", field1IriValue1.toString())
        .replace("{field1LabelValue1}", field1LabelValue1).replace("{field1IriValue2}", field1IriValue2.toString())
        .replace("{field1LabelValue2}", field1LabelValue2);

    FieldInstanceArtifact controlledTermField1Instance1 =
        ControlledTermFieldInstance.builder().withValue(field1IriValue1).withLabel(field1LabelValue1).build();
    FieldInstanceArtifact controlledTermField1Instance2 =
        ControlledTermFieldInstance.builder().withValue(field1IriValue2).withLabel(field1LabelValue2).build();
    List<FieldInstanceArtifact> controlledTermField1Instances = new ArrayList<>();
    controlledTermField1Instances.add(controlledTermField1Instance1);
    controlledTermField1Instances.add(controlledTermField1Instance2);

    TemplateInstanceArtifact templateInstanceArtifact = TemplateInstanceArtifact.builder()
        .withName(instanceName)
        .withJsonLdId(instanceUri)
        .withIsBasedOn(isBasedOnTemplateUri)
        .withMultiInstanceFieldInstances(controledTermField1Name, controlledTermField1Instances)
        .build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(false);

    LinkedHashMap<String, Object> actualRendering =
        yamlArtifactRenderer.renderTemplateInstanceArtifact(templateInstanceArtifact);

    String actualYaml = mapper.writeValueAsString(actualRendering);
    assertEquals(expectedYaml, actualYaml);
  }

  @Test
  public void testRenderTemplateInstanceWithNestedChildren() throws JsonProcessingException {
    String instanceName = "Instance 1";
    URI instanceUri = java.net.URI.create("https://repo.metadatacenter.org/template-instances/4343");
    URI isBasedOnTemplateUri = java.net.URI.create("https://repo.metadatacenter.org/templates/3232");
    String textField1Name = "Text Field 1";
    String value1 = "Value 1";
    String value2 = "Value 2";
    String value3 = "Value 3";
    String element1Name = "Element 1";
    String textField2Name = "Text Field 2";
    URI propertyIri = java.net.URI.create("https://example.com/p1");

    String expectedYaml = """
        type: instance
        name: {instanceName}
        id: {instanceUri}
        isBasedOn: {isBasedOn}
        children:
          {textField2Name}:
            - value: {value2}
            - value: {value3}
          {element1Name}:
            children:
              {textField1Name}:
                value: {value1}
        """
        .replace("{isBasedOn}", isBasedOnTemplateUri.toString())
        .replace("{instanceName}", instanceName)
        .replace("{instanceUri}", instanceUri.toString())
        .replace("{textField1Name}", textField1Name)
        .replace("{textField2Name}", textField2Name)
        .replace("{element1Name}", element1Name)
        .replace("{value1}", value1)
        .replace("{value2}", value2)
        .replace("{value3}", value3);

    FieldInstanceArtifact textField1Instance = TextFieldInstance.builder().withValue(value1).build();
    ElementInstanceArtifact element1Instance =
        ElementInstanceArtifact.builder().withSingleInstanceFieldInstance(textField1Name, textField1Instance).build();
    FieldInstanceArtifact textField2Instance1 = TextFieldInstance.builder().withValue(value2).build();
    FieldInstanceArtifact textField2Instance2 = TextFieldInstance.builder().withValue(value3).build();
    List<FieldInstanceArtifact> textField2Instances = new ArrayList<>();
    textField2Instances.add(textField2Instance1);
    textField2Instances.add(textField2Instance2);

    TemplateInstanceArtifact templateInstanceArtifact = TemplateInstanceArtifact.builder()
        .withName(instanceName)
        .withJsonLdContextEntry(element1Name, propertyIri)
        .withJsonLdId(instanceUri)
        .withIsBasedOn(isBasedOnTemplateUri)
        .withMultiInstanceFieldInstances(textField2Name, textField2Instances)
        .withSingleInstanceElementInstance(element1Name, element1Instance)
        .build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(false);

    LinkedHashMap<String, Object> actualRendering =
        yamlArtifactRenderer.renderTemplateInstanceArtifact(templateInstanceArtifact);

    String actualYaml = mapper.writeValueAsString(actualRendering);
    assertEquals(expectedYaml, actualYaml);
  }

  @Test
  public void testRenderTemplateInstanceWithAttributeValues() throws JsonProcessingException {
    String instanceName = "Instance 1";
    URI instanceUri = java.net.URI.create("https://repo.metadatacenter.org/template-instances/4343");
    URI isBasedOnTemplateUri = java.net.URI.create("https://repo.metadatacenter.org/templates/3232");
    String attributeValueFieldGroupName = "Attribute-value Field A";
    String attributeValueFieldInstanceName1 = "Attribute-value Field Instance 1";
    String attributeValueFieldInstanceName2 = "Attribute-value Field Instance 2";
    String attributeValueValue1 = "AV Value 1";
    String attributeValueValue2 = "AV Value 2";

    String expectedYaml = """
        type: instance
        name: {instanceName}
        id: {instanceUri}
        isBasedOn: {isBasedOn}
        {attributeValueFieldGroupName}:
          {attributeValueFieldInstanceName1}:
            value: {attributeValueValue1}
          {attributeValueFieldInstanceName2}:
            value: {attributeValueValue2}
        """
        .replace("{isBasedOn}", isBasedOnTemplateUri.toString())
        .replace("{instanceName}", instanceName)
        .replace("{instanceUri}", instanceUri.toString())
        .replace("{attributeValueFieldGroupName}", attributeValueFieldGroupName)
        .replace("{attributeValueFieldInstanceName1}", attributeValueFieldInstanceName1)
        .replace("{attributeValueFieldInstanceName2}", attributeValueFieldInstanceName2)
        .replace("{attributeValueValue1}", attributeValueValue1)
        .replace("{attributeValueValue2}", attributeValueValue2);

    FieldInstanceArtifact attributeValueFieldInstance1 =
        TextFieldInstance.builder().withValue(attributeValueValue1).build();
    FieldInstanceArtifact attributeValueFieldInstance2 =
        TextFieldInstance.builder().withValue(attributeValueValue2).build();
    LinkedHashMap<String, FieldInstanceArtifact> attributeValueFieldInstances = new LinkedHashMap<>();
    attributeValueFieldInstances.put(attributeValueFieldInstanceName1, attributeValueFieldInstance1);
    attributeValueFieldInstances.put(attributeValueFieldInstanceName2, attributeValueFieldInstance2);

    TemplateInstanceArtifact templateInstanceArtifact = TemplateInstanceArtifact.builder()
        .withName(instanceName)
        .withJsonLdId(instanceUri)
        .withIsBasedOn(isBasedOnTemplateUri)
        .withAttributeValueFieldGroup(attributeValueFieldGroupName, attributeValueFieldInstances)
        .build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(false);

    LinkedHashMap<String, Object> actualRendering =
        yamlArtifactRenderer.renderTemplateInstanceArtifact(templateInstanceArtifact);

    String actualYaml = mapper.writeValueAsString(actualRendering);
    assertEquals(expectedYaml, actualYaml);
  }

  @Test
  public void testRenderTemplateInstanceWithAnnotations() throws JsonProcessingException {
    String instanceName = "Instance 1";
    URI instanceUri = java.net.URI.create("https://repo.metadatacenter.org/template-instances/4343");
    URI isBasedOnTemplateUri = java.net.URI.create("https://repo.metadatacenter.org/templates/3232");
    String annotation1AttributeName = "https://example.com/literal-annotation";
    String annotation2AttributeName = "https://example.com/iri-annotation";
    String annotation1Value = "A literal value";
    URI annotation2Value = java.net.URI.create("https://example.com/c1");

    String expectedYaml = """
        type: instance
        name: {instanceName}
        id: {instanceUri}
        isBasedOn: {isBasedOn}
        annotations:
          {annotation1AttributeName}:
            value: {annotation1Value}
          {annotation2AttributeName}:
            id: {annotation2Value}
        """
        .replace("{isBasedOn}", isBasedOnTemplateUri.toString())
        .replace("{instanceName}", instanceName)
        .replace("{instanceUri}", instanceUri.toString())
        .replace("{annotation1AttributeName}", annotation1AttributeName)
        .replace("{annotation2AttributeName}", annotation2AttributeName)
        .replace("{annotation1Value}", annotation1Value)
        .replace("{annotation2Value}", annotation2Value.toString());

    Annotations annotations = Annotations.builder()
        .withLiteralAnnotation(annotation1AttributeName, annotation1Value)
        .withIriAnnotation(annotation2AttributeName, annotation2Value)
        .build();

    TemplateInstanceArtifact templateInstanceArtifact = TemplateInstanceArtifact.builder()
        .withName(instanceName)
        .withJsonLdId(instanceUri)
        .withIsBasedOn(isBasedOnTemplateUri)
        .withAnnotations(annotations)
        .build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(false);

    LinkedHashMap<String, Object> actualRendering =
        yamlArtifactRenderer.renderTemplateInstanceArtifact(templateInstanceArtifact);

    String actualYaml = mapper.writeValueAsString(actualRendering);
    assertEquals(expectedYaml, actualYaml);
  }

  // ---- Compact-mode toggle ----

  @Test
  public void testCompactModeOmitsAuditFields() {
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("T")
        .withCreatedBy(java.net.URI.create("http://example.com/u/1"))
        .withModifiedBy(java.net.URI.create("http://example.com/u/2"))
        .withCreatedOn(OffsetDateTime.now())
        .withLastUpdatedOn(OffsetDateTime.now())
        .build();

    YamlArtifactRenderer compactRenderer = new YamlArtifactRenderer(true);
    LinkedHashMap<String, Object> rendering = compactRenderer.renderTemplateSchemaArtifact(template);

    assertFalse(rendering.containsKey(CREATED_BY));
    assertFalse(rendering.containsKey(MODIFIED_BY));
    assertFalse(rendering.containsKey(CREATED_ON));
    assertFalse(rendering.containsKey(MODIFIED_ON));
  }

  @Test
  public void testCompactModeIncludesIdButOmitsVersion() {
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("T")
        .withJsonLdId(java.net.URI.create("https://repo.metadatacenter.org/templates/abc"))
        .withVersion(new Version(2, 1, 0))
        .withStatus(Status.PUBLISHED)
        .build();

    YamlArtifactRenderer compactRenderer = new YamlArtifactRenderer(true);
    LinkedHashMap<String, Object> rendering = compactRenderer.renderTemplateSchemaArtifact(template);

    assertEquals("https://repo.metadatacenter.org/templates/abc", rendering.get(ID));
    assertFalse(rendering.containsKey(VERSION));
    assertFalse(rendering.containsKey(STATUS));
    assertFalse(rendering.containsKey(MODEL_VERSION));
  }

  @Test
  public void testCompactModeIncludesIdOnInstance() {
    TemplateInstanceArtifact instance = TemplateInstanceArtifact.builder().withName("Inst")
        .withJsonLdId(java.net.URI.create("https://repo.metadatacenter.org/template-instances/xyz"))
        .withIsBasedOn(java.net.URI.create("https://repo.metadatacenter.org/templates/abc"))
        .build();

    YamlArtifactRenderer compactRenderer = new YamlArtifactRenderer(true);
    LinkedHashMap<String, Object> rendering = compactRenderer.renderTemplateInstanceArtifact(instance);

    assertEquals("https://repo.metadatacenter.org/template-instances/xyz", rendering.get(ID));
  }

  @Test
  public void testCompactModeOmitsProvenanceOnInstance() {
    TemplateInstanceArtifact instance = TemplateInstanceArtifact.builder().withName("Inst")
        .withIsBasedOn(java.net.URI.create("https://repo.metadatacenter.org/templates/abc"))
        .withCreatedBy(java.net.URI.create("http://example.com/u/1"))
        .withCreatedOn(OffsetDateTime.now())
        .withLastUpdatedOn(OffsetDateTime.now())
        .build();

    YamlArtifactRenderer compactRenderer = new YamlArtifactRenderer(true);
    LinkedHashMap<String, Object> rendering = compactRenderer.renderTemplateInstanceArtifact(instance);

    assertFalse(rendering.containsKey(CREATED_BY));
    assertFalse(rendering.containsKey(CREATED_ON));
    assertFalse(rendering.containsKey(MODIFIED_ON));
  }

  // ---- Full provenance (non-compact) ----

  @Test
  public void testRenderTemplateWithFullProvenance() {
    OffsetDateTime when = OffsetDateTime.parse("2026-05-01T10:00:00Z");
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("T")
        .withPreviousVersion(java.net.URI.create("https://example.com/v1"))
        .withDerivedFrom(java.net.URI.create("https://example.com/parent"))
        .withCreatedBy(java.net.URI.create("http://example.com/u/1"))
        .withModifiedBy(java.net.URI.create("http://example.com/u/2"))
        .withCreatedOn(when)
        .withLastUpdatedOn(when)
        .build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderTemplateSchemaArtifact(template);

    assertEquals("https://example.com/v1", rendering.get(PREVIOUS_VERSION));
    assertEquals("https://example.com/parent", rendering.get(DERIVED_FROM));
    assertEquals("http://example.com/u/1", rendering.get(CREATED_BY));
    assertEquals("http://example.com/u/2", rendering.get(MODIFIED_BY));
    assertNotNull(rendering.get(CREATED_ON));
    assertNotNull(rendering.get(MODIFIED_ON));
  }

  @Test
  public void testRenderTemplateWithPreviousVersionOnly() {
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("T")
        .withPreviousVersion(java.net.URI.create("https://example.com/v1"))
        .build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderTemplateSchemaArtifact(template);

    assertEquals("https://example.com/v1", rendering.get(PREVIOUS_VERSION));
    assertFalse(rendering.containsKey(DERIVED_FROM));
    assertFalse(rendering.containsKey(CREATED_BY));
  }

  @Test
  public void testRenderInstanceWithCreatedAndModifiedTimestamps() {
    OffsetDateTime when = OffsetDateTime.parse("2026-05-01T10:00:00Z");
    TemplateInstanceArtifact instance = TemplateInstanceArtifact.builder().withName("Inst")
        .withIsBasedOn(java.net.URI.create("https://repo.metadatacenter.org/templates/abc"))
        .withCreatedBy(java.net.URI.create("http://example.com/u/1"))
        .withCreatedOn(when)
        .withLastUpdatedOn(when)
        .build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderTemplateInstanceArtifact(instance);

    assertNotNull(rendering.get(CREATED_ON));
    assertNotNull(rendering.get(MODIFIED_ON));
    assertEquals("http://example.com/u/1", rendering.get(CREATED_BY));
  }

  // ---- Nested-child configuration block ----

  @Test
  public void testRenderNestedFieldWithRequiredAndRecommended() {
    TextField child = TextField.builder().withName("CRP")
        .withRequiredValue(true).withRecommendedValue(true).build();
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("T")
        .withFieldSchema(child).build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderTemplateSchemaArtifact(template);
    LinkedHashMap<String, Object> config = configurationOf(firstChild(rendering));

    assertEquals(true, config.get(REQUIRED));
    assertEquals(true, config.get(RECOMMENDED));
  }

  @Test
  public void testRenderNestedFieldWithMinMaxItems() {
    TextField child = TextField.builder().withName("CRP")
        .withIsMultiple(true).withMinItems(2).withMaxItems(5).build();
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("T")
        .withFieldSchema(child).build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderTemplateSchemaArtifact(template);
    LinkedHashMap<String, Object> config = configurationOf(firstChild(rendering));

    assertEquals(true, config.get(MULTIPLE));
    assertEquals(2, config.get(MIN_ITEMS));
    assertEquals(5, config.get(MAX_ITEMS));
  }

  @Test
  public void testRenderNestedFieldWithPropertyUri() {
    URI propUri = java.net.URI.create("https://schema.metadatacenter.org/properties/abc");
    TextField child = TextField.builder().withName("CRP").withPropertyUri(propUri).build();
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("T")
        .withFieldSchema(child).build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderTemplateSchemaArtifact(template);
    LinkedHashMap<String, Object> config = configurationOf(firstChild(rendering));

    assertEquals(propUri.toString(), config.get(PROPERTY_IRI));
  }

  @Test
  public void testRenderNestedElementWithMultipleAndPropertyUri() {
    URI propUri = java.net.URI.create("https://schema.metadatacenter.org/properties/addr");
    ElementSchemaArtifact child = ElementSchemaArtifact.builder().withName("Address")
        .withIsMultiple(true).withMinItems(0).withMaxItems(4)
        .withPropertyUri(propUri).build();
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("T")
        .withElementSchema(child).build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderTemplateSchemaArtifact(template);
    LinkedHashMap<String, Object> config = configurationOf(firstChild(rendering));

    assertEquals(true, config.get(MULTIPLE));
    assertEquals(0, config.get(MIN_ITEMS));
    assertEquals(4, config.get(MAX_ITEMS));
    assertEquals(propUri.toString(), config.get(PROPERTY_IRI));
  }

  // ---- Field-type-name discrimination ----

  @Test
  public void testRenderListFieldEmitsSingleSelectListType() {
    ListField field = ListField.builder().withName("Pick One").build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderFieldSchemaArtifact(field);

    assertEquals(SINGLE_SELECT_LIST_FIELD, rendering.get(TYPE));
  }

  @Test
  public void testRenderMultipleChoiceListFieldEmitsMultiSelectListType() {
    ListField field = ListField.builder().withName("Pick Many").withMultipleChoice(true).build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderFieldSchemaArtifact(field);

    assertEquals(MULTI_SELECT_LIST_FIELD, rendering.get(TYPE));
    assertTrue(field.isMultiple());
    assertTrue(field.isMultipleByNature());
    assertEquals(Optional.of(0), field.minItems());
  }

  @Test
  public void testRenderCheckboxFieldEmitsCheckboxType() {
    CheckboxField field = CheckboxField.builder().withName("Flags").build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderFieldSchemaArtifact(field);

    assertEquals(CHECKBOX_FIELD, rendering.get(TYPE));
  }

  @Test
  public void testRenderRadioFieldEmitsRadioType() {
    RadioField field = RadioField.builder().withName("Choice").build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderFieldSchemaArtifact(field);

    assertEquals(RADIO_FIELD, rendering.get(TYPE));
  }

  // ---- Controlled-term constraint variants ----

  @Test
  public void testRenderControlledTermFieldWithOntologyConstraint() {
    URI ontUri = java.net.URI.create("https://data.bioontology.org/ontologies/DOID");
    ControlledTermField field = ControlledTermField.builder().withName("Disease")
        .withOntologyValueConstraint(ontUri, "DOID", "Human Disease Ontology").build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderFieldSchemaArtifact(field);
    List<LinkedHashMap<String, Object>> values = valuesOf(rendering);

    assertEquals(1, values.size());
    assertEquals(ONTOLOGY, values.get(0).get(TYPE));
    assertEquals("DOID", values.get(0).get(SOURCE_ACRONYM));
    assertEquals("Human Disease Ontology", values.get(0).get(SOURCE_NAME));
    // The ontology's backend URL is derivable from the acronym, so it is no longer a YAML key.
  }

  @Test
  public void testRenderControlledTermFieldWithValueSetConstraint() {
    URI vsUri = java.net.URI.create("https://purl.humanatlas.io/vocab/hravs#HRAVS_1000161");
    ControlledTermField field = ControlledTermField.builder().withName("AreaUnit")
        .withValueSetValueConstraint(vsUri, "HRAVS", "Area unit", 40).build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderFieldSchemaArtifact(field);
    List<LinkedHashMap<String, Object>> values = valuesOf(rendering);

    assertEquals(1, values.size());
    assertEquals(VALUE_SET, values.get(0).get(TYPE));
    assertEquals("HRAVS", values.get(0).get(SOURCE_ACRONYM));
    assertEquals("Area unit", values.get(0).get(TERM_BASE_LABEL));
    assertEquals(vsUri.toString(), values.get(0).get(TERM_BASE_IRI));
    assertEquals(40, values.get(0).get(TERM_COUNT));
  }

  // ---- Instance variants ----

  @Test
  public void testRenderInstanceWithDescriptionAndJsonLdId() {
    URI id = java.net.URI.create("https://repo.metadatacenter.org/instances/abc");
    TemplateInstanceArtifact instance = TemplateInstanceArtifact.builder().withName("Inst")
        .withDescription("a study record")
        .withJsonLdId(id)
        .withIsBasedOn(java.net.URI.create("https://repo.metadatacenter.org/templates/xyz"))
        .build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderTemplateInstanceArtifact(instance);

    assertEquals("a study record", rendering.get(DESCRIPTION));
    assertEquals(id.toString(), rendering.get(ID));
  }

  @Test
  public void testRenderFieldInstanceWithLabelNotationAndPreferredLabel() {
    FieldInstanceArtifact fieldInstance = FieldInstanceArtifact.create(
        List.of(java.net.URI.create("https://example.com/types/Disease")),
        Optional.of(java.net.URI.create("https://example.com/values/v1")),
        Optional.empty(),
        Optional.of("a label"), Optional.of("a notation"), Optional.of("a prefLabel"),
        Optional.of("en"));

    TemplateInstanceArtifact instance = TemplateInstanceArtifact.builder().withName("Inst")
        .withIsBasedOn(java.net.URI.create("https://repo.metadatacenter.org/templates/xyz"))
        .withSingleInstanceFieldInstance("Disease", fieldInstance)
        .build();

    YamlArtifactRenderer renderer = new YamlArtifactRenderer(false);
    LinkedHashMap<String, Object> rendering = renderer.renderTemplateInstanceArtifact(instance);
    @SuppressWarnings("unchecked")
    LinkedHashMap<String, Object> children = (LinkedHashMap<String, Object>) Objects.requireNonNull(rendering.get(CHILDREN));
    @SuppressWarnings("unchecked")
    LinkedHashMap<String, Object> diseaseField = (LinkedHashMap<String, Object>) Objects.requireNonNull(children.get("Disease"));

    assertEquals("a label", diseaseField.get(LABEL));
    assertEquals("a notation", diseaseField.get(NOTATION));
    assertEquals("a prefLabel", diseaseField.get(PREF_LABEL));
    assertEquals("en", diseaseField.get(LANGUAGE));
    assertNotNull(diseaseField.get(INSTANCE_TYPE));
    org.junit.jupiter.api.Assertions.assertNull(diseaseField.get(DATATYPE));
    assertNotNull(diseaseField.get(ID));
  }

  // ---- Helpers for the additions above ----

  @SuppressWarnings("unchecked")
  private static LinkedHashMap<String, Object> firstChild(LinkedHashMap<String, Object> templateRendering) {
    List<Object> children = (List<Object>) templateRendering.get(CHILDREN);
    assertNotNull(children, "Template rendering must include a children list");
    assertTrue(children.size() >= 1, "Children list must not be empty");
    return (LinkedHashMap<String, Object>) children.get(0);
  }

  @SuppressWarnings("unchecked")
  private static LinkedHashMap<String, Object> configurationOf(LinkedHashMap<String, Object> childRendering) {
    LinkedHashMap<String, Object> config =
        (LinkedHashMap<String, Object>) childRendering.get(CONFIGURATION);
    assertNotNull(config, "Child rendering must include a configuration block");
    return config;
  }

  @SuppressWarnings("unchecked")
  private static List<LinkedHashMap<String, Object>> valuesOf(LinkedHashMap<String, Object> fieldRendering) {
    List<LinkedHashMap<String, Object>> values =
        (List<LinkedHashMap<String, Object>>) fieldRendering.get(VALUES);
    assertNotNull(values, "Controlled-term field must include a values list");
    return values;
  }

  // ----------------------------------------------------------------------
  // Numeric default-value rendering: plain numbers should land in the YAML
  // map as Number-typed values (so the YAML serializer emits them unquoted),
  // and round-trip through the reader to the same canonical model state.
  // Pathological forms stay String-typed so the YAML serializer keeps them
  // quoted.
  // ----------------------------------------------------------------------

  @Test
  public void numericDefaultRendersUnquoted_integer() {
    NumericField field = NumericField.builder()
        .withName("Age")
        .withNumericType(org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype.INT)
        .withDefaultValue(42)
        .build();

    LinkedHashMap<String, Object> rendering = new YamlArtifactRenderer(true).renderFieldSchemaArtifact(field);

    Object emitted = rendering.get(DEFAULT);
    assertNotNull(emitted, "DEFAULT key must be present");
    assertTrue(emitted instanceof Number,
        "plain-integer default should land in the map as a Number so YAML emits it unquoted; "
            + "got " + emitted.getClass().getSimpleName() + " = " + emitted);
    assertEquals(42L, ((Number) emitted).longValue());
  }

  @Test
  public void numericDefaultRendersUnquoted_decimal() {
    NumericField field = NumericField.builder()
        .withName("pH")
        .withNumericType(org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype.DECIMAL)
        .withDefaultValue(3.14)
        .build();

    LinkedHashMap<String, Object> rendering = new YamlArtifactRenderer(true).renderFieldSchemaArtifact(field);

    Object emitted = rendering.get(DEFAULT);
    assertNotNull(emitted, "DEFAULT key must be present");
    assertTrue(emitted instanceof Number,
        "plain-decimal default should land in the map as a Number; got "
            + emitted.getClass().getSimpleName() + " = " + emitted);
    assertEquals(3.14, ((Number) emitted).doubleValue(), 1e-9);
  }

  @Test
  public void numericDefaultRendersUnquoted_zero() {
    // Zero is a valid plain-integer form that must not match the leading-zero
    // pathological case; this pins the regex boundary.
    NumericField field = NumericField.builder()
        .withName("Count")
        .withNumericType(org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype.INT)
        .withDefaultValue(0)
        .build();

    LinkedHashMap<String, Object> rendering = new YamlArtifactRenderer(true).renderFieldSchemaArtifact(field);

    Object emitted = rendering.get(DEFAULT);
    assertTrue(emitted instanceof Number, "0 should emit unquoted; got " + emitted);
    assertEquals(0L, ((Number) emitted).longValue());
  }

  @Test
  public void numericDefaultRendersUnquoted_negativeInteger() {
    NumericField field = NumericField.builder()
        .withName("Offset")
        .withNumericType(org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype.INT)
        .withDefaultValue(-17)
        .build();

    LinkedHashMap<String, Object> rendering = new YamlArtifactRenderer(true).renderFieldSchemaArtifact(field);

    Object emitted = rendering.get(DEFAULT);
    assertTrue(emitted instanceof Number, "negative integer should emit unquoted; got " + emitted);
    assertEquals(-17L, ((Number) emitted).longValue());
  }

  private ObjectNode getFileContentAsObjectNode(String jsonFileName) {
    try {
      return (ObjectNode) mapper.readTree(new File(
          JsonArtifactReaderTest.class.getClassLoader().getResource(jsonFileName).getFile()));
    } catch (IOException e) {
      throw new RuntimeException("Error reading JSON file " + jsonFileName + ": " + e.getMessage());
    }
  }

  @Test public void standaloneFieldStatesNoConfiguration()
  {
    org.metadatacenter.artifacts.model.core.TextField field =
      org.metadatacenter.artifacts.model.core.TextField.builder()
        .withName("Probe").withRequiredValue(true).withIsMultiple(true).withMinItems(1).withMaxItems(3).build();

    LinkedHashMap<String, Object> rendering = new YamlArtifactRenderer(true).renderFieldSchemaArtifact(field);

    // A configuration is what a parent says of its child: whether it is required, whether and how
    // often it repeats. A field written on its own has no parent, so it has none.
    assertFalse(rendering.containsKey("configuration"), rendering.toString());

    org.metadatacenter.artifacts.model.core.FieldSchemaArtifact reread =
      new org.metadatacenter.artifacts.model.reader.YamlArtifactReader(true).readFieldSchemaArtifact(rendering);
    assertFalse(reread.valueConstraints().get().requiredValue(), "a field written on its own is not required");
    assertFalse(reread.isMultiple(), "a field written on its own does not repeat");
  }


  @Test
  public void testRenderListFieldStatesOnlyStatedSelections()
  {
    ListField listField = ListField.builder().
      withName("Answers").
      withDescription("Help Text").
      withOption("A").
      withOption("B", false).
      withOption("C", true).
      build();

    YamlArtifactRenderer yamlArtifactRenderer = new YamlArtifactRenderer(true);

    LinkedHashMap<String, Object> rendering = yamlArtifactRenderer.renderFieldSchemaArtifact(listField);
    List<?> values = assertInstanceOf(List.class, rendering.get(VALUES));

    assertFalse(assertInstanceOf(Map.class, values.get(0)).containsKey(SELECTED_BY_DEFAULT));
    assertEquals(false, assertInstanceOf(Map.class, values.get(1)).get(SELECTED_BY_DEFAULT));
    assertEquals(true, assertInstanceOf(Map.class, values.get(2)).get(SELECTED_BY_DEFAULT));
  }

  @Test
  public void aTemplateInstanceWithAnEmptyNameIsRefusedAsOneWithoutAName() throws Exception
  {
    // The YAML reader refuses an instance document without a name, and one whose name is empty. The
    // renderer refused only the first, and wrote name: "" for the second.
    URI isBasedOn = URI.create("https://repo.metadatacenter.org/templates/t1");
    TemplateInstanceArtifact unnamed = TemplateInstanceArtifact.builder().withIsBasedOn(isBasedOn).build();
    TemplateInstanceArtifact emptyNamed = TemplateInstanceArtifact.builder().withName("").withIsBasedOn(isBasedOn)
      .build();

    for (TemplateInstanceArtifact instance : List.of(unnamed, emptyNamed))
      for (boolean compact : new boolean[] { true, false }) {
        ArtifactRenderException thrown = assertThrows(ArtifactRenderException.class,
          () -> new YamlArtifactRenderer(compact).renderTemplateInstanceArtifact(instance));
        assertEquals("template instance must have a name", thrown.getMessage());
        assertThrows(ArtifactRenderException.class, () -> YamlSerializer.getYAML(instance, compact, true));
      }

    // The name stays optional in the model and in JSON.
    assertEquals("", new JsonArtifactRenderer().renderTemplateInstanceArtifact(emptyNamed).path("schema:name")
      .asText(null));
    assertFalse(new JsonArtifactRenderer().renderTemplateInstanceArtifact(unnamed).has("schema:name"));

    // A name of nothing but white space is one the YAML reader takes, so it is still written.
    TemplateInstanceArtifact blankNamed = TemplateInstanceArtifact.builder().withName(" ").withIsBasedOn(isBasedOn)
      .build();
    assertEquals(Optional.of(" "), new YamlArtifactReader().readTemplateInstanceArtifact(
      ArtifactSourceParser.yaml(YamlSerializer.getYAML(blankNamed, false, true))).name());
  }
}
