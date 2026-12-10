package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

/**
 * The draft-04 meta-schema, which every JSON Schema this library writes must satisfy. Building a schema from
 * a document checks almost nothing, so a test that a rendering is a JSON Schema validates it against this.
 * The validator reads Jackson 3 trees, so a document is handed to it as text.
 */
public final class JsonSchemaMetaSchema
{
  private static final SchemaRegistry REGISTRY = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_4);
  private static final Schema DRAFT_04 = REGISTRY.getSchema(SchemaLocation.of("http://json-schema.org/draft-04/schema#"));
  private static final ObjectMapper JACKSON_3 = new ObjectMapper();

  private JsonSchemaMetaSchema() {}

  /** What makes the document not a draft-04 JSON Schema; empty when it is one. */
  public static List<Error> violations(JsonNode schema)
  {
    return DRAFT_04.validate(jackson3(schema));
  }

  /** What makes {@code instance} not conform to the draft-04 {@code schema}; empty when it conforms. */
  public static List<Error> violations(JsonNode schema, JsonNode instance)
  {
    return REGISTRY.getSchema(jackson3(schema)).validate(jackson3(instance));
  }

  private static tools.jackson.databind.JsonNode jackson3(JsonNode node)
  {
    return JACKSON_3.readTree(node.toString());
  }
}
