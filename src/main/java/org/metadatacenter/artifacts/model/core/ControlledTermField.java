package org.metadatacenter.artifacts.model.core;

import org.metadatacenter.artifacts.model.core.fields.FieldInputType;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraintsAction;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueSetValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.core.ui.FieldUi;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBinding;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBindings;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_TYPE_URI;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_OBJECT;

public sealed interface ControlledTermField extends FieldSchemaArtifact
{
  @Override ControlledTermField withExtensions(SchemaExtensions extensions);

  @Override ControlledTermField withValueConstraintBinding(Optional<ValueConstraintBinding> binding,
    Optional<ValueConstraints> valueConstraints);

  static ControlledTermField create(String internalName, String internalDescription,
    LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
    String name, String description, Optional<String> identifier, Optional<Version> version,
    Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom, boolean isMultiple,
    Optional<Integer> minItems, Optional<Integer> maxItems, Optional<URI> propertyUri, Optional<URI> createdBy,
    Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
    Optional<String> preferredLabel, List<String> alternateLabels,
    Optional<String> language, FieldUi fieldUi, Optional<ValueConstraints> valueConstraints,
    Optional<Annotations> annotations)
  {
    return new ControlledTermFieldRecord(internalName, internalDescription,
      jsonLdContext, jsonLdTypes, jsonLdId,
      name, description, identifier, version,
      status, previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri,
      createdBy, modifiedBy, createdOn, lastUpdatedOn,
      preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations);
  }

  static ControlledTermFieldBuilder builder() { return new ControlledTermFieldBuilder(); }

  static ControlledTermFieldBuilder builder(ControlledTermField controlledTermField) {
    return new ControlledTermFieldBuilder(controlledTermField);
  }

