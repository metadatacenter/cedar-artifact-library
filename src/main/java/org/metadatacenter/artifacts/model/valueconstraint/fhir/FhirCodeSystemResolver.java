package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;

import java.util.List;
import java.util.Optional;

/**
 * Pluggable resolver mirroring CEDAR terminology server's {@code POST /code-systems/resolve} batch protocol.
 */
public interface FhirCodeSystemResolver
{
  /** Standard FHIR Extension URL carrying CEDAR's exact source/version/codeMapping pin on compose groups. */
  String CEDAR_SOURCE_PIN_EXTENSION_URL =
      "https://schema.metadatacenter.org/fhir/StructureDefinition/cedar-source-pin";

  /** Standard FHIR Extension URL carrying a referenced CEDAR value constraint id and scalar version. */
  String CEDAR_REFERENCE_EXTENSION_URL =
      "https://schema.metadatacenter.org/fhir/StructureDefinition/cedar-reference";

  BatchResponse resolveBatch(BatchRequest request);

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record BatchRequest(
      @Nullable List<FhirToCedarQuery> fhirToCedar,
      @Nullable List<CedarToFhirQuery> cedarToFhir,
      @Nullable Boolean verifyUnheldLive)
  {
    public BatchRequest(
        @Nullable List<FhirToCedarQuery> fhirToCedar,
        @Nullable List<CedarToFhirQuery> cedarToFhir)
    {
      this(fhirToCedar, cedarToFhir, null);
    }

    public static BatchRequest ofFhirToCedar(List<FhirToCedarQuery> queries)
    {
      return new BatchRequest(List.copyOf(queries), null, null);
    }

    public static BatchRequest ofFhirToCedar(List<FhirToCedarQuery> queries, boolean verifyUnheldLive)
    {
      return new BatchRequest(List.copyOf(queries), null, verifyUnheldLive ? Boolean.TRUE : null);
    }

    public static BatchRequest ofCedarToFhir(List<CedarToFhirQuery> queries)
    {
      return new BatchRequest(null, List.copyOf(queries), null);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record BatchResponse(
      @Nullable String registryVersion,
      @Nullable List<FhirToCedarAnswer> fhirToCedar,
      @Nullable List<CedarToFhirAnswer> cedarToFhir)
  {
    public List<FhirToCedarAnswer> fhirToCedarOrEmpty()
    {
      return fhirToCedar == null ? List.of() : fhirToCedar;
    }

    public List<CedarToFhirAnswer> cedarToFhirOrEmpty()
    {
      return cedarToFhir == null ? List.of() : cedarToFhir;
    }
  }

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record FhirToCedarQuery(
      String system,
      @Nullable String version,
      @Nullable String code,
      @Nullable JsonNode codeMapping)
  {
    public FhirToCedarQuery(String system, @Nullable String version, @Nullable String code)
    {
      this(system, version, code, null);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record VersionTriple(
      String id,
      @Nullable String effectiveDate,
      @Nullable String declaredVersion) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  record FhirToCedarAnswer(
      String status,
      @Nullable String canonicalSystem,
      @Nullable String requestedVersion,
      @Nullable String code,
      @Nullable String sourceSystem,
      @Nullable String sourceAcronym,
      @Nullable String sourceIri,
      @Nullable String tier,
      boolean sourceHeld,
      @Nullable VersionTriple version,
      @Nullable Boolean versionAmbiguous,
      @Nullable String versionMatchKind,
      @Nullable List<VersionTriple> heldVersions,
      @Nullable String termIri,
      @Nullable String termLabel,
      @Nullable String notation,
      @Nullable Boolean termVerified,
      @Nullable String reason,
      @Nullable String detail,
      @Nullable List<String> candidates,
      @Nullable String matchedBy,
      @Nullable JsonNode codeMapping) {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record CedarToFhirQuery(
      @Nullable String sourceSystem,
      @Nullable String sourceAcronym,
      @Nullable String sourceIri,
      @Nullable String versionId,
      @Nullable String termIri,
      @Nullable JsonNode codeMapping)
  {
    public CedarToFhirQuery(
        @Nullable String sourceSystem,
        @Nullable String sourceAcronym,
        @Nullable String sourceIri,
        @Nullable String versionId,
        @Nullable String termIri)
    {
      this(sourceSystem, sourceAcronym, sourceIri, versionId, termIri, null);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record CedarToFhirAnswer(
      String status,
      @Nullable String sourceSystem,
      @Nullable String sourceAcronym,
      @Nullable String sourceIri,
      @Nullable String canonicalSystem,
      @Nullable String version,
      @Nullable String code,
      @Nullable String display,
      @Nullable String tier,
      @Nullable Boolean codeFromNotation,
      @Nullable String reason,
      @Nullable String detail,
      @Nullable JsonNode codeMapping) {}

  /**
   * Maps FHIR ValueSet canonical URLs ({@code url} / {@code version}) to and from exact published CEDAR
   * {@link ValueConstraintReference}s.
   */
  interface ValueSetReferenceResolver
  {
    ValueSetReferenceResolver NONE = new ValueSetReferenceResolver()
    {
      @Override
      public Optional<ValueConstraintReference> resolveFhirValueSet(String canonicalUrl, @Nullable String version)
      {
        return Optional.empty();
      }

      @Override
      public Optional<String> resolveCedarReference(ValueConstraintReference reference)
      {
        return Optional.empty();
      }
    };

    Optional<ValueConstraintReference> resolveFhirValueSet(String canonicalUrl, @Nullable String version);

    Optional<String> resolveCedarReference(ValueConstraintReference reference);
  }
}
