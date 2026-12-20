package org.metadatacenter.artifacts.model.core;

import org.metadatacenter.artifacts.model.core.fields.XsdDatatype;
import org.metadatacenter.model.validation.DurationPolicy;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateListFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateAtMostOneFieldInstanceType;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateOptionalFieldNotNull;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_ID;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_LANGUAGE;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_TYPE;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_VALUE;
import static org.metadatacenter.model.ModelNodeNames.RDFS_LABEL;
import static org.metadatacenter.model.ModelNodeNames.SKOS_NOTATION;
import static org.metadatacenter.model.ModelNodeNames.SKOS_PREFLABEL;

public sealed interface DurationFieldInstance extends FieldInstanceArtifact, LiteralFieldInstance
{
  URI TYPE = XsdDatatype.DURATION.toUri();

  static boolean hasDurationType(List<URI> types)
  {
    return types.size() == 1 && (TYPE.toString().equals(types.get(0).toString())
      || XsdDatatype.DURATION.getText().equals(types.get(0).toString()));
  }

  static DurationFieldInstance create(List<URI> jsonLdTypes, Optional<String> jsonLdValue)
  {
    return new DurationFieldInstanceRecord(jsonLdTypes, Optional.empty(), jsonLdValue,
      Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
  }

  static DurationFieldInstanceBuilder builder()
  {
    return new DurationFieldInstanceBuilder();
  }

  static DurationFieldInstanceBuilder builder(DurationFieldInstance durationFieldInstance)
  {
    return new DurationFieldInstanceBuilder(durationFieldInstance);
  }

  final class DurationFieldInstanceBuilder extends FieldInstanceArtifactBuilder
  {
    public DurationFieldInstanceBuilder() {}

    public DurationFieldInstanceBuilder(DurationFieldInstance durationFieldInstance) {
      super(durationFieldInstance);
    }

    public DurationFieldInstanceBuilder withValue(String value)
    {
      super.withJsonLdValue(value);
      return this;
    }

    public DurationFieldInstance build()
    {
      return create(jsonLdTypes, jsonLdValue);
    }
  }
}

record DurationFieldInstanceRecord(List<URI> jsonLdTypes, Optional<URI> jsonLdId, Optional<String> jsonLdValue,
                               Optional<String> label, Optional<String> notation, Optional<String> preferredLabel,
                               Optional<String> language)
  implements DurationFieldInstance
{
  public DurationFieldInstanceRecord
  {
    validateListFieldNotNull(this, jsonLdTypes, JSON_LD_TYPE);
    validateAtMostOneFieldInstanceType(this, jsonLdTypes);
    validateOptionalFieldNotNull(this, jsonLdValue, JSON_LD_VALUE);
    validateOptionalFieldNotNull(this, jsonLdId, JSON_LD_ID);
    validateOptionalFieldNotNull(this, label, RDFS_LABEL);
    validateOptionalFieldNotNull(this, language, JSON_LD_LANGUAGE);
    validateOptionalFieldNotNull(this, notation, SKOS_NOTATION);
    validateOptionalFieldNotNull(this, preferredLabel, SKOS_PREFLABEL);
    if (!jsonLdTypes.isEmpty() && !DurationFieldInstance.hasDurationType(jsonLdTypes))
      throw new IllegalArgumentException("Expected xsd:duration");
    jsonLdTypes = List.of(TYPE);
    if (jsonLdValue.isPresent() && !DurationPolicy.isValidLiteral(jsonLdValue.get()))
      throw new IllegalArgumentException("Invalid xsd:duration literal");
  }
}
