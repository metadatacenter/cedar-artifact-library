package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The {@code datatype} of an inline field. A stated datatype is one the field type allows, and a field type with one
 * datatype or a default can leave it out. The TypeScript library's {@code YamlFieldDatatype.spec.ts} reads the same
 * rows.
 */
public class YamlFieldDatatypeTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static String json(String fields) throws Exception
  {
    var source = ArtifactSourceParser.yaml("name: Field\n" + fields.replace("; ", "\n") + "\n");
    var field = new YamlArtifactReader(true).readFieldSchemaArtifact(source);
    return MAPPER.writeValueAsString(new JsonArtifactRenderer().renderFieldSchemaArtifact(field));
  }

  @ParameterizedTest(name = "{0}, {1}")
  @CsvSource({
      "type: text-field, xsd:string",
      "type: boolean-field, xsd:boolean",
      "type: duration-field, xsd:duration",
      "type: controlled-term-field, iri",
      "type: numeric-field, xsd:decimal",
      "type: temporal-field; granularity: minute, xsd:dateTime"})
  public void aFieldCanLeaveOutTheDatatypeItWouldState(String fields, String datatype) throws Exception
  {
    assertEquals(json(fields + "; datatype: " + datatype), json(fields));
  }

  @ParameterizedTest(name = "{0}, {1}")
  @CsvSource({
      "type: text-field, xsd:int",
      "type: text-field, xsd:boolean",
      "type: text-field, iri",
      "type: text-field, string",
      "type: text-field, ",
      "type: text-field, null",
      "type: boolean-field, xsd:string",
      "type: boolean-field, ",
      "type: boolean-field, null",
      "type: duration-field, xsd:dateTime",
      "type: duration-field, null",
      "type: controlled-term-field, xsd:string",
      "type: numeric-field, xsd:string",
      "type: temporal-field; granularity: minute, xsd:string",
      "type: text-area-field, xsd:string",
      "type: link-field, iri"})
  public void aDatatypeTheFieldTypeDoesNotAllowIsRefused(String fields, String datatype)
  {
    assertEquals("datatype", Refusals.keyAndPath(() -> json(fields + "; datatype: " + datatype)).split(" ")[0]);
  }
}
