package org.metadatacenter.artifacts.model.core;

import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.core.ui.FieldUi;
import org.metadatacenter.model.validation.IdentifierPolicy;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateListFieldDoesNotHaveDuplicates;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateListFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateMapFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateOptionalFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateStringFieldNotEmpty;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateStringFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateUiFieldNotNull;
import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateUriListFieldContainsOneOf;
import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.FIELD_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeNames.BIBO_STATUS;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_CONTEXT;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_ID;
import static org.metadatacenter.model.ModelNodeNames.JSON_LD_TYPE;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_DESCRIPTION;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_MAX_ITEMS;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_MIN_ITEMS;
import static org.metadatacenter.model.ModelNodeNames.JSON_SCHEMA_TITLE;
import static org.metadatacenter.model.ModelNodeNames.PAV_DERIVED_FROM;
import static org.metadatacenter.model.ModelNodeNames.PAV_PREVIOUS_VERSION;
import static org.metadatacenter.model.ModelNodeNames.PAV_VERSION;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_DESCRIPTION;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_NAME;
import static org.metadatacenter.model.ModelNodeNames.SKOS_ALTLABEL;
import static org.metadatacenter.model.ModelNodeNames.SKOS_PREFLABEL;
import static org.metadatacenter.model.ModelNodeNames.STATIC_FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS;
import static org.metadatacenter.model.ModelNodeNames.STATIC_FIELD_SCHEMA_ARTIFACT_TYPE_IRI;
import static org.metadatacenter.model.ModelNodeNames.UI;
import static org.metadatacenter.model.ModelNodeNames.VALUE_CONSTRAINTS;

/**
 * Shared compact-constructor invariants for every field-schema record.
 * <p>
 * Each field-record's compact constructor was previously a ~25-line copy of the same null checks,
 * min/maxItems range check, and JSON-LD context normalization. Centralizing them here
 * eliminates the duplication (and the typos and misattributed error messages that came with it).
 */
final class FieldSchemaArtifactInvariants
{
  private static final Set<URI> ALLOWED_TYPE_IRIS = Set.of(
    URI.create(FIELD_SCHEMA_ARTIFACT_TYPE_IRI),
    URI.create(STATIC_FIELD_SCHEMA_ARTIFACT_TYPE_IRI));

  private FieldSchemaArtifactInvariants() {}

  /**
   * Validate the field-schema-artifact invariants shared by every field type.
   * <p>
   * Throws {@link IllegalStateException} with a message that names the offending field type
   * (derived from {@code self.getClass().getSimpleName()}) and field name.
   */
  static void validate(Object self,
                       String name,
                       LinkedHashMap<String, URI> jsonLdContext,
                       List<URI> jsonLdTypes,
                       Optional<String> preferredLabel,
                       List<String> alternateLabels,
                       Optional<Integer> minItems,
                       Optional<Integer> maxItems,
                       Optional<URI> propertyUri,
                       Optional<String> language,
                       FieldUi fieldUi,
                       Optional<ValueConstraints> valueConstraints,
                       Optional<Annotations> annotations)
  {
    validateStringFieldNotEmpty(self, name, SCHEMA_ORG_NAME);
    validateMapFieldNotNull(self, jsonLdContext, JSON_LD_CONTEXT);
    validateUriListFieldContainsOneOf(self, jsonLdTypes, JSON_LD_TYPE, ALLOWED_TYPE_IRIS);
    validateOptionalFieldNotNull(self, preferredLabel, SKOS_PREFLABEL);
    validateListFieldNotNull(self, alternateLabels, SKOS_ALTLABEL);
    validateOptionalFieldNotNull(self, minItems, JSON_SCHEMA_MIN_ITEMS);
    validateOptionalFieldNotNull(self, maxItems, JSON_SCHEMA_MAX_ITEMS);
    validateOptionalFieldNotNull(self, propertyUri, "propertyUri");
    validateOptionalFieldNotNull(self, language, "language");
    validateUiFieldNotNull(self, fieldUi, UI);
    validateOptionalFieldNotNull(self, valueConstraints, VALUE_CONSTRAINTS);
    validateOptionalFieldNotNull(self, annotations, "annotations");

    ValidationHelper.validateItemBounds(self, name, minItems, maxItems);
  }

