package org.metadatacenter.artifacts.model.core.ui;

import org.metadatacenter.artifacts.model.core.fields.FieldInputType;
import org.metadatacenter.artifacts.model.core.fields.InputTimeFormat;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;

import java.util.Optional;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.validateOptionalFieldNotNull;
import static org.metadatacenter.model.ModelNodeNames.UI_INPUT_TIME_FORMAT;
import static org.metadatacenter.model.ModelNodeNames.UI_TIMEZONE_ENABLED;
import org.jspecify.annotations.Nullable;

public non-sealed interface TemporalFieldUi extends FieldUi
{
  TemporalGranularity temporalGranularity();

  /** A bound YAML field without local precision awaits a rule from its exact revision. */
  @com.fasterxml.jackson.annotation.JsonIgnore
  default boolean awaitingRules() { return false; }

  Optional<InputTimeFormat> inputTimeFormat();

  Optional<Boolean> timezoneEnabled();

  boolean hidden();

  default boolean valueRecommendationEnabled() { return false; }

  static TemporalFieldUi create(TemporalGranularity temporalGranularity,
    Optional<InputTimeFormat> inputTimeFormat, Optional<Boolean> timezoneEnabled,
    boolean hidden, boolean continuePreviousLine)
  {
    return new TemporalFieldUiRecord(FieldInputType.TEMPORAL, temporalGranularity, inputTimeFormat, timezoneEnabled,
      hidden, continuePreviousLine, false);
  }

  static TemporalFieldUiBuilder builder()
  {
    return new TemporalFieldUiBuilder();
  }

  static TemporalFieldUiBuilder builder(TemporalFieldUi temporalFieldUi)
  {
    return new TemporalFieldUiBuilder(temporalFieldUi);
  }

  final class TemporalFieldUiBuilder implements FieldUiBuilder
  {
    private boolean awaitingRules;
    private FieldInputType inputType = FieldInputType.TEMPORAL;
    private @Nullable TemporalGranularity temporalGranularity;
    private Optional<InputTimeFormat> inputTimeFormat = Optional.empty();
    private Optional<Boolean> timezoneEnabled = Optional.empty();
    private boolean hidden = false;
    private boolean continuePreviousLine = false;

    private TemporalFieldUiBuilder()
    {
    }

    private TemporalFieldUiBuilder(TemporalFieldUi temporalFieldUi)
    {
      this.awaitingRules = temporalFieldUi.awaitingRules();
      this.inputType = temporalFieldUi.inputType();
      this.temporalGranularity = temporalFieldUi.temporalGranularity();
      this.inputTimeFormat = temporalFieldUi.inputTimeFormat();
      this.timezoneEnabled = temporalFieldUi.timezoneEnabled();
      this.hidden = temporalFieldUi.hidden();
      this.continuePreviousLine = temporalFieldUi.continuePreviousLine();
    }

    public TemporalFieldUiBuilder withTemporalGranularity(TemporalGranularity temporalGranularity)
    {
      this.temporalGranularity = temporalGranularity;
      return this;
    }

    public TemporalFieldUiBuilder withInputTimeFormat(InputTimeFormat inputTimeFormat)
    {
      this.inputTimeFormat = Optional.ofNullable(inputTimeFormat);
      return this;
    }

    public TemporalFieldUiBuilder withTimezoneEnabled(boolean timezoneEnabled)
    {
      this.timezoneEnabled = Optional.of(timezoneEnabled);
      return this;
    }

    public TemporalFieldUiBuilder withHidden(boolean hidden)
    {
      this.hidden = hidden;
      return this;
    }

    public TemporalFieldUiBuilder withContinuePreviousLine(boolean continuePreviousLine)
    {
      this.continuePreviousLine = continuePreviousLine;
      return this;
    }

    /** @deprecated Recommendations apply to text fields only. Retained as a no-op for existing callers. */
    @Deprecated
    @SuppressWarnings("InlineMeSuggester") // Inlining this no-op can drop evaluation of the caller's argument.
    public TemporalFieldUiBuilder withValueRecommendationEnabled(boolean ignored)
    {
      return this;
    }

    public TemporalFieldUi buildBound()
    {
      if (temporalGranularity == null) {
        if (timezoneEnabled.isPresent())
          throw new IllegalArgumentException("A bound field cannot override timezoneEnabled");
        awaitingRules = true;
        // Broad placeholder for lexical checks only. Never written to the wire.
        temporalGranularity = TemporalGranularity.DECIMAL_SECOND;
        timezoneEnabled = Optional.of(true);
      }
      return build();
    }

    public TemporalFieldUi build()
    {
      return new TemporalFieldUiRecord(inputType,
        java.util.Objects.requireNonNull(temporalGranularity, "temporalGranularity must not be null"), inputTimeFormat,
        timezoneEnabled, hidden,
        continuePreviousLine, awaitingRules);
    }
  }
}

record TemporalFieldUiRecord(FieldInputType inputType, TemporalGranularity temporalGranularity,
                             Optional<InputTimeFormat> inputTimeFormat, Optional<Boolean> timezoneEnabled,
                             boolean hidden, boolean continuePreviousLine, boolean awaitingRules) implements TemporalFieldUi
{
  public TemporalFieldUiRecord
  {
    java.util.Objects.requireNonNull(inputType, "inputType must not be null");
    java.util.Objects.requireNonNull(temporalGranularity, "temporalGranularity must not be null");
    validateOptionalFieldNotNull(this, inputTimeFormat, UI_INPUT_TIME_FORMAT);
    validateOptionalFieldNotNull(this, timezoneEnabled, UI_TIMEZONE_ENABLED);

    // Time format and timezone apply only to time-bearing granularities; at a date-only
    // granularity (day, month, year) they are meaningless and are normalized away.
    if (temporalGranularity == TemporalGranularity.DAY || temporalGranularity == TemporalGranularity.MONTH ||
      temporalGranularity == TemporalGranularity.YEAR) {
      inputTimeFormat = Optional.empty();
      timezoneEnabled = Optional.empty();
    }
  }
}
