package org.metadatacenter.artifacts.model.renderer;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;
import org.metadatacenter.artifacts.model.core.AnnotationValue;
import org.metadatacenter.artifacts.model.core.Annotations;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.IriAnnotationValue;
import org.metadatacenter.artifacts.model.core.IriFieldInstance;
import org.metadatacenter.artifacts.model.core.JsonLdArtifact;
import org.metadatacenter.artifacts.model.core.LiteralAnnotationValue;
import org.metadatacenter.artifacts.model.core.LiteralFieldInstance;
import org.metadatacenter.artifacts.model.core.MonitoredArtifact;
import org.metadatacenter.artifacts.model.core.ParentInstanceArtifact;
import org.metadatacenter.artifacts.model.core.SchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.tools.InstanceInflater;
import org.metadatacenter.model.ModelNodeNames;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.metadatacenter.model.ModelNodeNames.ANNOTATIONS;
import static org.metadatacenter.model.ModelNodeNames.BIBO_STATUS;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_CONTEXT;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_ID;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_LANGUAGE;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_TYPE;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_VALUE;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_ADDITIONAL_PROPERTIES;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_DESCRIPTION;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_OBJECT;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_PROPERTIES;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_REQUIRED;
import static org.metadatacenter.model.ModelNodeNames.TEMPLATE_SCHEMA_ARTIFACT_JSON_SCHEMA_REQUIRED;
import static org.metadatacenter.model.ModelNodeNames.ELEMENT_SCHEMA_ARTIFACT_JSON_SCHEMA_REQUIRED;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_SCHEMA;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_SCHEMA_IRI;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_STRING;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_TITLE;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_TYPE;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_MAX_ITEMS;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_MIN_ITEMS;
import static org.metadatacenter.model.ModelNodeNames.OSLC_MODIFIED_BY;
import static org.metadatacenter.model.ModelNodeNames.PAV_CREATED_BY;
import static org.metadatacenter.model.ModelNodeNames.PAV_CREATED_ON;
import static org.metadatacenter.model.ModelNodeNames.PAV_DERIVED_FROM;
import static org.metadatacenter.model.ModelNodeNames.PAV_LAST_UPDATED_ON;
import static org.metadatacenter.model.ModelNodeNames.PAV_PREVIOUS_VERSION;
import static org.metadatacenter.model.ModelNodeNames.PAV_VERSION;
import static org.metadatacenter.model.ModelNodeNames.RDFS_LABEL;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_IS_BASED_ON;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_DESCRIPTION;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_IDENTIFIER;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_NAME;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_SCHEMA_VERSION;
import static org.metadatacenter.model.ModelNodeNames.SKOS_ALTLABEL;
import static org.metadatacenter.model.ModelNodeNames.SKOS_NOTATION;
import static org.metadatacenter.model.ModelNodeNames.SKOS_PREFLABEL;
import static org.metadatacenter.model.ModelNodeNames.UI;
import static org.metadatacenter.model.ModelNodeNames.UI_SIZE;
import static org.metadatacenter.model.ModelNodeNames.UI_HEIGHT;
import static org.metadatacenter.model.ModelNodeNames.UI_WIDTH;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_MULTIPLE_CHOICE;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_RECOMMENDED_VALUE;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS_REQUIRED_VALUE;

import static org.metadatacenter.artifacts.model.renderer.JsonLdContextRenderers.*;
import static org.metadatacenter.artifacts.model.renderer.JsonSchemaArtifactPropertyRenderers.*;
import static org.metadatacenter.artifacts.model.renderer.JsonSchemaSpecRenderers.*;

public class JsonArtifactRenderer implements ArtifactRenderer<ObjectNode> {
  static final ObjectMapper MAPPER = new ObjectMapper()
    .registerModule(new Jdk8Module())
    .setSerializationInclusion(JsonInclude.Include.NON_ABSENT);

  static final Version MODEL_VERSION = Version.fromString(ModelNodeNames.MODEL_VERSION);
  static final URI JSON_SCHEMA_SCHEMA_URI = URI.create(JSON_SCHEMA_SCHEMA_IRI);

  public JsonArtifactRenderer() {
  }

