package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Objects;

/**
 * One machine-readable finding emitted during FHIR ValueSet import or export.
 */
public record FhirExchangeDiagnostic(Severity severity, String code, String path, String message)
{
  public enum Severity
  {
    ERROR("error"),
    WARNING("warning"),
    INFO("info");

    private final String wireValue;

    Severity(String wireValue)
    {
      this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue()
    {
      return wireValue;
    }
  }

  public FhirExchangeDiagnostic
  {
    Objects.requireNonNull(severity, "severity");
    Objects.requireNonNull(code, "code");
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(message, "message");
  }

  public static FhirExchangeDiagnostic error(String code, String path, String message)
  {
    return new FhirExchangeDiagnostic(Severity.ERROR, code, path, message);
  }

  public static FhirExchangeDiagnostic warning(String code, String path, String message)
  {
    return new FhirExchangeDiagnostic(Severity.WARNING, code, path, message);
  }

  public static FhirExchangeDiagnostic info(String code, String path, String message)
  {
    return new FhirExchangeDiagnostic(Severity.INFO, code, path, message);
  }
}