  final class ControlledTermFieldBuilder extends FieldSchemaArtifactBuilder<ControlledTermField.ControlledTermFieldBuilder>
      implements ControlledTermDefaultableFieldBuilder
  {
    private final FieldUi.Builder fieldUiBuilder;
    private final ControlledTermValueConstraints.ControlledTermValueConstraintsBuilder valueConstraintsBuilder;
    private Optional<ValueConstraintBinding> valueConstraintBinding = Optional.empty();

    public ControlledTermFieldBuilder()
    {
      super(JSON_SCHEMA_OBJECT, FIELD_SCHEMA_ARTIFACT_TYPE_URI);
      withJsonLdContext(new LinkedHashMap<>(FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS));
      this.valueConstraintsBuilder = ControlledTermValueConstraints.builder();
      this.fieldUiBuilder = FieldUi.builder().withInputType(FieldInputType.TEXTFIELD);
    }

    /** A builder from an existing field. The field's binding, if any, carries over to what the builder builds. */
    public ControlledTermFieldBuilder(ControlledTermField controlledTermField)
    {
      super(controlledTermField);
      this.fieldUiBuilder = FieldUi.builder(controlledTermField.fieldUi());
      this.valueConstraintsBuilder = controlledTermField.valueConstraints()
        .map(vc -> ControlledTermValueConstraints.builder(vc.asControlledTermValueConstraints()))
        .orElseGet(ControlledTermValueConstraints::builder);
      this.valueConstraintBinding = controlledTermField.valueConstraintBinding();
    }

    /**
     * Binds the field to an exact published revision. The field states no entries of its own; its effective
     * entries come from the revision when a projection supplies it.
     */
    public ControlledTermFieldBuilder withValueConstraintBinding(ValueConstraintReference reference)
    {
      this.valueConstraintBinding = Optional.of(ValueConstraintBinding.unresolved(reference));
      return this;
    }

    @Override public ControlledTermFieldBuilder withRequiredValue(boolean requiredValue)
    {
      valueConstraintsBuilder.withRequiredValue(requiredValue);
      return this;
    }

    @Override public ControlledTermFieldBuilder withRecommendedValue(boolean recommendedValue)
    {
      valueConstraintsBuilder.withRecommendedValue(recommendedValue);
      return this;
    }

    @Override public ControlledTermFieldBuilder withHidden(boolean hidden)
    {
      fieldUiBuilder.withHidden(hidden);
      return this;
    }

    public ControlledTermFieldBuilder withValueRecommendationEnabled(boolean valueRecommendationEnabled)
    {
      fieldUiBuilder.withValueRecommendationEnabled(valueRecommendationEnabled);
      return this;
    }

    public ControlledTermFieldBuilder withContinuePreviousLine(boolean continuePreviousLine)
    {
      fieldUiBuilder.withContinuePreviousLine(continuePreviousLine);
      return this;
    }

    /** Adds an ontology entry named by its acronym, with no service address. */
    public ControlledTermFieldBuilder withOntologyValueConstraint(String acronym, String name)
    {
      valueConstraintsBuilder.withOntologyValueConstraint(
        new OntologyValueConstraint(acronym, name, Optional.empty()));
      return this;
    }

    /** Adds an ontology entry named by its acronym, with no service address. */
    public ControlledTermFieldBuilder withOntologyValueConstraint(String acronym, String name, Integer numTerms)
    {
      valueConstraintsBuilder.withOntologyValueConstraint(
        new OntologyValueConstraint(acronym, name, Optional.of(numTerms)));
      return this;
    }

    /** Adds an ontology entry that states the given service address, as a stored entry may. */
    public ControlledTermFieldBuilder withOntologyValueConstraint(URI uri, String acronym, String name)
    {
      valueConstraintsBuilder.withOntologyValueConstraint(
        new OntologyValueConstraint(uri, acronym, name, Optional.empty()));
      return this;
    }

    /** Adds an ontology entry that states the given service address, as a stored entry may. */
    public ControlledTermFieldBuilder withOntologyValueConstraint(URI uri, String acronym, String name,
      Integer numTerms)
    {
      valueConstraintsBuilder.withOntologyValueConstraint(
        new OntologyValueConstraint(uri, acronym, name, Optional.of(numTerms)));
      return this;
    }

    /** Accepts a pre-built constraint (e.g. a frozen one carrying iri / sourceSystem / version). */
    public ControlledTermFieldBuilder withOntologyValueConstraint(OntologyValueConstraint constraint)
    {
      valueConstraintsBuilder.withOntologyValueConstraint(constraint);
      return this;
    }

    public ControlledTermFieldBuilder withValueSetValueConstraint(URI uri, String vsCollection, String name)
    {
      valueConstraintsBuilder.withValueSetValueConstraint(
        new ValueSetValueConstraint(uri, vsCollection, name, Optional.empty()));
      return this;
    }

    public ControlledTermFieldBuilder withValueSetValueConstraint(URI uri, String vsCollection, String name,
      Integer numberOfTerms)
    {
      valueConstraintsBuilder.withValueSetValueConstraint(
        new ValueSetValueConstraint(uri, vsCollection, name, Optional.of(numberOfTerms)));
      return this;
    }

    public ControlledTermFieldBuilder withClassValueConstraint(URI uri, String source, String label, String prefLabel,
      ValueType type)
    {
      valueConstraintsBuilder.withClassValueConstraint(new ClassValueConstraint(uri, source, label, prefLabel, type));
      return this;
    }

    public ControlledTermFieldBuilder withBranchValueConstraint(URI uri, String source, String acronym, String name,
      int maxDepth)
    {
      valueConstraintsBuilder.withBranchValueConstraint(
        new BranchValueConstraint(uri, source, acronym, name, maxDepth));
      return this;
    }

    /** Accepts a complete constraint, including source, version and public links. */
    public ControlledTermFieldBuilder withBranchValueConstraint(BranchValueConstraint constraint)
    {
      valueConstraintsBuilder.withBranchValueConstraint(constraint);
      return this;
    }

    /** Whether the field admits inactive terms, such as retired or deprecated ones. The default is false. */
    public ControlledTermFieldBuilder withIncludeInactive(boolean includeInactive)
    {
      valueConstraintsBuilder.withIncludeInactive(includeInactive);
      return this;
    }

    /** Accepts a complete constraint, including source, version and public links. */
    public ControlledTermFieldBuilder withClassValueConstraint(ClassValueConstraint constraint)
    {
      valueConstraintsBuilder.withClassValueConstraint(constraint);
      return this;
    }

    /** Accepts a complete constraint, including source, version and public links. */
    public ControlledTermFieldBuilder withValueSetValueConstraint(ValueSetValueConstraint constraint)
    {
      valueConstraintsBuilder.withValueSetValueConstraint(constraint);
      return this;
    }

    public ControlledTermFieldBuilder withValueConstraintsAction(URI termUri, String source, ValueType type,
      ValueConstraintsActionType action, URI sourceUri, Integer to)
    {
      valueConstraintsBuilder.withValueConstraintsAction(
        new ControlledTermValueConstraintsAction(termUri, source, type, action, Optional.of(sourceUri),
          Optional.of(to)));
      return this;
    }

    /** Adds an action that states no position, which a deletion does not need. */
    public ControlledTermFieldBuilder withValueConstraintsAction(URI termUri, String source, ValueType type,
      ValueConstraintsActionType action, URI sourceUri)
    {
      valueConstraintsBuilder.withValueConstraintsAction(
        new ControlledTermValueConstraintsAction(termUri, source, type, action, Optional.of(sourceUri),
          Optional.empty()));
      return this;
    }

    public ControlledTermFieldBuilder withDefaultValue(URI uri, String label)
    {
      valueConstraintsBuilder.withDefaultValue(uri, label);
      return this;
    }

    public ControlledTermField build()
    {
      withFieldUi(fieldUiBuilder.build());
      withValueConstraints(valueConstraintsBuilder.build());
      // A composed snapshot is valid only together with its binding, so it is attached with the binding.
      boolean composed = valueConstraints.orElse(null) instanceof ControlledTermValueConstraints coded
        && coded.isComposed();
      return create(internalName, internalDescription, jsonLdContext,
        jsonLdTypes, jsonLdId, nameToBuild(), description, identifier, version, status, previousVersion,
        derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn,
        preferredLabel, alternateLabels, language, fieldUiToBuild(), composed ? Optional.empty() : valueConstraints,
        annotations).withExtensions(extensions)
        .withValueConstraintBinding(valueConstraintBinding, valueConstraints);
    }
  }
}

