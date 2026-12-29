package org.metadatacenter.artifacts.model.renderer;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.Annotations;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.SchemaArtifact;

import java.util.Optional;


import static org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer.MAPPER;
import static org.metadatacenter.artifacts.model.renderer.JsonLdContextRenderers.*;
import static org.metadatacenter.artifacts.model.renderer.JsonSchemaArtifactPropertyRenderers.*;
import static org.metadatacenter.artifacts.model.renderer.JsonSchemaSpecRenderers.*;
import static org.metadatacenter.model.ModelNodeNames.*;

final class JsonLdContextRenderers {
  private JsonLdContextRenderers() {}

  /** The JSON-LD keyword {@code _annotations} maps to. */
  static final String ANNOTATIONS_NEST = "@nest";

  /**
   * Maps {@code _annotations} to {@code @nest} in a {@code @context} when the artifact carries at least
   * one annotation, so JSON-LD reads each annotation as a statement about the artifact, keyed by its
   * predicate's IRI. With no annotations the context states no such term. A schema artifact and a
   * value constraint call this once the rest of the context is written, which puts the term last; a
   * template instance calls it after the standard terms and before its child property mappings.
   */
  static void addAnnotationsNest(Optional<Annotations> annotations, ObjectNode context) {
    context.remove(ANNOTATIONS);
    if (annotations.isPresent() && !annotations.get().isEmpty())
      context.put(ANNOTATIONS, ANNOTATIONS_NEST);
  }

  public static ObjectNode renderParentSchemaArtifactContextJsonLdSpecification(SchemaArtifact schemaArtifact) {
    ObjectNode rendering = renderParentSchemaArtifactContextPrefixesJsonLdSpecification();

    rendering.put(SCHEMA_ORG_NAME, renderXsdStringJsonLdSpecification());
    rendering.put(SCHEMA_ORG_DESCRIPTION, renderXsdStringJsonLdSpecification());
    rendering.put(PAV_CREATED_ON, renderXsdDateTimeJsonLdSpecification());
    rendering.put(PAV_CREATED_BY, renderIriJsonLdSpecification());
    rendering.put(PAV_LAST_UPDATED_ON, renderXsdDateTimeJsonLdSpecification());
    rendering.put(OSLC_MODIFIED_BY, renderIriJsonLdSpecification());

    if (schemaArtifact.language().isPresent()) {
      String language = schemaArtifact.language().get();
      if (!language.isEmpty()) {
        rendering.put(JSON_LD_LANGUAGE, language);
      }
    }

    return rendering;
  }


  public static ObjectNode renderTemplateInstanceArtifactContextJsonLdSpecification() {
    ObjectNode rendering = MAPPER.createObjectNode();

    for (var entry : INSTANCE_ARTIFACT_CONTEXT_PREFIX_MAPPINGS.entrySet()) {
      rendering.put(entry.getKey(), entry.getValue().toString());
    }

    rendering.put(RDFS_LABEL, renderXsdStringJsonLdSpecification());
    rendering.put(SCHEMA_IS_BASED_ON, renderIriJsonLdSpecification());
    rendering.put(SCHEMA_ORG_NAME, renderXsdStringJsonLdSpecification());
    rendering.put(SCHEMA_ORG_DESCRIPTION, renderXsdStringJsonLdSpecification());
    rendering.put(PAV_DERIVED_FROM, renderIriJsonLdSpecification());
    rendering.put(PAV_CREATED_ON, renderXsdDateTimeJsonLdSpecification());
    rendering.put(PAV_CREATED_BY, renderIriJsonLdSpecification());
    rendering.put(PAV_LAST_UPDATED_ON, renderXsdDateTimeJsonLdSpecification());
    rendering.put(OSLC_MODIFIED_BY, renderIriJsonLdSpecification());
    rendering.put(SKOS_NOTATION, renderXsdStringJsonLdSpecification());

    return rendering;
  }


  public static ObjectNode renderParentSchemaArtifactContextPrefixesJsonLdSpecification() {
    ObjectNode rendering = MAPPER.createObjectNode();

    for (var entry : PARENT_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS.entrySet()) {
      rendering.put(entry.getKey(), entry.getValue().toString());
    }

    return rendering;
  }


  public static ObjectNode renderFieldSchemaArtifactContextPrefixesJsonLdSpecification(
      FieldSchemaArtifact fieldSchemaArtifact) {
    ObjectNode rendering = MAPPER.createObjectNode();

    for (var entry : FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS.entrySet()) {
      rendering.put(entry.getKey(), entry.getValue().toString());
    }

    rendering.put(SCHEMA_ORG_NAME, renderXsdStringJsonLdSpecification());
    rendering.put(SCHEMA_ORG_DESCRIPTION, renderXsdStringJsonLdSpecification());
    rendering.put(SKOS_PREFLABEL, renderXsdStringJsonLdSpecification());
    rendering.put(SKOS_ALTLABEL, renderXsdStringJsonLdSpecification());
    rendering.put(PAV_CREATED_ON, renderXsdDateTimeJsonLdSpecification());
    rendering.put(PAV_CREATED_BY, renderIriJsonLdSpecification());
    rendering.put(PAV_LAST_UPDATED_ON, renderXsdDateTimeJsonLdSpecification());
    rendering.put(OSLC_MODIFIED_BY, renderIriJsonLdSpecification());

    if (fieldSchemaArtifact.language().isPresent()) {
      String language = fieldSchemaArtifact.language().get();
      if (!language.isEmpty()) {
        rendering.put(JSON_LD_LANGUAGE, language);
      }
    }

    return rendering;
  }


  public static ObjectNode renderStaticFieldSchemaArtifactContextPrefixesJsonLdSpecification(
      FieldSchemaArtifact fieldSchemaArtifact) {
    ObjectNode rendering = MAPPER.createObjectNode();

    for (var entry : STATIC_FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS.entrySet()) {
      rendering.put(entry.getKey(), entry.getValue().toString());
    }

    if (fieldSchemaArtifact.language().isPresent()) {
      String language = fieldSchemaArtifact.language().get();
      if (!language.isEmpty()) {
        rendering.put(JSON_LD_LANGUAGE, language);
      }
    }

    return rendering;
  }

}
