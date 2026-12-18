package org.metadatacenter.artifacts.model.core;

import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.TemporalRules;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.metadatacenter.model.validation.FieldValuePolicy;
import org.metadatacenter.model.validation.ValidationFinding;
import org.metadatacenter.artifacts.model.core.fields.InputTimeFormat;
import org.metadatacenter.artifacts.model.core.fields.TemporalDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.TemporalValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.core.ui.TemporalFieldUi;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBinding;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBindings;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintException;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFailure;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_TYPE_URI;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_OBJECT;

public sealed interface TemporalField extends FieldSchemaArtifact
{
  @Override TemporalField withExtensions(SchemaExtensions extensions);

  @Override TemporalField withValueConstraintBinding(Optional<ValueConstraintBinding> binding,
    Optional<ValueConstraints> valueConstraints);

  /**
   * The temporal type a field with an unresolved binding holds until a projection supplies the revision's.
   *
   * <p>The field states no temporal type of its own, but its value constraints need one, and its own default is
   * checked against that type and the field's presentation. The placeholder is the first of {@code xsd:dateTime},
   * {@code xsd:date} and {@code xsd:time} under which the field's default is valid, or {@code xsd:dateTime} when
   * there is no default or none is valid. It is never a rule: no renderer writes it, no projection reads it, and
   * the projection checks the default again against the revision's type.
   */
  static XsdTemporalDatatype unresolvedTemporalType(TemporalFieldUi fieldUi,
    Optional<TemporalDefaultValue> defaultValue)
  {
    if (defaultValue.isEmpty())
      return XsdTemporalDatatype.DATETIME;
    for (XsdTemporalDatatype candidate : List.of(XsdTemporalDatatype.DATETIME, XsdTemporalDatatype.DATE,
      XsdTemporalDatatype.TIME)) {
      try {
        TemporalValueConstraints.create(candidate, defaultValue, false, false, false);
      } catch (IllegalStateException | IllegalArgumentException invalid) {
        continue;
      }
      if (fieldUi.awaitingRules() || TemporalFieldRecord.defaultFindings(fieldUi, candidate, defaultValue.get().value()).isEmpty())
        return candidate;
    }
    return XsdTemporalDatatype.DATETIME;
  }

