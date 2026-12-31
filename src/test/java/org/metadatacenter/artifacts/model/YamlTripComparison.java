package org.metadatacenter.artifacts.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;

/**
 * Compares the JSON this library writes straight from an artifact with the JSON it writes after the
 * artifact has been through its own YAML, and sorts every difference into a known family or none.
 *
 * <p>The YAML tests compare YAML with YAML, and the JSON tests compare JSON with JSON, so a reader and
 * a writer that agree on a wrong reading of an absent key pass them all. Writing JSON from both paths
 * and comparing it is what exposes such a reading. The TypeScript library makes the same comparison
 * in {@code itest/resources/JsonThroughYaml.ts}, with the same families.
 */
final class YamlTripComparison
{
  private YamlTripComparison() {}

  /** The differences the YAML form is known to produce. A difference outside them is a defect. */
  enum Family
  {
    /** YAML does not carry a schema artifact's JSON Schema {@code title} and {@code description}. */
    SCHEMA_TEXT("schemaText"),
    /** YAML has no place for an absent {@code _ui} label or description entry, so the child's own fills it. */
    UI_ENTRY_FILLED("uiEntryFilled"),
    /**
     * The template supplies empty slots and property IRIs for declared children. A dynamic
     * attribute carries its own property IRI in YAML even when unanswered. Losing one cannot
     * be explained by completion against a template.
     */
    INSTANCE_COMPLETION("instanceCompletion"),
    /**
     * YAML writes a number in its shortest spelling, so a number can come back with the same value written
     * another way: a decimal bound stored as {@code 5.0} comes back as {@code 5}. The two are equal as
     * decimals.
     */
    NUMBER_SPELLING("numberSpelling"),
    /**
     * Reading temporal YAML produces the current {@code _valueConstraints} temporal rules profile,
     * moving legacy {@code _ui.temporalGranularity} and {@code _ui.timezoneEnabled} into
     * {@code _valueConstraints} with the same values.
     */
    TEMPORAL_RULES("temporalRules"),
    /** A legacy JSON constraint with no system acquires the explicit YAML BioPortal default. */
    VOCABULARY_SYSTEM("vocabularySystem");

    private final String key;

    Family(String key) { this.key = key; }

    String key() { return key; }

    static Family of(String key)
    {
      for (Family family : values())
        if (family.key.equals(key)) return family;
      throw new IllegalArgumentException("Unknown YAML trip family: " + key);
    }
  }

  /** One place the two renderings differ. An absent value is {@code null}; {@code family} is empty when unexplained. */
  record Difference(String path, JsonNode direct, JsonNode viaYaml, Optional<Family> family)
  {
    @Override public String toString()
    {
      return path + ": direct " + shown(direct) + ", via YAML " + shown(viaYaml);
    }

    private static String shown(JsonNode node)
    {
      if (node == null) return "absent";
      String text = node.toString();
      return text.length() > 120 ? text.substring(0, 120) + "…" : text;
    }
  }


  static List<Difference> compareSchemas(JsonNode direct, JsonNode viaYaml)
  {
    List<Difference> out = new ArrayList<>();
    walkSchema(direct, viaYaml, null, null, List.of(), out);
    return out;
  }

  /**
   * Compares an instance written directly with the same instance written after its YAML trip. {@code template}
   * is the JSON of the template the instance is completed against, which says what property IRI each child
   * takes on the YAML path.
   */
  static List<Difference> compareInstances(JsonNode template, JsonNode direct, JsonNode viaYaml)
  {
    List<Difference> out = new ArrayList<>();
    walkInstance(template, direct, viaYaml, List.of(), out);
    return out;
  }

  /** A literal value with no {@code @value}, or an IRI value with nothing in it. */
  static boolean isEmptyValue(JsonNode value)
  {
    if (!(value instanceof ObjectNode object)) return false;
    if (object.isEmpty()) return true;
    return object.has("@value") && object.get("@value").isNull()
      && names(object).stream().allMatch(key -> key.equals("@value") || key.equals("@type") || key.equals("@language"));
  }

