package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Explicit fidelity grade of a FHIR R4/R5 ValueSet import or export.
 */
public enum FhirExchangeFidelity
{
  /** Plain FHIR preserves every rule, code identity, and exact release pin without ambiguity. */
  EXACT("exact"),
  /** Exact round-trip requires the accompanying {@code codeMapping} and/or {@code cedar-source-pin} extension. */
  EXACT_WITH_CODE_MAPPING("exact-with-code-mapping"),
  /** Converted with explicit diagnostics because pin precision or rule fidelity was degraded. */
  LOSSY("lossy"),
  /** Refused because one or more rules, systems, or pins cannot be represented safely. */
  UNSUPPORTED("unsupported");

  private final String wireValue;

  FhirExchangeFidelity(String wireValue)
  {
    this.wireValue = wireValue;
  }

  @JsonValue
  public String wireValue()
  {
    return wireValue;
  }

  @Override
  public String toString()
  {
    return wireValue;
  }
}
