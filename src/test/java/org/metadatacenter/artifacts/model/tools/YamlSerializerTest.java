package org.metadatacenter.artifacts.model.tools;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.metadatacenter.artifacts.model.core.Artifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.renderer.ArtifactRenderException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class YamlSerializerTest
{
  @TempDir Path temporaryDirectory;

  @Test
  @SuppressWarnings("NullAway") // Intentionally supply null to exercise the serializer guard.
  public void rejectsNullArtifact()
  {
    ArtifactRenderException exception = assertThrows(ArtifactRenderException.class,
      () -> YamlSerializer.getYAML(null, false, false));

    assertEquals("Cannot render a null artifact as YAML", exception.getMessage());
  }

  @Test public void rejectsUnsupportedArtifactType()
  {
    Artifact unsupportedArtifact = new UnsupportedArtifact();

    ArtifactRenderException exception = assertThrows(ArtifactRenderException.class,
      () -> YamlSerializer.getYAML(unsupportedArtifact, false, false));

    assertTrue(requireNonNull(exception.getMessage()).contains(UnsupportedArtifact.class.getName()));
  }

  @Test public void saveYamlPropagatesFileWriteFailureWithContext()
  {
    TemplateSchemaArtifact artifact = TemplateSchemaArtifact.builder().withName("Study").build();

    UncheckedIOException exception = assertThrows(UncheckedIOException.class,
      () -> YamlSerializer.saveYAML(artifact, false, false, temporaryDirectory));

    assertTrue(requireNonNull(exception.getMessage()).contains(temporaryDirectory.toAbsolutePath().toString()));
    assertInstanceOf(IOException.class, exception.getCause());
  }

  @Test public void saveYamlWritesTheRenderedContent() throws IOException
  {
    TemplateSchemaArtifact artifact = TemplateSchemaArtifact.builder().withName("Study").build();
    Path outputFile = temporaryDirectory.resolve("study.yaml");

    YamlSerializer.saveYAML(artifact, false, false, outputFile);

    assertEquals(YamlSerializer.getYAML(artifact, false, false), Files.readString(outputFile));
  }

  @Test public void canonicalYamlLeavesOnlyCedarOwnedStructuralValuesPlain()
  {
    TemplateSchemaArtifact artifact = TemplateSchemaArtifact.builder().withName("Study").build();

    String yaml = YamlSerializer.getYAML(artifact, false, true);

    assertTrue(yaml.startsWith("type: template\n"), yaml);
    assertTrue(yaml.contains("name: \"Study\"\n"), yaml);
    assertTrue(yaml.contains("modelVersion: "), yaml);
    assertFalse(yaml.contains("modelVersion: \""), yaml);
  }

  private static final class UnsupportedArtifact implements Artifact
  {
  }
}
