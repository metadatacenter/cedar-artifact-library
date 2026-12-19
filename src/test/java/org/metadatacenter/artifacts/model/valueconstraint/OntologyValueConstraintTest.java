package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.reader.YamlValueConstraintReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.JsonValueConstraintRenderer;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;
import org.metadatacenter.model.validation.CedarValidator;
import org.metadatacenter.model.validation.ValueConstraintBindingValidator;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFixtures.*;

class OntologyValueConstraintTest
{
  private static final String DERIVED = "https://data.bioontology.org/ontologies/CL";
  private static final String SOURCE_IRI = "http://purl.obolibrary.org/obo/cl.owl";
  private static final String DEFINITION = """
    type: value-constraint
    name: Cell types
    description: Terms from the Cell Ontology.
    id: %s
    status: published
    version: 1.0.0
    modelVersion: 1.7.0
    datatype: iri
    values:
      - type: ontology
        sourceAcronym: CL
        sourceName: Cell Ontology
        sourceSystem: bioportal
        sourceIri: %s
        version:
          id: aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
    """.formatted(BRANCH_ID, SOURCE_IRI);

  @ParameterizedTest
  @ValueSource(strings = { DERIVED, "http://data.bioontology.org/ontologies/CL",
    "https://bioportal.bioontology.org/ontologies/CL", "https://data.bioontology.org/ontologies/CL-OLD",
    "http://purl.obolibrary.org/obo/cl.owl" })
  void serviceUriSurvivesSerializationAndBinding(String uri) throws Exception
  {
    var revision = definition(DEFINITION + "    sourceUri: " + uri + "\n");
    var source = new JsonValueConstraintRenderer().renderValueConstraintArtifact(revision);
    assertEquals(uri, source.at("/_valueConstraints/values/0/sourceUri").asText());
    assertEquals(SOURCE_IRI, source.at("/_valueConstraints/values/0/sourceIri").asText());
    assertEquals(revision, jsonDefinition(source));
    var validator = new CedarValidator();
    assertTrue(validator.validateValueConstraint(source).canSave());
    // YAML names a BioPortal ontology by its acronym, so it leaves out a BioPortal address for CL in any form,
    // and the reader derives none.
    boolean bioPortalAddressForAcronym = !uri.endsWith("CL-OLD") && uri.contains("bioontology.org");
    for (boolean compact : List.of(false, true)) {
      String document = YamlSerializer.getYAML(revision, compact, true);
      assertEquals(!bioPortalAddressForAcronym, document.contains("sourceUri:"));
      var restored = new YamlValueConstraintReader(compact).readValueConstraintArtifact(yaml(document));
      var restoredSource = new JsonValueConstraintRenderer().renderValueConstraintArtifact(restored);
      assertEquals(bioPortalAddressForAcronym, restoredSource.at("/_valueConstraints/values/0/sourceUri").isMissingNode());
      if (!bioPortalAddressForAcronym)
        assertEquals(revision.rules(), restored.rules());
    }

    var bound = ValueConstraintProjection.project(field(BOUND_BRANCH), jsonDefinition(source));
    var snapshot = new JsonArtifactRenderer().renderFieldSchemaArtifact(bound);
    assertEquals(uri, snapshot.at("/_valueConstraints/ontologies/0/uri").asText());
    assertTrue(validator.validateTemplateField(snapshot).canSave());
    assertTrue(ValueConstraintBindingValidator.verifyBindingAgainstSource(snapshot, source, "").isEmpty());
    ((ObjectNode)snapshot.at("/_valueConstraints/ontologies/0")).put("uri", SOURCE_IRI + "#other");
    assertFalse(ValueConstraintBindingValidator.verifyBindingAgainstSource(snapshot, source, "").isEmpty());
    ((ObjectNode)source.at("/_valueConstraints/values/0")).remove("sourceUri");
    assertTrue(validator.validateValueConstraint(source).canSave());
  }

  @Test
  void entryWithoutServiceUriWritesNoneAndBindsWithoutOne() throws Exception
  {
    var revision = definition(DEFINITION);
    var source = new JsonValueConstraintRenderer().renderValueConstraintArtifact(revision);
    assertTrue(source.at("/_valueConstraints/values/0/sourceUri").isMissingNode());
    assertEquals(SOURCE_IRI, source.at("/_valueConstraints/values/0/sourceIri").asText());
    assertEquals(revision, jsonDefinition(source));
    var validator = new CedarValidator();
    assertTrue(validator.validateValueConstraint(source).canSave());
    for (boolean compact : List.of(false, true)) {
      String document = YamlSerializer.getYAML(revision, compact, true);
      assertFalse(document.contains("sourceUri:"));
      assertEquals(revision.rules(), new YamlValueConstraintReader(compact).readValueConstraintArtifact(yaml(document)).rules());
    }

    var bound = ValueConstraintProjection.project(field(BOUND_BRANCH), jsonDefinition(source));
    var snapshot = new JsonArtifactRenderer().renderFieldSchemaArtifact(bound);
    assertTrue(snapshot.at("/_valueConstraints/ontologies/0/uri").isMissingNode());
    assertEquals("CL", snapshot.at("/_valueConstraints/ontologies/0/acronym").asText());
    assertTrue(validator.validateTemplateField(snapshot).canSave());
    assertTrue(ValueConstraintBindingValidator.verifyBindingAgainstSource(snapshot, source, "").isEmpty());
    ((ObjectNode)snapshot.at("/_valueConstraints/ontologies/0")).put("uri", DERIVED);
    assertFalse(ValueConstraintBindingValidator.verifyBindingAgainstSource(snapshot, source, "").isEmpty());
  }
}
