package org.metadatacenter.artifacts.model.property;

import org.opentest4j.AssertionFailedError;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;

/**
 * Checks a property over artifacts generated from consecutive seeds, and reduces the first failure.
 *
 * <p>{@code CEDAR_FUZZ_RUNS} sets how many seeds run, starting from one. {@code CEDAR_FUZZ_SEED} runs that
 * seed alone. The system properties {@code cedar.fuzz.runs} and {@code cedar.fuzz.seed} do the same.
 *
 * <p>A reduction is kept only when it fails in the same way as the original. Two failures are the same when
 * they report the same kind of violation, or when the same exception leaves the library at the same place.
 */
final class PropertyCheck<T>
{
  static final int DEFAULT_RUNS = 200;

  /** Bounds the work one failure can cost. Each attempt generates and checks one artifact. */
  private static final int MAX_SHRINK_ATTEMPTS = 10_000;

  private static final String LIBRARY_PACKAGE = "org.metadatacenter.";
  private static final String HARNESS_PACKAGE = PropertyCheck.class.getPackageName() + ".";

  private final String name;
  private final Function<Choices, T> generator;
  private final Consumer<T> property;
  private final Function<T, String> description;

  PropertyCheck(String name, Function<Choices, T> generator, Consumer<T> property, Function<T, String> description)
  {
    this.name = name;
    this.generator = generator;
    this.property = property;
    this.description = description;
  }

  /** A failure of the property. {@code kind} identifies the way it failed, and stays the same as it is reduced. */
  static final class Violation extends AssertionError
  {
    private final String kind;

    Violation(String kind, String message)
    {
      super(message);
      this.kind = kind;
    }

    String kind()
    {
      return kind;
    }
  }

  /** What one list of decisions led to. The subject is null when the generator itself failed. */
  record Failure<T>(List<Integer> decisions, T subject, Throwable cause, String signature) {}

  void run()
  {
    seeds().forEach(seed -> failureOf(Choices.seeded(seed)).ifPresent(original -> {
      throw report(seed, original, shrink(original));
    }));
  }

  Optional<Failure<T>> failureOf(Choices choices)
  {
    T subject = null;
    try {
      subject = generator.apply(choices);
      property.accept(subject);
      return Optional.empty();
    } catch (Exception | AssertionError | StackOverflowError cause) {
      return Optional.of(new Failure<>(choices.drawn(), subject, cause, signature(cause)));
    }
  }

  Failure<T> shrink(Failure<T> original)
  {
    return new Shrinker(original).run();
  }

  private AssertionFailedError report(long seed, Failure<T> original, Failure<T> smallest)
  {
    String subject = smallest.subject() == null ? "The generator could not build an artifact."
      : "Reduced from " + original.decisions().size() + " decisions to " + smallest.decisions().size() + ":\n"
        + describe(smallest.subject());
    return new AssertionFailedError(name + " failed. Replay it with CEDAR_FUZZ_SEED=" + seed + ".\n"
      + smallest.cause() + "\n" + subject, smallest.cause());
  }

  private String describe(T subject)
  {
    try {
      return description.apply(subject);
    } catch (RuntimeException unrenderable) {
      return String.valueOf(subject);
    }
  }

  private static String signature(Throwable cause)
  {
    if (cause instanceof Violation violation)
      return violation.kind();
    return cause.getClass().getName() + Stream.of(cause.getStackTrace())
      .filter(frame -> frame.getClassName().startsWith(LIBRARY_PACKAGE)
        && !frame.getClassName().startsWith(HARNESS_PACKAGE))
      .limit(2)
      .map(frame -> " at " + frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber())
      .collect(Collectors.joining());
  }

  private static LongStream seeds()
  {
    Optional<String> seed = setting("CEDAR_FUZZ_SEED", "cedar.fuzz.seed");
    if (seed.isPresent())
      return LongStream.of(Long.decode(seed.get()));
    long runs = setting("CEDAR_FUZZ_RUNS", "cedar.fuzz.runs").map(Long::parseLong).orElse((long)DEFAULT_RUNS);
    if (runs < 1)
      throw new IllegalArgumentException("CEDAR_FUZZ_RUNS must be at least 1, got " + runs);
    return LongStream.rangeClosed(1, runs);
  }

