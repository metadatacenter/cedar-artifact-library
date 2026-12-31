package org.metadatacenter.artifacts.model.valueconstraint;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.reader.ArtifactSourceParser;
import org.metadatacenter.artifacts.model.reader.JsonValueConstraintReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlValueConstraintReader;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;

/** Synthetic value constraints, bound fields and their inline equivalents, written for these tests. */
final class ValueConstraintFixtures
{
  private ValueConstraintFixtures() {}

  static final String TEXT_ID = "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001";
  static final String NUMERIC_ID =
    "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000002";
  static final String BRANCH_ID =
    "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000003";

  static final String TEXT_DEFINITION = """
    type: value-constraint
    name: Specimen identifier
    description: Study specimen codes begin with SP- and contain 3 to 13 uppercase letters or digits after the prefix.
    id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001
    status: published
    version: 1.2.2
    modelVersion: 1.7.0
    datatype: xsd:string
    minLength: 6
    maxLength: 16
    regex: ^SP-[A-Z0-9]+$
    """;

  static final String NUMERIC_DEFINITION = """
    type: value-constraint
    name: Percentage to one decimal place
    description: Percentage from zero through one hundred.
    id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000002
    status: published
    version: 1.3.3
    modelVersion: 1.7.0
    datatype: xsd:decimal
    unit: "%"
    minValue: 0
    maxValue: 100
    decimalPlaces: 1
    """;

  static final String BRANCH_DEFINITION = """
    type: value-constraint
    name: Epithelial cell types
    description: Cell Ontology branch used for epithelial cell typing.
    id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000003
    status: published
    version: 1.0.0
    modelVersion: 1.7.0
    datatype: iri
    values:
      - type: branch
        vocabulary:
          acronym: CL
          system: bioportal
          name: Cell Ontology
          version:
            id: aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
            effectiveDate: "2026-07-01"
            declaredVersion: "2026-07-01"
        termBaseIri: http://purl.obolibrary.org/obo/CL_0000066
        termBaseLabel: epithelial cell
        termMaxDepth: 0
    """;

  static final String BOUND_TEXT = """
    type: text-field
    name: Specimen ID
    description: The identifier printed on the specimen label.
    constraint:
      id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001
      version: 1.2.2
    id: https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000001
    status: draft
    version: 0.0.1
    modelVersion: 1.7.0
    """;

  static final String BOUND_RECEIPT = """
    type: text-field
    name: Specimen ID at receipt
    description: Transcribe the identifier seen by the receiving laboratory.
    constraint:
      id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001
      version: 1.2.2
    id: https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000004
    status: draft
    version: 0.0.1
    modelVersion: 1.7.0
    default: SP-A12
    """;

  static final String BOUND_NUMERIC = """
    type: numeric-field
    name: Tumor content
    description: Estimated tumor content of the specimen.
    constraint:
      id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000002
      version: 1.3.3
    id: https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000002
    status: draft
    version: 0.0.1
    modelVersion: 1.7.0
    """;

  static final String BOUND_BRANCH = """
    type: controlled-term-field
    name: Cell type
    description: The epithelial cell type observed.
    constraint:
      id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000003
      version: 1.0.0
    id: https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000003
    status: draft
    version: 0.0.1
    modelVersion: 1.7.0
    """;

  /** The bound receipt field after resolution, as JSON, with the rules projected beside the reference. */
  static final String RESOLVED_RECEIPT_JSON = """
    {
      "@id": "https://repo.metadatacenter.org/template-fields/30000000-0000-4000-8000-000000000004",
      "@type": "https://schema.metadatacenter.org/core/TemplateField",
      "@context": {
        "xsd": "http://www.w3.org/2001/XMLSchema#",
        "pav": "http://purl.org/pav/",
        "bibo": "http://purl.org/ontology/bibo/",
        "oslc": "http://open-services.net/ns/core#",
        "schema": "http://schema.org/",
        "skos": "http://www.w3.org/2004/02/skos/core#",
        "schema:name": { "@type": "xsd:string" },
        "schema:description": { "@type": "xsd:string" },
        "skos:prefLabel": { "@type": "xsd:string" },
        "skos:altLabel": { "@type": "xsd:string" },
        "pav:createdOn": { "@type": "xsd:dateTime" },
        "pav:createdBy": { "@type": "@id" },
        "pav:lastUpdatedOn": { "@type": "xsd:dateTime" },
        "oslc:modifiedBy": { "@type": "@id" }
      },
      "type": "object",
      "title": "Specimen ID at receipt field schema",
      "description": "Specimen ID at receipt field schema generated by the CEDAR Artifact Library",
      "_ui": { "inputType": "textfield" },
      "_valueConstraints": {
        "requiredValue": false,
        "minLength": 6,
        "maxLength": 16,
        "regex": "^SP-[A-Z0-9]+$",
        "defaultValue": "SP-A12"
      },
      "properties": {
        "@type": { "type": "string", "format": "uri" },
        "rdfs:label": { "type": [ "string", "null" ] },
        "@value": { "type": [ "string", "null" ] },
        "@language": { "type": [ "string", "null" ], "minLength": 1 }
      },
      "required": [ "@value" ],
      "schema:name": "Specimen ID at receipt",
      "schema:description": "Transcribe the identifier seen by the receiving laboratory.",
      "pav:createdOn": null,
      "pav:createdBy": null,
      "pav:lastUpdatedOn": null,
      "oslc:modifiedBy": null,
      "pav:version": "0.0.1",
      "bibo:status": "bibo:draft",
      "schema:schemaVersion": "1.7.0",
      "additionalProperties": false,
      "$schema": "http://json-schema.org/draft-04/schema#",
      "_valueConstraintRef": {
        "id": "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001",
        "version": "1.2.2"
      }
    }
    """;

