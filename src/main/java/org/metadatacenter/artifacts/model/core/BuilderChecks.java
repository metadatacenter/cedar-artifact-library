package org.metadatacenter.artifacts.model.core;

import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Settings the builders refuse because {@code CedarValidator} refuses the artifact that holds them.
 * <p>
 * A builder applies these when it is given the setting, so the error appears at the call that makes the
 * mistake. The records do not apply them. A reader constructs a record without a builder, so a stored
 * artifact that holds such a setting can still be opened and repaired. A copy builder keeps what it
 * copied for the same reason.
 */
final class BuilderChecks
{
  /** The meta-schema's pattern for the name of a template annotation. */
  private static final Pattern TEMPLATE_ANNOTATION_NAME = Pattern.compile(".+");

  private BuilderChecks() {}

  /** Refuse a child name that contains a dot or begins with a dollar sign. */
  static void requireChildName(String name)
  {
    if (name.indexOf('.') >= 0 || name.startsWith("$"))
      throw new IllegalArgumentException(
        "child name \"" + name + "\" passed to builder contains a dot or begins with a dollar sign");
  }

  /** Refuse a repeated alternate label. */
  static void requireDistinctAlternateLabels(List<String> labels)
  {
    if (new HashSet<>(labels).size() != labels.size())
      throw new IllegalArgumentException("repeated alternate label passed to builder in " + labels);
  }

  /** Refuse a template annotation whose name is empty or contains a line break. Elements and fields may hold one. */
  static void requireTemplateAnnotationNames(Annotations annotations)
  {
    for (String name : annotations.annotations().keySet())
      if (!TEMPLATE_ANNOTATION_NAME.matcher(name).matches())
        throw new IllegalArgumentException(
          "template annotation name \"" + name + "\" passed to builder is empty or contains a line break");
  }

  /** Refuse a display setting an attribute-value field cannot have. */
  static void requireUnset(String setting, boolean value)
  {
    if (value)
      throw new IllegalArgumentException("an attribute-value field cannot be " + setting);
  }
}
