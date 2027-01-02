package org.metadatacenter.artifacts.model.yaml;

import org.metadatacenter.artifacts.model.core.fields.FieldInputType;

/**
 * Which field types take the keys that some types lack. The reader refuses a key on a type that lacks it, and the
 * renderer leaves it out, so a document the renderer writes is one the reader accepts.
 */
public final class YamlFieldKeys
{
  private YamlFieldKeys() {}

  /** {@code valueRecommendation}, which a stored text or controlled-term field can carry. */
  public static boolean takesValueRecommendation(FieldInputType type)
  {
    return type == FieldInputType.TEXTFIELD;
  }

  /** {@code continuePreviousLine}. Static content always starts a line. */
  public static boolean takesContinuePreviousLine(FieldInputType type)
  {
    return !type.isStatic();
  }

  /** {@code width} and {@code height}. */
  public static boolean takesSize(FieldInputType type)
  {
    return type == FieldInputType.IMAGE || type == FieldInputType.YOUTUBE;
  }

  /** {@code minLength} and {@code maxLength}. */
  public static boolean takesLength(FieldInputType type)
  {
    return type == FieldInputType.TEXTFIELD || type == FieldInputType.TEXTAREA || type == FieldInputType.EMAIL
      || type == FieldInputType.PHONE_NUMBER;
  }

  /** {@code regex}. */
  public static boolean takesRegex(FieldInputType type)
  {
    return type == FieldInputType.TEXTFIELD;
  }

  /** {@code values} that list a choice field's options. */
  public static boolean takesOptions(FieldInputType type)
  {
    return type == FieldInputType.RADIO || type == FieldInputType.CHECKBOX || type == FieldInputType.LIST;
  }
}
