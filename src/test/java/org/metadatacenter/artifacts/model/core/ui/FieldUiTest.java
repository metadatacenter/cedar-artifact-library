package org.metadatacenter.artifacts.model.core.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.metadatacenter.artifacts.model.core.fields.FieldInputType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class FieldUiTest
{
  @Test
  public void testUiType() {
    FieldUi fieldUi = FieldUi.builder()
      .withInputType(FieldInputType.TEXTFIELD)
      .build();

    assertEquals(FieldInputType.TEXTFIELD, fieldUi.inputType());
  }

  @Test
  public void testInputType() {
    FieldInputType inputType = FieldInputType.TEXTAREA;
    FieldUi fieldUi = FieldUi.builder()
      .withInputType(inputType)
      .build();

    assertEquals(inputType, fieldUi.inputType());
  }

  @Test
  public void testTextField() {
    FieldUi fieldUi = FieldUi.builder()
      .withInputType(FieldInputType.TEXTFIELD)
      .build();

    assertTrue(fieldUi.isTextField());
    assertFalse(fieldUi.isTextarea());
  }

  @Test
  public void testValueRecommendation() {
    boolean valueRecommendation = true;
    boolean hidden = true;

    FieldUi fieldUi = FieldUi.builder()
      .withInputType(FieldInputType.TEXTFIELD)
      .withValueRecommendationEnabled(valueRecommendation)
      .withHidden(hidden)
      .build();

    assertEquals(valueRecommendation, fieldUi.valueRecommendationEnabled());
    assertEquals(hidden, fieldUi.hidden());
  }

  @Test
  @SuppressWarnings("deprecation")
  void legacyRecommendationSettersCannotEnableUnsupportedFieldTypes() {
    assertFalse(NumericFieldUi.builder().withValueRecommendationEnabled(true).build().valueRecommendationEnabled());
    assertFalse(TemporalFieldUi.builder()
      .withTemporalGranularity(org.metadatacenter.artifacts.model.core.fields.TemporalGranularity.DAY)
      .withValueRecommendationEnabled(true).build().valueRecommendationEnabled());
  }

  @ParameterizedTest
  @EnumSource(FieldInputType.class)
  void onlyATextInputKeepsAValueRecommendation(FieldInputType inputType) {
    if (inputType.isStatic() || inputType.isTemporal())
      return;
    boolean kept = inputType == FieldInputType.TEXTFIELD;

    assertEquals(kept, FieldUi.create(inputType, false, false, true).valueRecommendationEnabled());
    assertEquals(kept, FieldUi.builder().withInputType(inputType).withValueRecommendationEnabled(true).build()
      .valueRecommendationEnabled());
  }
}
