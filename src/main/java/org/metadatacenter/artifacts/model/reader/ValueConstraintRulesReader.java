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
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedOperand;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Reads the rules of a standalone value constraint from the mapping both wire forms share: the YAML document's rule
 * keys, or the JSON document's {@code _valueConstraints} object.
 *
 * <p>The mapping holds {@code datatype} and the rule keys of that datatype's family. A key that belongs to a field,
 * such as a default or a requiredness flag, is refused, as is a rule key of another family. A coded entry is read
 * by the controlled-term field reader, so a definition accepts the entries an inline field accepts, with one
 * exception. An entry's {@code version} is absent, the string {@code latest} or a mapping that pins the entry. The
 * field reader takes any other value to mean the latest version, but a definition refuses it.
 */
final class ValueConstraintRulesReader
{
  static final Set<String> STRING_KEYS = Set.of("minLength", "maxLength", "regex");
  static final Set<String> NUMERIC_KEYS = Set.of("unit", "minValue", "maxValue", "decimalPlaces");
  static final Set<String> CODED_KEYS = Set.of("values", "includeInactive");
  static final Set<String> TEMPORAL_KEYS = Set.of("granularity", "timezoneEnabled");
  static final Set<String> DURATION_KEYS = Set.of("minValue", "maxValue", "coarsestGranularity", "finestGranularity");
  /** Every rule key of any family, with the datatype. A bound field states none of these. */
  static final Set<String> RULE_KEYS = Set.of(ValueConstraintModel.DATATYPE, "minLength", "maxLength", "regex",
    "unit", "minValue", "maxValue", "decimalPlaces", "values", "exclude", "actions", "coarsestGranularity", "finestGranularity",
    "includeInactive");
  /** Keys that describe a field's use of a value constraint, never the value constraint itself. */
  static final Set<String> FIELD_LOCAL_KEYS = Set.of("requiredValue", "recommendedValue", "multipleChoice",
    "defaultValue", "default", "required", "recommended", "multiple", "isMultiple", "minItems", "maxItems", "hidden",
    "_ui", "ui", "children", "configuration", "valueRecommendation", "continuePreviousLine", "actions", "literals",
    "properties", "constraint", "_valueConstraintRef", "numberType", "unitOfMeasure", "decimalPlace", "ontologies",
    "classes", "branches", "valueSets", "booleanType", "durationType", "temporalType", "inputTimeFormat", "inputTimeZone", "temporalGranularity");
  /** Experimental spellings of the binding that the grammar does not accept. */
  static final Set<String> REJECTED_ALIASES = Set.of("value-domain", "valueDomain", "constraintIri", "constraintId");
  /** Coded entry kinds a later increment may add. Each is refused rather than read as something else. */
  private static final Set<String> CODED_ENTRY_TYPES = Set.of("ontology", "class", "branch");
  /** The one string a coded entry's version may be. It means the latest version, as an absent version does. */
  private static final String LATEST_VERSION = "latest";

  private ValueConstraintRulesReader() {}

