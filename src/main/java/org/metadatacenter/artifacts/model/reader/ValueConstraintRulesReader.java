package org.metadatacenter.artifacts.model.reader;

import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdDatatype;
import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintException;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFailure;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.AtomicCodedOperand;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedOperand;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedRules;
import org.metadatacenter.artifacts.model.yaml.YamlConstants;
import org.metadatacenter.model.ModelNodeNames;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Reads standalone rules at the top level of YAML or inside JSON {@code _valueConstraints}.
 * Defaults and requiredness belong to the field. Each datatype permits only its own rule keys.
 *
 * <p>Both {@code values} and {@code exclude} accept individual terms, ontologies, branches,
 * exact constraint references and intersections. The field reader handles the first three
 * in the requested format. A vocabulary pin is {@code vocabulary.version} in YAML and {@code version}
 * in JSON. References use {@code version} in both. An ontology entry cannot have per-source
 * {@code exclusions} because a standalone constraint uses {@code exclude}.
 *
 * <p>A bound field's composed snapshot holds the same operands, read by {@link #readSnapshot}, except that each
 * reference also carries the referenced rules under {@code resolved}. A definition refuses that key.
 */
final class ValueConstraintRulesReader
{
  static final Set<String> STRING_KEYS = Set.of("minLength", "maxLength", "regex");
  static final Set<String> NUMERIC_KEYS = Set.of("unit", "minValue", "maxValue", "decimalPlaces");
  static final Set<String> CODED_KEYS = Set.of("values", "exclude", "includeInactive");
  static final Set<String> TEMPORAL_KEYS = Set.of("granularity", "timezoneEnabled");
  static final Set<String> DURATION_KEYS = Set.of("minValue", "maxValue", "coarsestGranularity", "finestGranularity");
  /** Every rule key of any family, with the datatype. A bound field states none of these. */
  static final Set<String> RULE_KEYS = Set.of(ValueConstraintModel.DATATYPE, "minLength", "maxLength", "regex",
    "unit", "minValue", "maxValue", "decimalPlaces", "values", "exclude", "coarsestGranularity", "finestGranularity",
    "includeInactive");
  /** Keys that describe a field's use of a value constraint, never the value constraint itself. */
  static final Set<String> FIELD_LOCAL_KEYS = Set.of("requiredValue", "recommendedValue", "multipleChoice",
    "defaultValue", "default", "required", "recommended", "multiple", "isMultiple", "minItems", "maxItems", "hidden",
    "_ui", "children", "configuration", "continuePreviousLine", "literals",
    "properties", "constraint", "_valueConstraintRef", "numberType", "unitOfMeasure", "decimalPlace", "ontologies",
    "classes", "branches", "valueSets", "booleanType", "durationType", "temporalType", "inputTimeFormat", "temporalGranularity");
  private static final String VALUES = ModelNodeNames.VALUE_CONSTRAINTS_VALUES;
  private static final String EXCLUDE = ModelNodeNames.VALUE_CONSTRAINTS_EXCLUDE;
  private static final String INCLUDE_INACTIVE = ModelNodeNames.VALUE_CONSTRAINTS_INCLUDE_INACTIVE;
  private static final String OF = ModelNodeNames.VALUE_CONSTRAINTS_OF;
  private static final String RESOLVED = ModelNodeNames.VALUE_CONSTRAINTS_RESOLVED;
  private static final String REFERENCE = ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_REFERENCE;
  private static final String INTERSECTION = ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_INTERSECTION;
  private static final String ONTOLOGY = ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_ONTOLOGY;
  private static final String EXCLUSIONS = ModelNodeNames.VALUE_CONSTRAINTS_EXCLUSIONS;
  private static final Set<String> YAML_OPERAND_TYPES =
    Set.of(ONTOLOGY, YamlConstants.TERM, YamlConstants.BRANCH, REFERENCE, INTERSECTION);
  private static final String OPERAND_TYPES = "ontology, class, branch, reference or intersection";

  /** Where coded rules are read: a standalone definition states them, a bound field's snapshot copies them. */
  enum Mode
  {
    YAML, JSON, SNAPSHOT;

