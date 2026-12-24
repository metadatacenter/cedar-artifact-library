package org.metadatacenter.artifacts.model.property;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.metadatacenter.artifacts.model.core.Artifact;
import org.metadatacenter.artifacts.model.property.PropertyCheck.Violation;
import org.metadatacenter.artifacts.model.reader.ArtifactSourceParser;
import org.metadatacenter.artifacts.model.tools.YamlSerializer;
import org.metadatacenter.model.validation.CedarValidator;
import org.metadatacenter.model.validation.report.ValidationReport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Generated artifacts survive being written and read back, in every written form.
 *
 * <p>The other round-trip suites hold the shapes somebody thought of, or found in production. These
 * properties combine every field type, setting and awkward name the library accepts. Each artifact passes
 * through text, as it does between the server and a file, and not only through the parsed tree.
 *
 * <p>A failure reports the seed that replays it and the smallest failing artifact found.
 * {@link PropertyCheck} describes the settings that replay a seed or run more of them.
 */
class ArtifactRoundTripPropertyTest
{
  @ParameterizedTest @EnumSource
  void jsonKeepsTheArtifactAndItsDocument(ArtifactKind kind)
  {
    check("JSON round trip of a generated " + kind, kind, Form.JSON, artifact -> json(kind, artifact), artifact -> {
      String written = json(kind, artifact);
      Artifact read = readJson(kind, written);
      requireSameArtifact(artifact, read);
      requireSameDocument("JSON", written, json(kind, read));
    });
  }

  @ParameterizedTest @EnumSource
  void yamlKeepsTheArtifactAndItsDocument(ArtifactKind kind)
  {
    yamlRoundTrip(kind, false);
  }

  @ParameterizedTest @EnumSource
  void fullyQuotedYamlKeepsTheArtifactAndItsDocument(ArtifactKind kind)
  {
    yamlRoundTrip(kind, true);
  }

  /** Compact YAML leaves out what a repository records, so only its document can come back unchanged. */
  @ParameterizedTest @EnumSource
  void compactYamlKeepsItsDocument(ArtifactKind kind)
  {
    check("Compact YAML round trip of a generated " + kind, kind, Form.YAML, artifact -> yaml(artifact, true, false),
      artifact -> {
        String written = yaml(artifact, true, false);
        requireSameDocument("compact YAML", written, yaml(readYaml(kind, written, true), true, false));
      });
  }

  /**
   * An artifact carried by YAML renders the JSON it would have rendered without the trip. Model equality
   * leaves some state out, and this catches a loss there.
   */
  @ParameterizedTest @EnumSource
  void yamlKeepsTheJsonDocument(ArtifactKind kind)
  {
    check("JSON of a generated " + kind + " carried by YAML", kind, Form.YAML, artifact -> yaml(artifact, false, false),
      artifact -> requireSameDocument("JSON", json(kind, artifact),
        json(kind, readYaml(kind, yaml(artifact, false, false), false))));
  }

  /** The generator would prove little if it built templates, elements and fields the server refuses. */
  @ParameterizedTest @EnumSource(names = {"TEMPLATE", "ELEMENT", "FIELD"})
  void generatedSchemaArtifactsAreValid(ArtifactKind kind)
  {
    check("Validation of a generated " + kind, kind, Form.JSON, artifact -> json(kind, artifact), artifact -> {
      ValidationReport report = validate(kind, artifact);
      if (!"true".equals(report.getValidationStatus()))
        throw new Violation("invalid", report.getErrors().stream()
          .map(error -> error.getLocation() + ": " + error.getMessage()).toList().toString());
    });
  }

  private static void yamlRoundTrip(ArtifactKind kind, boolean fullQuotes)
  {
    check("YAML round trip of a generated " + kind, kind, Form.YAML, artifact -> yaml(artifact, false, fullQuotes),
      artifact -> {
        String written = yaml(artifact, false, fullQuotes);
        Artifact read = readYaml(kind, written, false);
        requireSameArtifact(artifact, read);
        requireSameDocument("YAML", written, yaml(read, false, fullQuotes));
      });
  }

  private static void check(String name, ArtifactKind kind, Form form, Function<Artifact, String> description,
    Consumer<Artifact> property)
  {
    new PropertyCheck<>(name, choices -> kind.generate(choices, form), property, description).run();
  }

  private static void requireSameArtifact(Artifact expected, Artifact actual)
  {
    Difference.between(expected, actual).ifPresent(difference -> {
      throw new Violation("artifact " + difference.kind(), difference.toString());
    });
  }

  private static void requireSameDocument(String form, String expected, String actual)
  {
    if (!expected.equals(actual))
      throw new Violation("document", "The artifact read back is written as different " + form + ":\n" + actual);
  }

  private static String json(ArtifactKind kind, Artifact artifact)
  {
    return kind.toJson(artifact).toPrettyString();
  }

  private static Artifact readJson(ArtifactKind kind, String text)
  {
    try {
      return kind.fromJson(ArtifactSourceParser.json(text));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static String yaml(Artifact artifact, boolean compact, boolean fullQuotes)
  {
    return YamlSerializer.getYAML(artifact, compact, fullQuotes);
  }

  private static Artifact readYaml(ArtifactKind kind, String text, boolean compact)
  {
    try {
      return kind.fromYaml(ArtifactSourceParser.yaml(text), compact);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static ValidationReport validate(ArtifactKind kind, Artifact artifact)
  {
    try {
      CedarValidator validator = new CedarValidator();
      return switch (kind) {
        case TEMPLATE -> validator.validateTemplate(kind.toJson(artifact));
        case ELEMENT -> validator.validateTemplateElement(kind.toJson(artifact));
        case FIELD -> validator.validateTemplateField(kind.toJson(artifact));
        default -> throw new IllegalArgumentException(kind + " is validated against its template");
      };
    } catch (Exception e) {
      throw new IllegalStateException("The validator failed on a " + kind, e);
    }
  }
}