  private static Optional<String> setting(String variable, String systemProperty)
  {
    return Stream.of(Optional.ofNullable(System.getenv(variable)), Optional.ofNullable(System.getProperty(systemProperty)))
      .flatMap(Optional::stream).map(String::trim).filter(value -> !value.isEmpty()).findFirst();
  }

  /** Edits the decisions behind a failure until no edit makes them simpler and keeps the failure. */
  private final class Shrinker
  {
    private Failure<T> best;
    private int attempts = 0;

    private Shrinker(Failure<T> original)
    {
      this.best = original;
    }

    private Failure<T> run()
    {
      boolean improved = true;
      while (improved && attempts < MAX_SHRINK_ATTEMPTS)
        improved = deleteBlocks() | zeroBlocks() | lowerEach() | deleteParts();
      return best;
    }

    private boolean deleteBlocks()
    {
      boolean improved = false;
      for (int size = largestBlock(); size > 0; size /= 2)
        for (int start = best.decisions().size() - size; start >= 0; start -= Math.max(1, size / 2)) {
          if (start + size > best.decisions().size())
            continue;
          List<Integer> edited = new ArrayList<>(best.decisions());
          edited.subList(start, start + size).clear();
          improved |= accept(edited);
        }
      return improved;
    }

    private boolean zeroBlocks()
    {
      boolean improved = false;
      for (int size = largestBlock(); size > 0; size /= 2)
        for (int start = 0; start + size <= best.decisions().size(); start += size) {
          List<Integer> edited = new ArrayList<>(best.decisions());
          Collections.fill(edited.subList(start, start + size), 0);
          improved |= accept(edited);
        }
      return improved;
    }

    private boolean lowerEach()
    {
      boolean improved = false;
      for (int index = 0; index < best.decisions().size(); index++) {
        int decision = best.decisions().get(index);
        for (int lower = 1; lower < decision; lower++) {
          List<Integer> edited = new ArrayList<>(best.decisions());
          edited.set(index, lower);
          if (accept(edited)) {
            improved = true;
            break;
          }
        }
      }
      return improved;
    }

    /**
     * Deletes one part of the artifact whole. A part, such as a child, begins with a decision above zero, and
     * the parts after it keep their meaning only when exactly its own decisions go.
     */
    private boolean deleteParts()
    {
      boolean improved = false;
      for (int start = 0; start < best.decisions().size(); start++)
        for (int end = best.decisions().size(); end > start && best.decisions().get(start) != 0; end--) {
          List<Integer> edited = new ArrayList<>(best.decisions());
          edited.subList(start, end).clear();
          if (accept(edited)) {
            improved = true;
            end = best.decisions().size() + 1;
            if (start >= best.decisions().size())
              break;
          }
        }
      return improved;
    }

    private int largestBlock()
    {
      return Math.max(1, Integer.highestOneBit(best.decisions().size()));
    }

    private boolean accept(List<Integer> edited)
    {
      if (attempts >= MAX_SHRINK_ATTEMPTS || !simpler(edited, best.decisions()))
        return false;
      attempts++;
      Optional<Failure<T>> failure = failureOf(Choices.replaying(edited));
      if (failure.isEmpty() || !failure.get().signature().equals(best.signature())
        || !simpler(failure.get().decisions(), best.decisions()))
        return false;
      best = failure.get();
      return true;
    }

    /** Fewer decisions are simpler, and of two lists as long as each other, the one lower at the first difference. */
    private static boolean simpler(List<Integer> candidate, List<Integer> current)
    {
      if (candidate.size() != current.size())
        return candidate.size() < current.size();
      for (int index = 0; index < candidate.size(); index++) {
        int order = Integer.compare(candidate.get(index), current.get(index));
        if (order != 0)
          return order < 0;
      }
      return false;
    }
  }
}