  /**
   * The rules the mapping states.
   *
   * @param rules    the datatype and rule keys, with no envelope key
   * @param basePath the JSON Pointer of the mapping, ending in {@code /}
   */
  static ValueConstraintRules read(Map<String, Object> rules, String basePath)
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
        Object includeInactive = rules.get("includeInactive");
        if (includeInactive != null && !(includeInactive instanceof Boolean))
          throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
            "\"includeInactive\" is a Boolean", "includeInactive", basePath);
        return new ValueConstraintRules.CodedRules(readCodedEntries(rules.get("values"), basePath),
          Boolean.TRUE.equals(includeInactive));
      }
      if (isBoolean(datatype)) {
        requireFamily(rules, Set.of(), datatype, basePath);
        return new ValueConstraintRules.BooleanRules();
      }
      if (isDuration(datatype)) {
        requireFamily(rules, DURATION_KEYS, datatype, basePath);
        return duration(rules, basePath);
      }
      Optional<XsdTemporalDatatype> temporalType = temporalDatatype(datatype);
      if (temporalType.isPresent()) {
        requireFamily(rules, TEMPORAL_KEYS, datatype, basePath);
        Object zone = rules.get("timezoneEnabled");
        if (zone != null && !(zone instanceof Boolean))
          throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
            "Expected a Boolean", "timezoneEnabled", basePath);
        return new ValueConstraintRules.TemporalRules(temporalType.get(), precision(rules, "granularity", basePath),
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
   * The temporal datatype spelled exactly as the temporal field's vocabulary spells it. Unlike an inline field's
   * temporal type, a definition's datatype matches case.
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
    if (key.equals("exclude"))
      throw new ValueConstraintParseException(ValueConstraintFailure.UNSUPPORTED_OPERATOR,
        "exclusion is not supported", key, basePath);
    if (REJECTED_ALIASES.contains(key))
      throw new ValueConstraintParseException(ValueConstraintFailure.REJECTED_ALIAS,
        "\"" + key + "\" is not part of the value-constraint grammar", key, basePath);
    if (FIELD_LOCAL_KEYS.contains(key))
      throw new ValueConstraintParseException(ValueConstraintFailure.FORBIDDEN_DEFINITION_KEY,
        "\"" + key + "\" describes a field's use of a value constraint and belongs on the field", key, basePath);
    if (!RULE_KEYS.contains(key) && !TEMPORAL_KEYS.contains(key))
      throw new ValueConstraintParseException(ValueConstraintFailure.UNKNOWN_KEY,
        "unknown key; it is not part of a value constraint", key, basePath);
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

  static boolean isBoolean(String datatype)
  {
    return XsdDatatype.BOOLEAN.getText().equals(datatype) || XsdDatatype.BOOLEAN.toUri().toString().equals(datatype);
  }

  static boolean isDuration(String datatype)
  {
    return XsdDatatype.DURATION.getText().equals(datatype) || XsdDatatype.DURATION.toUri().toString().equals(datatype);
  }

  static ValueConstraintRules.DurationRules duration(Map<String, Object> rules, String path)
  {
    return new ValueConstraintRules.DurationRules(readString(rules, "minValue", path),
      readString(rules, "maxValue", path), precision(rules, "coarsestGranularity", path),
      precision(rules, "finestGranularity", path));
  }

  private static Optional<TemporalGranularity> precision(Map<String, Object> rules, String key, String path)
  {
    return readString(rules, key, path).map(value -> {
      for (TemporalGranularity unit : TemporalGranularity.values())
        if (unit.getText().equals(value)) return unit;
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

  private static List<CodedOperand> readCodedEntries(@Nullable Object rawValues, String basePath)
  {
    if (rawValues == null)
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
        "a coded value constraint needs at least one entry", "values", basePath);
    if (!(rawValues instanceof List<?> values))
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, "\"values\" is a list", "values",
        basePath);
    if (values.isEmpty())
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
        "a coded value constraint needs at least one entry", "values", basePath);

    List<CodedOperand> operands = new ArrayList<>();
    for (int i = 0; i < values.size(); i++)
      operands.add(readCodedEntry(values.get(i), basePath + "values/" + i));
    return operands;
  }

  @SuppressWarnings("unchecked")
  private static CodedOperand readCodedEntry(Object rawEntry, String entryPath)
  {
    if (!(rawEntry instanceof Map<?, ?> entry))
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, "a coded entry is a mapping", "",
        entryPath);
    Object type = entry.get("type");
    if (type == null)
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
        "a coded entry states its type: ontology, class or branch", "type", entryPath);
    if (!(type instanceof String typeName) || !CODED_ENTRY_TYPES.contains(typeName))
      throw new ValueConstraintParseException(ValueConstraintFailure.UNSUPPORTED_OPERATOR,
        "unsupported coded entry type \"" + type + "\"; should be ontology, class or branch", "type",
        entryPath);
    if (entry.get("termMaxDepth") instanceof Number depth && depth.longValue() < 0)
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
        "a branch depth must be zero, for unrestricted, or greater", "termMaxDepth", entryPath);
    // Only an absent version or the literal "latest" may select the current release.
    Object version = entry.get("version");
    if (entry.containsKey("version") && !(version instanceof Map<?, ?>) && !LATEST_VERSION.equals(version))
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE,
        "a coded entry's version is a mapping that pins it or the string \"" + LATEST_VERSION
          + "\"; omit it for the latest version", "version", entryPath);

    LinkedHashMap<String, Object> synthetic = new LinkedHashMap<>();
    synthetic.put("type", "controlled-term-field");
    synthetic.put("name", "Value constraint entry");
    synthetic.put("values", List.of(rawEntry));
    FieldSchemaArtifact field;
    try {
      field = new YamlArtifactReader(true).readFieldSchemaArtifact(synthetic);
    } catch (ArtifactParseException e) {
      String innerPath = e.getPath();
      String suffix = innerPath == null || innerPath.equals("/") ? "" : innerPath;
      throw new ValueConstraintParseException(ValueConstraintFailure.INVALID_RULE, e.getParseErrorMessage(),
        e.getFieldKey(), entryPath + suffix);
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
