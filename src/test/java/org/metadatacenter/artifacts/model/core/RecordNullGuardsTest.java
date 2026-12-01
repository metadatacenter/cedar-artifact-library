package org.metadatacenter.artifacts.model.core;

import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraintsAction;
import org.metadatacenter.artifacts.model.core.fields.constraints.EmailValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.LiteralValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.PhoneNumberValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueSetValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every record of the model refuses a null component with an {@link IllegalStateException} that says
 * which one. A record is built by its builder, by a reader, or by a public {@code create} method that
 * takes each component as it is given; the guard is what keeps the last from making a record whose
 * accessors return null where they promise an Optional, a list or a map.
 *
 * <p>Each sample is a record the model accepts. Its canonical constructor is called once for each
 * reference component, with that component null and every other as the sample holds it. A guard either
 * throws an {@link IllegalStateException} that says the component is null or a
 * {@link NullPointerException} that names it. The components in {@link #UNGUARDED} have no guard, and
 * the test fails when one of them gains one, so the list stays exact.
 */
public class RecordNullGuardsTest
{
  private static final URI TERM = URI.create("http://purl.obolibrary.org/obo/DOID_4");

  private static List<Record> samples()
  {
    VersionSpec version = new VersionSpec("2024-01", Optional.of("2024-01-01"), Optional.of("v1"));
    OntologyValueConstraint ontology = new OntologyValueConstraint(URI.create("https://data.bioontology.org/ontologies/DOID"),
      "DOID", "Human Disease Ontology", Optional.of(10), Optional.of(URI.create("http://purl.obolibrary.org/obo/doid.owl")),
      Optional.of("BioPortal"), Optional.of(version), Optional.empty());
    ClassValueConstraint term = new ClassValueConstraint(TERM, "DOID", "disease", "disease", ValueType.ONTOLOGY_CLASS,
      Optional.of(TERM), Optional.of("BioPortal"), Optional.of(version), Optional.empty());
    ValueSetValueConstraint valueSet = new ValueSetValueConstraint(URI.create("https://example.org/value-sets/units"),
      "CADSR-VS", "Units", Optional.of(3), Optional.of(URI.create("https://example.org/value-sets/units")),
      Optional.of("BioPortal"), Optional.of(version), Optional.empty());
    BranchValueConstraint branch = new BranchValueConstraint(TERM, "DOID", "DOID", "disease", 2, Optional.of(TERM),
      Optional.of("BioPortal"), Optional.of(version), Optional.empty());
    ControlledTermValueConstraintsAction action = new ControlledTermValueConstraintsAction(TERM, "DOID",
      ValueType.ONTOLOGY_CLASS, ValueConstraintsActionType.MOVE, Optional.of(URI.create("https://example.org/source")),
      Optional.of(1));

    ControlledTermField controlledTerm = ControlledTermField.builder().withName("Disease")
      .withOntologyValueConstraint(ontology).withClassValueConstraint(term).withValueSetValueConstraint(valueSet)
      .withBranchValueConstraint(branch).build();
    TextField text = TextField.builder().withName("Title").withMinLength(1).withMaxLength(10).build();
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("Study")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/null-guards"))
      .withFieldSchema(text).build();
    ElementSchemaArtifact element = ElementSchemaArtifact.builder().withName("Address")
      .withFieldSchema(TextField.builder().withName("Street").build()).build();
    TemplateInstanceArtifact templateInstance = TemplateInstanceArtifact.builder().withName("Study 1")
      .withIsBasedOn(URI.create("https://repo.metadatacenter.org/templates/null-guards"))
      .withSingleInstanceFieldInstance("Title", TextFieldInstance.builder().withValue("Heart").build()).build();
    ElementInstanceArtifact elementInstance = ElementInstanceArtifact.builder().withName("Address 1")
      .withSingleInstanceFieldInstance("Street", TextFieldInstance.builder().withValue("Main St").build()).build();

    return List.of(version, ontology, term, valueSet, branch, action, new LiteralValueConstraint("Yes", true),
      (Record) text, (Record) text.valueConstraints().orElseThrow(), (Record) controlledTerm.valueConstraints().orElseThrow(),
      (Record) NumericField.builder().withName("Count").withNumericType(XsdNumericDatatype.DECIMAL).withMinValue(1)
        .build().valueConstraints().orElseThrow(),
      (Record) TemporalField.builder().withName("When").withTemporalType(XsdTemporalDatatype.DATE)
        .withTemporalGranularity(TemporalGranularity.DAY).build()
        .valueConstraints().orElseThrow(),
      (Record) EmailValueConstraints.create(Optional.empty(), false, false, false),
      (Record) PhoneNumberValueConstraints.create(Optional.empty(), false, false, false),
      (Record) LinkField.builder().withName("Page").build().valueConstraints().orElseThrow(),
      (Record) SectionBreakField.builder().withName("Break").withContent("Part two").build(),
      (Record) template, (Record) element, (Record) templateInstance, (Record) elementInstance);
  }

  @Test public void eachRecordRefusesANullComponentExactlyWhereItHasAGuard() throws Exception
  {
    List<String> misjudged = new ArrayList<>();
    for (Record sample : samples()) {
      RecordComponent[] components = sample.getClass().getRecordComponents();
      Class<?>[] types = Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
      Constructor<?> canonical = sample.getClass().getDeclaredConstructor(types);
      canonical.setAccessible(true);
      Object[] values = new Object[components.length];
      for (int i = 0; i < components.length; i++) {
        components[i].getAccessor().setAccessible(true);
        values[i] = components[i].getAccessor().invoke(sample);
      }
      canonical.newInstance(values);

      for (int i = 0; i < components.length; i++) {
        if (types[i].isPrimitive() || exempt(sample, components[i].getName()))
          continue;
        Object[] withNull = values.clone();
        withNull[i] = null;
        String component = sample.getClass().getSimpleName() + "." + components[i].getName();
        boolean guarded;
        try {
          canonical.newInstance(withNull);
          guarded = false;
        } catch (InvocationTargetException refused) {
          Throwable cause = refused.getCause();
          guarded = cause instanceof IllegalStateException && cause.getMessage().contains(" is null in ")
            || cause instanceof NullPointerException && components[i].getName().equals(cause.getMessage());
        }
        if (guarded == UNGUARDED.contains(component))
          misjudged.add(component + (guarded ? " is guarded" : " is not guarded"));
      }
    }
    assertEquals(List.of(), misjudged);
  }

  /**
   * The components no guard covers. Each takes null without complaint, and the record's accessor then
   * returns null. The readers and the builders never pass one; a caller of a public {@code create}
   * method can.
   */
  private static final java.util.Set<String> UNGUARDED = java.util.Set.of(
    "ClassValueConstraint.type",
    "ControlledTermValueConstraintsAction.type", "ControlledTermValueConstraintsAction.action",
    // List.copyOf refuses a null list before any guard is reached.
    "ControlledTermValueConstraintsRecord.classes",
    "TextFieldRecord.jsonLdId", "TextFieldRecord.description", "TextFieldRecord.identifier",
    "TextFieldRecord.version", "TextFieldRecord.status", "TextFieldRecord.previousVersion",
    "TextFieldRecord.derivedFrom", "TextFieldRecord.createdBy", "TextFieldRecord.modifiedBy",
    "TextFieldRecord.createdOn", "TextFieldRecord.lastUpdatedOn", "TextFieldRecord.internalName",
    "TextFieldRecord.internalDescription",
    "SectionBreakFieldRecord.jsonLdId", "SectionBreakFieldRecord.description", "SectionBreakFieldRecord.identifier",
    "SectionBreakFieldRecord.version", "SectionBreakFieldRecord.status", "SectionBreakFieldRecord.previousVersion",
    "SectionBreakFieldRecord.derivedFrom", "SectionBreakFieldRecord.createdBy", "SectionBreakFieldRecord.modifiedBy",
    "SectionBreakFieldRecord.createdOn", "SectionBreakFieldRecord.lastUpdatedOn",
    "SectionBreakFieldRecord.internalName", "SectionBreakFieldRecord.internalDescription",
    "TemplateSchemaArtifactRecord.identifier", "TemplateSchemaArtifactRecord.createdBy",
    "TemplateSchemaArtifactRecord.modifiedBy", "TemplateSchemaArtifactRecord.createdOn",
    "TemplateSchemaArtifactRecord.lastUpdatedOn",
    "ElementSchemaArtifactRecord.identifier", "ElementSchemaArtifactRecord.createdBy",
    "ElementSchemaArtifactRecord.modifiedBy", "ElementSchemaArtifactRecord.createdOn",
    "ElementSchemaArtifactRecord.lastUpdatedOn");

  /** Components whose null the model gives a meaning, rather than refuses. */
  private static boolean exempt(Record sample, String component)
  {
    // A literal choice that states no default selection holds null there.
    return sample instanceof LiteralValueConstraint && component.equals("selectedByDefault");
  }
}