  /**
   * Generate a JSON Schema specification for a template schema artifact
   * <p></p>
   * An example template schema artifact specification could look as follows:
   * <pre>
   * {
   *   "$schema": "http://json-schema.org/draft-04/schema#",
   *   "type": "object",
   *   "title": "Study template schema", "description": "Study template schema generated by the CEDAR Artifact Library",
   *   "schema:name": "Study", "schema:description": "Study template",
   *   "schema:schemaVersion": "1.6.0", "schema:identifier": "id1212132",
   *   "pav:version": "0.0.1", "bibo:status": "bibo:draft",
   *   "pav:previousVersion": "https://repo.metadatacenter.org/templates/54343",
   *   "pav:derivedFrom": "https://repo.metadatacenter.org/templates/232323",
   *   "@id": "https://repo.metadatacenter.org/templates/474378",
   *   "pav:createdOn": "2023-07-28T11:10:41-07:00", "pav:createdBy": "https://metadatacenter.org/users/656433",
   *   "pav:lastUpdatedOn": "2023-07-28T11:10:41-07:00", "oslc:modifiedBy": "https://metadatacenter.org/users/524332",
   *   "@context": { ... },
   *   "properties": { ... },
   *   "required": [ "@context", "@id",
   *                 "schema:isBasedOn", "schema:name", "schema:description",
   *                 "pav:createdOn", "pav:createdBy", "pav:lastUpdatedOn", "oslc:modifiedBy",
   *                 "Child Name 1", ... "Child Name n"],
   *   "additionalProperties": false,
   *   "_ui": { ... }
   *  }
   * </pre>
   */
  public ObjectNode renderTemplateSchemaArtifact(TemplateSchemaArtifact templateSchemaArtifact) {
    ObjectNode rendering = renderJsonLdArtifact(templateSchemaArtifact);

    rendering.set(JSON_LD_CONTEXT, renderParentSchemaArtifactContextJsonLdSpecification(templateSchemaArtifact));

    rendering.put(JSON_SCHEMA_TYPE, JSON_SCHEMA_OBJECT);
    addCoreJsonSchemaRendering(templateSchemaArtifact, rendering);
    rendering.put(UI, MAPPER.valueToTree(templateSchemaArtifact.templateUi()));

    rendering.put(JSON_SCHEMA_PROPERTIES,
        renderTemplateSchemaArtifactPropertiesJsonSchemaSpecification(templateSchemaArtifact));

    rendering.put(JSON_SCHEMA_REQUIRED, MAPPER.createArrayNode());
    for (String requiredKey : TEMPLATE_SCHEMA_ARTIFACT_JSON_SCHEMA_REQUIRED) {
      rendering.withArray(JSON_SCHEMA_REQUIRED).add(requiredKey);
    }

    for (String childKey : templateSchemaArtifact.getNonStaticNonAttributeValueChildKeys()) {
      rendering.withArray(JSON_SCHEMA_REQUIRED).add(childKey);
    }

    if (templateSchemaArtifact.hasAttributeValueField()) {
      rendering.put(JSON_SCHEMA_ADDITIONAL_PROPERTIES,
          renderAdditionalPropertiesForAttributeValueFieldJsonSchemaSpecification());
    } else {
      rendering.put(JSON_SCHEMA_ADDITIONAL_PROPERTIES, false);
    }

    if (templateSchemaArtifact.annotations().isPresent()) {
      rendering.put(ANNOTATIONS, renderAnnotations(templateSchemaArtifact.annotations().get()));
    }

    // TODO Think about moving this to renderParentSchemaArtifactPropertiesJsonSchemaSpecification above
    for (String childKey : templateSchemaArtifact.templateUi().order()) {
      if (templateSchemaArtifact.isField(childKey)) {
        FieldSchemaArtifact childFieldSchemaArtifact = templateSchemaArtifact.getFieldSchemaArtifact(childKey);

        if (childFieldSchemaArtifact.isMultiple() && !childFieldSchemaArtifact.isAttributeValue()) {
          rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).put(childKey, renderJsonSchemaArrayWrapperSpecification(
              renderFieldSchemaArtifact(childFieldSchemaArtifact.name(), childFieldSchemaArtifact),
              childFieldSchemaArtifact.startingOccurrences(), childFieldSchemaArtifact.maxItems()));
        } else {
          rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
              .put(childKey, renderFieldSchemaArtifact(childFieldSchemaArtifact.name(), childFieldSchemaArtifact));
        }

      } else if (templateSchemaArtifact.isElement(childKey)) {
        ElementSchemaArtifact childElementSchemaArtifact = templateSchemaArtifact.getElementSchemaArtifact(childKey);

        if (childElementSchemaArtifact.isMultiple()) {
          rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).put(childKey,
              renderJsonSchemaArrayWrapperSpecification(renderElementSchemaArtifact(childElementSchemaArtifact),
                  childElementSchemaArtifact.startingOccurrences(), childElementSchemaArtifact.maxItems()));
        } else {
          rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
              .put(childKey, renderElementSchemaArtifact(childElementSchemaArtifact));
        }

      } // TODO Use typesafe switch on ChildSchemaArtifact when available
    }

    addCoreSchemaOrgRendering(templateSchemaArtifact, rendering);
    addProvenanceRendering(templateSchemaArtifact, rendering);
    addVersionRendering(templateSchemaArtifact, rendering);
    rendering.put(SCHEMA_ORG_SCHEMA_VERSION, MODEL_VERSION.toString());

    if (templateSchemaArtifact.identifier().isPresent()) {
      String identifier = templateSchemaArtifact.identifier().get();
      if (!identifier.isEmpty()) {
        rendering.put(SCHEMA_ORG_IDENTIFIER, identifier);
      }
    }

    rendering.put(JSON_SCHEMA_SCHEMA, renderUri(JSON_SCHEMA_SCHEMA_URI));

    addSchemaExtensions(templateSchemaArtifact, rendering);
    return rendering;
  }

  /**
   * Generate a JSON Schema specification for an element schema artifact
   * <p></p>
   * An example JSON Schema artifact specification could look as follows:
   * <pre>
   * {
   *   "$schema": "http://json-schema.org/draft-04/schema#",
   *   "type": "object",
   *   "title": "Address element schema", "description: "Address element schema generated by the CEDAR Template Editor 2.6.19",
   *   "schema:name": "Address", "schema:description": "Address element",
   *   "schema:schemaVersion": "1.6.0", "schema:identifier": "id999434",
   *   "pav:version": "0.0.1", "bibo:status": "bibo:draft",
   *   "pav:previousVersion": "https://repo.metadatacenter.org/template-elements/54343",
   *   "pav:derivedFrom": "https://repo.metadatacenter.org/template-elements/232323",
   *   "@type": "https://schema.metadatacenter.org/core/TemplateElement",
   *   "@id": "https://repo.metadatacenter.org/templates-elements/474378",
   *   "pav:createdOn": "2023-07-28T11:10:41-07:00", "pav:createdBy": "https://metadatacenter.org/users/656433",
   *   "pav:lastUpdatedOn": "2023-07-28T11:10:41-07:00", "oslc:modifiedBy": "https://metadatacenter.org/users/524332",
   *   "@context": { ... },
   *   "properties": { ... },
   *   "required": [ "@context", "@id", "Child Name 1", ... "Child Name n"],
   *   "additionalProperties": false,
   *   "_ui": { ... }
   *  }
   * </pre>
   */
  public ObjectNode renderElementSchemaArtifact(String elementKey, ElementSchemaArtifact elementSchemaArtifact) {
    ObjectNode rendering = renderJsonLdArtifact(elementSchemaArtifact);

    rendering.put(JSON_LD_CONTEXT, renderParentSchemaArtifactContextJsonLdSpecification(elementSchemaArtifact));

    rendering.put(JSON_SCHEMA_TYPE, JSON_SCHEMA_OBJECT);
    addCoreJsonSchemaRendering(elementSchemaArtifact, rendering);

    rendering.put(UI, MAPPER.valueToTree(elementSchemaArtifact.elementUi()));

    rendering.put(JSON_SCHEMA_PROPERTIES,
        renderElementSchemaArtifactPropertiesJsonSchemaSpecification(elementSchemaArtifact));

    rendering.put(JSON_SCHEMA_REQUIRED, MAPPER.createArrayNode());
    for (String requiredKey : ELEMENT_SCHEMA_ARTIFACT_JSON_SCHEMA_REQUIRED) {
      rendering.withArray(JSON_SCHEMA_REQUIRED).add(requiredKey);
    }

    for (String childKey : elementSchemaArtifact.getNonStaticNonAttributeValueChildKeys()) {
      rendering.withArray(JSON_SCHEMA_REQUIRED).add(childKey);
    }

    if (elementSchemaArtifact.annotations().isPresent()) {
      rendering.put(ANNOTATIONS, renderAnnotations(elementSchemaArtifact.annotations().get()));
    }

    for (String childKey : elementSchemaArtifact.elementUi().order()) {
      if (elementSchemaArtifact.isField(childKey)) {
        FieldSchemaArtifact childFieldSchemaArtifact = elementSchemaArtifact.getFieldSchemaArtifact(childKey);

        if (childFieldSchemaArtifact.isMultiple() && !childFieldSchemaArtifact.isAttributeValue()) {
          rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).put(childKey, renderJsonSchemaArrayWrapperSpecification(
              renderFieldSchemaArtifact(childFieldSchemaArtifact.name(), childFieldSchemaArtifact),
              childFieldSchemaArtifact.startingOccurrences(), childFieldSchemaArtifact.maxItems()));
        } else {
          rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
              .put(childKey, renderFieldSchemaArtifact(childFieldSchemaArtifact.name(), childFieldSchemaArtifact));
        }

      } else if (elementSchemaArtifact.isElement(childKey)) {
        ElementSchemaArtifact childElementSchemaArtifact = elementSchemaArtifact.getElementSchemaArtifact(childKey);

        if (childElementSchemaArtifact.isMultiple()) {
          rendering.withObject("/" + JSON_SCHEMA_PROPERTIES).put(childKey,
              renderJsonSchemaArrayWrapperSpecification(renderElementSchemaArtifact(childElementSchemaArtifact),
                  childElementSchemaArtifact.startingOccurrences(), childElementSchemaArtifact.maxItems()));
        } else {
          rendering.withObject("/" + JSON_SCHEMA_PROPERTIES)
              .put(childKey, renderElementSchemaArtifact(childElementSchemaArtifact));
        }

      }  // TODO Use typesafe switch on ChildSchemaArtifact when available
    }

    addCoreSchemaOrgRendering(elementSchemaArtifact, rendering);
    addProvenanceRendering(elementSchemaArtifact, rendering);

    if (elementSchemaArtifact.preferredLabel().isPresent()) {
      rendering.put(SKOS_PREFLABEL, elementSchemaArtifact.preferredLabel().get());
    }

    if (!elementSchemaArtifact.alternateLabels().isEmpty()) {
      rendering.put(SKOS_ALTLABEL, MAPPER.createArrayNode());
      for (String alternateLabel : elementSchemaArtifact.alternateLabels()) {
        rendering.withArray(SKOS_ALTLABEL).add(alternateLabel);
      }
    }

    addVersionRendering(elementSchemaArtifact, rendering);

    rendering.put(SCHEMA_ORG_SCHEMA_VERSION, MODEL_VERSION.toString());

    if (elementSchemaArtifact.hasAttributeValueField()) {
      rendering.put(JSON_SCHEMA_ADDITIONAL_PROPERTIES,
          renderAdditionalPropertiesForAttributeValueFieldJsonSchemaSpecification());
    } else {
      rendering.put(JSON_SCHEMA_ADDITIONAL_PROPERTIES, false);
    }

    if (elementSchemaArtifact.identifier().isPresent()) {
      String identifier = elementSchemaArtifact.identifier().get();
      if (!identifier.isEmpty()) {
        rendering.put(SCHEMA_ORG_IDENTIFIER, identifier);
      }
    }

    rendering.put(JSON_SCHEMA_SCHEMA, renderUri(JSON_SCHEMA_SCHEMA_URI));

    addSchemaExtensions(elementSchemaArtifact, rendering);
    return rendering;
  }

  /**
   * Generate a JSON Schema specification for a field schema artifact
   * <p></p>
   * An example JSON Schema field artifact could look as follows:
   * <pre>
   * {
   *   "$schema": "http://json-schema.org/draft-04/schema#",
   *   "type": "object",
   *   "title": "Disease field schema", "description": "Disease field schema generated by the CEDAR Template Editor 2.6.19",
   *   "schema:name": "Disease", "schema:description": "Please enter a disease",
   *   "schema:schemaVersion": "1.6.0", "schema:identifier": "id5666",
   *   "pav:version": "0.0.1", "bibo:status": "bibo:draft",
   *   "pav:previousVersion": "https://repo.metadatacenter.org/templates/435454",
   *   "pav:derivedFrom": "https://repo.metadatacenter.org/templates/893443",
   *   "@type": "https://schema.metadatacenter.org/core/Template",
   *   "@id": "https://repo.metadatacenter.org/templates/127666",
   *   "pav:createdOn": "2023-07-28T11:10:41-07:00", "pav:createdBy": "https://metadatacenter.org/users/656433",
   *   "pav:lastUpdatedOn": "2023-07-28T11:10:41-07:00", "oslc:modifiedBy": "https://metadatacenter.org/users/524332",
   *   "@context": { ... },
   *   "properties": { ... },
   *   "required": [ "@id" ],
   *   "additionalProperties": false,
   *   "skos:prefLabel": "Condition", "skos:altLabel": [ "Problem", "Illness" ],
   *   "_valueConstraints": { ... },
   *   "_ui": { ... }
   *  }
   * </pre>
   */
  /**
   * A field written on its own. Whether a field is required or recommended, and whether and how
   * often it repeats, is a parent's to say, so a field written on its own states none of them. The
   * meta-schema requires every field to state requiredValue, which is false here. It writes an
   * attribute-value field as an array of its attribute names, which must state a minimum, and that
   * array has none but the minimum of zero the form requires.
   */
  @Override public ObjectNode renderFieldSchemaArtifact(FieldSchemaArtifact fieldSchemaArtifact) {
    ObjectNode rendering = renderFieldSchemaArtifact(fieldSchemaArtifact.name(), fieldSchemaArtifact);
    if (fieldSchemaArtifact.isAttributeValue()) {
      rendering.put(JSON_SCHEMA_MIN_ITEMS, 0);
      rendering.remove(JSON_SCHEMA_MAX_ITEMS);
    }
    if (rendering.get(VALUE_CONSTRAINTS) instanceof ObjectNode valueConstraints) {
      if (valueConstraints.has(VALUE_CONSTRAINTS_REQUIRED_VALUE))
        valueConstraints.put(VALUE_CONSTRAINTS_REQUIRED_VALUE, false);
      valueConstraints.remove(VALUE_CONSTRAINTS_RECOMMENDED_VALUE);
    }
    return rendering;
  }

  public ObjectNode renderFieldSchemaArtifact(String fieldKey, FieldSchemaArtifact fieldSchemaArtifact) {
    ObjectNode rendering = renderJsonLdArtifact(fieldSchemaArtifact);

    if (fieldSchemaArtifact.isStatic()) {
      rendering.put(JSON_LD_CONTEXT,
          renderStaticFieldSchemaArtifactContextPrefixesJsonLdSpecification(fieldSchemaArtifact));
    } else {
      rendering.put(JSON_LD_CONTEXT, renderFieldSchemaArtifactContextPrefixesJsonLdSpecification(fieldSchemaArtifact));
    }

    if (fieldSchemaArtifact.isAttributeValue()) {
      rendering.put(JSON_SCHEMA_TYPE, JSON_SCHEMA_STRING);
    } else {
      rendering.put(JSON_SCHEMA_TYPE, JSON_SCHEMA_OBJECT);
    }

    addCoreJsonSchemaRendering(fieldSchemaArtifact, rendering);

    rendering.put(UI, MAPPER.valueToTree(fieldSchemaArtifact.fieldUi()));

    // The model holds a static field's dimensions flat, but the canonical wire form nests
    // them as _ui._size {width, height} — the shape the CEDAR meta-schema requires (the
    // flat keys are rejected by its additionalProperties: false).
    ObjectNode fieldUiNode = (ObjectNode) rendering.get(UI);
    JsonNode uiWidth = fieldUiNode.remove(UI_WIDTH);
    JsonNode uiHeight = fieldUiNode.remove(UI_HEIGHT);
    if (uiWidth != null || uiHeight != null) {
      ObjectNode sizeNode = MAPPER.createObjectNode();
      if (uiWidth != null)
        sizeNode.set(UI_WIDTH, uiWidth);
      if (uiHeight != null)
        sizeNode.set(UI_HEIGHT, uiHeight);
      fieldUiNode.set(UI_SIZE, sizeNode);
    }

    // Static fields or attribute-value field have no value constraints field or JSON Schema properties specification
    if (!(fieldSchemaArtifact.isStatic() || fieldSchemaArtifact.isAttributeValue())) {

      if (fieldSchemaArtifact.valueConstraints().isPresent()) {
        ValueConstraints valueConstraints = fieldSchemaArtifact.valueConstraints().get();
        ObjectNode valueConstraintRendering = MAPPER.valueToTree(valueConstraints);

        // We render multiple choice for list, checkbox and radio fields only (even if false)
        if (fieldSchemaArtifact.fieldUi().isCheckbox()) {
          valueConstraintRendering.put(VALUE_CONSTRAINTS_MULTIPLE_CHOICE, true);
        } else if (fieldSchemaArtifact.fieldUi().isRadio()) {
          valueConstraintRendering.put(VALUE_CONSTRAINTS_MULTIPLE_CHOICE, false);
        } else if (fieldSchemaArtifact.fieldUi().isList()) {
          valueConstraintRendering.put(VALUE_CONSTRAINTS_MULTIPLE_CHOICE, valueConstraints.multipleChoice());
        } else {
          valueConstraintRendering.remove(VALUE_CONSTRAINTS_MULTIPLE_CHOICE); // Remove if present
        }

        rendering.put(VALUE_CONSTRAINTS, valueConstraintRendering);
      }

      if (fieldSchemaArtifact.hasIRIValue()) {
        rendering.put(JSON_SCHEMA_PROPERTIES, renderIRIFieldArtifactPropertiesJsonSchemaSpecification());
      } else {
        rendering.put(JSON_SCHEMA_PROPERTIES, renderLiteralFieldArtifactPropertiesJsonSchemaSpecification());
        rendering.put(JSON_SCHEMA_REQUIRED, MAPPER.createArrayNode());
        rendering.withArray(JSON_SCHEMA_REQUIRED).add(JSON_LD_VALUE);

        if (fieldSchemaArtifact.fieldUi().isTemporal() || fieldSchemaArtifact.fieldUi().isNumeric()) {
          rendering.withArray(JSON_SCHEMA_REQUIRED).add(JSON_LD_TYPE);
        }
      }
    }

    addCoreSchemaOrgRendering(fieldSchemaArtifact, rendering);
    addProvenanceRendering(fieldSchemaArtifact, rendering);

    if (fieldSchemaArtifact.preferredLabel().isPresent()) {
      rendering.put(SKOS_PREFLABEL, fieldSchemaArtifact.preferredLabel().get());
    }

    if (!fieldSchemaArtifact.alternateLabels().isEmpty()) {
      rendering.put(SKOS_ALTLABEL, MAPPER.createArrayNode());
      for (String alternateLabel : fieldSchemaArtifact.alternateLabels()) {
        rendering.withArray(SKOS_ALTLABEL).add(alternateLabel);
      }
    }

    addVersionRendering(fieldSchemaArtifact, rendering);
    rendering.put(SCHEMA_ORG_SCHEMA_VERSION, MODEL_VERSION.toString());

    rendering.put(JSON_SCHEMA_ADDITIONAL_PROPERTIES, false);

    if (fieldSchemaArtifact.identifier().isPresent()) {
      String identifier = fieldSchemaArtifact.identifier().get();
      if (!identifier.isEmpty()) {
        rendering.put(SCHEMA_ORG_IDENTIFIER, identifier);
      }
    }

    rendering.put(JSON_SCHEMA_SCHEMA, renderUri(JSON_SCHEMA_SCHEMA_URI));

    if (fieldSchemaArtifact.annotations().isPresent()) {
      rendering.put(ANNOTATIONS, renderAnnotations(fieldSchemaArtifact.annotations().get()));
    }

    addSchemaExtensions(fieldSchemaArtifact, rendering);
    // An attribute-value field is a list by nature, so it is always wrapped; the bounds are the
    // model's, as for any other repeated child. Writing a fixed 0 and no maximum lost the ones an
    // author stated.
    if (fieldSchemaArtifact.isAttributeValue()) {
      return renderJsonSchemaArrayWrapperSpecification(rendering, fieldSchemaArtifact.startingOccurrences(),
          fieldSchemaArtifact.maxItems());
    } else {
      return rendering;
    }
  }

  /**
   * Generate a template instance artifact
   * <p></p>
   * An example template instance artifact could look as follows:
   * <pre>
   *   {
   *   "@context": {
   *     "xsd": "http://www.w3.org/2001/XMLSchema#",
   *     "pav": "http://purl.org/pav/",
   *     "schema": "http://schema.org/",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "skos": "http://www.w3.org/2004/02/skos/core#",
   *     "schema:name": {"@type": "xsd:string" },
   *     "schema:description": { "@type": "xsd:string" },
   *     "pav:derivedFrom": { "@type": "@id" },
   *     "pav:createdOn": { "@type": "xsd:dateTime" },
   *     "pav:createdBy": { "@type": "@id" },
   *     "pav:lastUpdatedOn": { "@type": "xsd:dateTime" },
   *     "oslc:modifiedBy": { "@type": "@id" },
   *     "schema:isBasedOn": { "@type": "@id" },
   *     "rdfs:label": { "@type": "xsd:string" },
   *     "skos:notation": { "@type": "xsd:string" }
   *   },
   *   "@id": "https://repo.metadatacenter.org/template-instances/66776767"
   *   "schema:isBasedOn": "https://repo.metadatacenter.org/templates/5454545",
   *   "schema:name": "Study metadata", "schema:description": "",
   *   "pav:createdOn": "2023-08-01T11:03:05-07:00",
   *   "pav:createdBy": "https://metadatacenter.org/users/344343",
   *   "pav:lastUpdatedOn": "2023-08-01T11:03:05-07:00",
   *   "oslc:modifiedBy": "https://metadatacenter.org/users/5666565"
   * }
   * </pre>
   */
  public ObjectNode renderTemplateInstanceArtifact(TemplateInstanceArtifact templateInstanceArtifact) {
    ObjectNode rendering = renderParentInstanceArtifact(templateInstanceArtifact);

    rendering.put(JSON_LD_CONTEXT, renderTemplateInstanceArtifactContextJsonLdSpecification());

    if (templateInstanceArtifact.annotations().isPresent()) {
      rendering.put(ANNOTATIONS, renderAnnotations(templateInstanceArtifact.annotations().get()));
    }

    // Emit the @context child property mappings the instance carries, and only those. An instance
    // read from the YAML exchange form carries none — that form leaves them out, because they are
    // the template's to supply, and the overload that takes the template puts them back from it.
    // Deriving one from the child's name instead produced an IRI that is not the one the template
    // pins its context entry to, so an instance rendered that way failed against its own template
    // where it was required, and carried a fabricated mapping where it was not.
    if (!templateInstanceArtifact.jsonLdContext().isEmpty()) {
      for (var propertyMapping : templateInstanceArtifact.jsonLdContext().entrySet())
        rendering.withObject("/" + JSON_LD_CONTEXT)
          .put(propertyMapping.getKey(), renderUri(propertyMapping.getValue()));
    }

    rendering.put(SCHEMA_IS_BASED_ON, renderUri(templateInstanceArtifact.isBasedOn()));

    if (templateInstanceArtifact.jsonLdId().isPresent()) {
      rendering.put(JSON_LD_ID, renderUri(templateInstanceArtifact.jsonLdId().get()));
    } else {
      rendering.putNull(JSON_LD_ID);
    }

    if (templateInstanceArtifact.name().isPresent()) {
      rendering.put(SCHEMA_ORG_NAME, templateInstanceArtifact.name().get());
    }

    if (templateInstanceArtifact.createdOn().isPresent()) {
      rendering.put(PAV_CREATED_ON, renderOffsetDateTime(templateInstanceArtifact.createdOn().get()));
    } else {
      rendering.putNull(PAV_CREATED_ON);
    }

    if (templateInstanceArtifact.createdBy().isPresent()) {
      rendering.put(PAV_CREATED_BY, renderUri(templateInstanceArtifact.createdBy().get()));
    } else {
      rendering.putNull(PAV_CREATED_BY);
    }

    if (templateInstanceArtifact.lastUpdatedOn().isPresent()) {
      rendering.put(PAV_LAST_UPDATED_ON, renderOffsetDateTime(templateInstanceArtifact.lastUpdatedOn().get()));
    } else {
      rendering.putNull(PAV_LAST_UPDATED_ON);
    }

    if (templateInstanceArtifact.modifiedBy().isPresent()) {
      rendering.put(OSLC_MODIFIED_BY, renderUri(templateInstanceArtifact.modifiedBy().get()));
    } else {
      rendering.putNull(OSLC_MODIFIED_BY);
    }

    templateInstanceArtifact.derivedFrom().ifPresent(uri -> rendering.put(PAV_DERIVED_FROM, renderUri(uri)));

    return rendering;
  }

  /**
   * Generate a template instance artifact completed against its template.
   * <p></p>
   * A JSON instance carries an entry for every field and element its template defines, unset ones
   * included, because the template's JSON Schema marks each of those properties required. The model
   * has no such rule. An instance read from YAML omits every unset field, and an instance built in
   * code may omit them too. {@link #renderTemplateInstanceArtifact(TemplateInstanceArtifact)} renders
   * whatever the instance carries, so such an instance comes out as JSON its own template rejects.
   * Only the template says which entries are missing.
   * <p></p>
   * This method first completes the instance against the template with
   * {@link InstanceInflater#inflate}, then renders it. Completion adds an empty entry for each missing
   * child, fills a repeated child to the lower bound the template states, restores the child property
   * mappings in {@code @context}, and orders the children as the template orders them. It changes no
   * value the instance already carries.
   *
   * @param templateSchemaArtifact the template the instance is based on
   * @param templateInstanceArtifact the instance, whether complete or sparse
   * @throws IllegalArgumentException if the instance and the template disagree about a child, for
   *     example when the instance holds a list where the template declares a single field
   */
  public ObjectNode renderTemplateInstanceArtifact(TemplateSchemaArtifact templateSchemaArtifact,
    TemplateInstanceArtifact templateInstanceArtifact) {
    return renderTemplateInstanceArtifact(InstanceInflater.inflate(templateSchemaArtifact, templateInstanceArtifact));
  }

  public ObjectNode renderElementInstanceArtifact(ElementInstanceArtifact elementInstanceArtifact) {
    ObjectNode rendering = renderParentInstanceArtifact(elementInstanceArtifact);

    if (!elementInstanceArtifact.jsonLdContext().isEmpty()) {
      rendering.put(JSON_LD_CONTEXT, MAPPER.createObjectNode());
      for (var propertyMapping : elementInstanceArtifact.jsonLdContext().entrySet())
        rendering.withObject("/" + JSON_LD_CONTEXT)
          .put(propertyMapping.getKey(), renderUri(propertyMapping.getValue()));
    } else {
      // No carried context: the YAML exchange form leaves the child property mappings out, and they
      // are the schema's to supply, through the overload that takes it, rather than this renderer's
      // to invent. The @context is still what classifies a nested object as an element instance on
      // read (a field value carries none), so it is emitted, empty — an all-empty element instance
      // must stay an element across the JSON round trip.
      rendering.put(JSON_LD_CONTEXT, MAPPER.createObjectNode());
    }

    if (elementInstanceArtifact.createdOn().isPresent()) {
      rendering.put(PAV_CREATED_ON, renderOffsetDateTime(elementInstanceArtifact.createdOn().get()));
    }

    if (elementInstanceArtifact.createdBy().isPresent()) {
      rendering.put(PAV_CREATED_BY, renderUri(elementInstanceArtifact.createdBy().get()));
    }

    if (elementInstanceArtifact.lastUpdatedOn().isPresent()) {
      rendering.put(PAV_LAST_UPDATED_ON, renderOffsetDateTime(elementInstanceArtifact.lastUpdatedOn().get()));
    }

    if (elementInstanceArtifact.modifiedBy().isPresent()) {
      rendering.put(OSLC_MODIFIED_BY, renderUri(elementInstanceArtifact.modifiedBy().get()));
    }

    return rendering;
  }

  /**
   * Generate an element instance artifact completed against its element schema.
   * <p></p>
   * This is the element counterpart of
   * {@link #renderTemplateInstanceArtifact(TemplateSchemaArtifact, TemplateInstanceArtifact)}. It
   * completes the instance against the element schema with {@link InstanceInflater#inflateElement},
   * then renders it.
   *
   * @param elementSchemaArtifact the element schema the instance fills
   * @param elementInstanceArtifact the instance, whether complete or sparse
   * @throws IllegalArgumentException if the instance and the element schema disagree about a child
   */
  public ObjectNode renderElementInstanceArtifact(ElementSchemaArtifact elementSchemaArtifact,
    ElementInstanceArtifact elementInstanceArtifact) {
    return renderElementInstanceArtifact(InstanceInflater.inflateElement(elementSchemaArtifact, elementInstanceArtifact));
  }

  private ObjectNode renderFieldInstanceArtifact(FieldInstanceArtifact fieldInstanceArtifact) {
    ObjectNode objectNode = MAPPER.createObjectNode();

    if (fieldInstanceArtifact instanceof IriFieldInstance) {
      if (fieldInstanceArtifact.jsonLdId().isPresent() && fieldInstanceArtifact.jsonLdId().get() != null) {
        objectNode.put(JSON_LD_ID, fieldInstanceArtifact.jsonLdIdIri().orElseThrow());
      }

    } else if (fieldInstanceArtifact instanceof LiteralFieldInstance) {
      if (fieldInstanceArtifact.jsonLdValue().isEmpty()) {
        objectNode.putNull(JSON_LD_VALUE);
      } else if (fieldInstanceArtifact.jsonLdValue() == null) { // @value is explicitly null
        objectNode.putNull(JSON_LD_VALUE);
      } else {
        objectNode.put(JSON_LD_VALUE, fieldInstanceArtifact.jsonLdValue().get().toString());
      }
    } else { // No type given so some guessing involved
      if (fieldInstanceArtifact.jsonLdId().isPresent()) {
        objectNode.put(JSON_LD_ID, fieldInstanceArtifact.jsonLdIdIri().orElseThrow());
      } else if (fieldInstanceArtifact.jsonLdValue() == null) { // @value is explicitly null
        objectNode.putNull(JSON_LD_VALUE);
      } else if (fieldInstanceArtifact.jsonLdValue().isPresent()) {
        objectNode.put(JSON_LD_VALUE, fieldInstanceArtifact.jsonLdValue().get().toString());
      } else if (fieldInstanceArtifact.carriesValueKey()) {
        // jsonLdValue() is Optional.empty() on the generic FieldInstanceArtifact the JsonArtifactReader
        // produces when it reads an instance with no template to say what kind each field is. The
        // document wrote an @value key, so this is an unfilled literal field, whose sub-schema requires
        // one ('required: [@value]').
        objectNode.putNull(JSON_LD_VALUE);
      } // The document wrote {}: an unfilled controlled-term or link field, whose sub-schema allows no
        // @value at all. Rendering one here made the instance invalid against its own template.
    }

    // A stated null the stored template requires is kept, where the model holds no value for the key.
    Set<String> keptNulls = fieldInstanceArtifact.statedNulls().kept();

    if (fieldInstanceArtifact.label().isPresent() && fieldInstanceArtifact.label().get() != null) {
      objectNode.put(RDFS_LABEL, fieldInstanceArtifact.label().get());
    } else if (keptNulls.contains(RDFS_LABEL)) {
      objectNode.putNull(RDFS_LABEL);
    }

    // One type is written as a string and several as a list, as the value stated them.
    if (fieldInstanceArtifact.jsonLdTypes().size() == 1) {
      objectNode.put(JSON_LD_TYPE, renderPossiblyXsdPrefixedUri(fieldInstanceArtifact.jsonLdTypes().get(0)));
    } else if (fieldInstanceArtifact.jsonLdTypes().size() > 1) {
      ArrayNode types = objectNode.putArray(JSON_LD_TYPE);
      for (URI jsonLdType : fieldInstanceArtifact.jsonLdTypes())
        types.add(renderPossiblyXsdPrefixedUri(jsonLdType));
    }

    if (fieldInstanceArtifact.language().isPresent()) {
      objectNode.put(JSON_LD_LANGUAGE, fieldInstanceArtifact.language().get());
    } else if (keptNulls.contains(JSON_LD_LANGUAGE)) {
      objectNode.putNull(JSON_LD_LANGUAGE);
    }

    if (fieldInstanceArtifact.notation().isPresent()) {
      objectNode.put(SKOS_NOTATION, fieldInstanceArtifact.notation().get());
    } else if (keptNulls.contains(SKOS_NOTATION)) {
      objectNode.putNull(SKOS_NOTATION);
    }

    if (fieldInstanceArtifact.preferredLabel().isPresent()) {
      objectNode.put(SKOS_PREFLABEL, fieldInstanceArtifact.preferredLabel().get());
    } else if (keptNulls.contains(SKOS_PREFLABEL)) {
      objectNode.putNull(SKOS_PREFLABEL);
    }

    return objectNode;
  }

  /** A regular (field/element, not attribute-value) child needing an @context property mapping. */
  /**
   * The @context property URI for an instance child: the value the model carries when present
   * (preserving any custom propertyIri), otherwise the deterministic default the CEDAR JSON
   * serialization assigns (mirrors ParentSchemaArtifact.getChildPropertyUris). The default path
   * lets an instance read from the (context-free) YAML exchange form still serialize a valid
   * @context.
   */
  private ObjectNode renderParentInstanceArtifact(ParentInstanceArtifact parentInstanceArtifact) {
    ObjectNode rendering = MAPPER.createObjectNode();

    // An instance whose source carries no identifier gets a null one, not a minted one. The key has to
    // be there: a template's schema lists @id among an element instance's required properties, and 30
    // element children across the shared corpus do. A fresh URI would satisfy that too, and did, but it
    // asserted an identity the artifact does not have and made every rendering of the same document
    // differ from the last. A null passes validation and says what is true.
    if (parentInstanceArtifact.jsonLdId().isPresent()) {
      rendering.put(JSON_LD_ID, renderUri(parentInstanceArtifact.jsonLdId().get()));
    } else {
      rendering.putNull(JSON_LD_ID);
    }

    // The classes an instance or an element occurrence states as its own @type, which the reader keeps:
    // one is written as a string and several as a list, as a schema artifact's are.
    if (parentInstanceArtifact.jsonLdTypes().size() == 1) {
      rendering.put(JSON_LD_TYPE, renderUri(parentInstanceArtifact.jsonLdTypes().get(0)));
    } else if (parentInstanceArtifact.jsonLdTypes().size() > 1) {
      rendering.put(JSON_LD_TYPE, MAPPER.createArrayNode());
      for (URI jsonLdType : parentInstanceArtifact.jsonLdTypes()) {
        rendering.withArray(JSON_LD_TYPE).add(renderUri(jsonLdType));
      }
    }

    if (parentInstanceArtifact.name().isPresent()) {
      rendering.put(SCHEMA_ORG_NAME, parentInstanceArtifact.name().get());
    }

    // A template instance requires schema:description, so it is written with the name whether or not the
    // instance has one, as "" where it has none. The YAML form leaves an empty description out, and an
    // instance read from it then wrote the description in another place than the same instance read
    // from JSON. An element occurrence does not require one, and has one written only where it has one.
    if (parentInstanceArtifact.description().isPresent()) {
      rendering.put(SCHEMA_ORG_DESCRIPTION, parentInstanceArtifact.description().get());
    } else if (parentInstanceArtifact instanceof TemplateInstanceArtifact) {
      rendering.put(SCHEMA_ORG_DESCRIPTION, "");
    }

    for (String childKey : parentInstanceArtifact.childKeys()) {

      if (parentInstanceArtifact.singleInstanceFieldInstances().containsKey(childKey)) {
        FieldInstanceArtifact fieldInstanceArtifact = parentInstanceArtifact.singleInstanceFieldInstances()
            .get(childKey);

        rendering.put(childKey, renderFieldInstanceArtifact(fieldInstanceArtifact));
      } else if (parentInstanceArtifact.multiInstanceFieldInstances().containsKey(childKey)) {
        List<FieldInstanceArtifact> fieldInstanceArtifacts = parentInstanceArtifact.multiInstanceFieldInstances()
            .get(childKey);

        rendering.put(childKey, renderFieldInstanceArtifacts(fieldInstanceArtifacts));
      } else if (parentInstanceArtifact.singleInstanceElementInstances().containsKey(childKey)) {
        ElementInstanceArtifact elementInstanceArtifact = parentInstanceArtifact.singleInstanceElementInstances()
            .get(childKey);

        rendering.put(childKey, renderElementInstanceArtifact(elementInstanceArtifact));
      } else if (parentInstanceArtifact.multiInstanceElementInstances().containsKey(childKey)) {
        List<ElementInstanceArtifact> elementInstanceArtifacts = parentInstanceArtifact.multiInstanceElementInstances()
            .get(childKey);

        rendering.put(childKey, renderElementInstanceArtifacts(elementInstanceArtifacts));
      } else if (parentInstanceArtifact.attributeValueFieldInstanceGroups().containsKey(childKey)) {
        Map<String, FieldInstanceArtifact> attributeValueFieldInstances =
            parentInstanceArtifact.attributeValueFieldInstanceGroups()
            .get(childKey);

        Set<String> attributeValueInstanceFieldKeys = attributeValueFieldInstances.keySet();
        ArrayNode attributeValueFieldInstanceKeysNode = MAPPER.createArrayNode();

        for (String attributeValueFieldInstanceKey : attributeValueInstanceFieldKeys) {
          attributeValueFieldInstanceKeysNode.add(attributeValueFieldInstanceKey);
        }

        rendering.put(childKey, attributeValueFieldInstanceKeysNode);

      } else if (parentInstanceArtifact.attributeValueFieldInstanceGroups().values().stream()
          .anyMatch(instancesForAttributeValueField -> instancesForAttributeValueField.containsKey(childKey))) {

        for (var attributeValueFieldInstancesGroupEntry : parentInstanceArtifact.attributeValueFieldInstanceGroups()
            .entrySet()) {
          Map<String, FieldInstanceArtifact> attributeValueFieldInstances =
              attributeValueFieldInstancesGroupEntry.getValue();

          if (attributeValueFieldInstances.containsKey(childKey)) {
            rendering.put(childKey, renderFieldInstanceArtifact(attributeValueFieldInstances.get(childKey)));
          }
        }
      } else {
        throw new ArtifactRenderException("unknown child " + childKey + " in parent instance artifact");
      }
    }

    return rendering;
  }

  private ArrayNode renderFieldInstanceArtifacts(List<FieldInstanceArtifact> fieldInstanceArtifacts) {
    ArrayNode arrayNode = MAPPER.createArrayNode();

    for (FieldInstanceArtifact fieldInstanceArtifact : fieldInstanceArtifacts) {
      arrayNode.add(renderFieldInstanceArtifact(fieldInstanceArtifact));
    }

    return arrayNode;
  }

  private ArrayNode renderElementInstanceArtifacts(List<ElementInstanceArtifact> elementInstanceArtifacts) {
    ArrayNode arrayNode = MAPPER.createArrayNode();

    for (ElementInstanceArtifact elementInstanceArtifact : elementInstanceArtifacts) {
      arrayNode.add(renderElementInstanceArtifact(elementInstanceArtifact));
    }

    return arrayNode;
  }

  /**
   * Generate a base schema artifact rendering. In addition to core artifact fields (@type, @id, pav:createdOn,
   * pav:createdBy, pav:lastUpdatedOn, and oslc:modifiedBy), it will have JSON Schema fields (@schema, type,
   * title, description), Schema.org fields (schema:name, schema:description, schema:schemaVersion,
   * schema:identifier), version fields (pav:version, bibo:status, pav:previousVersion), and a derivation field
   * (pav:derivedFrom).
   * <p></p>
   * An example artifact could look as follows:
   * <pre>
   * {
   *   "$schema": "http://json-schema.org/draft-04/schema#",
   *   "type": "object",
   *   "title": "Study template schema", "description": "Bare template schema generated by the CEDAR Template Editor 2.6.19",
   * }
   * </pre>
   */
  private void addCoreJsonSchemaRendering(SchemaArtifact schemaArtifact, ObjectNode rendering) {
    rendering.put(JSON_SCHEMA_TITLE, schemaArtifact.internalName());
    rendering.put(JSON_SCHEMA_DESCRIPTION, schemaArtifact.internalDescription());
  }

  /**
   * Generate a base schema artifact rendering. In addition to core artifact fields (@type, @id, pav:createdOn,
   * pav:createdBy, pav:lastUpdatedOn, and oslc:modifiedBy), it will have JSON Schema fields (@schema, type,
   * title, description), Schema.org fields (schema:name, schema:description, schema:schemaVersion,
   * schema:identifier), version fields (pav:version, bibo:status, pav:previousVersion), and a derivation field
   * (pav:derivedFrom).
   * <p></p>
   * An example artifact could look as follows:
   * <pre>
   * {
   *   "schema:name": "Study", "schema:description": "",
   *   "schema:schemaVersion": "1.6.0", "schema:identifier": "id4343",
   *  }
   * </pre>
   */
  private void addCoreSchemaOrgRendering(SchemaArtifact schemaArtifact, ObjectNode rendering) {
    rendering.put(SCHEMA_ORG_NAME, schemaArtifact.name());
    rendering.put(SCHEMA_ORG_DESCRIPTION, schemaArtifact.description());
  }

  private void addVersionRendering(SchemaArtifact schemaArtifact, ObjectNode rendering) {
    if (schemaArtifact.version().isPresent()) {
      rendering.put(PAV_VERSION, schemaArtifact.version().get().toString());
    }

    if (schemaArtifact.status().isPresent()) {
      rendering.put(BIBO_STATUS, schemaArtifact.status().get().toString());
    }

    if (schemaArtifact.previousVersion().isPresent()) {
      Optional<URI> previousVersion = schemaArtifact.previousVersion();
      if (!previousVersion.isEmpty()) {
        rendering.put(PAV_PREVIOUS_VERSION, renderUri(previousVersion.get()));
      }
    }

    if (schemaArtifact.derivedFrom().isPresent()) {
      Optional<URI> derivedFrom = schemaArtifact.derivedFrom();
      if (!derivedFrom.isEmpty()) {
        rendering.put(PAV_DERIVED_FROM, renderUri(derivedFrom.get()));
      }
    }
  }

  /**
   * Generate a base JSON-LD artifact rendering with core fields, which are @type, and @id
   * <p></p>
   * An example artifact could look as follows:
   * <pre>
   * {
   *   "@type": "https://schema.metadatacenter.org/core/Template",
   *   "@id": "https://repo.metadatacenter.org/templates/6d21a997-b884-4779-966a-aa71632f3232",
   *  }
   * </pre>
   */
  private ObjectNode renderJsonLdArtifact(JsonLdArtifact jsonLdArtifact) {
    ObjectNode rendering = MAPPER.createObjectNode();

    if (jsonLdArtifact.jsonLdId().isPresent()) {
      rendering.put(JSON_LD_ID, renderUri(jsonLdArtifact.jsonLdId().get()));
    } else {
      rendering.putNull(JSON_LD_ID);
    }

    if (jsonLdArtifact.jsonLdTypes().size() == 1) {
      rendering.put(JSON_LD_TYPE, renderUri(jsonLdArtifact.jsonLdTypes().get(0)));
    } else if (jsonLdArtifact.jsonLdTypes().size() > 1) {
      rendering.put(JSON_LD_TYPE, MAPPER.createArrayNode());
      for (URI jsonLdType : jsonLdArtifact.jsonLdTypes()) {
        rendering.withArray(JSON_LD_TYPE).add(renderUri(jsonLdType));
      }
    }

    return rendering;
  }

  /**
   * Generate a monitored artifact rendering, which will have fields pav:createdOn, pav:createdBy, pav:lastUpdatedOn,
   * and oslc:modifiedBy
   * <p></p>
   * An example could look as follows:
   * <pre>
   * {
   *   "pav:createdOn": "2023-07-28T11:10:41-07:00", "pav:createdBy": "https://metadatacenter.org/users/656433",
   *   "pav:lastUpdatedOn": "2023-07-28T11:10:41-07:00", "oslc:modifiedBy": "https://metadatacenter.org/users/524332"
   *  }
   * </pre>
   */
  private ObjectNode addProvenanceRendering(MonitoredArtifact monitoredArtifact, ObjectNode rendering) {
    if (monitoredArtifact.createdOn().isPresent()) {
      rendering.put(PAV_CREATED_ON, renderOffsetDateTime(monitoredArtifact.createdOn().get()));
    } else {
      rendering.putNull(PAV_CREATED_ON);
    }

    if (monitoredArtifact.createdBy().isPresent()) {
      rendering.put(PAV_CREATED_BY, renderUri(monitoredArtifact.createdBy().get()));
    } else {
      rendering.putNull(PAV_CREATED_BY);
    }

    if (monitoredArtifact.lastUpdatedOn().isPresent()) {
      rendering.put(PAV_LAST_UPDATED_ON, renderOffsetDateTime(monitoredArtifact.lastUpdatedOn().get()));
    } else {
      rendering.putNull(PAV_LAST_UPDATED_ON);
    }

    if (monitoredArtifact.modifiedBy().isPresent()) {
      rendering.put(OSLC_MODIFIED_BY, renderUri(monitoredArtifact.modifiedBy().get()));
    } else {
      rendering.putNull(OSLC_MODIFIED_BY);
    }

    return rendering;
  }

  /**
   * Generate a JSON Schema specification for an additionalProperties field for a template or element containing
   * an attribute-value field
   * <p>
   * The specification is defined as follows:
   * <pre>
   * {
   *   "type": "object",
   *   "properties": {
   *     "@value": { "type": [ "string", "null" ] },
   *     "@type": { "type": "string", "format": "uri" }
   *   },
   *   "required": [ "@value" ],
   *   "additionalProperties": false
   * }
   * </pre>
   * The additional properties are of type object and contain two main properties:
   * - "@value": A string or null value.
   * - "@type": A string representing a URI.
   * <p>
   * The "@value" property is required, while the "@type" property is optional.
   * The "@value" property can hold a string value or be null, while the "@type" property must be a string in URI
   * format.
   * <p>
   * Note that no other additional properties are allowed due to "additionalProperties" being set to false.
   */
  /**
   * Generate a JSON Schema specification for an additionalProperties field for a template or element containing
   * an attribute-value field
   * <p>
   * The specification is defined as follows:
   * <pre>
   * "additionalProperties": {
   * "type": "string",
   * "format": "uri"
   * }
   * </pre>
   */
  /**
   * Render a JSON Schema properties specification in a template schema artifact. First, this specification defines
   * the top-level fields that should be present in a template instance.
   * <p></p>
   * Defined as follows:
   * <pre>
   *   {
   *     "@context": {
   *       "type": "object",
   *       "properties": {
   *         "schema": { "type": "string", "format": "uri", "enum": ["http://schema.org/"] },
   *         "oslc": { "type": "string", "format": "uri", "enum": ["http://open-services.net/ns/core#"] },
   *         "pav": { "type": "string", "format": "uri", "enum": ["http://purl.org/pav/"] },
   *         "rdfs": { "type": "string", "format": "uri", "enum": ["http://www.w3.org/2000/01/rdf-schema#"] },
   *         "xsd": { "type": "string", "format": "uri", "enum": ["http://www.w3.org/2001/XMLSchema#"] },
   *         "skos": { "type": "string", "format": "uri", "enum": ["http://www.w3.org/2004/02/skos/core#"] },
   *         "rdfs:label": { "type": "object", "properties": { "@type": { "type": "string", "enum": ["xsd:string"] }}},
   *         "schema:isBasedOn": { "type": "object", "properties": {"@type": {  "type": "string",  "enum": ["@id"] }}},
   *         "schema:name": { "type": "object", "properties": {"@type": { "type": "string",  "enum": ["xsd:string"] }}},
   *         "schema:description": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["xsd:string"] }}},
   *         "pav:derivedFrom": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["@id"] }}},
   *         "pav:createdOn": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["xsd:dateTime"] }}},
   *         "pav:createdBy": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["@id"] }}},
   *         "pav:lastUpdatedOn": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["xsd:dateTime"] }}},
   *         "oslc:modifiedBy": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["@id"] }} },
   *         "[Child Name 1]": { "enum": [ "[CHILD_PROPERTY_URI_1]"] },
   *         ...
   *         "[Child Name n]": { "enum": [ "[CHILD_PROPERTY_URI_n]"] }
   *       },
   *       "required": [ "xsd", "pav", "schema", "oslc", "schema:isBasedOn", "schema:name", "schema:description",
   *                     "pav:createdOn", "pav:createdBy", "pav:lastUpdatedOn", "oslc:modifiedBy",
   *                     "[Child Name 1]", ... "[Child Name n]" ],
   *       "additionalProperties": false
   *     },
   *     "@id": { "type": [ "string", "null" ], "format": "uri" },
   *     "@type": { "oneOf": [ { "type": "string","format": "uri" },
   *                           { "type": "array", "minItems": 1, 'items": { "type": "string","format": "uri" }, "uniqueItems": true } ]
   *              },
   *     "schema:isBasedOn": { "type": "string", "format": "uri" },
   *     "schema:name": { "type": "string","minLength": 1 },
   *     "schema:description": { "type": "string" },
   *     "pav:derivedFrom": { "type": "string", "format": "uri" },
   *     "pav:createdOn": { "type": [ "string", "null" ], "format": "date-time" },
   *     "pav:createdBy": { "type": [ "string", "null" ], "format": "uri" },
   *     "pav:lastUpdatedOn": {  "type": [ "string", "null" ], "format": "date-time" },
   *     "oslc:modifiedBy": { "type": [ "string", "null" ], "format": "uri" }
   *     "[Child Name 1]": { [Child JSON Schema 1] },
   *     ...
   *     "[Child Name n]": { [Child JSON Schema n] }
   *   }
   * </pre>
   * A conforming instance should look as follows:
   * <pre>
   * {
   *   "@context": {
   *     "schema": "https://schema.org/",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "pav": "http://purl.org/pav/",
   *     "rdfs": "http://www.w3.org/2000/01/rdf-schema#",
   *     "xsd": "http://www.w3.org/2001/XMLSchema#",
   *     "skos": "http://www.w3.org/2004/02/skos/core#",
   *     "rdfs:label": { "@type": "xsd:string" },
   *     "schema:isBasedOn": { "@type": "@id" },
   *     "schema:name": { "@type": "xsd:string" },
   *     "schema:description": { "@type": "xsd:string" },
   *     "pav:derivedFrom": { "@type": "@id" },
   *     "pav:createdOn": {  "@type": "xsd:dateTime" },
   *     "pav:createdBy": { "@type": "@id" },
   *     "oslc:modifiedBy": { "@type": "@id" },
   *     "Child Name 1": "https://myschema.org/property/p1"
   *     ...
   *     "Child Name n": "https://myschema.org/property/pn"
   *   },
   *   "@type": "https://www.example.com/Study",
   *   "@id": "https://repo.metadatacenter.org/template-instances/474378",
   *   "schema:isBasedOn": "",
   *   "schema:name": "Study SDY232", "schema:description": "Metadata for SDY232 study",
   *   "pav:createdOn": "2023-07-28T11:10:41-07:00", "pav:createdBy": "https://metadatacenter.org/users/656433",
   *   "pav:lastUpdatedOn": "2023-07-28T11:10:41-07:00", "oslc:modifiedBy": "https://metadatacenter.org/users/524332",
   *   "Child Name 1": { [Child JSON-LD 1] },
   *   ...
   *   "Child Name n": { [Child JSON-LD n] }
   * }
   * </pre>
   */
  /**
   * Render a JSON Schema properties specification in an element schema artifact. First, this specification defines
   * the top-level fields that should be present in an element instance.
   * <p></p>
   * Defined as follows:
   * <pre>
   *   {
   *     "@context": {
   *       "type": "object",
   *       "properties": {
   *         "rdfs:label": { "type": "object", "properties": { "@type": { "type": "string", "enum": ["xsd:string"] }}},
   *         "[Child Name 1]": { "enum": [ "[CHILD_PROPERTY_URI_1]"] },
   *         ...
   *         "[Child Name n]": { "enum": [ "[CHILD_PROPERTY_URI_n]"] }
   *       },
   *       "required": [ "[Child Name 1]", ... "[Child Name n]" ],
   *       "additionalProperties": false
   *     },
   *     "@id": { "type": "string", "format": "uri" },
   *     "@type": { "oneOf": [ { "type": "string","format": "uri" },
   *                           { "type": "array", "minItems": 1, 'items": { "type": "string","format": "uri" }, "uniqueItems": true } ]
   *              },
   *     "[Child Name 1]": { [Child JSON Schema 1] },
   *     ...
   *     "[Child Name n]": { [Child JSON Schema n] }
   *   }
   * </pre>
   * A conforming element instance should look as follows:
   * <pre>
   * {
   *   "@context": {
   *     "schema": "https://schema.org/",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "pav": "http://purl.org/pav/",
   *     "rdfs": "http://www.w3.org/2000/01/rdf-schema#",
   *     "xsd": "http://www.w3.org/2001/XMLSchema#",
   *     "skos": "http://www.w3.org/2004/02/skos/core#",
   *     "rdfs:label": { "@type": "xsd:string" },
   *     "Child Name 1": "https://myschema.org/property/p1"
   *     ...
   *     "Child Name n": "https://myschema.org/property/pn"
   *   },
   *   "@type": "https://www.example.com/Study",
   *   "@id": "https://repo.metadatacenter.org/template-instances/474378",
   *   "Child Name 1": { [Child JSON-LD 1] },
   *   ...
   *   "Child Name n": { [Child JSON-LD n] }
   * }
   * </pre>
   */
  /**
   * Generate a JSON Schema specification for a @context properties specification in a template schema artifact
   * <p></p>
   * Defined as follows:
   * <pre>
   *   {
   *     "properties": {
   *         "type": "object",
   *         "rdfs": { "type": "string", "format": "uri", "enum": ["http://www.w3.org/2000/01/rdf-schema#"] },
   *         "xsd": { "type": "string", "format": "uri", "enum": ["http://www.w3.org/2001/XMLSchema#"] },
   *         "pav": { "type": "string", "format": "uri", "enum": ["http://purl.org/pav/"] },
   *         "schema": { "type": "string", "format": "uri", "enum": ["http://schema.org/"] },
   *         "oslc": { "type": "string", "format": "uri", "enum": ["http://open-services.net/ns/core#"] },
   *         "skos": { "type": "string", "format": "uri", "enum": ["http://www.w3.org/2004/02/skos/core#"] },
   *         "rdfs:label": { "type": "object", "properties": { "@type": { "type": "string", "enum": ["xsd:string"] }}},
   *         "schema:isBasedOn": { "type": "object", "properties": {"@type": {  "type": "string",  "enum": ["@id"] }}},
   *         "schema:name": { "type": "object", "properties": {"@type": { "type": "string",  "enum": ["xsd:string"] }}},
   *         "schema:description": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["xsd:string"] }}},
   *         "pav:derivedFrom": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["@id"] }}},
   *         "pav:createdOn": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["xsd:dateTime"] }}},
   *         "pav:createdBy": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["@id"] }}},
   *         "pav:lastUpdatedOn": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["xsd:dateTime"] }}},
   *         "oslc:modifiedBy": { "type": "object", "properties": { "@type": {  "type": "string",  "enum": ["@id"] }} },
   *         "skos:notation": { "type": "object", "properties": {"@type": { "type": "string",  "enum": ["xsd:string"] }}},
   *         "<Child Name 1>": { "enum": [ "<PROPERTY URI 1>"] },
   *         ...
   *         "<Child Name n>": { "enum": [ "<PROPERTY URI n>"] }
   *     }
   *   }
   * </pre>
   * A conforming template instance should look as follows:
   * <pre>
   *   {
   *     "rdfs": "http://www.w3.org/2000/01/rdf-schema#",
   *     "xsd": "http://www.w3.org/2001/XMLSchema#",
   *     "pav": "http://purl.org/pav/",
   *     "schema": "https://schema.org/",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "skos": "http://www.w3.org/2004/02/skos/core#",
   *     "rdfs:label": { "@type": "xsd:string" },
   *     "schema:isBasedOn": { "@type": "@id" },
   *     "schema:name": { "@type": "xsd:string" },
   *     "schema:description": { "@type": "xsd:string" },
   *     "pav:derivedFrom": { "@type": "@id" },
   *     "pav:createdOn": {  "@type": "xsd:dateTime" },
   *     "pav:createdBy": { "@type": "@id" },
   *     "oslc:modifiedBy": { "@type": "@id" },
   *     "Child Name 1": "https://myschema.org/property/p1"
   *     ...
   *     "Child Name n": "https://myschema.org/property/pn"
   *   }
   * </pre>
   */
  /**
   * Generate a JSON Schema specification for a @context properties specification in an element schema artifact
   * <p></p>
   * Defined as follows:
   * <pre>
   *   {
   *     "properties": {
   *         "type": "object",
   *         "rdfs:label": { "type": "object", "properties": { "@type": { "type": "string", "enum": ["xsd:string"] }}},
   *         "skos:notation": { "type": "object", "properties": {"@type": { "type": "string",  "enum": ["xsd:string"] }}},
   *         "<Child Name 1>": { "enum": [ "<PROPERTY URI 1>"] },
   *         ...
   *         "<Child Name n>": { "enum": [ "<PROPERTY URI n>"] }
   *     }
   *   }
   * </pre>
   * A conforming template instance should look as follows:
   * <pre>
   *   {
   *     "skos:notation": { "@type": "xsd:string" },
   *     "Child Name 1": "https://myschema.org/property/p1"
   *     ...
   *     "Child Name n": "https://myschema.org/property/pn"
   *   }
   * </pre>
   */
  /**
   * Generate a JSON Schema specification for a URI-formatted string value with a specific value.
   * <p></p>
   * Defined as follows:
   * <pre>
   * { "type": "string", "format": "uri", "enum": [ "<URI>" ] }
   * </pre>
   * A conforming value could look as follows:
   * <pre>
   *   "http://purl.org/pav/"
   * </pre>
   */
  /**
   * Generate a JSON Schema specification for an enum with a specific value.
   * <p></p>
   * Defined as follows:
   * <pre>
   * { "enum": [ "<IRI>" ] }
   * </pre>
   * A conforming value could look as follows:
   * <pre>
   *   "http://purl.org/pav/"
   * </pre>
   */
  /**
   * Generate a JSON Schema specification for a JSON-LD @type datatype specification
   * <p></p>
   * Defined as follows:
   * <pre>
   * { "type": "object", "properties": { "@type": { "type": "string", "enum": ["<DATATYPE>"] }}},
   * </pre>
   * A conforming value could look as follows:
   * <pre>
   *   { "@type": "xsd:string" }
   * </pre>
   */
  /**
   * Generate a JSON-LD @context for parent schema artifacts (i.e., templates and elements)
   * <p>
   * Defined as follows:
   * <pre>
   *   {
   *     "schema": "http://schema.org/",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "pav": "http://purl.org/pav/",
   *     "bibo": "http://purl.org/ontology/bibo/",
   *     "schema:name": { "@type": "xsd:string" },
   *     "schema:description": { "@type": "xsd:string" },
   *     "pav:createdOn": { "@type": "xsd:dateTime" },
   *     "pav:createdBy": { "@type": "@id" },
   *     "pav:lastUpdatedOn": { "@type": "xsd:dateTime" },
   *     "oslc:modifiedBy": { "@type": "@id" }
   *   }
   * </pre>
   */
  /**
   * Generate a JSON-LD @context for template instance artifacts
   * <p>
   * Defined as follows:
   * <pre>
   *   {
   *     "schema": "http://schema.org/",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "pav": "http://purl.org/pav/",
   *     "rdfs": "http://www.w3.org/2000/01/rdf-schema#",
   *     "xsd": "http://www.w3.org/2001/XMLSchema#",
   *     "skos": "http://www.w3.org/2004/02/skos/core#",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "schema:name": { "@type": "xsd:string" },
   *     "schema:description": { "@type": "xsd:string" },
   *     "pav:createdOn": { "@type": "xsd:dateTime" },
   *     "pav:createdBy": { "@type": "@id" },
   *     "pav:lastUpdatedOn": { "@type": "xsd:dateTime" },
   *     "oslc:modifiedBy": { "@type": "@id" },
   *     "pav:isDerivedFrom": { "@type": "@id" }
   *     "schema:isBasedOn": { "@type": "@id" }
   *   }
   * </pre>
   */
  /**
   * Generate JSON-LD @context prefix specification for parent schema artifacts
   * <p></p>
   * Defined as follows:
   * <pre>
   *   "@context": {
   *     "schema": "http://schema.org/",
   *     "pav": "http://purl.org/pav/",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "bibo": "http://purl.org/ontology/bibo/",
   *     "xsd": "http://www.w3.org/2001/XMLSchema#"
   *   }
   * </pre>
   */
  /**
   * Generate JSON-LD @context prefix specification for field schema artifacts
   * <p></p>
   * Defined as follows:
   * <pre>
   *   "@context": {
   *     "schema": "http://schema.org/",
   *     "pav": "http://purl.org/pav/",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "bibo": "http://purl.org/ontology/bibo/",
   *     "xsd": "http://www.w3.org/2001/XMLSchema#",
   *     "skos": "http://www.w3.org/2004/02/skos/core#",
   *     "schema:name": { "@type": "xsd:string" },
   *     "schema:description": { "@type": "xsd:string" },
   *     "pav:createdOn": { "@type": "xsd:dateTime" },
   *     "pav:createdBy": { "@type": "@id" },
   *     "pav:lastUpdatedOn": { "@type": "xsd:dateTime" },
   *     "oslc:modifiedBy": { "@type": "@id" },
   *     "skos:prefLabel": { "@type": "xsd:string" },
   *     "skos:altLabel": { "@type": "xsd:string" }
   *   }
   * </pre>
   */
  /**
   * Generate JSON-LD @context prefix specification for static field schema artifacts
   * <p></p>
   * Defined as follows:
   * <pre>
   *   "@context": {
   *     "schema": "http://schema.org/",
   *     "pav": "http://purl.org/pav/",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "bibo": "http://purl.org/ontology/bibo/",
   *   }
   * </pre>
   */
  /**
   * Generate JSON-LD @context prefix specification for instance artifacts
   * <p></p>
   * Defined as follows:
   * <pre>
   *   "@context": {
   *     "schema": "http://schema.org/",
   *     "pav": "http://purl.org/pav/",
   *     "oslc": "http://open-services.net/ns/core#",
   *     "skos": "http://www.w3.org/2004/02/skos/core#",
   *     "rdfs": "http://www.w3.org/2000/01/rdf-schema#",
   *     "xsd": "http://www.w3.org/2001/XMLSchema#"
   *   }
   * </pre>
   */
  /**
   * Generate a JSON Schema properties specification for a label-valued field
   * <p></p>
   * Defined as follows:
   * <pre>
   * {
   *   "@type": { "type": "string", "format": "uri" },
   *   "rdfs:label": {  "type": [ "string", "null" ] },
   *   "@value": {  "type": [ "string", "null" ] },
   *   "@language": {  "type": [ "string", "null" ], "minLength": 1 },
   * }
   * </pre>
   * A conforming value could look like:
   * <pre>
   * {
   *   "@type": "http://www.w3.org/2001/XMLSchema#string",
   *   "@value": "Bob"
   *   "@language": "en"
   * }
   * </pre>
   */
  /**
   * Generate a JSON Schema properties specification for a IRI-valued field
   * <p>
   * Defined as follows:
   * <pre>
   * {
   *   "@type": { "type": "string", "format": "uri" },
   *   "rdfs:label": {  "type": [ "string", "null" ] },
   *   "@id": { "type": "string", "format": "uri" }
   * }
   * </pre>
   * A conforming value could look like:
   * <pre>
   * {
   *   "rsfs:label": "Melanoma",
   *   "@id": "http://purl.bioontology.org/ontology/LNC/LA14279-6"
   * }
   * </pre>
   */
  /**
   * Generate a JSON Schema type specification for a string value
   * <p>
   * Defined as follows:
   * <pre>
   *   { "type": "string", "minLength": [minLength] }
   * </pre>
   */
  /**
   * Generate a JSON Schema type specification for a string or null value
   * <p>
   * Defined as follows:
   * <pre>
   *   { "type": [ "string", "null" ] }
   * </pre>
   */
  /**
   * Generate a JSON Schema type specification for a string or null value
   * <p>
   * Defined as follows:
   * <pre>
   *   { "type": [ "string", "null" ], "minLength": [minLength] }
   * </pre>
   */
  /**
   * Generate a JSON Schema type specification for a URI-formatted string or null value
   * <p>
   * Defined as follows:
   * <pre>
   * //   { "type": [ "string", "null" ], "format": "uri" },
   * </pre>
   */
  /**
   * Generate a JSON-LD @type specification for an xsd:string
   * <p>
   * Defined as follows:
   * <pre>
   *   { "@type": "xsd:string" }
   * </pre>
   */
  /**
   * Generate a JSON-LD @type specification for an xsd:dateTime
   * <p>
   * Defined as follows:
   * <pre>
   *   { "@type": "xsd:dateTime" }
   * </pre>
   */
  /**
   * Generate a JSON-LD @type specification for an IRI
   * <p>
   * Defined as follows:
   * <pre>
   *   { "@type": "@id" }
   * </pre>
   */
  /**
   * Generate a JSON Schema type specification for a datetime-formatted string or null value
   * <p>
   * Defined as follows:
   * <pre>
   *  { "type": [ "string", "null" ], "format": "date-time" },
   * </pre>
   */
  /**
   * Generate a JSON Schema type specification for a URI-formatted string
   * <p>
   * Defined as follows:
   * <pre>
   *   { "type": "string", "format": "uri" }
   * </pre>
   */
  /**
   * Generate a JSON Schema specification for URI-formatted string or URI-formatted string array
   * <p>
   * Defined as follows:
   * <pre>
   * {
   *   "oneOf": [
   *     { "type": "string", "format": "uri" },
   *     { "type": "array", "minItems": 1, "items": { "type": "string", "format": "uri" }, "uniqueItems": true }
   *   ]
   * }
   * </pre>
   */
  /**
   * Generate a JSON Schema specification for a specific URI as a single value or as a value in an array
   * <p>
   * Defined as follows:
   * <pre>
   *     "@type": {
   *       "oneOf": [
   *         { "type": "string", "format": "uri",
   *           "enum": [ "http://ncicb.nci.nih.gov/xml/owl/EVS/Thesaurus.owl#C15206" ]
   *         },
   *         { "type": "array", "minItems": 1,
   *           "items": {
   *             "type": "string", "format": "uri",
   *             "enum": [ "http://ncicb.nci.nih.gov/xml/owl/EVS/Thesaurus.owl#C15206" ]
   *           },
   *           "uniqueItems": true
   *         }
   *       ]
   *     }
   * </pre>
   */
  /**
   * Generate a JSON Schema type specification for URI-formatted string array
   * <p>
   * Defined as follows:
   * <pre>
   * {
   *   "type": "array", "minItems": <minItems>,
   *   "items": { "type": "string", "format": "uri" },
   *   "uniqueItems": <uniqueItems>
   * }
   * </pre>
   */
  /**
   * Generate a JSON Schema type specification for an array containing a specific URI
   * <p>
   * Defined as follows:
   * <pre>
   * {
   *   "type": "array", "minItems": <minItems>,
   *   "items": { "type": "string", "format": "uri", "enum": [ "<URI>" ] },
   *   "uniqueItems": <uniqueItems>
   * }
   * </pre>
   */
  /**
   * Generate a JSON Schema array specification wrapping a supplied JSON Schema specification
   * <p>
   * Defined as follows:
   * <pre>
   * { "type": "array", "minItems": [minItems], "maxItems": [maxItems], "items": [wrappedRendering] }
   * </pre>
   */
  private ObjectNode renderAnnotations(Annotations annotations) {
    ObjectNode rendering = MAPPER.createObjectNode();

    for (Map.Entry<String, AnnotationValue> annotationValueEntry : annotations.annotations().entrySet()) {
      String annotationName = annotationValueEntry.getKey();
      AnnotationValue annotationValue = annotationValueEntry.getValue();

      if (annotationValue instanceof LiteralAnnotationValue) {
        LiteralAnnotationValue literalAnnotationValue = (LiteralAnnotationValue) annotationValue;
        ObjectNode annotationValueNode = MAPPER.createObjectNode();
        annotationValueNode.put(JSON_LD_VALUE, literalAnnotationValue.getValue());
        rendering.put(annotationName, annotationValueNode);
      } else if (annotationValue instanceof IriAnnotationValue) {
        IriAnnotationValue iriAnnotationValue = (IriAnnotationValue) annotationValue;
        ObjectNode annotationValueNode = MAPPER.createObjectNode();
        annotationValueNode.put(JSON_LD_ID, renderUri(iriAnnotationValue.getValue()));
        rendering.put(annotationName, annotationValueNode);
      }
    }

    return rendering;
  }

  private void addSchemaExtensions(SchemaArtifact artifact, ObjectNode rendering) {
    if (artifact.extensions().isEmpty()) return;
    ObjectNode context = (ObjectNode) rendering.get("@context");
    artifact.extensions().prefixes().forEach((key, value) -> context.put(key, value.toString()));
    rendering.setAll(artifact.extensions().properties());
  }
}
