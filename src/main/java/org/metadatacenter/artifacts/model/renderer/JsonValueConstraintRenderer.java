package org.metadatacenter.artifacts.model.renderer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.AnnotationValue;
import org.metadatacenter.artifacts.model.core.IriAnnotationValue;
import org.metadatacenter.artifacts.model.core.LiteralAnnotationValue;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintArtifact;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;

import java.net.URI;
import java.util.Map;
import java.util.Objects;

/**
 * Writes a standalone value constraint in its JSON form: a field's JSON-LD metadata and context, with model version
 * {@code 1.7.0}, and a {@code _valueConstraints} object holding the datatype and rule keys as the YAML form spells
 * them. It has none of a field's JSON Schema keys.
 */
public final class JsonValueConstraintRenderer
{
  private static final ObjectMapper MAPPER = new ObjectMapper();

  public ObjectNode renderValueConstraintArtifact(ValueConstraintArtifact artifact)
  {
    Objects.requireNonNull(artifact, "artifact");
    ObjectNode rendering = MAPPER.createObjectNode();
    if (artifact.jsonLdId().isPresent())
      rendering.put("@id", artifact.jsonLdId().get().toString());
    else
      rendering.putNull("@id");
    rendering.put("@type", ValueConstraintModel.JSON_LD_TYPE_IRI);
    rendering.set("@context", renderContext(artifact));
    rendering.put("schema:name", artifact.name());
    rendering.put("schema:description", artifact.description());
    putTime(rendering, "pav:createdOn", artifact.createdOn().map(JsonSchemaSpecRenderers::renderOffsetDateTime)
      .orElse(null));
    putTime(rendering, "pav:createdBy", artifact.createdBy().map(URI::toString).orElse(null));
    putTime(rendering, "pav:lastUpdatedOn", artifact.lastUpdatedOn().map(JsonSchemaSpecRenderers::renderOffsetDateTime)
      .orElse(null));
    putTime(rendering, "oslc:modifiedBy", artifact.modifiedBy().map(URI::toString).orElse(null));
    artifact.preferredLabel().ifPresent(label -> rendering.put("skos:prefLabel", label));
    if (!artifact.alternateLabels().isEmpty()) {
      ArrayNode labels = rendering.putArray("skos:altLabel");
      artifact.alternateLabels().forEach(labels::add);
    }
    artifact.version().ifPresent(version -> rendering.put("pav:version", version.toString()));
    artifact.status().ifPresent(status -> rendering.put("bibo:status", status.getText()));
    artifact.previousVersion().ifPresent(uri -> rendering.put("pav:previousVersion", uri.toString()));
    artifact.derivedFrom().ifPresent(uri -> rendering.put("pav:derivedFrom", uri.toString()));
    rendering.put("schema:schemaVersion", ValueConstraintModel.EXTENDED_MODEL_VERSION.toString());
    artifact.identifier().filter(identifier -> !identifier.isEmpty())
      .ifPresent(identifier -> rendering.put("schema:identifier", identifier));
    rendering.set("_valueConstraints", MAPPER.valueToTree(
      ValueConstraintRulesRenderer.render(artifact.rules(), ValueConstraintRulesRenderer.Format.JSON)));
    artifact.annotations().filter(a -> !a.isEmpty()).ifPresent(annotations -> {
      ObjectNode annotationsRendering = rendering.putObject("_annotations");
      for (Map.Entry<String, AnnotationValue> entry : annotations.annotations().entrySet()) {
        ObjectNode body = annotationsRendering.putObject(entry.getKey());
        switch (entry.getValue()) {
          case LiteralAnnotationValue literal -> body.put("@value", literal.getValue());
          case IriAnnotationValue iri -> body.put("@id", iri.getValue().toString());
        }
      }
    });
    return rendering;
  }

  /** A field's context, whose metadata vocabulary a value constraint shares. */
  private static ObjectNode renderContext(ValueConstraintArtifact artifact)
  {
    ObjectNode context = MAPPER.createObjectNode();
    artifact.jsonLdContext().forEach((prefix, uri) -> context.put(prefix, uri.toString()));
    for (String key : new String[] { "schema:name", "schema:description", "skos:prefLabel", "skos:altLabel" })
      context.putObject(key).put("@type", "xsd:string");
    context.putObject("pav:createdOn").put("@type", "xsd:dateTime");
    context.putObject("pav:createdBy").put("@type", "@id");
    context.putObject("pav:lastUpdatedOn").put("@type", "xsd:dateTime");
    context.putObject("oslc:modifiedBy").put("@type", "@id");
    artifact.language().filter(language -> !language.isEmpty())
      .ifPresent(language -> context.put("@language", language));
    JsonLdContextRenderers.addAnnotationsNest(artifact.annotations(), context);
    return context;
  }

  private static void putTime(ObjectNode rendering, String key, @Nullable String value)
  {
    if (value == null)
      rendering.putNull(key);
    else
      rendering.put(key, value);
  }
}
