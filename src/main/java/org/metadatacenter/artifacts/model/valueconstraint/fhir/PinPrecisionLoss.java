package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonValue;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Explicit record of any release-pin or code-mapping precision loss detected during FHIR exchange.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PinPrecisionLoss(
    String path,
    @Nullable String sourceSystem,
    @Nullable String sourceAcronym,
    @Nullable String canonicalSystem,
    @Nullable String versionId,
    @Nullable String declaredVersion,
    Reason reason,
    String detail)
{
  public enum Reason
  {
    MISSING_PUBLISHER_VERSION("missingPublisherVersion"),
    AMBIGUOUS_PUBLISHER_VERSION("ambiguousPublisherVersion"),
    IDENTICAL_CONTENT_MULTIPLE_VERSIONS("identicalContentMultipleVersions"),
    DERIVED_CODE_MAPPING("derivedCodeMapping"),
    UNHELD_VERSION_PIN("unheldVersionPin"),
    PIN_DROPPED_WITHOUT_EXTENSION("pinDroppedWithoutExtension");

    private final String wireValue;

    Reason(String wireValue)
    {
      this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue()
    {
      return wireValue;
    }
  }

  public PinPrecisionLoss
  {
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(reason, "reason");
    Objects.requireNonNull(detail, "detail");
  }
}