  static TemporalField create(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
    String name, String description, Optional<String> identifier, Optional<Version> version, Optional<Status> status,
    Optional<URI> previousVersion, Optional<URI> derivedFrom, boolean isMultiple, Optional<Integer> minItems,
    Optional<Integer> maxItems, Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy,
    Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn, Optional<String> preferredLabel,
    List<String> alternateLabels, Optional<String> language, TemporalFieldUi fieldUi,
    Optional<ValueConstraints> valueConstraints, Optional<Annotations> annotations, String internalName,
    String internalDescription)
  {
    return new TemporalFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status,
      previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn,
      lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName,
      internalDescription);
  }

  static TemporalFieldBuilder builder() {return new TemporalFieldBuilder();}

  static TemporalFieldBuilder builder(TemporalField temporalField) {return new TemporalFieldBuilder(temporalField);}

  final class TemporalFieldBuilder extends FieldSchemaArtifactBuilder<TemporalField.TemporalFieldBuilder>
      implements TemporalDefaultableFieldBuilder
  {
    private final TemporalFieldUi.TemporalFieldUiBuilder fieldUiBuilder;
    private final TemporalValueConstraints.TemporalValueConstraintsBuilder valueConstraintsBuilder;
    private Optional<ValueConstraintBinding> valueConstraintBinding = Optional.empty();
    private Optional<TemporalDefaultValue> defaultValue = Optional.empty();
    private boolean temporalTypeStated = false;

    public TemporalFieldBuilder()
    {
      super(JSON_SCHEMA_OBJECT, FIELD_SCHEMA_ARTIFACT_TYPE_URI);
      this.fieldUiBuilder = TemporalFieldUi.builder();
      this.valueConstraintsBuilder = TemporalValueConstraints.builder();
    }

    /** A builder from an existing field. The field's binding, if any, carries over to what the builder builds. */
    public TemporalFieldBuilder(TemporalField temporalField)
    {
      super(temporalField);
      this.fieldUiBuilder = TemporalFieldUi.builder(temporalField.fieldUi().asTemporalFieldUi());
      this.valueConstraintsBuilder = temporalField.valueConstraints()
        .map(vc -> TemporalValueConstraints.builder(vc.asTemporalValueConstraints()))
        .orElseGet(TemporalValueConstraints::builder);
      this.valueConstraintBinding = temporalField.valueConstraintBinding();
      this.defaultValue = temporalField.valueConstraints()
        .flatMap(vc -> vc.asTemporalValueConstraints().defaultValue());
    }

    /**
     * Binds the field to an exact published revision. The field states no temporal type of its own; its effective
     * type comes from the revision when a projection supplies it. Only legacy revisions take granularity and zone from the field.
     * Clock format, default and flags stay local. Stating a temporal type as well is refused.
     */
    public TemporalFieldBuilder withValueConstraintBinding(ValueConstraintReference reference)
    {
      withJsonLdContext(new LinkedHashMap<>(FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS));
      this.valueConstraintBinding = Optional.of(ValueConstraintBinding.unresolved(reference));
      return this;
    }

    @Override public TemporalFieldBuilder withRequiredValue(boolean requiredValue)
    {
      valueConstraintsBuilder.withRequiredValue(requiredValue);
      return this;
    }

    @Override public TemporalFieldBuilder withRecommendedValue(boolean recommendedValue)
    {
      valueConstraintsBuilder.withRecommendedValue(recommendedValue);
      return this;
    }

    @Override public TemporalFieldBuilder withHidden(boolean hidden)
    {
      fieldUiBuilder.withHidden(hidden);
      return this;
    }

    public TemporalFieldBuilder withContinuePreviousLine(boolean continuePreviousLine)
    {
      fieldUiBuilder.withContinuePreviousLine(continuePreviousLine);
      return this;
    }

    /** @deprecated This field type does not support value recommendations. */
    @Deprecated
    public TemporalFieldBuilder withValueRecommendationEnabled(boolean valueRecommendationEnabled)
    {
      fieldUiBuilder.withValueRecommendationEnabled(valueRecommendationEnabled);
      return this;
    }

    public TemporalFieldBuilder withTemporalRules(TemporalRules rules)
    {
      withTemporalType(rules.temporalType());
      valueConstraintsBuilder.withTemporalRules(rules);
      rules.granularity().ifPresent(fieldUiBuilder::withTemporalGranularity);
      rules.timezoneEnabled().ifPresent(fieldUiBuilder::withTimezoneEnabled);
      return this;
    }

    public TemporalFieldBuilder withTemporalType(XsdTemporalDatatype temporalType)
    {
      withJsonLdContext(new LinkedHashMap<>(FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS));
      valueConstraintsBuilder.withTemporalType(temporalType);
      temporalTypeStated = true;
      return this;
    }

    public TemporalFieldBuilder withTemporalGranularity(TemporalGranularity temporalGranularity)
    {
      fieldUiBuilder.withTemporalGranularity(temporalGranularity);
      return this;
    }

    public TemporalFieldBuilder withInputTimeFormat(InputTimeFormat inputTimeFormat)
    {
      fieldUiBuilder.withInputTimeFormat(inputTimeFormat);
      return this;
    }

    public TemporalFieldBuilder withTimeZoneEnabled(boolean timeZoneEnabled)
    {
      fieldUiBuilder.withTimezoneEnabled(timeZoneEnabled);
      return this;
    }

    public TemporalFieldBuilder withDefaultValue(String defaultValue)
    {
      valueConstraintsBuilder.withDefaultValue(defaultValue);
      this.defaultValue = Optional.of(new TemporalDefaultValue(defaultValue));
      return this;
    }

    public TemporalField build()
    {
      TemporalFieldUi fieldUi = valueConstraintBinding.isPresent() ? fieldUiBuilder.buildBound() : fieldUiBuilder.build();
      withFieldUi(fieldUi);
      if (valueConstraintBinding.isPresent() && !valueConstraintBinding.get().isResolved()) {
        if (temporalTypeStated)
          throw new ValueConstraintException(ValueConstraintFailure.MIXED_INLINE_AND_BOUND,
            "an unresolved bound temporal field must not state a temporal type", "/temporalType");
        valueConstraintsBuilder.withTemporalType(unresolvedTemporalType(fieldUi, defaultValue));
      }
      withValueConstraints(valueConstraintsBuilder.build());
      return create(jsonLdContext, jsonLdTypes, jsonLdId, nameToBuild(), description, identifier, version, status,
        previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn,
        lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUiToBuild().asTemporalFieldUi(), valueConstraints,
        annotations, internalName, internalDescription).withExtensions(extensions)
        .withValueConstraintBinding(valueConstraintBinding, valueConstraints);
    }
  }
}

record TemporalFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                           String name, String description, Optional<String> identifier, Optional<Version> version,
                           Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                           boolean isMultiple, Optional<Integer> minItems, Optional<Integer> maxItems,
                           Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy,
                           Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                           Optional<String> preferredLabel, List<String> alternateLabels, Optional<String> language,
                           TemporalFieldUi fieldUi, Optional<ValueConstraints> valueConstraints,
                           Optional<Annotations> annotations, String internalName, String internalDescription, SchemaExtensions extensions,
                           Optional<ValueConstraintBinding> valueConstraintBinding)
  implements TemporalField
{
  public TemporalFieldRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes, Optional<URI> jsonLdId,
                           String name, String description, Optional<String> identifier, Optional<Version> version,
                           Optional<Status> status, Optional<URI> previousVersion, Optional<URI> derivedFrom,
                           boolean isMultiple, Optional<Integer> minItems, Optional<Integer> maxItems,
                           Optional<URI> propertyUri, Optional<URI> createdBy, Optional<URI> modifiedBy,
                           Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                           Optional<String> preferredLabel, List<String> alternateLabels, Optional<String> language,
                           TemporalFieldUi fieldUi, Optional<ValueConstraints> valueConstraints,
                           Optional<Annotations> annotations, String internalName, String internalDescription) {
    this(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version, status, previousVersion,
      derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy, createdOn, lastUpdatedOn,
      preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations, internalName,
      internalDescription, SchemaExtensions.empty(), Optional.empty());
  }

  @Override public TemporalField withExtensions(SchemaExtensions extensions) {
    return new TemporalFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version,
      status, previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy,
      createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, fieldUi, valueConstraints, annotations,
      internalName, internalDescription, extensions, valueConstraintBinding);
  }

  @Override public TemporalField withValueConstraintBinding(Optional<ValueConstraintBinding> valueConstraintBinding,
    Optional<ValueConstraints> valueConstraints) {
    TemporalFieldUi ui = fieldUi;
    if (valueConstraints.orElse(null) instanceof TemporalValueConstraints temporal) {
      boolean shared = temporal.temporalGranularity().isPresent();
      if (this.valueConstraintBinding.isPresent() && !this.valueConstraintBinding.get().isResolved()
        && valueConstraintBinding.filter(ValueConstraintBinding::isResolved).isPresent()
        && fieldUi.awaitingRules() != shared)
        throw new ValueConstraintException(ValueConstraintFailure.MIXED_INLINE_AND_BOUND,
          "Temporal field settings do not match the pinned revision's rule ownership", "/granularity");
      if (shared)
        ui = TemporalFieldUi.create(temporal.temporalGranularity().orElseThrow(), fieldUi.inputTimeFormat(),
          temporal.timezoneEnabled(), fieldUi.hidden(), fieldUi.continuePreviousLine());
    }
    return new TemporalFieldRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, identifier, version,
      status, previousVersion, derivedFrom, isMultiple, minItems, maxItems, propertyUri, createdBy, modifiedBy,
      createdOn, lastUpdatedOn, preferredLabel, alternateLabels, language, ui, valueConstraints, annotations,
      internalName, internalDescription, extensions, valueConstraintBinding);
  }

  public TemporalFieldRecord
  {
    java.util.Objects.requireNonNull(extensions, "extensions");
    ValueConstraintBindings.validate(ValueConstraintBindings.BindableKind.TEMPORAL, valueConstraints,
      valueConstraintBinding);
    FieldSchemaArtifactInvariants.validateMetadata(this, jsonLdId, description, identifier, version, status,
      previousVersion, derivedFrom, createdBy, modifiedBy, createdOn, lastUpdatedOn, internalName, internalDescription);
    FieldSchemaArtifactInvariants.validate(this, name, jsonLdContext, jsonLdTypes,
      preferredLabel, alternateLabels, minItems, maxItems, propertyUri, language,
      fieldUi, valueConstraints, annotations);
    if (valueConstraintBinding.isPresent() && !valueConstraintBinding.get().isResolved()) {
      // An unresolved field states no temporal type, so it holds exactly the placeholder its own settings select.
      TemporalValueConstraints temporal = valueConstraints.orElseThrow().asTemporalValueConstraints();
      if (temporal.temporalGranularity().isPresent() || temporal.temporalType() != TemporalField.unresolvedTemporalType(fieldUi, temporal.defaultValue()))
        throw new ValueConstraintException(ValueConstraintFailure.MIXED_INLINE_AND_BOUND,
          "an unresolved bound temporal field must not state a temporal type", "/temporalType");
    }
    if (valueConstraints.orElse(null) instanceof TemporalValueConstraints rules && rules.temporalGranularity().isPresent()
      && (fieldUi.temporalGranularity() != rules.temporalGranularity().get()
      || !fieldUi.timezoneEnabled().equals(rules.timezoneEnabled())))
      throw new IllegalArgumentException("Conflicting temporal settings in _ui and _valueConstraints");
    minItems = FieldSchemaArtifactInvariants.heldMinItems(isMultiple, minItems);
    if (valueConstraints.isPresent() && valueConstraints.get() instanceof TemporalValueConstraints temporal
        && temporal.temporalGranularity().isEmpty() && !fieldUi.awaitingRules() && temporal.defaultValue().isPresent()) {
      var findings = defaultFindings(fieldUi, temporal.temporalType(), temporal.defaultValue().get().value());
      if (!findings.isEmpty()) throw new IllegalStateException(findings.get(0).message());
    }
    jsonLdContext = FieldSchemaArtifactInvariants.canonicalContext(fieldUi);
    jsonLdTypes = List.copyOf(jsonLdTypes);
    alternateLabels = List.copyOf(alternateLabels);
  }

  /** What the field value policy finds wrong with a default under a temporal type and the field's presentation. */
  static List<ValidationFinding> defaultFindings(TemporalFieldUi fieldUi, XsdTemporalDatatype temporalType,
    String defaultValue)
  {
    var field = JsonNodeFactory.instance.objectNode();
    field.putObject("_ui").put("inputType", "temporal")
        .put("temporalGranularity", fieldUi.temporalGranularity().getText())
        .put("timezoneEnabled", fieldUi.timezoneEnabled().orElse(false));
    field.putObject("_valueConstraints").put("temporalType", temporalType.getText());
    return FieldValuePolicy.validate(defaultValue, field, "/_valueConstraints/defaultValue", true);
  }

  @Override public LinkedHashMap<String, URI> jsonLdContext()
  {
    return ModelCollections.copyMap(jsonLdContext);
  }
}
