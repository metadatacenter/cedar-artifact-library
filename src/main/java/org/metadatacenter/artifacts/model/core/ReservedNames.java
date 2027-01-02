package org.metadatacenter.artifacts.model.core;

import java.util.Set;
import java.util.TreeSet;

/**
 * The names a child of a template or element may not take.
 *
 * Every child's key, and every attribute name a form-filler invents for an attribute-value field,
 * becomes a property of an instance's JSON object beside the properties CEDAR writes there itself.
 * Such a name therefore may not be a JSON-LD keyword, a CEDAR instance property or an object
 * internal that JavaScript consumers of the same document cannot hold as an ordinary key.
 *
 * An attribute's name has one more constraint. In YAML an attribute-value field sits under {@code
 * children} beside answers and element occurrences, and only its keys tell a reader which of the three
 * a mapping is. An attribute therefore may not take a key that an answer or an element occurrence can
 * have there.
 *
 * The sets are the validation library's {@link org.metadatacenter.model.validation.ReservedNames},
 * which the validator asks too, so what this library refuses to read the validator refuses to pass.
 * The TypeScript model library's {@code ReservedNames} answers the same two questions with the
 * same sets, and the editors ask whichever library they are built on.
 */
public final class ReservedNames
{
  /** The keys an answer or an element occurrence can have under {@code children} in an instance's YAML. */
  public static final Set<String> CHILD_INSTANCE_YAML_KEYS =
    org.metadatacenter.model.validation.ReservedNames.CHILD_INSTANCE_YAML_KEYS;

  private ReservedNames() {}

  /** Why an attribute may not take a name of {@link #CHILD_INSTANCE_YAML_KEYS}, with every such name. */
  public static String yamlKeyRequirement(String name)
  {
    return "\"" + name + "\" is a reserved name (" + String.join(", ", new TreeSet<>(CHILD_INSTANCE_YAML_KEYS))
      + ") and cannot name an attribute";
  }

  /** Whether neither a child nor an attribute may take this name. */
  public static boolean isReservedName(String name)
  {
    return org.metadatacenter.model.validation.ReservedNames.isReservedName(name);
  }

  /** Whether an attribute of an attribute-value field may not take this name. */
  public static boolean isReservedAttributeName(String name)
  {
    return org.metadatacenter.model.validation.ReservedNames.isReservedAttributeName(name);
  }
}