  /** The text definition as JSON. */
  static final String TEXT_DEFINITION_JSON = """
    {
      "@id": "https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001",
      "@type": "https://schema.metadatacenter.org/core/ValueConstraint",
      "@context": {
        "xsd": "http://www.w3.org/2001/XMLSchema#",
        "pav": "http://purl.org/pav/",
        "bibo": "http://purl.org/ontology/bibo/",
        "oslc": "http://open-services.net/ns/core#",
        "schema": "http://schema.org/",
        "skos": "http://www.w3.org/2004/02/skos/core#",
        "schema:name": { "@type": "xsd:string" },
        "schema:description": { "@type": "xsd:string" },
        "skos:prefLabel": { "@type": "xsd:string" },
        "skos:altLabel": { "@type": "xsd:string" },
        "pav:createdOn": { "@type": "xsd:dateTime" },
        "pav:createdBy": { "@type": "@id" },
        "pav:lastUpdatedOn": { "@type": "xsd:dateTime" },
        "oslc:modifiedBy": { "@type": "@id" }
      },
      "schema:name": "Specimen identifier",
      "schema:description": "Study specimen codes begin with SP- and contain 3 to 13 uppercase letters or digits after the prefix.",
      "pav:createdOn": null,
      "pav:createdBy": null,
      "pav:lastUpdatedOn": null,
      "oslc:modifiedBy": null,
      "pav:version": "1.2.2",
      "bibo:status": "bibo:published",
      "schema:schemaVersion": "1.7.0",
      "_valueConstraints": {
        "datatype": "xsd:string",
        "minLength": 6,
        "maxLength": 16,
        "regex": "^SP-[A-Z0-9]+$"
      }
    }
    """;

  /** A template holding a repeated element with a bound field and an unbound sibling, plus an unbound element. */
  static final String NESTED_TEMPLATE = """
    type: template
    name: Specimen intake
    id: https://repo.metadatacenter.org/templates/40000000-0000-4000-8000-000000000001
    status: draft
    version: 0.0.1
    modelVersion: 1.7.0
    children:
      - key: study
        type: text-field
        name: Study
        modelVersion: 1.6.0
        configuration:
          propertyIri: https://example.org/properties/study
      - key: specimen
        type: element
        name: Specimen
        modelVersion: 1.7.0
        configuration:
          propertyIri: https://example.org/properties/specimen
          multiple: true
          minItems: 1
          maxItems: 5
        children:
          - key: specimen-id
            type: text-field
            name: Specimen ID
            constraint:
              id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000001
              version: 1.2.2
            modelVersion: 1.7.0
            configuration:
              propertyIri: https://example.org/properties/specimen-id
              required: true
          - key: tumor-content
            type: numeric-field
            name: Tumor content
            constraint:
              id: https://repo.metadatacenter.org/value-constraints/10000000-0000-4000-8000-000000000002
              version: 1.3.3
            modelVersion: 1.7.0
            configuration:
              propertyIri: https://example.org/properties/tumor-content
              multiple: true
              minItems: 0
              maxItems: 3
          - key: note
            type: text-field
            name: Note
            minLength: 2
            modelVersion: 1.6.0
            configuration:
              propertyIri: https://example.org/properties/note
      - key: site
        type: element
        name: Site
        modelVersion: 1.6.0
        configuration:
          propertyIri: https://example.org/properties/site
        children:
          - key: site-name
            type: text-field
            name: Site name
            modelVersion: 1.6.0
            configuration:
              propertyIri: https://example.org/properties/site-name
    """;

  static LinkedHashMap<String, Object> yaml(String source)
  {
    try {
      return ArtifactSourceParser.yaml(source);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static ObjectNode json(String source)
  {
    try {
      return ArtifactSourceParser.json(source);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static ValueConstraintArtifact definition(String source)
  {
    return new YamlValueConstraintReader().readValueConstraintArtifact(yaml(source));
  }

  static ValueConstraintArtifact jsonDefinition(ObjectNode source)
  {
    return new JsonValueConstraintReader().readValueConstraintArtifact(source);
  }

  static FieldSchemaArtifact field(String source)
  {
    return new YamlArtifactReader().readFieldSchemaArtifact(yaml(source));
  }

  static TemplateSchemaArtifact template(String source)
  {
    return new YamlArtifactReader().readTemplateSchemaArtifact(yaml(source));
  }

  static MapValueConstraintResolver resolver()
  {
    return MapValueConstraintResolver.of(definition(TEXT_DEFINITION), definition(NUMERIC_DEFINITION),
      definition(BRANCH_DEFINITION));
  }
}
