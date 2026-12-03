package org.metadatacenter.artifacts.model.core;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateOptionalFieldNotNull;
import static org.metadatacenter.model.ModelNodeNames.OSLC_MODIFIED_BY;
import static org.metadatacenter.model.ModelNodeNames.PAV_CREATED_BY;
import static org.metadatacenter.model.ModelNodeNames.PAV_CREATED_ON;
import static org.metadatacenter.model.ModelNodeNames.PAV_LAST_UPDATED_ON;
import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_IDENTIFIER;

/**
 * Compact-constructor invariants shared by every schema record: template, element and field.
 */
final class SchemaArtifactInvariants
{
  private SchemaArtifactInvariants() {}

  /**
   * Refuse a null identifier or provenance component. An absent value is {@code Optional.empty()}.
   * <p>
   * Throws {@link IllegalStateException} that says which component is null.
   */
  static void validateProvenance(Object self,
                                 Optional<String> identifier,
                                 Optional<URI> createdBy,
                                 Optional<URI> modifiedBy,
                                 Optional<OffsetDateTime> createdOn,
                                 Optional<OffsetDateTime> lastUpdatedOn)
  {
    validateOptionalFieldNotNull(self, identifier, SCHEMA_ORG_IDENTIFIER);
    validateOptionalFieldNotNull(self, createdBy, PAV_CREATED_BY);
    validateOptionalFieldNotNull(self, modifiedBy, OSLC_MODIFIED_BY);
    validateOptionalFieldNotNull(self, createdOn, PAV_CREATED_ON);
    validateOptionalFieldNotNull(self, lastUpdatedOn, PAV_LAST_UPDATED_ON);
  }
}
