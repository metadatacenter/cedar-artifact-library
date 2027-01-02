package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFailure;

import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A YAML list of controlled terms states each entry once. The TypeScript library's tests hold the same cases. */
class YamlRepeatedEntryTest
{
  private static final ObjectMapper MAPPER = new ObjectMapper(new YAMLFactory());
  private static final String FIELD = "type: controlled-term-field\nname: F\ndatatype: iri\nvalues:\n";
  private static final String DEFINITION = "type: value-constraint\nname: V\ndatatype: iri\nvalues:\n";
  private static final String ONTOLOGY = "{type: ontology, vocabulary: {acronym: CL, system: bioportal, name: CL}}";
  private static final String BRANCH = "{type: branch, termBaseIri: 'https://e.org/b', termBaseLabel: b, "
    + "vocabulary: {acronym: CL, system: bioportal, name: CL}%s}";
  private static final String TERM = "{type: term, termIri: 'https://e.org/t', termLabel: t%s}";
  private static final String OTHER = "{type: ontology, vocabulary: {acronym: GO, system: bioportal, name: GO}}";

  private static String list(String... entries)
  {
    return "- " + String.join("\n- ", entries) + "\n";
  }

  @SuppressWarnings("unchecked") private static LinkedHashMap<String, Object> yaml(String source)
  {
    try {
      return MAPPER.readValue(source, LinkedHashMap.class);
    } catch (JsonProcessingException e) {
      throw new IllegalArgumentException(e);
    }
  }

  private static void assertRefused(String entries, int repeat)
  {
    var field = assertThrows(ArtifactParseException.class,
      () -> new YamlArtifactReader(true).readFieldSchemaArtifact(yaml(FIELD + entries)));
    assertEquals("This entry repeats an earlier one at /values/" + repeat, field.getMessage());

    assertDefinitionRefused(DEFINITION + entries, "/values", repeat);
    assertDefinitionRefused(DEFINITION + list(OTHER) + "exclude:\n" + entries, "/exclude", repeat);
  }

  private static void assertDefinitionRefused(String source, String path, int repeat)
  {
    var refusal = assertThrows(ValueConstraintParseException.class,
      () -> new YamlValueConstraintReader(true).readValueConstraintArtifact(yaml(source)));
    assertEquals(ValueConstraintFailure.INVALID_RULE, refusal.failure());
    assertEquals(path + "/" + repeat, refusal.path());
    assertEquals("this entry repeats an earlier one at " + path + "/" + repeat, refusal.getMessage());
  }

  private static void assertRead(String entries)
  {
    assertDoesNotThrow(() -> new YamlArtifactReader(true).readFieldSchemaArtifact(yaml(FIELD + entries)));
    assertDoesNotThrow(() -> new YamlValueConstraintReader(true).readValueConstraintArtifact(yaml(DEFINITION + entries)));
  }

  @Test void refusesAnIdenticalEntry()
  {
    assertRefused(list(ONTOLOGY, ONTOLOGY), 1);
    assertRefused(list(ONTOLOGY, BRANCH.formatted(""), BRANCH.formatted("")), 2);
  }

  @ParameterizedTest
  @ValueSource(strings = {", operator: is-a", ", termMaxDepth: 0", ", termMaxDepth: 0, operator: is-a"})
  void refusesABranchThatOnlyStatesADefault(String stated)
  {
    assertRefused(list(BRANCH.formatted(""), BRANCH.formatted(stated)), 1);
    assertRefused(list(BRANCH.formatted(stated), BRANCH.formatted("")), 1);
  }

  @ParameterizedTest
  @ValueSource(strings = {", source: CEDAR", ", termDisplayLabel: t"})
  void refusesATermThatOnlyStatesADefault(String stated)
  {
    assertRefused(list(TERM.formatted(""), TERM.formatted(stated)), 1);
  }

  @Test void refusesAStatedLatestVersion()
  {
    assertRefused(list(ONTOLOGY, ONTOLOGY.replace("name: CL", "name: CL, version: latest")), 1);
  }

  @Test void readsEntriesThatDiffer()
  {
    assertRead(list(ONTOLOGY, OTHER));
    assertRead(list(ONTOLOGY, ONTOLOGY.replace("name: CL", "name: CL, version: {id: '2026'}")));
    assertRead(list(BRANCH.formatted(""), BRANCH.formatted(", operator: descendant-of")));
    assertRead(list(BRANCH.formatted(""), BRANCH.formatted(", termMaxDepth: 1")));
    assertRead(list(TERM.formatted(""), TERM.formatted(", source: LOCAL")));
    assertRead(list(TERM.formatted(""), TERM.formatted(", termDisplayLabel: T")));
  }

  @Test void refusesAnIntersectionWhoseMembersRepeat()
  {
    String members = "{type: intersection, of: [" + ONTOLOGY + ", " + ONTOLOGY + "]}";
    assertDefinitionRefused(DEFINITION + list(members), "/values/0/of", 1);
    String distinct = "{type: intersection, of: [" + ONTOLOGY + ", " + OTHER + "]}";
    assertDefinitionRefused(DEFINITION + list(distinct, distinct), "/values", 1);
  }
}