  /**
   * Refuse a null identity, description, version or provenance component, which every field record
   * holds, static or not. An absent optional value is {@code Optional.empty()}, and an absent
   * description is the empty string.
   * <p>
   * Throws {@link IllegalStateException} that says which component is null.
   */
  static void validateMetadata(Object self,
                               Optional<URI> jsonLdId,
                               String description,
                               Optional<String> identifier,
                               Optional<Version> version,
                               Optional<Status> status,
                               Optional<URI> previousVersion,
                               Optional<URI> derivedFrom,
                               Optional<URI> createdBy,
                               Optional<URI> modifiedBy,
                               Optional<OffsetDateTime> createdOn,
                               Optional<OffsetDateTime> lastUpdatedOn,
                               String internalName,
                               String internalDescription)
  {
    validateOptionalFieldNotNull(self, jsonLdId, JSON_LD_ID);
    validateStringFieldNotNull(self, description, SCHEMA_ORG_DESCRIPTION);
    validateOptionalFieldNotNull(self, version, PAV_VERSION);
    validateOptionalFieldNotNull(self, status, BIBO_STATUS);
    validateOptionalFieldNotNull(self, previousVersion, PAV_PREVIOUS_VERSION);
    validateOptionalFieldNotNull(self, derivedFrom, PAV_DERIVED_FROM);
    SchemaArtifactInvariants.validateProvenance(self, identifier, createdBy, modifiedBy, createdOn, lastUpdatedOn);
    validateStringFieldNotNull(self, internalName, JSON_SCHEMA_TITLE);
    validateStringFieldNotNull(self, internalDescription, JSON_SCHEMA_DESCRIPTION);
  }

  /**
   * Variant for the static-content field records (section break, page break, image, YouTube, rich text)
   * which do not carry isMultiple / minItems / maxItems / propertyUri.
   */
  static void validateStatic(Object self,
                             String name,
                             LinkedHashMap<String, URI> jsonLdContext,
                             List<URI> jsonLdTypes,
                             Optional<String> preferredLabel,
                             List<String> alternateLabels,
                             Optional<String> language,
                             FieldUi fieldUi,
                             Optional<ValueConstraints> valueConstraints,
                             Optional<Annotations> annotations)
  {
    validateStringFieldNotEmpty(self, name, SCHEMA_ORG_NAME);
    validateMapFieldNotNull(self, jsonLdContext, JSON_LD_CONTEXT);
    validateUriListFieldContainsOneOf(self, jsonLdTypes, JSON_LD_TYPE, ALLOWED_TYPE_IRIS);
    validateOptionalFieldNotNull(self, preferredLabel, SKOS_PREFLABEL);
    validateListFieldNotNull(self, alternateLabels, SKOS_ALTLABEL);
    validateOptionalFieldNotNull(self, language, "language");
    validateUiFieldNotNull(self, fieldUi, UI);
    validateOptionalFieldNotNull(self, valueConstraints, VALUE_CONSTRAINTS);
    validateOptionalFieldNotNull(self, annotations, "annotations");
  }

  /**
   * The canonical JSON-LD @context prefix mapping that every field record uses,
   * selected by whether the field is static (e.g. section break, image) or not.
   */
  static LinkedHashMap<String, URI> canonicalContext(FieldUi fieldUi)
  {
    return new LinkedHashMap<>(fieldUi.isStatic()
      ? STATIC_FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS
      : FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS);
  }

  /**
   * The lower bound a field record holds.
   * <p>
   * The meta-schema requires every document to state a repeated field's lower bound, and both
   * writers state one, zero included. A repeated field given no bound therefore holds zero, so it
   * reads back equal to the field that was built. A field that does not repeat keeps what it was
   * given.
   */
  static Optional<Integer> heldMinItems(boolean repeats, Optional<Integer> minItems)
  {
    return repeats ? Optional.of(minItems.orElse(ChildSchemaArtifact.DEFAULT_MIN_ITEMS)) : minItems;
  }

  /**
   * Static-only context. Used by records (page break, section break, image, etc.) that
   * by construction always serialize with the static prefix mapping.
   */
  static LinkedHashMap<String, URI> staticContext()
  {
    return new LinkedHashMap<>(STATIC_FIELD_SCHEMA_ARTIFACT_CONTEXT_PREFIX_MAPPINGS);
  }

  /**
   * Validate permitted answer classes on a field that accepts them: non-null list, no duplicates,
   * and every entry is a standalone absolute IRI.
   */
  static List<URI> validateInstanceJsonLdTypes(Object self, List<URI> instanceJsonLdTypes)
  {
    validateListFieldDoesNotHaveDuplicates(self, instanceJsonLdTypes, "instanceJsonLdTypes");
    for (URI type : instanceJsonLdTypes) {
      if (type == null || !IdentifierPolicy.isStandalone(type.toString()))
        throw new IllegalArgumentException("Instance types must be standalone absolute IRIs");
    }
    return List.copyOf(instanceJsonLdTypes);
  }
}
