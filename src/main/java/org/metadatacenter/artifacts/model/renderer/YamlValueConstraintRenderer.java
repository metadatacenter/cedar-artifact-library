package org.metadatacenter.artifacts.model.renderer;

import org.metadatacenter.artifacts.model.core.AnnotationValue;
import org.metadatacenter.artifacts.model.core.IriAnnotationValue;
import org.metadatacenter.artifacts.model.core.LiteralAnnotationValue;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintArtifact;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;
import org.metadatacenter.model.validation.TimestampPolicy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ALT_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ANNOTATIONS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CREATED_BY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.CREATED_ON;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DERIVED_FROM;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DESCRIPTION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DRAFT_STATUS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.ID;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.IDENTIFIER;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.LANGUAGE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MODEL_VERSION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MODIFIED_BY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MODIFIED_ON;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.NAME;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PREF_LABEL;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PREVIOUS_VERSION;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.PUBLISHED_STATUS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.STATUS;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TYPE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VALUE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.VERSION;

/**
 * Writes a standalone value constraint in its YAML form.
 *
 * <p>The full form states the metadata, lifecycle and model version, then the datatype and rule keys. The compact
 * form keeps the identity and drops the lifecycle, provenance and model version, as compact field YAML does. The
 * minimal form, written by {@link #renderMinimal}, is the compact form of a value constraint without an IRI, as
 * authored before the repository assigns one.
 */
public final class YamlValueConstraintRenderer
{
  private final boolean isCompact;

  public YamlValueConstraintRenderer(boolean isCompact)
  {
    this.isCompact = isCompact;
  }

  public LinkedHashMap<String, Object> renderValueConstraintArtifact(ValueConstraintArtifact artifact)
  {
    Objects.requireNonNull(artifact, "artifact");
    LinkedHashMap<String, Object> rendering = new LinkedHashMap<>();
    rendering.put(TYPE, ValueConstraintModel.TYPE);
    artifact.language().ifPresent(language -> rendering.put(LANGUAGE, language));
    rendering.put(NAME, artifact.name());
    if (!artifact.description().isEmpty())
      rendering.put(DESCRIPTION, artifact.description());
    artifact.identifier().ifPresent(identifier -> rendering.put(IDENTIFIER, identifier));
    artifact.jsonLdId().ifPresent(id -> rendering.put(ID, id.toString()));
    if (!isCompact) {
      artifact.status().ifPresent(status -> rendering.put(STATUS, status == Status.PUBLISHED ? PUBLISHED_STATUS
        : DRAFT_STATUS));
      artifact.version().ifPresent(version -> rendering.put(VERSION, version.toString()));
      rendering.put(MODEL_VERSION, ValueConstraintModel.EXTENDED_MODEL_VERSION.toString());
    }
    artifact.preferredLabel().ifPresent(label -> rendering.put(PREF_LABEL, label));
    if (!artifact.alternateLabels().isEmpty())
      rendering.put(ALT_LABEL, new ArrayList<>(artifact.alternateLabels()));
    rendering.putAll(ValueConstraintRulesRenderer.render(artifact.rules()));
    if (!isCompact) {
      artifact.previousVersion().ifPresent(uri -> rendering.put(PREVIOUS_VERSION, uri.toString()));
      artifact.derivedFrom().ifPresent(uri -> rendering.put(DERIVED_FROM, uri.toString()));
      artifact.createdOn().ifPresent(time -> rendering.put(CREATED_ON, TimestampPolicy.format(time)));
      artifact.createdBy().ifPresent(uri -> rendering.put(CREATED_BY, uri.toString()));
      artifact.lastUpdatedOn().ifPresent(time -> rendering.put(MODIFIED_ON, TimestampPolicy.format(time)));
      artifact.modifiedBy().ifPresent(uri -> rendering.put(MODIFIED_BY, uri.toString()));
    }
    artifact.annotations().filter(a -> !a.isEmpty()).ifPresent(annotations -> {
      LinkedHashMap<String, Object> annotationsRendering = new LinkedHashMap<>();
      for (Map.Entry<String, AnnotationValue> entry : annotations.annotations().entrySet()) {
        LinkedHashMap<String, Object> body = new LinkedHashMap<>();
        switch (entry.getValue()) {
          case LiteralAnnotationValue literal -> body.put(VALUE, literal.getValue());
          case IriAnnotationValue iri -> body.put(ID, iri.getValue().toString());
        }
        annotationsRendering.put(entry.getKey(), body);
      }
      rendering.put(ANNOTATIONS, annotationsRendering);
    });
    if (!artifact.extensions().isEmpty()) {
      var extensions = new LinkedHashMap<String, Object>();
      var prefixes = new LinkedHashMap<String, String>();
      artifact.extensions().prefixes().forEach((key, iri) -> prefixes.put(key, iri.toString()));
      extensions.put("prefixes", prefixes);
      extensions.put("properties", Map.of());
      rendering.put("extensions", extensions);
    }
    return rendering;
  }

  /** The minimal form: the compact form without the IRI. */
  public static LinkedHashMap<String, Object> renderMinimal(ValueConstraintArtifact artifact)
  {
    return new YamlValueConstraintRenderer(true).renderValueConstraintArtifact(
      ValueConstraintArtifact.builder(artifact).withoutJsonLdId().build());
  }
}