    /** The reason a malformed rule is refused: an invalid rule in a definition, a malformed snapshot in a field. */
    ValueConstraintFailure invalid()
    {
      return this != SNAPSHOT ? ValueConstraintFailure.INVALID_RULE : ValueConstraintFailure.MALFORMED_SNAPSHOT;
    }
  }

  /** The one string a coded entry's version may be. It means the latest version, as an absent version does. */
  private static final String LATEST_VERSION = "latest";

  /** The position of a coded entry in the field that {@link #readCodedEntry} builds to read it. */
  private static final String SYNTHETIC_ENTRY = "/" + VALUES + "/0";

  private ValueConstraintRulesReader() {}

  /**
   * The rules the mapping states.
   *
   * @param rules    the datatype and rule keys, with no envelope key
   * @param basePath the JSON Pointer of the mapping, ending in {@code /}
   */
  static ValueConstraintRules read(Map<String, Object> rules, String basePath)
  {
    return read(rules, basePath, Mode.JSON);
  }

  static ValueConstraintRules read(Map<String, Object> rules, String basePath, Mode mode)
  {
    for (Map.Entry<String, Object> entry : rules.entrySet()) {
      classifyKey(entry.getKey(), basePath);
      if (entry.getValue() == null)
        throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
          "a rule key states a value; omit the key instead", entry.getKey(), basePath);
    }

    Object rawDatatype = rules.get(ValueConstraintModel.DATATYPE);
    if (rawDatatype == null)
      throw new ValueConstraintParseException(ValueConstraintFailure.MISSING_DATATYPE,
        "a value constraint states exactly one datatype", ValueConstraintModel.DATATYPE, basePath);
    if (!(rawDatatype instanceof String datatype))
      throw new ValueConstraintParseException(ValueConstraintFailure.UNSUPPORTED_DATATYPE,
        "a datatype is a string", ValueConstraintModel.DATATYPE, basePath);

