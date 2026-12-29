package org.metadatacenter.artifacts.model.renderer;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.ParentSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;

import java.net.URI;
import java.util.LinkedHashMap;

import static org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer.MAPPER;
import static org.metadatacenter.artifacts.model.renderer.JsonLdContextRenderers.*;
import static org.metadatacenter.artifacts.model.renderer.JsonSchemaArtifactPropertyRenderers.*;
import static org.metadatacenter.artifacts.model.renderer.JsonSchemaSpecRenderers.*;
import static org.metadatacenter.model.ModelNodeNames.*;
import static org.metadatacenter.model.ModelNodeValues.OSLC_IRI;
import static org.metadatacenter.model.ModelNodeValues.PAV_IRI;
import static org.metadatacenter.model.ModelNodeValues.RDFS_IRI;
import static org.metadatacenter.model.ModelNodeValues.SCHEMA_IRI;
import static org.metadatacenter.model.ModelNodeValues.SKOS_IRI;
import static org.metadatacenter.model.ModelNodeValues.XSD_IRI;

final class JsonSchemaArtifactPropertyRenderers {
  private JsonSchemaArtifactPropertyRenderers() {}

  /** Declared schema mappings include optional group IRIs; instance requirements still exclude them. */
  private static LinkedHashMap<String, URI> declaredChildPropertyUris(ParentSchemaArtifact parent) {
    LinkedHashMap<String, URI> mappings = new LinkedHashMap<>();
    parent.getChildSchemas().forEach((key, child) -> {
      if (!parent.isStaticField(key))
        child.propertyUri().ifPresent(iri -> mappings.put(key, iri));
    });
    return mappings;
  }

  /** A child can share a prefix name, but cannot change the namespace of the instance metadata. */
  private static ObjectNode renderChildPropertyMapping(String childKey, URI propertyUri, boolean root) {
    URI prefix = INSTANCE_ARTIFACT_CONTEXT_PREFIX_MAPPINGS.get(childKey);
    if (prefix != null) {
      if (!prefix.equals(propertyUri))
        throw new IllegalArgumentException("Property IRI for child '" + childKey + "' conflicts with its JSON-LD namespace");
      if (root) return renderJsonSchemaTypeUriEnumSpecification(prefix.toString());
    }
    return renderJsonSchemaEnumSpecification(renderUri(propertyUri));
  }

  public static ObjectNode renderAdditionalPropertiesForAttributeValueFieldJsonSchemaSpecification() {
    ObjectNode rendering = MAPPER.createObjectNode();

    rendering.put(JSON_SCHEMA_TYPE, JSON_SCHEMA_OBJECT);

    rendering.put(JSON_SCHEMA_PROPERTIES, MAPPER.createObjectNode());
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(JSON_LD_VALUE, renderStringOrNullJsonSchemaTypeSpecification());
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).put(JSON_LD_TYPE, renderUriJsonSchemaTypeSpecification());
    rendering.put(JSON_SCHEMA_REQUIRED, MAPPER.createArrayNode());
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(JSON_LD_VALUE);
    rendering.put(JSON_SCHEMA_ADDITIONAL_PROPERTIES, false);

