package org.metadatacenter.artifacts.model.valueconstraint;

import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.Annotations;
import org.metadatacenter.artifacts.model.core.Artifact;
import org.metadatacenter.artifacts.model.core.JsonLdArtifact;
import org.metadatacenter.artifacts.model.core.MonitoredArtifact;
import org.metadatacenter.artifacts.model.core.SchemaExtensions;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.VersionedArtifact;
import org.metadatacenter.model.validation.TextPolicy;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;

/**
 * A standalone value constraint: a versioned artifact whose content is one datatype and its rules.
 *
 * <p>The artifact carries its own name, description, language and labels, independent of every field that uses
 * it. It has no widget, children, default, requiredness, multiplicity or instance of its own. Those belong to a
 * field or to the field's use in a template or element.
 *
 * <p>A field binds to one revision by its IRI and version. {@link #reference()} gives that pair for a revision that
 * has both.
 */
public record ValueConstraintArtifact(Optional<URI> jsonLdId, String name, String description,
                                      Optional<String> identifier, Optional<String> language,
                                      Optional<Version> version, Optional<Status> status,
                                      Optional<URI> previousVersion, Optional<URI> derivedFrom,
                                      Optional<URI> createdBy, Optional<URI> modifiedBy,
                                      Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                                      Optional<String> preferredLabel, List<String> alternateLabels,
                                      Optional<Annotations> annotations, ValueConstraintRules rules,
                                      SchemaExtensions extensions)
  implements Artifact, JsonLdArtifact, VersionedArtifact, MonitoredArtifact
{
  /** Compatibility constructor for callers using just the standard field context. */
  public ValueConstraintArtifact(Optional<URI> jsonLdId, String name, String description,
    Optional<String> identifier, Optional<String> language, Optional<Version> version, Optional<Status> status,
    Optional<URI> previousVersion, Optional<URI> derivedFrom, Optional<URI> createdBy, Optional<URI> modifiedBy,
    Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel,
    List<String> alternateLabels, Optional<Annotations> annotations, ValueConstraintRules rules)
  {
    this(jsonLdId, name, description, identifier, language, version, status, previousVersion, derivedFrom, createdBy,
      modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, annotations, rules, SchemaExtensions.empty());
  }

  public ValueConstraintArtifact
  {
    Objects.requireNonNull(jsonLdId, "jsonLdId");
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(description, "description");
    Objects.requireNonNull(identifier, "identifier");
    Objects.requireNonNull(language, "language");
    Objects.requireNonNull(version, "version");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(previousVersion, "previousVersion");
    Objects.requireNonNull(derivedFrom, "derivedFrom");
    Objects.requireNonNull(createdBy, "createdBy");
    Objects.requireNonNull(modifiedBy, "modifiedBy");
    Objects.requireNonNull(createdOn, "createdOn");
    Objects.requireNonNull(lastUpdatedOn, "lastUpdatedOn");
    Objects.requireNonNull(preferredLabel, "preferredLabel");
    Objects.requireNonNull(alternateLabels, "alternateLabels");
    Objects.requireNonNull(annotations, "annotations");
    Objects.requireNonNull(rules, "rules");
    Objects.requireNonNull(extensions, "extensions");
    if (!extensions.properties().isEmpty())
      throw new IllegalArgumentException("A standalone definition permits context prefixes but no extension properties");
    if (TextPolicy.isBlank(name))
      throw new IllegalArgumentException("a value constraint's name must have a visible character");
    jsonLdId.ifPresent(id -> {
      if (!ValueConstraintReference.isValueConstraintIri(id))
        throw new ValueConstraintException(ValueConstraintFailure.WRONG_REFERENCE_KIND,
          "a value constraint's IRI must identify a value-constraint revision, not " + id, "/@id");
    });
    if (rules instanceof ValueConstraintRules.CodedRules coded) {
      coded.firstResolvedReference().ifPresent(pointer -> {
        throw new ValueConstraintException(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY,
          "a definition states a reference by its id and version; only a bound field's snapshot carries the "
            + "referenced rules", pointer);
      });
      jsonLdId.ifPresent(id -> {
        if (coded.references().anyMatch(reference -> reference.reference().id().equals(id)))
          throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_CYCLE,
            "a value constraint cannot refer to itself", "/values");
      });
    }
    previousVersion.ifPresent(id -> requireAbsolute(id, "previousVersion"));
    derivedFrom.ifPresent(id -> requireAbsolute(id, "derivedFrom"));
    alternateLabels = List.copyOf(alternateLabels);
  }

  private static void requireAbsolute(URI id, String key)
  {
    if (!id.isAbsolute())
      throw new IllegalArgumentException(key + " must be an absolute IRI, not " + id);
  }

  /** The revision's exact reference, when it has both an IRI and a version. */
  public Optional<ValueConstraintReference> reference()
  {
    return jsonLdId.isPresent() && version.isPresent()
      ? Optional.of(new ValueConstraintReference(jsonLdId.get(), version.get()))
      : Optional.empty();
  }

  public String datatype()
  {
    return rules.datatype();
  }

  @Override public List<URI> jsonLdTypes()
  {
    return List.of(ValueConstraintModel.JSON_LD_TYPE_URI);
  }

  /** The context of a field, whose metadata vocabulary a value constraint shares. */
  @Override public LinkedHashMap<String, URI> jsonLdContext()
  {
    var context = new LinkedHashMap<>(FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS);
    context.putAll(extensions.prefixes());
    return context;
  }

  public static Builder builder()
  {
    return new Builder();
  }

  public static Builder builder(ValueConstraintArtifact artifact)
  {
    return new Builder(artifact);
  }

  /** Builds a value constraint. A name and rules are required; everything else is optional. */
  public static final class Builder
  {
    private Optional<URI> jsonLdId = Optional.empty();
    private @Nullable String name;
    private String description = "";
    private Optional<String> identifier = Optional.empty();
    private Optional<String> language = Optional.empty();
    private Optional<Version> version = Optional.empty();
    private Optional<Status> status = Optional.empty();
    private Optional<URI> previousVersion = Optional.empty();
    private Optional<URI> derivedFrom = Optional.empty();
    private Optional<URI> createdBy = Optional.empty();
    private Optional<URI> modifiedBy = Optional.empty();
    private Optional<OffsetDateTime> createdOn = Optional.empty();
    private Optional<OffsetDateTime> lastUpdatedOn = Optional.empty();
    private Optional<String> preferredLabel = Optional.empty();
    private List<String> alternateLabels = new ArrayList<>();
    private Optional<Annotations> annotations = Optional.empty();
    private @Nullable ValueConstraintRules rules;
    private SchemaExtensions extensions = SchemaExtensions.empty();

    private Builder() {}

    private Builder(ValueConstraintArtifact artifact)
    {
      this.jsonLdId = artifact.jsonLdId();
      this.name = artifact.name();
      this.description = artifact.description();
      this.identifier = artifact.identifier();
      this.language = artifact.language();
      this.version = artifact.version();
      this.status = artifact.status();
      this.previousVersion = artifact.previousVersion();
      this.derivedFrom = artifact.derivedFrom();
      this.createdBy = artifact.createdBy();
      this.modifiedBy = artifact.modifiedBy();
      this.createdOn = artifact.createdOn();
      this.lastUpdatedOn = artifact.lastUpdatedOn();
      this.preferredLabel = artifact.preferredLabel();
      this.alternateLabels = new ArrayList<>(artifact.alternateLabels());
      this.annotations = artifact.annotations();
      this.rules = artifact.rules();
      this.extensions = artifact.extensions();
    }

    public Builder withJsonLdId(URI jsonLdId)
    {
      this.jsonLdId = Optional.of(Objects.requireNonNull(jsonLdId, "jsonLdId"));
      return this;
    }

    public Builder withoutJsonLdId()
    {
      this.jsonLdId = Optional.empty();
      return this;
    }

    public Builder withName(String name)
    {
      this.name = Objects.requireNonNull(name, "name");
      return this;
    }

    public Builder withDescription(String description)
    {
      this.description = Objects.requireNonNull(description, "description");
      return this;
    }

    public Builder withIdentifier(String identifier)
    {
      this.identifier = Optional.of(Objects.requireNonNull(identifier, "identifier"));
      return this;
    }

    public Builder withLanguage(String language)
    {
      this.language = Optional.of(Objects.requireNonNull(language, "language"));
      return this;
    }

    public Builder withVersion(Version version)
    {
      this.version = Optional.of(Objects.requireNonNull(version, "version"));
      return this;
    }

    public Builder withStatus(Status status)
    {
      this.status = Optional.of(Objects.requireNonNull(status, "status"));
      return this;
    }

    public Builder withPreviousVersion(URI previousVersion)
    {
      this.previousVersion = Optional.of(Objects.requireNonNull(previousVersion, "previousVersion"));
      return this;
    }

    public Builder withDerivedFrom(URI derivedFrom)
    {
      this.derivedFrom = Optional.of(Objects.requireNonNull(derivedFrom, "derivedFrom"));
      return this;
    }

    public Builder withCreatedBy(URI createdBy)
    {
      this.createdBy = Optional.of(Objects.requireNonNull(createdBy, "createdBy"));
      return this;
    }

    public Builder withModifiedBy(URI modifiedBy)
    {
      this.modifiedBy = Optional.of(Objects.requireNonNull(modifiedBy, "modifiedBy"));
      return this;
    }

    public Builder withCreatedOn(OffsetDateTime createdOn)
    {
      this.createdOn = Optional.of(Objects.requireNonNull(createdOn, "createdOn"));
      return this;
    }

    public Builder withLastUpdatedOn(OffsetDateTime lastUpdatedOn)
    {
      this.lastUpdatedOn = Optional.of(Objects.requireNonNull(lastUpdatedOn, "lastUpdatedOn"));
      return this;
    }

    public Builder withPreferredLabel(String preferredLabel)
    {
      this.preferredLabel = Optional.of(Objects.requireNonNull(preferredLabel, "preferredLabel"));
      return this;
    }

    public Builder withAlternateLabels(List<String> alternateLabels)
    {
      this.alternateLabels = new ArrayList<>(Objects.requireNonNull(alternateLabels, "alternateLabels"));
      return this;
    }

    public Builder withAnnotations(Annotations annotations)
    {
      this.annotations = Optional.of(Objects.requireNonNull(annotations, "annotations"));
      return this;
    }

    public Builder withExtensions(SchemaExtensions extensions)
    {
      this.extensions = Objects.requireNonNull(extensions, "extensions");
      return this;
    }

    public Builder withRules(ValueConstraintRules rules)
    {
      this.rules = Objects.requireNonNull(rules, "rules");
      return this;
    }

    public ValueConstraintArtifact build()
    {
      if (name == null)
        throw new IllegalStateException("a value constraint needs a name");
      if (rules == null)
        throw new IllegalStateException("a value constraint needs rules");
      return new ValueConstraintArtifact(jsonLdId, name, description, identifier, language, version, status,
        previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel,
        alternateLabels, annotations, rules, extensions);
    }
  }
}