  /**
   * What completion can drop or re-add: an empty value, a list of them (none included), or an element
   * instance with no identifier whose children are all empty in turn.
   */
  static boolean isEmptyContent(JsonNode value)
  {
    if (isEmptyValue(value)) return true;
    if (value instanceof ArrayNode array) return StreamSupport.stream(array.spliterator(), false).allMatch(YamlTripComparison::isEmptyContent);
    return value instanceof ObjectNode object && isElementInstance(object) && isAbsentOrNull(object.get("@id")) && holdsNothing(object);
  }

  // An element instance holds children by name. A value holds only JSON-LD keywords and prefixed terms.
  private static boolean isElementInstance(ObjectNode value)
  {
    return value.has("@context") || names(value).stream().anyMatch(key -> !key.startsWith("@") && !key.contains(":"));
  }

  // Every child is empty. An attribute-value field lists its attributes' names, and counts as empty when
  // every attribute it names is.
  private static boolean holdsNothing(ObjectNode element)
  {
    return names(element).stream().allMatch(key -> {
      if (key.equals("@context") || key.equals("@id")) return true;
      JsonNode child = element.get(key);
      if (isNameList(child))
        return StreamSupport.stream(child.spliterator(), false).allMatch(name -> isEmptyContent(element.get(name.asText())));
      return isEmptyContent(child);
    });
  }

  private static void walkSchema(JsonNode direct, JsonNode viaYaml, @Nullable ObjectNode parentDirect,
    @Nullable ObjectNode parentViaYaml, List<String> at, List<Difference> out)
  {
    if (Objects.equals(direct, viaYaml)) return;
    if (direct instanceof ObjectNode x && viaYaml instanceof ObjectNode y) {
      for (String key : keys(x, y)) {
        JsonNode a = x.get(key), b = y.get(key);
        if (Objects.equals(a, b)) continue;
        List<String> here = append(at, key);
        Optional<Family> family = schemaFamily(x, parentDirect, parentViaYaml, here, a, b);
        if (family.isPresent()) out.add(new Difference(pointer(here), a, b, family));
        else walkSchema(a, b, x, y, here, out);
      }
      return;
    }
    if (direct instanceof ArrayNode x && viaYaml instanceof ArrayNode y && x.size() == y.size()) {
      for (int i = 0; i < x.size(); i++) walkSchema(x.get(i), y.get(i), null, null, append(at, String.valueOf(i)), out);
      return;
    }
    out.add(new Difference(pointer(at), direct, viaYaml, valueFamily(direct, viaYaml)));
  }

  // Two values the walk cannot descend into, which differ as JSON.
  private static Optional<Family> valueFamily(JsonNode direct, JsonNode viaYaml)
  {
    return isNumber(direct) && isNumber(viaYaml) && direct.decimalValue().compareTo(viaYaml.decimalValue()) == 0
      ? Optional.of(Family.NUMBER_SPELLING) : Optional.empty();
  }

  private static Optional<Family> schemaFamily(ObjectNode parent, @Nullable ObjectNode fieldDirect,
    @Nullable ObjectNode fieldViaYaml, List<String> at, @Nullable JsonNode direct, @Nullable JsonNode viaYaml)
  {
    String key = at.get(at.size() - 1);
    if (direct == null && viaYaml != null && "bioportal".equals(viaYaml.textValue())
        && (endsWith(at, "_valueConstraints", "ontologies", "*", "sourceSystem")
          || endsWith(at, "_valueConstraints", "branches", "*", "sourceSystem")
          || (endsWith(at, "_valueConstraints", "classes", "*", "sourceSystem")
            && "OntologyClass".equals(parent.path("type").textValue()))))
      return Optional.of(Family.VOCABULARY_SYSTEM);
    if (parent.has("$schema") && (key.equals("title") || key.equals("description")) && isText(direct) && isText(viaYaml))
      return Optional.of(Family.SCHEMA_TEXT);
    if (endsWith(at, "_ui", "propertyLabels", "*") || endsWith(at, "_ui", "propertyDescriptions", "*"))
      return direct == null && isText(viaYaml) ? Optional.of(Family.UI_ENTRY_FILLED) : Optional.empty();
    if (fieldDirect != null && fieldViaYaml != null
        && "temporal".equals(fieldDirect.path("_ui").path("inputType").asText(null))
        && "temporal".equals(fieldViaYaml.path("_ui").path("inputType").asText(null))) {
      if ((endsWith(at, "_ui", "temporalGranularity") || endsWith(at, "_ui", "timezoneEnabled"))
          && direct != null && viaYaml == null
          && Objects.equals(direct, fieldViaYaml.path("_valueConstraints").get(key)))
        return Optional.of(Family.TEMPORAL_RULES);
      if ((endsWith(at, "_valueConstraints", "temporalGranularity") || endsWith(at, "_valueConstraints", "timezoneEnabled"))
          && direct == null && viaYaml != null
          && Objects.equals(viaYaml, fieldDirect.path("_ui").get(key)))
        return Optional.of(Family.TEMPORAL_RULES);
    }
    return Optional.empty();
  }

