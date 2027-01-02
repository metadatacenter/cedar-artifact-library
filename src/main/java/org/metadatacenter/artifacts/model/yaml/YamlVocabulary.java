package org.metadatacenter.artifacts.model.yaml;

import org.metadatacenter.model.validation.TextPolicy;

import java.util.Optional;

/** Translate the JSON vocabulary identity to the explicit system required in YAML. */
public final class YamlVocabulary
{
  private YamlVocabulary() {}

  private static final String BIOPORTAL = "bioportal";

  public static String system(Optional<String> sourceSystem)
  {
    return sourceSystem.filter(value -> !TextPolicy.isBlank(value)).orElse(BIOPORTAL);
  }
}
