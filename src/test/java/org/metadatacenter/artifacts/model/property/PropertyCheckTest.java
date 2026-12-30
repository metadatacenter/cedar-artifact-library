package org.metadatacenter.artifacts.model.property;

import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.NumericField;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.property.PropertyCheck.Failure;
import org.metadatacenter.artifacts.model.property.PropertyCheck.Violation;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plants failures that a property would report, and checks that they are found, reduced and replayed. */
class PropertyCheckTest
{
  @Test void reducesAFailureToTheChildThatCausesIt()
  {
    PropertyCheck<TemplateSchemaArtifact> check = check(template -> {
      if (template.fieldSchemas().values().stream().anyMatch(NumericField.class::isInstance))
        throw new Violation("numeric", "holds a numeric field");
    });

    TemplateSchemaArtifact expected = TemplateSchemaArtifact.builder().withName("a")
      .withFieldSchema("a", NumericField.builder().withName("a").withNumericType(XsdNumericDatatype.values()[0])
        .withPropertyUri(java.net.URI.create("https://example.org/a")).build())
      .build();
    failures(check).limit(20).forEach(failure -> assertEquals(expected, check.shrink(failure).subject()));
  }

  /** A reduction that ran into a second defect would report that one and hide the first. */
  @Test void keepsTheFailureItStartedFrom()
  {
    PropertyCheck<TemplateSchemaArtifact> check = check(template -> {
      if (template.fieldSchemas().size() == 1)
        throw new Violation("one field", "holds one field");
      if (template.fieldSchemas().values().stream().filter(TextField.class::isInstance).count() > 1)
        throw new Violation("text fields", "holds several text fields");
    });
    Failure<TemplateSchemaArtifact> original = failures(check)
      .filter(failure -> failure.signature().equals("text fields")).findFirst().orElseThrow();

    Failure<TemplateSchemaArtifact> smallest = check.shrink(original);

    assertEquals("text fields", smallest.signature());
    assertEquals(2, smallest.subject().fieldSchemas().size());
  }

  @Test void replaysAnArtifactFromItsSeedAndFromItsDecisions()
  {
    for (ArtifactKind kind : ArtifactKind.values())
      for (Form form : Form.values()) {
        Choices first = Choices.seeded(42);
        Object artifact = kind.generate(first, form);
        assertEquals(artifact, kind.generate(Choices.seeded(42), form));
        assertEquals(artifact, kind.generate(Choices.replaying(first.drawn()), form));
      }
  }

  @Test void reportsTheSeedThatReplaysAFailure()
  {
    AssertionError report = assertThrows(AssertionError.class, () -> check(template -> {
      throw new Violation("always", "planted");
    }).run());

    assertTrue(report.getMessage().contains("CEDAR_FUZZ_SEED="), report.getMessage());
    assertTrue(report.getMessage().contains("planted"), report.getMessage());
  }

  private static PropertyCheck<TemplateSchemaArtifact> check(Consumer<TemplateSchemaArtifact> property)
  {
    return new PropertyCheck<>("Planted failure", choices -> new SchemaGenerator(choices, Form.JSON).template(), property,
      TemplateSchemaArtifact::name);
  }

  private static Stream<Failure<TemplateSchemaArtifact>> failures(PropertyCheck<TemplateSchemaArtifact> check)
  {
    return LongStream.rangeClosed(1, 10_000).mapToObj(seed -> check.failureOf(Choices.seeded(seed)))
      .flatMap(Optional::stream);
  }
}
