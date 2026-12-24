package org.metadatacenter.artifacts.model.property;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The first place two unequal model values differ.
 *
 * <p>{@code kind} is the path through the record components alone. It leaves out child names and list
 * positions, so it stays the same while the artifact around the difference is reduced.
 */
record Difference(String kind, String path, Object expected, Object actual)
{
  static Optional<Difference> between(Object expected, Object actual)
  {
    return between("", "", expected, actual);
  }

  @Override public String toString()
  {
    return (path.isEmpty() ? "the artifact" : path) + " was " + show(expected) + " and is now " + show(actual);
  }

  private static Optional<Difference> between(String kind, String path, Object expected, Object actual)
  {
    if (Objects.equals(expected, actual) || sameNumber(expected, actual))
      return Optional.empty();

    Optional<Difference> nested = Optional.empty();
    if (expected instanceof Optional<?> before && actual instanceof Optional<?> after) {
      if (before.isPresent() && after.isPresent())
        nested = between(kind, path, before.get(), after.get());
    } else if (expected instanceof Map<?, ?> before && actual instanceof Map<?, ?> after) {
      if (before.keySet().equals(after.keySet()))
        nested = before.keySet().stream()
          .flatMap(key -> between(kind, path + "[" + key + "]", before.get(key), after.get(key)).stream()).findFirst();
    } else if (expected instanceof List<?> before && actual instanceof List<?> after) {
      for (int index = 0; before.size() == after.size() && index < before.size() && nested.isEmpty(); index++)
        nested = between(kind, path + "[" + index + "]", before.get(index), after.get(index));
    } else if (expected instanceof Record && actual != null && expected.getClass() == actual.getClass()) {
      for (RecordComponent component : expected.getClass().getRecordComponents()) {
        String step = (path.isEmpty() ? "" : ".") + component.getName();
        nested = between(kind + "." + component.getName(), path + step, read(component, expected), read(component, actual));
        if (nested.isPresent())
          break;
      }
    }
    return nested.or(() -> Optional.of(new Difference(kind, path, expected, actual)));
  }

  /** The model compares a numeric bound as a decimal, so its class and trailing zeros are not a difference. */
  private static boolean sameNumber(Object expected, Object actual)
  {
    return expected instanceof Number && actual instanceof Number
      && new BigDecimal(expected.toString()).compareTo(new BigDecimal(actual.toString())) == 0;
  }

  private static Object read(RecordComponent component, Object owner)
  {
    try {
      // The model's records are package-private, so their public accessors need the access check lifted.
      Method accessor = component.getAccessor();
      accessor.setAccessible(true);
      return accessor.invoke(owner);
    } catch (IllegalAccessException | InvocationTargetException e) {
      throw new IllegalStateException("Could not read " + component, e);
    }
  }

  private static String show(Object value)
  {
    return value == null ? "null" : "<" + value + "> (" + value.getClass().getSimpleName() + ")";
  }
}