  private static void walkInstance(JsonNode template, JsonNode direct, JsonNode viaYaml, List<String> at,
    List<Difference> out)
  {
    if (Objects.equals(direct, viaYaml)) return;
    if (direct instanceof ObjectNode x && viaYaml instanceof ObjectNode y) {
      for (String key : keys(x, y)) {
        JsonNode a = x.get(key), b = y.get(key);
        if (Objects.equals(a, b)) continue;
        List<String> here = append(at, key);
        if (key.equals("@context") && a instanceof ObjectNode context && b instanceof ObjectNode contextViaYaml)
          compareContext(contextSchema(template, at), x, y, context, contextViaYaml, here, out);
        else if ((a == null || isEmptyContent(a)) && (b == null || isEmptyContent(b)))
          out.add(new Difference(pointer(here), a, b, Optional.of(Family.INSTANCE_COMPLETION)));
        else if (key.equals("@id") && isAbsentOrNull(b) && isElementInstance(x) && holdsNothing(x) && holdsNothing(y))
          // An element holding nothing is dropped with its identifier, and completion re-adds it without one.
          out.add(new Difference(pointer(here), a, b, Optional.of(Family.INSTANCE_COMPLETION)));
        else if (isNameList(a) && b instanceof ArrayNode && StreamSupport.stream(b.spliterator(), false).allMatch(JsonNode::isTextual))
          compareAttributeNames(x, a, b, here, out);
        else
          walkInstance(template, a, b, here, out);
      }
      return;
    }
    if (direct instanceof ArrayNode x && viaYaml instanceof ArrayNode y) {
      List<Integer> empties = emptyAt(x), emptiesViaYaml = emptyAt(y);
      if (!empties.equals(emptiesViaYaml) || empties.stream().anyMatch(i -> !Objects.equals(x.get(i), y.get(i))))
        out.add(new Difference(pointer(at), x, y, Optional.of(Family.INSTANCE_COMPLETION)));
      List<JsonNode> kept = filled(x), keptViaYaml = filled(y);
      if (kept.size() != keptViaYaml.size()) {
        out.add(new Difference(pointer(at), x, y, Optional.empty()));
        return;
      }
      for (int i = 0; i < kept.size(); i++)
        walkInstance(template, kept.get(i), keptViaYaml.get(i), append(at, String.valueOf(i)), out);
      return;
    }
    out.add(new Difference(pointer(at), direct, viaYaml, valueFamily(direct, viaYaml)));
  }

  // A child's property IRI is the template's on the YAML path, so a changed one is completion only where the
  // YAML side holds the IRI the template declares for that child, or holds none where the template does not
  // require one, as for an attribute-value group's optional mapping. An attribute's is the instance's own,
  // which the YAML form carries even for an unanswered attribute.
  // Any other @context entry has to survive too.
  private static void compareContext(ObjectNode contextSchema, ObjectNode container, ObjectNode containerViaYaml,
    ObjectNode context, ObjectNode contextViaYaml, List<String> at, List<Difference> out)
  {
    Set<String> attributes = new HashSet<>(attributeNames(container));
    attributes.addAll(attributeNames(containerViaYaml));
    for (String key : keys(context, contextViaYaml)) {
      JsonNode a = context.get(key), b = contextViaYaml.get(key);
      if (Objects.equals(a, b)) continue;
      boolean completion = !attributes.contains(key)
        && (container.has(key) || containerViaYaml.has(key)) && (a == null || a.isTextual())
          && (b == null ? !texts(contextSchema.path("required")).contains(key)
            : b.equals(contextSchema.path("properties").path(key).path("enum").path(0)));
      out.add(new Difference(pointer(append(at, key)), a, b, completion ? Optional.of(Family.INSTANCE_COMPLETION) : Optional.empty()));
    }
  }