    return rendering;
  }


  public static ObjectNode renderAdditionalPropertiesForAttributeValueFieldContextPropertiesJsonSchemaSpecification() {
    ObjectNode rendering = MAPPER.createObjectNode();

    rendering.put(JSON_SCHEMA_TYPE, JSON_SCHEMA_STRING);
    rendering.put(JSON_SCHEMA_FORMAT, JSON_SCHEMA_FORMAT_URI);

    return rendering;
  }


  public static ObjectNode renderTemplateSchemaArtifactPropertiesJsonSchemaSpecification(
      TemplateSchemaArtifact templateSchemaArtifact) {
    ObjectNode rendering = MAPPER.createObjectNode();

    rendering.put(JSON_LD_CONTEXT,
        renderTemplateSchemaArtifactContextPropertiesJsonSchemaSpecification(templateSchemaArtifact));

    rendering.put(JSON_LD_ID, renderUriOrNullJsonSchemaTypeSpecification());

    if (templateSchemaArtifact.instanceJsonLdTypes().isEmpty()) {
      rendering.put(JSON_LD_TYPE, renderUriOrUriArrayJsonSchemaTypeSpecification(1, true));
    } else {
      var instanceJsonLdTypes = templateSchemaArtifact.instanceJsonLdTypes();
      rendering.put(JSON_LD_TYPE, renderUriOrUriArrayJsonSchemaTypeEnumSpecification(1, true, instanceJsonLdTypes));
    }

    rendering.put(SCHEMA_IS_BASED_ON, renderUriJsonSchemaTypeSpecification());
    rendering.put(SCHEMA_ORG_NAME, renderStringJsonSchemaTypeSpecification(1));
    rendering.put(SCHEMA_ORG_DESCRIPTION, renderStringJsonSchemaTypeSpecification(0));
    rendering.put(PAV_DERIVED_FROM, renderUriJsonSchemaTypeSpecification());
    rendering.put(PAV_CREATED_ON, renderDateTimeOrNullJsonSchemaTypeSpecification());
    rendering.put(PAV_CREATED_BY, renderUriOrNullJsonSchemaTypeSpecification());
    rendering.put(PAV_LAST_UPDATED_ON, renderDateTimeOrNullJsonSchemaTypeSpecification());
    rendering.put(OSLC_MODIFIED_BY, renderUriOrNullJsonSchemaTypeSpecification());
    rendering.set(ANNOTATIONS, renderInstanceAnnotationsSpecification());

    return rendering;
  }


  /** Optional platform metadata; exactly one value shape must match each named annotation. */
  private static ObjectNode renderInstanceAnnotationsSpecification() {
    ObjectNode schema = MAPPER.createObjectNode().put("type", "object");
    var alternatives = schema.putObject("patternProperties").putObject("^.+$").putArray("oneOf");
    ObjectNode iri = alternatives.addObject().put("type", "object");
    iri.putObject("properties").set("@id", renderUriJsonSchemaTypeSpecification());
    iri.put("additionalProperties", false);
    ObjectNode literal = alternatives.addObject().put("type", "object");
    literal.putObject("properties").putObject("@value").putArray("type")
        .add("string").add("number").add("boolean").add("null");
    literal.put("additionalProperties", false);
    schema.put("additionalProperties", false);
    return schema;
  }

  public static ObjectNode renderElementSchemaArtifactPropertiesJsonSchemaSpecification(
      ElementSchemaArtifact elementSchemaArtifact) {
    ObjectNode rendering = MAPPER.createObjectNode();

    rendering.put(JSON_LD_CONTEXT,
        renderElementSchemaArtifactContextPropertiesJsonSchemaSpecification(elementSchemaArtifact));
    // As a template types its own instance's @id. An occurrence of this element has no identity until
    // the instance is uploaded, and null is what a document carries meanwhile; typed as a bare string,
    // the template refused a draft the server itself would fill. The meta-schema accepts either form,
    // so an element stored before this validates exactly as it did.
    rendering.put(JSON_LD_ID, renderUriOrNullJsonSchemaTypeSpecification());

    if (elementSchemaArtifact.instanceJsonLdTypes().isEmpty()) {
      rendering.put(JSON_LD_TYPE, renderUriOrUriArrayJsonSchemaTypeSpecification(1, true));
    } else {
      var instanceJsonLdTypes = elementSchemaArtifact.instanceJsonLdTypes();
      rendering.put(JSON_LD_TYPE, renderUriOrUriArrayJsonSchemaTypeEnumSpecification(1, true, instanceJsonLdTypes));
    }

    rendering.set(ANNOTATIONS, renderInstanceAnnotationsSpecification());
    return rendering;
  }


  public static ObjectNode renderTemplateSchemaArtifactContextPropertiesJsonSchemaSpecification(
      TemplateSchemaArtifact templateSchemaArtifact) {
    ObjectNode rendering = MAPPER.createObjectNode();

    rendering.put(JSON_SCHEMA_TYPE, JSON_SCHEMA_OBJECT);

    rendering.put(JSON_SCHEMA_PROPERTIES, MAPPER.createObjectNode());

    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).putObject(ANNOTATIONS)
        .put("type", "string").putArray("enum").add("@nest");
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).put(RDFS, renderJsonSchemaTypeUriEnumSpecification(RDFS_IRI));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).put(XSD, renderJsonSchemaTypeUriEnumSpecification(XSD_IRI));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).put(PAV, renderJsonSchemaTypeUriEnumSpecification(PAV_IRI));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(SCHEMA, renderJsonSchemaTypeUriEnumSpecification(SCHEMA_IRI));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).put(OSLC, renderJsonSchemaTypeUriEnumSpecification(OSLC_IRI));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).put(SKOS, renderJsonSchemaTypeUriEnumSpecification(SKOS_IRI));

    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(RDFS_LABEL, renderJsonSchemaJsonLdDatatypeSpecification("xsd:string"));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(SCHEMA_IS_BASED_ON, renderJsonSchemaJsonLdDatatypeSpecification(JSON_LD_ID));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(SCHEMA_ORG_NAME, renderJsonSchemaJsonLdDatatypeSpecification("xsd:string"));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(SCHEMA_ORG_DESCRIPTION, renderJsonSchemaJsonLdDatatypeSpecification("xsd:string"));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(PAV_DERIVED_FROM, renderJsonSchemaJsonLdDatatypeSpecification(JSON_LD_ID));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(PAV_CREATED_ON, renderJsonSchemaJsonLdDatatypeSpecification("xsd:dateTime"));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(PAV_CREATED_BY, renderJsonSchemaJsonLdDatatypeSpecification(JSON_LD_ID));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(PAV_LAST_UPDATED_ON, renderJsonSchemaJsonLdDatatypeSpecification("xsd:dateTime"));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(OSLC_MODIFIED_BY, renderJsonSchemaJsonLdDatatypeSpecification(JSON_LD_ID));
    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
        .put(SKOS_NOTATION, renderJsonSchemaJsonLdDatatypeSpecification("xsd:string"));

    for (var entry : declaredChildPropertyUris(templateSchemaArtifact).entrySet()) {
      String childKey = entry.getKey();
      URI propertyUri = entry.getValue();
      rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
          .put(childKey, renderChildPropertyMapping(childKey, propertyUri, true));
    }

    rendering.put(JSON_SCHEMA_REQUIRED, MAPPER.createArrayNode());
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(XSD);
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(PAV);
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(SCHEMA);
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(OSLC);
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(SCHEMA_IS_BASED_ON);
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(SCHEMA_ORG_NAME);
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(SCHEMA_ORG_DESCRIPTION);
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(PAV_CREATED_ON);
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(PAV_CREATED_BY);
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(PAV_LAST_UPDATED_ON);
    rendering.withArray(JSON_SCHEMA_REQUIRED).add(OSLC_MODIFIED_BY);

    for (String childKey : templateSchemaArtifact.getChildPropertyUris().keySet()) {
      if (!java.util.stream.StreamSupport.stream(rendering.withArray(JSON_SCHEMA_REQUIRED).spliterator(), false)
          .anyMatch(value -> childKey.equals(value.asText())))
        rendering.withArray(JSON_SCHEMA_REQUIRED).add(childKey);
    }

    if (templateSchemaArtifact.hasAttributeValueField()) {
      rendering.put(JSON_SCHEMA_ADDITIONAL_PROPERTIES,
          renderAdditionalPropertiesForAttributeValueFieldContextPropertiesJsonSchemaSpecification());
    } else {
      rendering.put(JSON_SCHEMA_ADDITIONAL_PROPERTIES, false);
    }

    return rendering;
  }


  public static ObjectNode renderElementSchemaArtifactContextPropertiesJsonSchemaSpecification(
      ElementSchemaArtifact elementSchemaArtifact) {
    ObjectNode rendering = MAPPER.createObjectNode();

    rendering.put(JSON_SCHEMA_TYPE, JSON_SCHEMA_OBJECT);

    rendering.put(JSON_SCHEMA_PROPERTIES, MAPPER.createObjectNode());

    rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).putObject(ANNOTATIONS)
        .put("type", "string").putArray("enum").add("@nest");
    for (var entry : declaredChildPropertyUris(elementSchemaArtifact).entrySet()) {
      String childKey = entry.getKey();
      URI propertyUri = entry.getValue();
      rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
          .put(childKey, renderChildPropertyMapping(childKey, propertyUri, false));
    }

    if (!elementSchemaArtifact.getChildPropertyUris().isEmpty()) {
      rendering.put(JSON_SCHEMA_REQUIRED, MAPPER.createArrayNode());
      for (String childKey : elementSchemaArtifact.getChildPropertyUris().keySet()) {
        rendering.withArray(JSON_SCHEMA_REQUIRED).add(childKey);
      }
    }

    if (elementSchemaArtifact.hasAttributeValueField()) {
      rendering.put(JSON_SCHEMA_ADDITIONAL_PROPERTIES,
          renderAdditionalPropertiesForAttributeValueFieldContextPropertiesJsonSchemaSpecification());
    } else {
      rendering.put(JSON_SCHEMA_ADDITIONAL_PROPERTIES, false);
    }

    return rendering;
  }

}
