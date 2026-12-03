package org.metadatacenter.artifacts.model.core.fields.constraints;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Each kind of value constraints answers to its own kind and to no other, converts to its own kind
 * only, and is rebuilt unchanged by the builder {@link ValueConstraintsBuilder#builder} chooses for it.
 */
public class ValueConstraintsKindsTest
{
  private static List<ValueConstraints> oneOfEachKind()
  {
    return List.of(
      TextValueConstraints.builder().withChoice("Yes", true).withChoice("No").withRequiredValue(true)
        .withRecommendedValue(true).build(),
      NumericValueConstraints.builder().withNumberType(XsdNumericDatatype.DECIMAL).withRequiredValue(true)
        .withRecommendedValue(true).build(),
      ControlledTermValueConstraints.builder().build(),
      TemporalValueConstraints.builder().withTemporalType(XsdTemporalDatatype.DATE).build(),
      LinkValueConstraints.builder().build(),
      EmailValueConstraints.create(Optional.empty(), true, false, false),
      PhoneNumberValueConstraints.create(Optional.empty(), false, true, false));
  }

  private static final List<Predicate<ValueConstraints>> KINDS = List.of(
    ValueConstraints::isTextValueConstraint, ValueConstraints::isNumericValueConstraint,
    ValueConstraints::isControlledTermValueConstraint, ValueConstraints::isTemporalValueConstraint,
    ValueConstraints::isLinkValueConstraint, ValueConstraints::isEmailValueConstraint,
    ValueConstraints::isPhoneNumberValueConstraint);

  @Test public void eachKindAnswersToItselfAlone()
  {
    List<ValueConstraints> constraints = oneOfEachKind();
    for (int i = 0; i < constraints.size(); i++)
      for (int k = 0; k < KINDS.size(); k++)
        assertEquals(i == k, KINDS.get(k).test(constraints.get(i)), constraints.get(i) + " as kind " + k);
  }

  @Test public void eachKindConvertsToItselfAndRefusesAnotherKind()
  {
    ValueConstraints email = EmailValueConstraints.create(Optional.empty(), false, false, false);
    ValueConstraints phone = PhoneNumberValueConstraints.create(Optional.empty(), false, false, false);

    assertEquals(email, email.asEmailValueConstraints());
    assertEquals(phone, phone.asPhoneNumberValueConstraints());
    assertThrows(ClassCastException.class, email::asPhoneNumberValueConstraints);
    assertThrows(ClassCastException.class, phone::asEmailValueConstraints);
  }

  @Test public void theBuilderChosenForEachKindRebuildsItUnchanged()
  {
    for (ValueConstraints constraints : oneOfEachKind())
      assertEquals(constraints, ValueConstraintsBuilder.builder(constraints).build(), constraints.toString());
  }

  @Test public void theBuildersKeepWhatTheyAreGiven()
  {
    TextValueConstraints text = (TextValueConstraints) oneOfEachKind().get(0);
    assertEquals(List.of(new LiteralValueConstraint("Yes", true), new LiteralValueConstraint("No")), text.literals());
    assertTrue(text.requiredValue());
    assertTrue(text.recommendedValue());
    assertTrue(oneOfEachKind().get(1).recommendedValue());
    assertTrue(EmailValueConstraints.builder().withRequiredValue(true).build().requiredValue());
    assertTrue(PhoneNumberValueConstraints.builder().withRecommendedValue(true).build().recommendedValue());
  }

  @Test public void aValueTypeIsWrittenAsItsText()
  {
    for (ValueType type : ValueType.values())
      assertEquals(type.getText(), type.toString());
  }

  @Test public void linksRefuseADestinationThatIsNotAnHttpUrl()
  {
    assertThrows(IllegalArgumentException.class, () -> new ConstraintLinks("ftp://example.org/page", null));
    assertThrows(IllegalArgumentException.class, () -> new ConstraintLinks(null, "ftp://example.org/icon.png"));
  }

  // The constructor checks only the two values; reading checks the whole mapping, so another key is refused.
  @Test public void readingLinksRefusesAKeyOtherThanTheTwoItKnows() throws Exception
  {
    assertThrows(IllegalArgumentException.class, () -> ConstraintLinks.read(new ObjectMapper()
      .readTree("{\"landingPage\":\"https://example.org/page\",\"homepage\":\"https://example.org\"}")));
    assertEquals(new ConstraintLinks("https://example.org/page", null),
      ConstraintLinks.read(new ObjectMapper().readTree("{\"landingPage\":\"https://example.org/page\"}")));
  }

  // A text default must meet the lengths and the pattern stated beside it.
  @Test public void aTextDefaultShorterThanTheMinimumLengthIsRefused()
  {
    assertThrows(IllegalStateException.class, () -> TextValueConstraints.create(Optional.of(5), Optional.empty(),
      Optional.of(new org.metadatacenter.artifacts.model.core.fields.TextDefaultValue("abc")), List.of(), false, false,
      false, Optional.empty()));
    assertEquals(Optional.of(5), TextValueConstraints.create(Optional.of(5), Optional.empty(),
      Optional.of(new org.metadatacenter.artifacts.model.core.fields.TextDefaultValue("abcde")), List.of(), false, false,
      false, Optional.empty()).minLength());
  }
}