    try {
      if (datatype.equals(ValueConstraintModel.STRING_DATATYPE)) {
        requireFamily(rules, STRING_KEYS, datatype, basePath);
        return new ValueConstraintRules.StringRules(readInteger(rules, "minLength", basePath),
          readInteger(rules, "maxLength", basePath), readString(rules, "regex", basePath));
      }
      Optional<XsdNumericDatatype> numberType = numericDatatype(datatype);
      if (numberType.isPresent()) {
        requireFamily(rules, NUMERIC_KEYS, datatype, basePath);
        return new ValueConstraintRules.NumericRules(numberType.get(), readString(rules, "unit", basePath),
          readNumber(rules, "minValue", basePath), readNumber(rules, "maxValue", basePath),
          readInteger(rules, "decimalPlaces", basePath));
      }
      if (datatype.equals(ValueConstraintModel.IRI_DATATYPE)) {
        requireFamily(rules, CODED_KEYS, datatype, basePath);
        return readCoded(rules, basePath, mode);
      }
      if (mode == Mode.YAML ? XsdDatatype.BOOLEAN.getText().equals(datatype) : isBoolean(datatype)) {
        requireFamily(rules, Set.of(), datatype, basePath);
        return new ValueConstraintRules.BooleanRules();
      }
      if (mode == Mode.YAML ? XsdDatatype.DURATION.getText().equals(datatype) : isDuration(datatype)) {
        requireFamily(rules, DURATION_KEYS, datatype, basePath);
        return duration(rules, basePath, mode);
      }
      Optional<XsdTemporalDatatype> temporalType = temporalDatatype(datatype);
      if (temporalType.isPresent()) {
        requireFamily(rules, TEMPORAL_KEYS, datatype, basePath);
        Object zone = rules.get("timezoneEnabled");
        if (zone != null && !(zone instanceof Boolean))
          throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
            "Expected a Boolean", "timezoneEnabled", basePath);
        return new ValueConstraintRules.TemporalRules(temporalType.get(), precision(rules, "granularity", basePath, mode),
          Optional.ofNullable((Boolean)zone));
      }
    } catch (ValueConstraintException e) {
      throw relocate(e, basePath);
    }
    throw new ValueConstraintParseException(ValueConstraintFailure.UNSUPPORTED_DATATYPE,
      "unsupported datatype \"" + datatype + "\"; should be " + ValueConstraintModel.STRING_DATATYPE + ", "
        + ValueConstraintModel.IRI_DATATYPE + ", xsd:boolean, xsd:duration, a numeric datatype or a temporal datatype",
      ValueConstraintModel.DATATYPE, basePath);
  }

  /**
   * The temporal datatype spelled exactly as the temporal field's vocabulary spells it.
   */
  static Optional<XsdTemporalDatatype> temporalDatatype(String datatype)
  {
    for (XsdTemporalDatatype candidate : XsdTemporalDatatype.values())
      if (candidate.getText().equals(datatype))
        return Optional.of(candidate);
    return Optional.empty();
  }

  /** Refuses a key that no definition may state, before any rule is read. */
  private static void classifyKey(String key, String basePath)
  {
    if (FIELD_LOCAL_KEYS.contains(key))
      throw new ValueConstraintParseException(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY,
        "\"" + key + "\" describes a field's use of a value constraint and belongs on the field", key, basePath);
    if (!RULE_KEYS.contains(key) && !TEMPORAL_KEYS.contains(key))
      throw new ValueConstraintParseException(ValueConstraintFailure.UNKNOWN_KEY,
        "Unknown key \"" + key + "\"; it is not part of a value constraint", key, basePath);
  }

  private static void requireFamily(Map<String, Object> rules, Set<String> family, String datatype, String basePath)
  {
    for (String key : rules.keySet())
      if (!key.equals(ValueConstraintModel.DATATYPE) && !family.contains(key))
        throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
          "\"" + key + "\" is not a rule of datatype " + datatype, key, basePath);
  }

  /** The numeric datatype spelled exactly as the numeric field's vocabulary spells it. */
  static Optional<XsdNumericDatatype> numericDatatype(String datatype)
  {
    for (XsdNumericDatatype candidate : XsdNumericDatatype.values())
      if (candidate.getText().equals(datatype))
        return Optional.of(candidate);
    return Optional.empty();
  }

  private static Optional<Integer> readInteger(Map<String, Object> rules, String key, String basePath)
  {
    Object raw = rules.get(key);
    if (raw == null)
      return Optional.empty();
    BigInteger value = null;
    if (raw instanceof Integer || raw instanceof Long || raw instanceof Short || raw instanceof Byte)
      value = BigInteger.valueOf(((Number)raw).longValue());
    else if (raw instanceof BigInteger big)
      value = big;
    if (value == null || value.bitLength() > 31)
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, "\"" + key + "\" is an integer",
        key, basePath);
    if (value.signum() < 0)
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
        "\"" + key + "\" must not be negative", key, basePath);
    return Optional.of(value.intValue());
  }

  private static Optional<Number> readNumber(Map<String, Object> rules, String key, String basePath)
  {
    Object raw = rules.get(key);
    if (raw == null)
      return Optional.empty();
    if (!(raw instanceof Number number))
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, "\"" + key + "\" is a number",
        key, basePath);
    if ((number instanceof Double d && (d.isNaN() || d.isInfinite()))
      || (number instanceof Float f && (f.isNaN() || f.isInfinite())))
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, "\"" + key + "\" is finite", key,
        basePath);
    if (number instanceof BigDecimal || number instanceof BigInteger || number instanceof Double
      || number instanceof Float)
      return Optional.of(number);
    return Optional.of(number.longValue() >= Integer.MIN_VALUE && number.longValue() <= Integer.MAX_VALUE
      ? (Number)number.intValue() : (Number)number.longValue());
  }

  /** Whether JSON states a Boolean datatype, by name or by full IRI. YAML definitions state the name alone. */
  static boolean isBoolean(String datatype)
  {
    return XsdDatatype.BOOLEAN.getText().equals(datatype) || XsdDatatype.BOOLEAN.toUri().toString().equals(datatype);
  }

  /** Whether JSON states a duration datatype, by name or by full IRI. YAML definitions state the name alone. */
  static boolean isDuration(String datatype)
  {
    return XsdDatatype.DURATION.getText().equals(datatype) || XsdDatatype.DURATION.toUri().toString().equals(datatype);
  }

  static ValueConstraintRules.DurationRules duration(Map<String, Object> rules, String path)
  {
    return duration(rules, path, Mode.JSON);
  }

  static ValueConstraintRules.DurationRules duration(Map<String, Object> rules, String path, Mode mode)
  {
    return new ValueConstraintRules.DurationRules(readString(rules, "minValue", path),
      readString(rules, "maxValue", path), precision(rules, "coarsestGranularity", path, mode),
      precision(rules, "finestGranularity", path, mode));
  }

  private static Optional<TemporalGranularity> precision(Map<String, Object> rules, String key, String path, Mode mode)
  {
    return readString(rules, key, path).map(value -> {
      for (TemporalGranularity unit : TemporalGranularity.values())
        if ((mode == Mode.YAML ? YamlConstants.granularity(unit) : unit.getText()).equals(value)) return unit;
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, "Invalid granularity", key, path);
    });
  }

  private static Optional<String> readString(Map<String, Object> rules, String key, String basePath)
  {
    Object raw = rules.get(key);
    if (raw == null)
      return Optional.empty();
    if (!(raw instanceof String text) || text.isEmpty())
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
        "\"" + key + "\" is a nonempty string", key, basePath);
    return Optional.of(text);
  }

  /**
   * A bound controlled-term field's composed snapshot: its operands and whether it admits inactive terms. Each
   * reference carries the referenced rules under {@code resolved}, so the snapshot is self-contained.
   *
   * @param snapshot the snapshot's {@code values}, {@code exclude} and {@code includeInactive}, and no other key
   * @param basePath the JSON Pointer of the field's value constraints, ending in {@code /}
   */
  static CodedRules readSnapshot(Map<String, Object> snapshot, String basePath)
  {
    try {
      return readCoded(snapshot, basePath, Mode.SNAPSHOT);
    } catch (ValueConstraintException e) {
      throw relocate(e, basePath);
    }
  }

  /** The coded rule stated by {@code values}, an optional {@code exclude} and an optional {@code includeInactive}. */
  private static CodedRules readCoded(Map<?, ?> rules, String basePath, Mode mode)
  {
    Object includeInactive = rules.get(INCLUDE_INACTIVE);
    if (includeInactive != null && !(includeInactive instanceof Boolean))
      throw new ValueConstraintParseException(mode.invalid(),
        "\"" + INCLUDE_INACTIVE + "\" is a Boolean", INCLUDE_INACTIVE, basePath);
    List<CodedOperand> values = readCodedOperands(rules.get(VALUES), VALUES, basePath, mode);
    List<CodedOperand> exclude = rules.containsKey(EXCLUDE)
      ? readCodedOperands(rules.get(EXCLUDE), EXCLUDE, basePath, mode) : List.of();
    return new CodedRules(values, exclude, Boolean.TRUE.equals(includeInactive));
  }

  private static List<CodedOperand> readCodedOperands(@Nullable Object raw, String key, String basePath, Mode mode)
  {
    String nonEmpty = key.equals(VALUES) ? "a coded value constraint needs at least one entry"
      : "\"" + EXCLUDE + "\" lists at least one operand; omit it to exclude nothing";
    if (raw == null)
      throw new ValueConstraintParseException(mode.invalid(), nonEmpty, key, basePath);
    if (!(raw instanceof List<?> entries))
      throw new ValueConstraintParseException(mode.invalid(), "\"" + key + "\" is a list", key, basePath);
    if (entries.isEmpty())
      throw new ValueConstraintParseException(mode.invalid(), nonEmpty, key, basePath);

    List<CodedOperand> operands = new ArrayList<>();
    for (int i = 0; i < entries.size(); i++)
      operands.add(readCodedEntry(entries.get(i), basePath + key + "/" + i, mode, false));
    if (mode == Mode.YAML)
      YamlArtifactReader.firstRepeat(entries).ifPresent(i -> {
        throw new ValueConstraintParseException(mode.invalid(), "this entry repeats an earlier one", "",
          basePath + key + "/" + i);
      });
    return operands;
  }

  @SuppressWarnings("unchecked")
  private static CodedOperand readCodedEntry(Object rawEntry, String entryPath, Mode mode, boolean inIntersection)
  {
    if (!(rawEntry instanceof Map<?, ?> entry))
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, "a coded entry is a mapping", "",
        entryPath);
    String allowed = mode == Mode.YAML ? "ontology, term, branch, reference or intersection" : OPERAND_TYPES;
    Object type = entry.get("type");
    if (type == null)
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
        "a coded entry states its type: " + allowed, "type", entryPath);
    if (!(type instanceof String typeName) || !(mode == Mode.YAML
      ? YAML_OPERAND_TYPES.contains(typeName) : ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_TYPES.contains(typeName)))
      throw new ValueConstraintParseException(ValueConstraintFailure.UNSUPPORTED_OPERATOR,
        "unsupported coded entry type \"" + type + "\"; should be " + allowed, "type", entryPath);
    if (typeName.equals(INTERSECTION)) {
      if (inIntersection)
        throw new ValueConstraintParseException(ValueConstraintFailure.UNSUPPORTED_OPERATOR,
          "an intersection cannot contain another intersection", "type",
          entryPath);
      return readIntersection(entry, entryPath, mode);
    }
    if (typeName.equals(REFERENCE))
      return readReference(entry, entryPath, mode);
    if (typeName.equals(ONTOLOGY) && entry.containsKey(EXCLUSIONS))
      throw new ValueConstraintParseException(mode != Mode.SNAPSHOT ? ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY
        : ValueConstraintFailure.MALFORMED_SNAPSHOT,
        "a coded rule removes terms with \"" + EXCLUDE + "\"; per-source exclusions belong to an inline field",
        EXCLUSIONS, entryPath);
    if (entry.get("termMaxDepth") instanceof Number depth && depth.longValue() < 0)
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
        "a branch depth must be zero, for unrestricted, or greater", "termMaxDepth", entryPath);
    // Only an absent version or the literal "latest" may select the current release.
    String versionKey = "version";
    Map<?, ?> binding = mode != Mode.YAML ? entry :
      entry.get(YamlConstants.VOCABULARY) instanceof Map<?, ?> vocabulary ? vocabulary : Map.of();
    Object version = binding.get(versionKey);
    if (binding.containsKey(versionKey) && !(version instanceof Map<?, ?>) && !LATEST_VERSION.equals(version))
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
        "a coded entry's version is a mapping that pins it or the string \"" + LATEST_VERSION
          + "\"; omit it for the latest version", versionKey, mode == Mode.YAML ? entryPath + "/vocabulary" : entryPath);

    LinkedHashMap<String, Object> synthetic = new LinkedHashMap<>();
    synthetic.put("type", "controlled-term-field");
    synthetic.put("name", "Value constraint entry");
    synthetic.put("values", List.of(rawEntry));
    FieldSchemaArtifact field;
    try {
      field = new YamlArtifactReader(true, mode).readFieldSchemaArtifact(synthetic);
    } catch (ArtifactParseException e) {
      // The entry is the first of the field's values, so its own positions follow that prefix. A refusal of the
      // entry itself has the entry's index for its key.
      boolean within = e.getPath().startsWith(SYNTHETIC_ENTRY);
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, e.getParseErrorMessage(),
        within ? e.getFieldKey() : "", entryPath + (within ? e.getPath().substring(SYNTHETIC_ENTRY.length()) : ""));
    } catch (IllegalArgumentException | IllegalStateException e) {
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, String.valueOf(e.getMessage()), "",
        entryPath);
    }
    if (!(field instanceof ControlledTermField controlled)
      || !(controlled.valueConstraints().orElse(null) instanceof ControlledTermValueConstraints constraints))
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, "unreadable coded entry", "",
        entryPath);
    if (!constraints.ontologies().isEmpty())
      return new CodedOperand.OntologyOperand(constraints.ontologies().get(0));
    if (!constraints.classes().isEmpty())
      return new CodedOperand.ClassOperand(constraints.classes().get(0));
    if (!constraints.branches().isEmpty())
      return new CodedOperand.BranchOperand(constraints.branches().get(0));
    throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, "unreadable coded entry", "",
      entryPath);
  }

  /** An intersection: its type and at least two atomic operands under {@code of}, and nothing else. */
  private static CodedOperand readIntersection(Map<?, ?> entry, String entryPath, Mode mode)
  {
    for (Object key : entry.keySet())
      if (!"type".equals(key) && !OF.equals(key))
        throw new ValueConstraintParseException(mode.invalid(),
          "an intersection states only its type and \"" + OF + "\"", String.valueOf(key), entryPath);
    Object raw = entry.get(OF);
    if (!(raw instanceof List<?> operands))
      throw new ValueConstraintParseException(mode.invalid(),
        "an intersection lists its operands under \"" + OF + "\"", OF, entryPath);
    if (operands.size() < 2)
      throw new ValueConstraintParseException(mode.invalid(), "an intersection lists at least two operands", OF,
        entryPath);
    List<AtomicCodedOperand> atoms = new ArrayList<>(operands.size());
    for (int j = 0; j < operands.size(); j++)
      atoms.add((AtomicCodedOperand)readCodedEntry(operands.get(j), entryPath + "/" + OF + "/" + j, mode, true));
    YamlArtifactReader.firstRepeat(operands).ifPresent(j -> {
      throw new ValueConstraintParseException(mode.invalid(), "this entry repeats an earlier one", "",
        entryPath + "/" + OF + "/" + j);
    });
    return new CodedOperand.IntersectionOperand(atoms);
  }

  /**
   * A reference: its type and the exact {@code id} and {@code version} of a published value constraint. In a
   * snapshot it also carries the referenced rules under {@code resolved}, which a definition refuses.
   */
  private static CodedOperand readReference(Map<?, ?> entry, String entryPath, Mode mode)
  {
    for (Object key : entry.keySet()) {
      if ("type".equals(key) || ValueConstraintModel.REFERENCE_ID.equals(key)
        || ValueConstraintModel.REFERENCE_VERSION.equals(key) || mode == Mode.SNAPSHOT && RESOLVED.equals(key))
        continue;
      if (RESOLVED.equals(key))
        throw new ValueConstraintParseException(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY,
          "a definition states a reference by its id and version; only a bound field's snapshot carries the "
            + "referenced rules", RESOLVED, entryPath);
      throw new ValueConstraintParseException(mode.invalid(),
        "a reference states only its type, id and version", String.valueOf(key), entryPath);
    }
    ValueConstraintReference reference = ValueConstraintBindingReader.reference(
      entry.get(ValueConstraintModel.REFERENCE_ID), entry.get(ValueConstraintModel.REFERENCE_VERSION), entryPath,
      "a reference");
    if (mode != Mode.SNAPSHOT)
      return new CodedOperand.ReferenceOperand(reference);
    if (!(entry.get(RESOLVED) instanceof Map<?, ?> resolved))
      throw new ValueConstraintParseException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
        "a snapshot's reference carries the referenced rules under \"" + RESOLVED + "\"", RESOLVED, entryPath);
    String resolvedPath = entryPath + "/" + RESOLVED + "/";
    for (Object key : resolved.keySet())
      if (!VALUES.equals(key) && !EXCLUDE.equals(key) && !INCLUDE_INACTIVE.equals(key))
        throw new ValueConstraintParseException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
          "resolved rules state only values, exclude and includeInactive", String.valueOf(key), resolvedPath);
    // A snapshot states every referenced revision's includeInactive, false included, so that it reads alone.
    if (!(resolved.get(INCLUDE_INACTIVE) instanceof Boolean))
      throw new ValueConstraintParseException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
        "resolved rules state \"" + INCLUDE_INACTIVE + "\" as a Boolean", INCLUDE_INACTIVE, resolvedPath);
    return new CodedOperand.ReferenceOperand(reference, Optional.of(readCoded(resolved, resolvedPath, mode)));
  }

  /** A model refusal moved under the mapping's path, with its reason kept. */
  private static ValueConstraintParseException relocate(ValueConstraintException e, String basePath)
  {
    String path = e.path();
    String key = path.startsWith("/") ? path.substring(1) : path;
    int slash = key.lastIndexOf('/');
    String container = slash < 0 ? basePath : basePath + key.substring(0, slash);
    String fieldKey = slash < 0 ? key : key.substring(slash + 1);
    return new ValueConstraintParseException(e.failure(), e.detail(), fieldKey, container);
  }
}
