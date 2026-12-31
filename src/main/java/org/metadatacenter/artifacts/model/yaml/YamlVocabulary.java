package org.metadatacenter.artifacts.model.yaml;

import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.model.validation.TextPolicy;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Translate the JSON vocabulary identity to the explicit system required in YAML. */
public final class YamlVocabulary
{
  private YamlVocabulary() {}

  private static final String BIOPORTAL = "bioportal";

  public static String system(Optional<String> sourceSystem)
  {
    return sourceSystem.filter(value -> !TextPolicy.isBlank(value)).orElse(BIOPORTAL);
  }

  // JSON actions have no sourceSystem. Use the unique matching field system, or the
  // historical BioPortal default for an action with no matching vocabulary.
  public static Optional<String> actionSystem(String acronym, List<OntologyValueConstraint> ontologies,
    List<ClassValueConstraint> classes, List<BranchValueConstraint> branches)
  {
    Set<String> systems = new HashSet<>();
    for (var ontology : ontologies)
      if (acronym.equals(ontology.acronym())) systems.add(system(ontology.sourceSystem()));
    for (var term : classes)
      if (term.type() == ValueType.ONTOLOGY_CLASS && acronym.equals(term.source())) systems.add(system(term.sourceSystem()));
    for (var branch : branches)
      if (acronym.equals(branch.acronym())) systems.add(system(branch.sourceSystem()));
    if (systems.size() > 1) return Optional.empty();
    return Optional.of(systems.isEmpty() ? BIOPORTAL : systems.iterator().next());
  }
}
