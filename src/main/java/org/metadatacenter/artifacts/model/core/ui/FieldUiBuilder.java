package org.metadatacenter.artifacts.model.core.ui;

public sealed interface FieldUiBuilder permits FieldUi.Builder, TemporalFieldUi.TemporalFieldUiBuilder,
  NumericFieldUi.NumericFieldUiBuilder, StaticFieldUi.PageBreakFieldUiBuilder,
  StaticFieldUi.SectionBreakFieldUiBuilder, StaticFieldUi.RichTextFieldUiBuilder,
  StaticFieldUi.ImageFieldUiBuilder, StaticFieldUi.YouTubeFieldUiBuilder

{
  static FieldUiBuilder builder(FieldUi fieldUi)
  {
    return switch (fieldUi) {
      case TemporalFieldUi temporal -> TemporalFieldUi.builder(temporal);
      case NumericFieldUi numeric -> NumericFieldUi.builder(numeric);
      case StaticFieldUi staticField -> switch (staticField.inputType()) {
        case PAGE_BREAK -> StaticFieldUi.pageBreakFieldUiBuilder(staticField);
        case SECTION_BREAK -> StaticFieldUi.sectionBreakFieldUiBuilder(staticField);
        case RICHTEXT -> StaticFieldUi.richTextFieldUiBuilder(staticField);
        case IMAGE -> StaticFieldUi.imageFieldUiBuilder(staticField);
        case YOUTUBE -> StaticFieldUi.youTubeFieldUiBuilder(staticField);
        default ->
          throw new IllegalArgumentException("class " + fieldUi.getClass().getName() + " has no known static builder");
      };
      case FieldUiRecord general -> FieldUi.builder(general);
    };
  }

  FieldUi build();

  /*
   * There is no withContinuePreviousLine here. The CEDAR model gives it to a dynamic field, in
   * literalFieldUIContent and iriFieldUIContent, and denies it to a static field, whose _ui admits
   * an input type, content, a size and a hidden flag and nothing else. FieldUi.Builder,
   * NumericFieldUiBuilder and TemporalFieldUiBuilder each declare the setter; the five static
   * builders have none to call.
   */

  FieldUiBuilder withHidden(boolean hidden);
}
