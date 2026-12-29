package org.metadatacenter.artifacts.model.property;

import org.metadatacenter.artifacts.model.core.Annotations;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.model.validation.TextPolicy;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** Text, identifiers, dates and annotations, weighted towards the ones a serialization can get wrong. */
final class ValueGenerator
{
  private static final List<String> PLAIN = List.of("a", "b", "Study Name", "Disease", "sample_id");

  /** Text that a YAML scalar, a JSON pointer or a line-based writer could mistake for something else. */
  private static final List<String> TROUBLESOME = List.of(
    "true", "no", "Off", "null", "~", "1", "-1", "1.0", "1e3", "0x1F", "0o14", "1_000", "12:30:45", "2024-01-31",
    "2024-01-31T10:00:00Z", ".nan", "-.inf", "=", "<<", "---", "...", "a: b", "a:", "a #b", "#a", "- a", "-", "? a",
    "[a]", "{a: b}", "{}", "[]", "&a", "*a", "!a", "%a", "`a`", "'a'", "\"a\"", "a\\b", "|", ">", "a, b", " a", "a ",
    "a\nb", "a\n", "\na", "a\n\n b", "a\tb", "\ta", "a\r\nb", "a/b", "/a", "a~1b", "a~0b", "a.b", "$ref", "\u00e9",
    "e\u0301", "\u00a0a", "a\u0085b", "a\u2028b", "\ufeffa", "\u65e5\u672c\u8a9e", "\ud83d\ude00", "a\u0001b",
    "a\u007fb", "type", "name", "children", "value", "id", "properties", "items", "required");

  private static final List<String> CHARACTERS = List.of("a", "1", " ", ":", "#", "-", "\"", "'", "\\", "\n", "\t", "{",
    "[", ",", "&", "*", "!", "|", ">", "%", "@", "`", "/", "~", "\u00e9", "\u2028", "\ud83d\ude00");

  private static final List<String> IRIS = List.of("https://example.org/a", "https://example.org/b#c",
    "http://purl.obolibrary.org/obo/DOID_4", "urn:uuid:7f9c24e8-3b12-4fef-91e0-56a2d5a1b8c7",
    "https://example.org/a?b=c&d=e", "https://example.org/a%20b", "https://example.org/\u00e9",
    "https://example.org/a:b/c,d;e=f", "mailto:a@example.org");

  private static final List<String> DATES = List.of("2024-01-31T10:20:30Z", "2024-01-31T10:20:30-08:00",
    "2024-01-31T10:20:00+05:30", "2024-01-31T10:20:30.5Z", "2024-02-29T23:59:59.123456789+14:00",
    "0001-01-01T00:00:00Z");

  private static final List<String> LANGUAGES = List.of("en", "de", "no", "zh-Hans", "pt-BR");

  private final Choices choices;

  ValueGenerator(Choices choices)
  {
    this.choices = choices;
  }

  /** Text with at least one visible character. */
  String text()
  {
    return switch (choices.below(4)) {
      case 0, 1 -> choices.pick(PLAIN);
      case 2 -> choices.pick(TROUBLESOME);
      default -> {
        StringBuilder composed = new StringBuilder();
        do
          composed.append(choices.pick(CHARACTERS));
        while (composed.length() < 12 && choices.below(6) != 0);
        yield TextPolicy.isBlank(composed.toString()) ? composed + "a" : composed.toString();
      }
    };
  }

  /** Text that no other name in {@code taken} uses, and that {@code reserved} does not refuse. */
  String freshName(Set<String> taken, Predicate<String> reserved)
  {
    return freshName(taken, reserved, name -> name);
  }

  /** As above, with {@code spelling} applied to the text before it is judged. */
  String freshName(Set<String> taken, Predicate<String> reserved, UnaryOperator<String> spelling)
  {
    String name = spelling.apply(text());
    if (reserved.test(name))
      name = "a" + name;
    while (!taken.add(name))
      name += "a";
    return name;
  }

  URI iri()
  {
    return URI.create(choices.pick(IRIS));
  }

  OffsetDateTime date()
  {
    return OffsetDateTime.parse(choices.pick(DATES));
  }

  String language()
  {
    return choices.pick(LANGUAGES);
  }

  Version version()
  {
    return new Version(choices.below(3), choices.below(12), 1 + choices.below(3));
  }

  VersionSpec vocabularyVersion()
  {
    return new VersionSpec(text(), optional(4, this::text), optional(4, this::text));
  }

  /**
   * An annotation is keyed by its predicate's absolute IRI. The keys include the spellings a YAML scalar, a JSON
   * pointer or a JSON-LD compact IRI could mistake for something else.
   */
  private static final List<String> ANNOTATION_KEYS = List.of("https://datacite.com/doi",
    "http://www.w3.org/2000/01/rdf-schema#comment", "https://example.org/a~1b", "https://example.org/a/b",
    "https://example.org/a:b", "https://example.org/a?b=c&d=e", "https://example.org/a%20b",
    "https://example.org/\u00e9", "urn:x:true", "urn:uuid:7f9c24e8-3b12-4fef-91e0-56a2d5a1b8c7",
    "mailto:a@example.org");

  Annotations annotations()
  {
    Annotations.Builder annotations = Annotations.builder();
    do {
      String name = choices.pick(ANNOTATION_KEYS);
      if (choices.chance(2))
        annotations.withIriAnnotation(name, iri());
      else
        annotations.withLiteralAnnotation(name, text());
    } while (choices.chance(3));
    return annotations.build();
  }

  /** Gives {@code setter} a value once in {@code oneIn} times. */
  <V> void sometimes(int oneIn, Supplier<V> value, Consumer<V> setter)
  {
    if (choices.chance(oneIn))
      setter.accept(value.get());
  }

  <V> Optional<V> optional(int oneIn, Supplier<V> value)
  {
    return choices.chance(oneIn) ? Optional.of(value.get()) : Optional.empty();
  }
}