record ControlledTermFieldRecord(String internalName, String internalDescription,
                                 LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                                 String name, String description, Optional<String> identifier,
                                 Optional<Version> version, Optional<Status> status,
                                 Optional<URI> previousVersion, Optional<URI> derivedFrom,
                                 boolean isMultiple, Optional<Integer> minItems, Optional<Integer> maxItems,
                                 Optional<URI> propertyUri,
                                 Optional<URI> createdBy, Optional<URI> modifiedBy,
                                 Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                                 Optional<String> preferredLabel, List<String> alternateLabels,
                                 Optional<String> language, FieldUi fieldUi, Optional<ValueConstraints> valueConstraints,
                                 Optional<Annotations> annotations, SchemaExtensions extensions,
                                 Optional<ValueConstraintBinding> valueConstraintBinding)
implements ControlledTermField
{
  public ControlledTermFieldRecord(String internalName, String internalDescription,
                                 LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                                 String name, String description, Optional<String> identifier,
                                 Optional<Version> version, Optional<Status> status,
                                 Optional<URI> previousVersion, Optional<URI> derivedFrom,
                                 boolean isMultiple, Optional<Integer> minItems, Optional<Integer> maxItems,
                                 Optional<URI> propertyUri,
                                 Optional<URI> createdBy, Optional<URI> modifiedBy,
                                 Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                                 Optional<String> preferredLabel, List<String> alternateLabels,
                                 Optional<String> language, FieldUi fieldUi, Optional<ValueConstraints> valueConstraints,
                                 Optional<Annotations> annotations) {
    this(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status, previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, SchemaExtensions.empty(), Optional.empty());
  }

  @Override public ControlledTermField withExtensions(SchemaExtensions extensions) {
    return new ControlledTermFieldRecord(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId,
      name, description, identifier, version, status, previousVersion, derivedFrom, isMultiple, minItems, maxItems,
      propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language,
      fieldUi, valueConstraints, annotations, extensions, valueConstraintBinding);
  }

  @Override public ControlledTermField withValueConstraintBinding(
    Optional<ValueConstraintBinding> valueConstraintBinding, Optional<ValueConstraints> valueConstraints) {
    return new ControlledTermFieldRecord(internalName, internalDescription, jsonLdContext, jsonLdTypes, jsonLdId,
      name, description, identifier, version, status, previousVersion, derivedFrom, isMultiple, minItems, maxItems,
      propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language,
      fieldUi, valueConstraints, annotations, extensions, valueConstraintBinding);
  }

  public ControlledTermFieldRecord
  {
    java.util.Objects.requireNonNull(extensions, "extensions");
    ValueConstraintBindings.validate(ValueConstraintBindings.BindableKind.CONTROLLED_TERM, valueConstraints,
      valueConstraintBinding);
    FieldSchemaArtifactInvariants.validateMetadata(this, jsonLdId, description, identifier, version, status,
      previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, internalName, internalDescription);
    FieldSchemaArtifactInvariants.validate(this, name, jsonLdContext, jsonLdTypes,
      preferredLabel, alternateLabels, minItems, maxItems, propertyUri, language,
      fieldUi, valueConstraints, annotations);
    minItems = FieldSchemaArtifactInvariants.heldMinItems(isMultiple, minItems);
    jsonLdContext = FieldSchemaArtifactInvariants.canonicalContext(fieldUi);
    jsonLdTypes = List.copyOf(jsonLdTypes);
    alternateLabels = List.copyOf(alternateLabels);
  }

  @Override public LinkedHashMap<String, URI> jsonLdContext()
  {
    return ModelCollections.copyMap(jsonLdContext);
  }
}
