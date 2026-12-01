package org.metadatacenter.artifacts.model.tools;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Where the characters a plain YAML scalar cannot carry begin and end. Each range is tried at its
 * first and last character and at the character on either side of it, inside an otherwise plain word.
 */
public class YamlScalarQuotingCheckerTest
{
  private static final YamlScalarQuotingChecker CHECKER = new YamlScalarQuotingChecker();

  @Test public void quotingStartsAndStopsAtTheEdgesOfEachRangeAPlainScalarCannotCarry()
  {
    Map<Character, Boolean> quoted = Map.ofEntries(
      Map.entry('\u001f', true), Map.entry(' ', false),
      Map.entry('~', false), Map.entry('\u007f', true),
      Map.entry(' ', true), Map.entry('¡', false),
      Map.entry('῿', false), Map.entry(' ', true),
      Map.entry(' ', true), Map.entry('​', false));

    for (Map.Entry<Character, Boolean> character : quoted.entrySet())
      assertEquals(character.getValue(), CHECKER.needToQuoteValue("a" + character.getKey() + "b"),
        String.format("U+%04X", (int) character.getKey()));
  }
}
