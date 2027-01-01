package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.metadatacenter.artifacts.model.reader.ArtifactParseException;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.JsonValueConstraintReader;
import org.metadatacenter.model.validation.CedarValidator;
import org.metadatacenter.model.validation.report.ValidationReport;

import java.nio.file.Path;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The entries a schema artifact's {@code @context} states, as the validator and the JSON reader judge them. Each
 * reads a document exactly when the other accepts it. The TypeScript library reads the same cases.
 */
public class ContextEntriesConcordanceMatrixTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final String CONTEXT = "@context";

  @TestFactory public Stream<DynamicTest> theReaderReadsWhatTheValidatorAccepts() throws Exception
  {
    JsonNode corpus = MAPPER.readTree(Path.of("src/test/resources/concordance/context-entries.json").toFile());
    return StreamSupport.stream(corpus.get("cases").spliterator(), false)
      .map(row -> DynamicTest.dynamicTest(row.get("id").asText(), () -> {
        String kind = row.get("artifact").asText();
        ObjectNode artifact = corpus.get("artifacts").get(kind).deepCopy();
        change((ObjectNode)artifact.at(row.get("at").asText()), row);

        boolean valid = row.get("valid").asBoolean();
        ValidationReport report = validate(kind, artifact);
        assertEquals(valid, report.canSave(), report.toString());
        if (valid) assertDoesNotThrow(() -> read(kind, artifact));
        else assertThrows(ArtifactParseException.class, () -> read(kind, artifact));
      }));
  }

  private static void change(ObjectNode artifact, JsonNode row)
  {
    if (row.has("removed")) artifact.remove(CONTEXT);
    if (row.has("replaced")) artifact.set(CONTEXT, row.get("replaced"));
    if (row.has("omit")) ((ObjectNode)artifact.get(CONTEXT)).remove(row.get("omit").asText());
    if (row.has("context")) ((ObjectNode)artifact.get(CONTEXT)).setAll((ObjectNode)row.get("context"));
  }

  private static ValidationReport validate(String kind, ObjectNode artifact) throws Exception
  {
    CedarValidator validator = new CedarValidator();
    return switch (kind) {
      case "template" -> validator.validateTemplate(artifact);
      case "element" -> validator.validateTemplateElement(artifact);
      case "valueConstraint" -> validator.validateValueConstraint(artifact);
      default -> validator.validateTemplateField(artifact);
    };
  }

  private static Object read(String kind, ObjectNode artifact)
  {
    JsonArtifactReader reader = new JsonArtifactReader();
    return switch (kind) {
      case "template" -> reader.readTemplateSchemaArtifact(artifact);
      case "element" -> reader.readElementSchemaArtifact(artifact);
      case "valueConstraint" -> new JsonValueConstraintReader().readValueConstraintArtifact(artifact);
      default -> reader.readFieldSchemaArtifact(artifact);
    };
  }
}
