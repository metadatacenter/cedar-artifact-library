package org.metadatacenter.artifacts.model.core;

import org.metadatacenter.artifacts.model.core.fields.XsdDatatype;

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

public sealed interface BooleanFieldInstance extends FieldInstanceArtifact, LiteralFieldInstance
{
  URI TYPE = XsdDatatype.BOOLEAN.toUri();

  static BooleanFieldInstance create(List<URI> jsonLdTypes, Optional<Boolean> booleanValue)
  {
    return new BooleanFieldInstanceRecord(jsonLdTypes, Optional.empty(), booleanValue,
      Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
  }

  static BooleanFieldInstanceBuilder builder()
  {
    return new BooleanFieldInstanceBuilder();
  }

  static BooleanFieldInstanceBuilder builder(BooleanFieldInstance booleanFieldInstance)
  {
    return new BooleanFieldInstanceBuilder(booleanFieldInstance);
  }

  final class BooleanFieldInstanceBuilder extends FieldInstanceArtifactBuilder
  {
    private Optional<Boolean> booleanValue = Optional.empty();

    public BooleanFieldInstanceBuilder() {}

    public BooleanFieldInstanceBuilder(BooleanFieldInstance booleanFieldInstance) {
      super(booleanFieldInstance);
      booleanValue = booleanFieldInstance.booleanValue();
    }

    public BooleanFieldInstanceBuilder withValue(boolean value)
    {
      booleanValue = Optional.of(value);
      return this;
    }

    public BooleanFieldInstanceBuilder withoutValue()
    {
      booleanValue = Optional.empty();
      return this;
    }

    public BooleanFieldInstance build()
    {
      return create(jsonLdTypes, booleanValue);
    }
  }
}

record BooleanFieldInstanceRecord(List<URI> jsonLdTypes, Optional<URI> jsonLdId, Optional<Boolean> booleanValue,
                               Optional<String> label, Optional<String> notation, Optional<String> preferredLabel,
                               Optional<String> language)
  implements BooleanFieldInstance
{
  public BooleanFieldInstanceRecord
  {
    validateListFieldNotNull(this, jsonLdTypes, JSON_LD_TYPE);
    validateAtMostOneFieldInstanceType(this, jsonLdTypes);
    validateOptionalFieldNotNull(this, booleanValue, JSON_LD_VALUE);
    validateOptionalFieldNotNull(this, jsonLdId, JSON_LD_ID);
    validateOptionalFieldNotNull(this, label, RDFS_LABEL);
    validateOptionalFieldNotNull(this, language, JSON_LD_LANGUAGE);
    validateOptionalFieldNotNull(this, notation, SKOS_NOTATION);
    validateOptionalFieldNotNull(this, preferredLabel, SKOS_PREFLABEL);
    if (!jsonLdTypes.isEmpty() && !jsonLdTypes.get(0).equals(TYPE) && !jsonLdTypes.get(0).toString().equals(XsdDatatype.BOOLEAN.getText()))
      throw new IllegalArgumentException("Expected xsd:boolean");
    jsonLdTypes = List.of(TYPE);
  }

  @Override public Optional<String> jsonLdValue() { return Optional.empty(); }
}
