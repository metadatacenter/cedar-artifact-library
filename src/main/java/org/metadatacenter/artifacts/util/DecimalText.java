package org.metadatacenter.artifacts.util;

import org.metadatacenter.model.validation.NumericPolicy;

import java.math.BigDecimal;
import java.math.BigInteger;

/** The one form a number has in a document, so that a value is written the same whichever way it was read. */
public final class DecimalText
{
  /** Beyond this power of ten a number is written with an exponent, since its plain form would be all zeros. */
  private static final int PLAIN_LIMIT = 1000;

  private DecimalText()
  {
  }

  /** A whole number as an integer and any other number as it is, so that neither 10.0 nor 1E+1 is written for 10. */
  public static Number number(Number number)
  {
    if (number instanceof Integer || number instanceof Long)
      return number;
    BigDecimal value = NumericPolicy.parse(number.toString()).stripTrailingZeros();
    if (value.signum() == 0)
      return 0;
    if (value.scale() > 0 || (long) value.precision() - value.scale() > PLAIN_LIMIT)
      return number;
    BigInteger whole = value.toBigIntegerExact();
    if (whole.bitLength() < Integer.SIZE)
      return whole.intValue();
    return whole.bitLength() < Long.SIZE ? (Number) whole.longValue() : whole;
  }

  /**
   * The number in plain digits with no trailing zeros: {@code 1E+1} and {@code 10.0} are both {@code 10}. The
   * TypeScript library's {@code NumericPolicy.canonical} writes the same text.
   */
  public static String of(Number number)
  {
    BigDecimal value = NumericPolicy.parse(number.toString()).stripTrailingZeros();
    if (value.signum() == 0)
      return "0";
    long power = (long) value.precision() - 1 - value.scale();
    return power >= -PLAIN_LIMIT && power < PLAIN_LIMIT ? value.toPlainString() : value.toString();
  }
}
