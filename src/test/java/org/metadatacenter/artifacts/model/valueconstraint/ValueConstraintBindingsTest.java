package org.metadatacenter.artifacts.model.valueconstraint;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraintsAction;
import org.metadatacenter.artifacts.model.core.fields.constraints.DurationValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.NumericValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.TemporalValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.TextValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBindings.BindableKind;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The consistency a bindable field's value constraints must keep with its binding's state. */
class ValueConstraintBindingsTest
{
  private static final ValueConstraintReference REFERENCE = new ValueConstraintReference(
    URI.create(ValueConstraintFixtures.TEXT_ID), Version.fromString("1.2.2"));
  private static final Optional<ValueConstraintBinding> UNRESOLVED =
    Optional.of(ValueConstraintBinding.unresolved(REFERENCE));
  private static final Optional<ValueConstraintBinding> SNAPSHOT =
    Optional.of(ValueConstraintBinding.snapshot(REFERENCE));

  private static final ClassValueConstraint NEURON = new ClassValueConstraint(
    URI.create("http://purl.obolibrary.org/obo/CL_0000540"), "CL", "neuron", "neuron", ValueType.ONTOLOGY_CLASS);

  private static void refused(ValueConstraintFailure failure, String path, BindableKind kind,
    @Nullable ValueConstraints constraints, Optional<ValueConstraintBinding> binding)
  {
    ValueConstraintException thrown = assertThrows(ValueConstraintException.class,
      () -> ValueConstraintBindings.validate(kind, Optional.ofNullable(constraints), binding));
    assertEquals(failure, thrown.failure());
    assertEquals(path, thrown.path());
  }

  private static void accepted(BindableKind kind, ValueConstraints constraints,
    Optional<ValueConstraintBinding> binding)
  {
    assertDoesNotThrow(() -> ValueConstraintBindings.validate(kind, Optional.of(constraints), binding));
  }

  private static NumericValueConstraints.NumericValueConstraintsBuilder decimal()
  {
    return NumericValueConstraints.builder().withNumberType(XsdNumericDatatype.DECIMAL);
  }

  @Test
  void anUnboundFieldIsNotChecked()
  {
    TextValueConstraints choices = TextValueConstraints.builder().withChoice("SP-A12").build();
    accepted(BindableKind.TEXT, choices, Optional.empty());
  }

  @Test
  @SuppressWarnings("NullAway") // Deliberately violate the API contract to check its runtime guard.
  void aNullBindingIsRefused()
  {
    TextValueConstraints choices = TextValueConstraints.builder().withChoice("SP-A12").build();
    assertThrows(NullPointerException.class,
      () -> ValueConstraintBindings.validate(BindableKind.TEXT, Optional.of(choices), null));
  }

  @Test
  void aBoundFieldMustHoldValueConstraints()
  {
    for (BindableKind kind : BindableKind.values())
      refused(ValueConstraintFailure.MALFORMED_SNAPSHOT, "/_valueConstraints", kind, null, SNAPSHOT);
  }

  @Test
  void aBoundTextFieldRefusesLiteralsAndAnUnresolvedOneRefusesEachRule()
  {
    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, "/literals", BindableKind.TEXT,
      TextValueConstraints.builder().withChoice("SP-A12").build(), SNAPSHOT);