  // The schema the template declares for the @context of the container at {@code at}, whose properties hold
  // the children's IRIs. An array index names an occurrence, which shares its schema with the others.
  private static ObjectNode contextSchema(JsonNode template, List<String> at)
  {
    JsonNode schema = template;
    for (String key : at) {
      if (key.chars().allMatch(Character::isDigit)) continue;
      schema = schema.path("properties").path(key);
      if (schema.has("items")) schema = schema.get("items");
    }
    JsonNode context = schema.path("properties").path("@context");
    return context instanceof ObjectNode object ? object : new ObjectMapper().createObjectNode();
  }

  // The attributes a container holds: every name its attribute-value fields list.
  private static Set<String> attributeNames(ObjectNode container)
  {
    Set<String> attributes = new HashSet<>();
    for (String key : names(container))
      if (!key.startsWith("@") && isNameList(container.get(key))) attributes.addAll(texts(container.get(key)));
    return attributes;
  }

  // An attribute-value field lists the names of its attributes. Only unmapped empty values can be omitted.
  private static void compareAttributeNames(ObjectNode container, JsonNode names, JsonNode namesViaYaml, List<String> at,
    List<Difference> out)
  {
    List<String> listed = texts(names), listedViaYaml = texts(namesViaYaml);
    List<String> dropped = listed.stream().filter(Predicate.not(listedViaYaml::contains)).toList();
    boolean onlyEmptiesDropped = dropped.stream().allMatch(name -> isEmptyContent(container.get(name))
      && !container.path("@context").has(name))
      && listed.stream().filter(Predicate.not(dropped::contains)).toList().equals(listedViaYaml);
    out.add(new Difference(pointer(at), names, namesViaYaml,
      onlyEmptiesDropped ? Optional.of(Family.INSTANCE_COMPLETION) : Optional.empty()));
  }

  private static List<Integer> emptyAt(ArrayNode values)
  {
    return IntStream.range(0, values.size()).filter(i -> isEmptyContent(values.get(i))).boxed().toList();
  }

  private static List<JsonNode> filled(ArrayNode values)
  {
    return StreamSupport.stream(values.spliterator(), false).filter(Predicate.not(YamlTripComparison::isEmptyContent)).toList();
  }

  private static boolean isNameList(JsonNode node)
  {
    return node instanceof ArrayNode array && !array.isEmpty()
      && StreamSupport.stream(array.spliterator(), false).allMatch(JsonNode::isTextual);
  }

  private static boolean isText(JsonNode node) { return node != null && node.isTextual(); }

  private static boolean isNumber(JsonNode node) { return node != null && node.isNumber(); }

  private static boolean isAbsentOrNull(JsonNode node) { return node == null || node.isNull(); }

  private static List<String> texts(JsonNode array)
  {
    return StreamSupport.stream(array.spliterator(), false).map(JsonNode::asText).toList();
  }

  private static List<String> names(ObjectNode object)
  {
    List<String> names = new ArrayList<>();
    object.fieldNames().forEachRemaining(names::add);
    return names;
  }

  private static Set<String> keys(ObjectNode a, ObjectNode b)
  {
    Set<String> keys = new LinkedHashSet<>(names(a));
    keys.addAll(names(b));
    return keys;
  }

  private static List<String> append(List<String> at, String key)
  {
    List<String> here = new ArrayList<>(at);
    here.add(key);
    return here;
  }

  private static boolean endsWith(List<String> at, String... tail)
  {
    if (at.size() < tail.length) return false;
    for (int i = 0; i < tail.length; i++)
      if (!tail[i].equals("*") && !tail[i].equals(at.get(at.size() - tail.length + i))) return false;
    return true;
  }

  private static String pointer(List<String> at)
  {
    StringBuilder pointer = new StringBuilder();
    for (String segment : at) pointer.append('/').append(segment.replace("~", "~0").replace("/", "~1"));
    return pointer.toString();
  }
}
