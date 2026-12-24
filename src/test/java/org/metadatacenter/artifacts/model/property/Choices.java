package org.metadatacenter.artifacts.model.property;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.IntUnaryOperator;

/**
 * The bounded decisions a generator makes, recorded in the order it makes them.
 *
 * <p>A generator builds the same artifact whenever it is given the same decisions. A failing artifact can
 * therefore be made smaller by editing its recorded decisions and generating again, which needs no
 * knowledge of what the generator builds. For that to work, zero is always the simplest decision: no
 * optional part, the first alternative, the end of a list. A replay that runs past the recorded
 * decisions answers zero.
 */
final class Choices
{
  private final IntUnaryOperator source;
  private final List<Integer> drawn = new ArrayList<>();

  private Choices(IntUnaryOperator source)
  {
    this.source = source;
  }

  static Choices seeded(long seed)
  {
    // Neighbouring seeds of java.util.Random begin with nearly equal draws. SplittableRandom mixes the seed.
    SplittableRandom random = new SplittableRandom(seed);
    return new Choices(random::nextInt);
  }

  static Choices replaying(List<Integer> decisions)
  {
    Iterator<Integer> remaining = decisions.iterator();
    return new Choices(bound -> remaining.hasNext() ? remaining.next() % bound : 0);
  }

  /** A decision from zero up to, but not including, {@code bound}. */
  int below(int bound)
  {
    int decision = source.applyAsInt(bound);
    drawn.add(decision);
    return decision;
  }

  /** True once in {@code oneIn} times on average, and false when the decision is zero. */
  boolean chance(int oneIn)
  {
    return below(oneIn) == oneIn - 1;
  }

  <T> T pick(List<T> alternatives)
  {
    return alternatives.get(below(alternatives.size()));
  }

  /** The decisions made so far. */
  List<Integer> drawn()
  {
    return List.copyOf(drawn);
  }
}