    List<TextValueConstraints> rules = List.of(TextValueConstraints.builder().withMinLength(6).build(),
      TextValueConstraints.builder().withMaxLength(16).build(),
      TextValueConstraints.builder().withRegex("^SP-[A-Z0-9]+$").build());
    for (TextValueConstraints rule : rules) {
      refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, "/minLength", BindableKind.TEXT, rule, UNRESOLVED);
      accepted(BindableKind.TEXT, rule, SNAPSHOT);
    }
    accepted(BindableKind.TEXT,
      TextValueConstraints.builder().withRequiredValue(true).withDefaultValue("SP-A12").build(), UNRESOLVED);
  }

  @Test
  void anUnresolvedNumericFieldRefusesEachRuleAndANonDecimalType()
  {
    List<NumericValueConstraints> rules = List.of(decimal().withMinValue(0).build(),
      decimal().withMaxValue(100).build(), decimal().withDecimalPlaces(1).build(),
      decimal().withUnitOfMeasure("%").build(),
      NumericValueConstraints.builder().withNumberType(XsdNumericDatatype.INT).build());
    for (NumericValueConstraints rule : rules) {
      refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, "/numberType", BindableKind.NUMERIC, rule, UNRESOLVED);
      accepted(BindableKind.NUMERIC, rule, SNAPSHOT);
    }
    accepted(BindableKind.NUMERIC, decimal().withRequiredValue(true).build(), UNRESOLVED);
  }

  @Test
  void durationBoundsAndGranularitiesBelongToTheSnapshot()
  {
    accepted(BindableKind.DURATION, DurationValueConstraints.builder().build(), UNRESOLVED);
    for (DurationValueConstraints rule : List.of(
      DurationValueConstraints.builder().withMinValue("P1D").build(),
      DurationValueConstraints.builder().withMaxValue("P7D").build(),
      DurationValueConstraints.builder().withCoarsestGranularity(TemporalGranularity.DAY).build(),
      DurationValueConstraints.builder().withFinestGranularity(TemporalGranularity.HOUR).build())) {
      refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, "/durationType", BindableKind.DURATION, rule, UNRESOLVED);
      accepted(BindableKind.DURATION, rule, SNAPSHOT);
    }
  }

  @Test
  void aBoundTemporalFieldMustHoldTemporalConstraints()
  {
    refused(ValueConstraintFailure.MALFORMED_SNAPSHOT, "/_valueConstraints", BindableKind.TEMPORAL,
      TextValueConstraints.builder().build(), SNAPSHOT);
    accepted(BindableKind.TEMPORAL,
      TemporalValueConstraints.builder().withTemporalType(XsdTemporalDatatype.DATE).build(), SNAPSHOT);
  }

  @Test
  void aBoundControlledTermFieldHoldsEntriesOnlyWhenResolvedAndNeverActions()
  {
    ControlledTermValueConstraints entries = ControlledTermValueConstraints.builder()
      .withClassValueConstraint(NEURON).build();
    ControlledTermValueConstraints empty = ControlledTermValueConstraints.builder().withRequiredValue(true).build();
    ControlledTermValueConstraints withAction = ControlledTermValueConstraints.builder(entries)
      .withValueConstraintsAction(new ControlledTermValueConstraintsAction.Builder()
        .withTermUri(NEURON.uri()).withSource("CL").withType(ValueType.ONTOLOGY_CLASS)
        .withSourceUri(URI.create("https://data.bioontology.org/ontologies/CL"))
        .withAction(ValueConstraintsActionType.DELETE).build())
      .build();

    accepted(BindableKind.CONTROLLED_TERM, entries, SNAPSHOT);
    accepted(BindableKind.CONTROLLED_TERM,
      ControlledTermValueConstraints.builder(entries).withIncludeInactive(true).build(), SNAPSHOT);
    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, "/includeInactive", BindableKind.CONTROLLED_TERM,
      ControlledTermValueConstraints.builder().withIncludeInactive(true).build(), UNRESOLVED);
    accepted(BindableKind.CONTROLLED_TERM, empty, UNRESOLVED);
    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, "/actions", BindableKind.CONTROLLED_TERM, withAction,
      SNAPSHOT);
    refused(ValueConstraintFailure.MIXED_INLINE_AND_BOUND, "/values", BindableKind.CONTROLLED_TERM, entries,
      UNRESOLVED);
    refused(ValueConstraintFailure.MALFORMED_SNAPSHOT, "/_valueConstraints", BindableKind.CONTROLLED_TERM, empty,
      SNAPSHOT);
  }

  @Test void mismatchedSnapshotTypesHaveTheSameFailureForEveryKind() {
    for (BindableKind kind : BindableKind.values()) {
      ValueConstraints wrong = kind == BindableKind.TEXT
        ? NumericValueConstraints.builder().withNumberType(XsdNumericDatatype.INT).build()
        : TextValueConstraints.builder().build();
      refused(ValueConstraintFailure.MALFORMED_SNAPSHOT, "/_valueConstraints", kind, wrong, SNAPSHOT);
    }
  }
}
