package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;

/**
 * Supported FHIR release targets for bidirectional ValueSet exchange.
 */
public enum FhirVersion
{
  R4("4.0.1", "fhir-r4"),
  R5("5.0.0", "fhir-r5");

  private final String release;
  private final String formatToken;

  FhirVersion(String release, String formatToken)
  {
    this.release = release;
    this.formatToken = formatToken;
  }

  /** Semantic release string, e.g. {@code 4.0.1} or {@code 5.0.0}. */
  public String release()
  {
    return release;
  }

  /** REST download / CLI format token, e.g. {@code fhir-r4} or {@code fhir-r5}. */
  public String formatToken()
  {
    return formatToken;
  }

  /** FHIR R5 introduced the {@code descendent-leaf} filter operator; R4 does not define it. */
  public boolean supportsDescendantLeaf()
  {
    return this == R5;
  }

  public static Optional<FhirVersion> fromFormatToken(@Nullable String raw)
  {
    if (raw == null) {
      return Optional.empty();
    }
    String norm = raw.trim().toLowerCase(Locale.ROOT);
    for (FhirVersion v : values()) {
      if (v.formatToken.equals(norm) || v.name().toLowerCase(Locale.ROOT).equals(norm)
          || v.release.equals(norm)
          || (v == R4 && ("4.0".equals(norm) || "4".equals(norm)))
          || (v == R5 && ("5.0".equals(norm) || "5".equals(norm)))) {
        return Optional.of(v);
      }
    }
    return Optional.empty();
  }
}
