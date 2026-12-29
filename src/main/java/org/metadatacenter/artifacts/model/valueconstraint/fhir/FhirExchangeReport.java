package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.List;
import java.util.Objects;

/**
 * Complete diagnostic, fidelity, code-mapping, and pin-precision report for one FHIR exchange operation.
 */
public record FhirExchangeReport(
    FhirVersion fhirVersion,
    FhirExchangeFidelity fidelity,
    List<PinPrecisionLoss> pinPrecisionLosses,
    List<JsonNode> codeMappings,
    List<String> droppedMetadata,
    List<FhirExchangeDiagnostic> diagnostics)
{
  public FhirExchangeReport
  {
    Objects.requireNonNull(fhirVersion, "fhirVersion");
    Objects.requireNonNull(fidelity, "fidelity");
    pinPrecisionLosses = List.copyOf(Objects.requireNonNull(pinPrecisionLosses, "pinPrecisionLosses"));
    codeMappings = List.copyOf(Objects.requireNonNull(codeMappings, "codeMappings"));
    droppedMetadata = List.copyOf(Objects.requireNonNull(droppedMetadata, "droppedMetadata"));
    diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
  }

  public boolean isSupported()
  {
    return fidelity != FhirExchangeFidelity.UNSUPPORTED;
  }

  public boolean hasErrors()
  {
    return diagnostics.stream().anyMatch(d -> d.severity() == FhirExchangeDiagnostic.Severity.ERROR);
  }

  public boolean hasPinPrecisionLoss()
  {
    return !pinPrecisionLosses.isEmpty();
  }

  public ObjectNode toJson(ObjectMapper mapper)
  {
    ObjectNode root = mapper.createObjectNode();
    root.put("fhirVersion", fhirVersion.release());
    root.put("fidelity", fidelity.wireValue());
    ArrayNode losses = root.putArray("pinPrecisionLosses");
    for (PinPrecisionLoss loss : pinPrecisionLosses) {
      ObjectNode n = losses.addObject();
      n.put("path", loss.path());
      if (loss.sourceSystem() != null) n.put("sourceSystem", loss.sourceSystem());
      if (loss.sourceAcronym() != null) n.put("sourceAcronym", loss.sourceAcronym());
      if (loss.canonicalSystem() != null) n.put("canonicalSystem", loss.canonicalSystem());
      if (loss.versionId() != null) n.put("versionId", loss.versionId());
      if (loss.declaredVersion() != null) n.put("declaredVersion", loss.declaredVersion());
      n.put("reason", loss.reason().wireValue());
      n.put("detail", loss.detail());
    }
    ArrayNode mappings = root.putArray("codeMappings");
    for (JsonNode cm : codeMappings) {
      mappings.add(cm.deepCopy());
    }
    ArrayNode dropped = root.putArray("droppedMetadata");
    for (String path : droppedMetadata) {
      dropped.add(path);
    }
    ArrayNode diags = root.putArray("diagnostics");
    for (FhirExchangeDiagnostic d : diagnostics) {
      ObjectNode n = diags.addObject();
      n.put("severity", d.severity().wireValue());
      n.put("code", d.code());
      n.put("path", d.path());
      n.put("message", d.message());
    }
    return root;
  }
}
