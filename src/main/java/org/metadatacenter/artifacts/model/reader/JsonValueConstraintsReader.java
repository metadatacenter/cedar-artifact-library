package org.metadatacenter.artifacts.model.reader;

import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.BooleanDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.DurationDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.constraints.BooleanValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.DurationValueConstraints;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFailure;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedRules;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.TemporalRules;
import org.metadatacenter.model.validation.TextPolicy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.fields.ControlledTermDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.DefaultValue;
import org.metadatacenter.artifacts.model.core.fields.LinkDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.NumericDefaultValue;
import org.metadatacenter.model.validation.NumericPolicy;
import org.metadatacenter.artifacts.model.core.fields.TemporalDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.TextDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchOperator;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraintsAction;
import org.metadatacenter.artifacts.model.core.fields.constraints.LinkValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.LiteralValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.NumericValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.TemporalValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.TextValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueSetValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.core.fields.FieldInputType;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import static org.metadatacenter.artifacts.model.reader.JsonArtifactShapeChecks.*;
import static org.metadatacenter.artifacts.model.reader.JsonNodeReaders.*;
import static org.metadatacenter.artifacts.model.reader.JsonValueConstraintsReader.*;
import static org.metadatacenter.model.ModelNodeNames.*;

final class JsonValueConstraintsReader {
  private JsonValueConstraintsReader() {}

  static Optional<ValueConstraints> readValueConstraints(ObjectNode sourceNode, String path, String fieldKey,
                                                          FieldInputType fieldInputType, boolean isMultiInstance,
                                                          boolean isStandalone) {
    String vcPath = path + "/" + fieldKey;
    ObjectNode vcNode = readValueConstraintsNode(sourceNode, path, fieldKey);

    if (vcNode == null) {
      // No _valueConstraints in the JSON. Static and attribute-value fields carry none, so leave
      // them empty. For value-bearing fields, synthesize the type-appropriate empty constraints —
      // an empty node makes every read below yield its default — so a JSON-read field matches a
      // builder-built and a YAML-read one (which both always carry value constraints).
      if (fieldInputType.isStatic() || fieldInputType == FieldInputType.ATTRIBUTE_VALUE)
        return Optional.empty();
      vcNode = JsonNodeFactory.instance.objectNode();
    }

    {
      boolean requiredValue = readBoolean(vcNode, vcPath, VALUE_CONSTRAINTS_REQUIRED_VALUE, false);
      boolean recommendedValue = readBoolean(vcNode, vcPath, VALUE_CONSTRAINTS_RECOMMENDED_VALUE, false);
      // multipleChoice tells a multi-select list from a single-select one, so a list reads it
      // from the document. A list that does not state it is a multi-select when it repeats. A
      // checkbox is always multiple choice. No other field type has the setting: the writers
      // leave it out of their documents, historical files carry stray values, and the YAML
      // reader and the builders hold it false. Taking it from whether the field repeats made a
      // repeated text field read from JSON unequal to the same field built or read from YAML.
      // Standalone reads still honor the JSON value for backwards compatibility with consumers
      // that build constraints directly.
      boolean multipleChoice;
      if (fieldInputType == FieldInputType.LIST && vcNode.has(VALUE_CONSTRAINTS_MULTIPLE_CHOICE)) {
        multipleChoice = readBoolean(vcNode, vcPath, VALUE_CONSTRAINTS_MULTIPLE_CHOICE, false);
      } else if (isStandalone) {
        multipleChoice = readBoolean(vcNode, vcPath, VALUE_CONSTRAINTS_MULTIPLE_CHOICE, false);
      } else if (fieldInputType == FieldInputType.LIST) {
        multipleChoice = isMultiInstance;
      } else {
        multipleChoice = fieldInputType == FieldInputType.CHECKBOX;
      }
      if (fieldInputType.isBoolean()) {
        if (!vcNode.path(VALUE_CONSTRAINTS_REQUIRED_VALUE).isBoolean())
          throw new ArtifactParseException("Expected Boolean requiredValue", VALUE_CONSTRAINTS_REQUIRED_VALUE, vcPath);
        if (!ValueConstraintRulesReader.isBoolean(vcNode.path("booleanType").asText()))
          throw new ArtifactParseException("Expected xsd:boolean", "booleanType", vcPath);
        for (var keys = vcNode.fieldNames(); keys.hasNext();) {
          String key = keys.next();
          if (key.equals("booleanType")) continue;
          if (!List.of("requiredValue", "recommendedValue", "defaultValue").contains(key) || !vcNode.path(key).isBoolean())
            throw new ArtifactParseException("Invalid Boolean setting", key, vcPath);
        }
        for (String key : List.of("dateType", "inputTimeFormat", "inputTimeZone", "timezoneEnabled", "temporalGranularity", "granularity"))
          if (sourceNode.path("_ui").has(key))
            throw new ArtifactParseException("Boolean has no clock settings", key, path);
        return Optional.of(BooleanValueConstraints.create(new org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.BooleanRules(),
          vcNode.has("defaultValue") ? Optional.of(new BooleanDefaultValue(vcNode.path("defaultValue").booleanValue()))
            : Optional.empty(), requiredValue, recommendedValue, false));
      }
      if (vcNode.has("booleanType"))
        throw new ArtifactParseException("Expected Boolean field", "booleanType", vcPath);
      if (fieldInputType.isDuration()) {
        if (!ValueConstraintRulesReader.isDuration(vcNode.path("durationType").asText()))
          throw new ArtifactParseException("Expected xsd:duration", "durationType", vcPath);
        var values = new java.util.LinkedHashMap<String, Object>();
        for (var keys = vcNode.fieldNames(); keys.hasNext();) {
          String key = keys.next();
          if (List.of("durationType", "requiredValue", "recommendedValue").contains(key)) continue;
          if ((!ValueConstraintRulesReader.DURATION_KEYS.contains(key) && !key.equals("defaultValue"))
            || !vcNode.path(key).isTextual())
            throw new ArtifactParseException("Invalid duration setting", key, vcPath);
          values.put(key, vcNode.path(key).asText());
        }
        for (String key : List.of("dateType", "inputTimeFormat", "inputTimeZone", "timezoneEnabled", "temporalGranularity", "granularity"))
          if (sourceNode.path("_ui").has(key))
            throw new ArtifactParseException("Duration has no clock settings", key, path);
        return Optional.of(DurationValueConstraints.create(ValueConstraintRulesReader.duration(values, vcPath),
          Optional.ofNullable((String)values.get("defaultValue")).map(DurationDefaultValue::new),
          requiredValue, recommendedValue, multipleChoice));
      }
      for (String key : List.of("durationType", "coarsestGranularity", "finestGranularity"))
        if (vcNode.has(key)) throw new ArtifactParseException("Expected duration field", key, vcPath);
      Optional<XsdNumericDatatype> numberType = readNumberType(vcNode, vcPath, VALUE_CONSTRAINTS_NUMBER_TYPE);
      Optional<XsdTemporalDatatype> temporalType = readTemporalType(vcNode, vcPath, VALUE_CONSTRAINTS_TEMPORAL_TYPE);
      Optional<String> unitOfMeasure = readString(vcNode, vcPath, VALUE_CONSTRAINTS_UNIT_OF_MEASURE);
      Optional<Number> minValue = readNumber(vcNode, vcPath, VALUE_CONSTRAINTS_MIN_NUMBER_VALUE);
      Optional<Number> maxValue = readNumber(vcNode, vcPath, VALUE_CONSTRAINTS_MAX_NUMBER_VALUE);
      Optional<Integer> decimalPlaces = readInteger(vcNode, vcPath, VALUE_CONSTRAINTS_DECIMAL_PLACE);
      Optional<Integer> minLength = readInteger(vcNode, vcPath, VALUE_CONSTRAINTS_MIN_STRING_LENGTH);
      Optional<Integer> maxLength = readInteger(vcNode, vcPath, VALUE_CONSTRAINTS_MAX_STRING_LENGTH);
      Optional<String> regex = readString(vcNode, vcPath, VALUE_CONSTRAINTS_REGEX);
      List<OntologyValueConstraint> ontologies = readOntologyValueConstraints(vcNode, vcPath,
          VALUE_CONSTRAINTS_ONTOLOGIES);
      List<ValueSetValueConstraint> valueSets = readValueSetValueConstraints(vcNode, vcPath,
          VALUE_CONSTRAINTS_VALUE_SETS);
      List<ClassValueConstraint> classes = readClassValueConstraints(vcNode, vcPath, VALUE_CONSTRAINTS_CLASSES);
      List<BranchValueConstraint> branches = readBranchValueConstraints(vcNode, vcPath, VALUE_CONSTRAINTS_BRANCHES);
      List<LiteralValueConstraint> literals = readLiteralValueConstraints(vcNode, vcPath, VALUE_CONSTRAINTS_LITERALS);
      List<ControlledTermValueConstraintsAction> actions = readValueConstraintsActions(vcNode, vcPath,
          VALUE_CONSTRAINTS_ACTIONS);
      Optional<? extends DefaultValue> defaultValue =
          readDefaultValue(vcNode, vcPath, VALUE_CONSTRAINTS_DEFAULT_VALUE, fieldInputType);

      if (fieldInputType == FieldInputType.NUMERIC) {
        Optional<NumericDefaultValue> numericDefaultValue = defaultOfKind(defaultValue, NumericDefaultValue.class, vcPath);
        if (!numberType.isPresent()) {
          numberType = Optional.of(XsdNumericDatatype.DECIMAL); // Default to xsd:decimal if unspecifed
        }
        rejectIncludeInactive(vcNode, vcPath);
        return Optional.of(
            NumericValueConstraints.create(numberType.get(), minValue, maxValue, decimalPlaces, unitOfMeasure,
                numericDefaultValue, requiredValue, recommendedValue, multipleChoice));
      } else if (fieldInputType == FieldInputType.TEMPORAL) {
        rejectIncludeInactive(vcNode, vcPath);
        if (vcNode.has("granularity"))
          throw new ArtifactParseException("Expected temporalGranularity", "granularity", vcPath);
        if (vcNode.has("temporalGranularity") || vcNode.has("timezoneEnabled")) {
          var ui = JsonArtifactReader.effectiveTemporalUi(sourceNode, readChildNode(sourceNode, path, "_ui"), path);
          if (temporalType.isEmpty() || !ui.has("temporalGranularity"))
            throw new ArtifactParseException("Invalid temporal rules", "temporalType", vcPath);
          var rules = new TemporalRules(temporalType.get(),
            Optional.of(TemporalGranularity.fromString(ui.path("temporalGranularity").asText())),
            readOptionalBoolean(ui, vcPath, "timezoneEnabled"));
          return Optional.of(TemporalValueConstraints.create(rules,
            defaultOfKind(defaultValue, TemporalDefaultValue.class, vcPath), requiredValue, recommendedValue, multipleChoice));
        }
        Optional<TemporalDefaultValue> temporalDefaultValue =
            defaultOfKind(defaultValue, TemporalDefaultValue.class, vcPath);
        return Optional.of(
            TemporalValueConstraints.create(temporalType.orElse(XsdTemporalDatatype.DATETIME), temporalDefaultValue,
                requiredValue, recommendedValue, multipleChoice));

      } else if (fieldInputType.isIri()) {
        rejectIncludeInactive(vcNode, vcPath);
        Optional<LinkDefaultValue> linkDefaultValue = defaultOfKind(defaultValue, LinkDefaultValue.class, vcPath);
        return Optional.of(
            LinkValueConstraints.create(linkDefaultValue, requiredValue, recommendedValue, multipleChoice));
      } else if (fieldInputType == FieldInputType.ATTRIBUTE_VALUE) {
        return Optional.empty();
      } else if (fieldInputType == FieldInputType.TEXTFIELD && (!ontologies.isEmpty() || !valueSets.isEmpty()
          || !classes.isEmpty() || !branches.isEmpty()
          // An unfinished controlled-term field still stores IRI values, even before it has a constraint.
          || sourceNode.path(JSON_SCHEMA_PROPERTIES).has(JSON_LD_ID)
             && !sourceNode.path(JSON_SCHEMA_PROPERTIES).has(JSON_LD_VALUE))) {
        Optional<ControlledTermDefaultValue> controlledTermDefaultValue =
            defaultValue.isPresent() && defaultValue.get().isControlledTermDefaultValue() ?
                Optional.of(defaultValue.get().asControlledTermDefaultValue()) :
                Optional.empty();
        if (vcNode.has(VALUE_CONSTRAINTS_VALUES) || vcNode.has(VALUE_CONSTRAINTS_EXCLUDE))
          return Optional.of(readComposedSnapshot(sourceNode, vcNode, vcPath, ontologies, valueSets, classes, branches,
              actions, controlledTermDefaultValue, requiredValue, recommendedValue, multipleChoice));
        return Optional.of(
            ControlledTermValueConstraints.create(ontologies, valueSets, classes, branches, controlledTermDefaultValue,
                actions, requiredValue, recommendedValue, multipleChoice, readIncludeInactive(vcNode, vcPath)));
      } else {
        rejectIncludeInactive(vcNode, vcPath);
        Optional<TextDefaultValue> textDefaultValue = defaultOfKind(defaultValue, TextDefaultValue.class, vcPath);
        return Optional.of(
            TextValueConstraints.create(minLength, maxLength, textDefaultValue, literals, requiredValue,
                recommendedValue,
                multipleChoice, regex));
      }
    }
  }


  /**
   * A bound controlled-term field's composed snapshot. An inline field states flat entries only, and a snapshot
   * holds either grouped entries or a composed rule, never both.
   */
  @SuppressWarnings("unchecked")
  private static ValueConstraints readComposedSnapshot(ObjectNode sourceNode, ObjectNode vcNode, String vcPath,
      List<OntologyValueConstraint> ontologies, List<ValueSetValueConstraint> valueSets,
      List<ClassValueConstraint> classes, List<BranchValueConstraint> branches,
      List<ControlledTermValueConstraintsAction> actions, Optional<ControlledTermDefaultValue> defaultValue,
      boolean requiredValue, boolean recommendedValue, boolean multipleChoice) {
    String key = vcNode.has(VALUE_CONSTRAINTS_VALUES) ? VALUE_CONSTRAINTS_VALUES : VALUE_CONSTRAINTS_EXCLUDE;
    if (!sourceNode.has(ValueConstraintModel.JSON_VALUE_CONSTRAINT_REF))
      throw new ValueConstraintParseException(ValueConstraintFailure.UNSUPPORTED_OPERATOR,
          "an inline controlled-term field states flat entries; values and exclude belong to a bound field's snapshot",
          key, vcPath);
    if (!ontologies.isEmpty() || !valueSets.isEmpty() || !classes.isEmpty() || !branches.isEmpty()
        || !actions.isEmpty())
      throw new ValueConstraintParseException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
          "a composed snapshot replaces the grouped entries and actions", key, vcPath);
    if (!vcNode.has(VALUE_CONSTRAINTS_VALUES))
      throw new ValueConstraintParseException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
          "excluded operands need operands to exclude from", VALUE_CONSTRAINTS_EXCLUDE, vcPath);
    LinkedHashMap<String, Object> snapshot = new LinkedHashMap<>();
    for (String ruleKey : List.of(VALUE_CONSTRAINTS_VALUES, VALUE_CONSTRAINTS_EXCLUDE,
        VALUE_CONSTRAINTS_INCLUDE_INACTIVE))
      if (vcNode.has(ruleKey))
        snapshot.put(ruleKey, SNAPSHOT_MAPPER.convertValue(vcNode.get(ruleKey), Object.class));
    CodedRules rules = ValueConstraintRulesReader.readSnapshot(snapshot, vcPath + "/");
    return ControlledTermValueConstraints.createComposed(rules, defaultValue, requiredValue, recommendedValue,
        multipleChoice);
  }

  private static final ObjectMapper SNAPSHOT_MAPPER = new ObjectMapper();

  /** The default value, refused when it is not of the kind its field holds, such as a number in a text field. */
  private static <D extends DefaultValue> Optional<D> defaultOfKind(Optional<? extends DefaultValue> defaultValue,
                                                                    Class<D> kind, String path) {
    if (defaultValue.isPresent() && !kind.isInstance(defaultValue.get()))
      throw new ArtifactParseException("The default value does not suit the type of the field",
          VALUE_CONSTRAINTS_DEFAULT_VALUE, path);
    return defaultValue.map(kind::cast);
  }

  static Optional<DefaultValue> readDefaultValue(ObjectNode sourceNode, String path, String fieldKey,
                                                  FieldInputType fieldInputType) {
    JsonNode childNode = sourceNode.get(fieldKey);

    if (childNode == null || childNode.isNull()) {
      return Optional.empty();
    } else if (childNode.isObject()) {
      String nestedPath = path + "/" + fieldKey;
      ObjectNode defaultValueNode = (ObjectNode) childNode;
      URI termUri = readRequiredAbsoluteUri(defaultValueNode, nestedPath, VALUE_CONSTRAINTS_DEFAULT_VALUE_TERM_URI);
      Optional<String> rdfsLabel = readString(defaultValueNode, nestedPath, RDFS_LABEL);
      return Optional.of(new ControlledTermDefaultValue(termUri, rdfsLabel.orElse("")));
    } else if (childNode.isNumber()) {
      // Legacy bare-number defaults are tolerated on read for backward compatibility,
      // even though the canonical CEDAR encoding renders numeric defaults as strings.
      return Optional.of(new NumericDefaultValue(childNode.numberValue()));
    } else if (childNode.isTextual()) {
      String textValue = childNode.asText();
      // An empty default is no default, which is how production stores one for a link field.
      if (textValue.isEmpty()) {
        return Optional.empty();
      } else {
        if (fieldInputType.isIri()) {
          try {
            return Optional.of(new LinkDefaultValue(IriSyntax.absolute(textValue)));
          } catch (URISyntaxException e) {
            throw new ArtifactParseException("A link default value must be an absolute IRI", fieldKey, path);
          }
        } else if (fieldInputType.isNumeric()) {
          return Optional.of(new NumericDefaultValue(parseNumericDefault(textValue, path, fieldKey)));
        } else if (fieldInputType.isTemporal()) {
          return Optional.of(new TemporalDefaultValue(textValue));
        } else {
          return Optional.of(new TextDefaultValue(textValue));
        }
      }
    } else {
      throw new ArtifactParseException(
          "default value must be a string, a number, or an object containing URI/string pair", fieldKey, path);
    }
  }

  private static Number parseNumericDefault(String textValue, String path, String fieldKey)
  {
    try {
      return NumericPolicy.number(textValue);
    } catch (NumberFormatException e) {
      throw new ArtifactParseException(
          "numeric default value '" + textValue + "' is not a valid number", fieldKey, path);
    }
  }



  static List<OntologyValueConstraint> readOntologyValueConstraints(ObjectNode sourceNode, String path,
                                                                     String fieldKey) {
    List<OntologyValueConstraint> ontologyValueConstraints = new ArrayList<>();

    JsonNode ontologyValueConstraintArrayNode = sourceNode.get(fieldKey);

    if (ontologyValueConstraintArrayNode != null && !ontologyValueConstraintArrayNode.isNull()
        && ontologyValueConstraintArrayNode.isArray()) {

      for (JsonNode valueConstraintNode : ontologyValueConstraintArrayNode) {
        if (valueConstraintNode != null) {
          if (!valueConstraintNode.isObject()) {
            throw new ArtifactParseException("Value in array must be an object", fieldKey, path);
          }
          OntologyValueConstraint ontologyValueConstraint =
              readOntologyValueConstraint((ObjectNode) valueConstraintNode,
                  path + "/" + fieldKey);
          ontologyValueConstraints.add(ontologyValueConstraint);
        }
      }
    }
    return ontologyValueConstraints;
  }


  static List<ClassValueConstraint> readClassValueConstraints(ObjectNode sourceNode, String path, String fieldKey) {
    List<ClassValueConstraint> classValueConstraints = new ArrayList<>();

    JsonNode classValueConstraintArrayNode = sourceNode.get(fieldKey);

    if (classValueConstraintArrayNode != null && !classValueConstraintArrayNode.isNull()
        && classValueConstraintArrayNode.isArray()) {

      for (JsonNode valueConstraintNode : classValueConstraintArrayNode) {
        if (valueConstraintNode != null) {
          if (!valueConstraintNode.isObject()) {
            throw new ArtifactParseException("Value in array must be an object", fieldKey, path);
          }
          ClassValueConstraint classValueConstraint = readClassValueConstraint((ObjectNode) valueConstraintNode,
              path + "/" + fieldKey);
          classValueConstraints.add(classValueConstraint);
        }
      }
    }
    return classValueConstraints;
  }


  static List<ValueSetValueConstraint> readValueSetValueConstraints(ObjectNode sourceNode, String path,
                                                                     String fieldKey) {
    List<ValueSetValueConstraint> valueSetValueConstraints = new ArrayList<>();

    JsonNode valueSetValueConstraintArrayNode = sourceNode.get(fieldKey);

    if (valueSetValueConstraintArrayNode != null && valueSetValueConstraintArrayNode.isArray()) {

      for (JsonNode valueConstraintNode : valueSetValueConstraintArrayNode) {
        if (valueConstraintNode != null) {
          if (!valueConstraintNode.isObject()) {
            throw new ArtifactParseException("Value in array must be an object", fieldKey, path);
          }
          ValueSetValueConstraint valueSetValueConstraint =
              readValueSetValueConstraint((ObjectNode) valueConstraintNode,
                  path + "/" + fieldKey);
          valueSetValueConstraints.add(valueSetValueConstraint);
        }
      }
    }
    return valueSetValueConstraints;
  }


  static List<BranchValueConstraint> readBranchValueConstraints(ObjectNode sourceNode, String path, String fieldKey) {
    List<BranchValueConstraint> branchValueConstraints = new ArrayList<>();

    JsonNode branchValueConstraintArrayNode = sourceNode.get(fieldKey);

    if (branchValueConstraintArrayNode != null && branchValueConstraintArrayNode.isArray()) {

      for (JsonNode valueConstraintNode : branchValueConstraintArrayNode) {
        if (valueConstraintNode != null) {
          if (!valueConstraintNode.isObject()) {
            throw new ArtifactParseException("Value in array must be an object", fieldKey, path);
          }
          BranchValueConstraint branchValueConstraint = readBranchValueConstraint((ObjectNode) valueConstraintNode,
              path + "/" + fieldKey);
          branchValueConstraints.add(branchValueConstraint);
        }
      }
    }

    return branchValueConstraints;
  }


  static List<LiteralValueConstraint> readLiteralValueConstraints(ObjectNode sourceNode, String path,
                                                                   String fieldKey) {
    List<LiteralValueConstraint> literalValueConstraints = new ArrayList<>();

    JsonNode literValueConstraintArrayNode = sourceNode.get(fieldKey);
    String literalsPath = path + "/" + fieldKey;

    if (literValueConstraintArrayNode != null && literValueConstraintArrayNode.isArray()) {

      for (JsonNode valueConstraintsNode : literValueConstraintArrayNode) {
        if (valueConstraintsNode != null) {
          if (!valueConstraintsNode.isObject()) {
            throw new ArtifactParseException("Value in array must be an object", fieldKey, literalsPath);
          }
          LiteralValueConstraint literalValueConstraint = readLiteralValueConstraint((ObjectNode) valueConstraintsNode,
              literalsPath);
          literalValueConstraints.add(literalValueConstraint);
        }
      }
    }
    return literalValueConstraints;
  }


  static List<ControlledTermValueConstraintsAction> readValueConstraintsActions(ObjectNode sourceNode, String path,
                                                                                 String fieldKey) {
    List<ControlledTermValueConstraintsAction> actions = new ArrayList<>();

    JsonNode controlledTermValueConstraintsActionArrayNode = sourceNode.get(fieldKey);

    if (controlledTermValueConstraintsActionArrayNode != null
        && controlledTermValueConstraintsActionArrayNode.isArray()) {

      for (JsonNode actionNode : controlledTermValueConstraintsActionArrayNode) {
        if (actionNode != null) {
          if (!actionNode.isObject()) {
            throw new ArtifactParseException("Value in array must be an object", fieldKey, path);
          }
          ControlledTermValueConstraintsAction action = readValueConstraintsAction((ObjectNode) actionNode,
              path + "/" + fieldKey);
          actions.add(action);
        }
      }
    }
    return actions;
  }


  static ControlledTermValueConstraintsAction readValueConstraintsAction(ObjectNode sourceNode, String path) {
    URI termUri = readRequiredAbsoluteUri(sourceNode, path, VALUE_CONSTRAINTS_TERM_URI);
    Optional<String> source = readString(sourceNode, path, VALUE_CONSTRAINTS_SOURCE);
    ValueConstraintsActionType actionType = readValueConstraintsActionType(sourceNode, path, VALUE_CONSTRAINTS_ACTION);
    ValueType valueType = readValueType(sourceNode, path, VALUE_CONSTRAINTS_TYPE);
    // Not an identifier: the legacy editor writes "template" here for one of the template's own classes.
    Optional<URI> sourceUri = readUri(sourceNode, path, VALUE_CONSTRAINTS_SOURCE_URI);
    Optional<Integer> to = readInteger(sourceNode, path, VALUE_CONSTRAINTS_ACTION_TO);

    return new ControlledTermValueConstraintsAction(termUri, source.orElse(""), valueType, actionType, sourceUri, to);
  }


  // A temporal type and a number type match ignoring case, as each enum's fromString does.
  static Optional<XsdTemporalDatatype> readTemporalType(ObjectNode sourceNode, String path, String fieldKey) {
    Optional<String> temporalTypeValue = readString(sourceNode, path, fieldKey);

    if (temporalTypeValue.isPresent()) {
      try {
        return Optional.of(XsdTemporalDatatype.fromString(temporalTypeValue.get()));
      } catch (IllegalArgumentException e) {
        throw new ArtifactParseException("Invalid temporal type \"" + temporalTypeValue.get() + "\"; should be "
            + alternatives(Arrays.stream(XsdTemporalDatatype.values()).map(XsdTemporalDatatype::getText).toList()),
            fieldKey, path);
      }
    } else {
      return Optional.empty();
    }
  }


  static Optional<XsdNumericDatatype> readNumberType(ObjectNode sourceNode, String path, String fieldKey) {
    Optional<String> numberTypeValue = readString(sourceNode, path, fieldKey);

    if (numberTypeValue.isPresent()) {
      try {
        return Optional.of(XsdNumericDatatype.fromString(numberTypeValue.get()));
      } catch (IllegalArgumentException e) {
        throw new ArtifactParseException("Invalid number type \"" + numberTypeValue.get() + "\"; should be "
            + alternatives(Arrays.stream(XsdNumericDatatype.values()).map(XsdNumericDatatype::getText).toList()),
            fieldKey, path);
      }
    } else {
      return Optional.empty();
    }
  }


  // An action matches exactly and a term type ignores case, as each enum's fromString does.
  static ValueConstraintsActionType readValueConstraintsActionType(ObjectNode sourceNode, String path,
                                                                    String fieldKey) {
    String actionType = readRequiredString(sourceNode, path, fieldKey);

    try {
      return ValueConstraintsActionType.fromString(actionType);
    } catch (IllegalArgumentException e) {
      throw new ArtifactParseException("Invalid action \"" + actionType + "\"; should be "
          + ValueConstraintsActionType.DELETE.getText() + " or " + ValueConstraintsActionType.MOVE.getText(),
          fieldKey, path);
    }
  }


  static ValueType readValueType(ObjectNode sourceNode, String path, String fieldKey) {
    String valueType = readRequiredString(sourceNode, path, fieldKey);

    try {
      return ValueType.fromString(valueType);
    } catch (IllegalArgumentException e) {
      throw new ArtifactParseException("Invalid term type \"" + valueType + "\"; should be "
          + ValueType.ONTOLOGY_CLASS.getText() + " or " + ValueType.VALUE.getText(), fieldKey, path);
    }
  }


  static OntologyValueConstraint readOntologyValueConstraint(ObjectNode sourceNode, String path) {
    Optional<URI> uri = readAbsoluteUri(sourceNode, path, VALUE_CONSTRAINTS_URI);
    String acronym = readRequiredString(sourceNode, path, VALUE_CONSTRAINTS_ACRONYM);
    String name = readRequiredString(sourceNode, path, VALUE_CONSTRAINTS_NAME);
    Optional<Integer> numTerms = readInteger(sourceNode, path, VALUE_CONSTRAINTS_NUM_TERMS);

    return new OntologyValueConstraint(uri, acronym, name, numTerms,
        readIri(sourceNode, path), readSourceSystem(sourceNode, path), readVersionSpec(sourceNode, path), readLinks(sourceNode, path),
        readExclusions(sourceNode, path));
  }


  static ClassValueConstraint readClassValueConstraint(ObjectNode sourceNode, String path) {
    URI uri = readRequiredAbsoluteUri(sourceNode, path, VALUE_CONSTRAINTS_URI);
    String preferredLabel = readRequiredString(sourceNode, path, VALUE_CONSTRAINTS_PREFLABEL);
    ValueType valueType = readValueType(sourceNode, path, VALUE_CONSTRAINTS_TYPE);
    String label = readRequiredString(sourceNode, path, VALUE_CONSTRAINTS_LABEL);
    String source = readRequiredString(sourceNode, path, VALUE_CONSTRAINTS_SOURCE);

    return new ClassValueConstraint(uri, source, label, preferredLabel, valueType,
        readIri(sourceNode, path), readSourceSystem(sourceNode, path), readVersionSpec(sourceNode, path), readLinks(sourceNode, path));
  }


  static ValueSetValueConstraint readValueSetValueConstraint(ObjectNode sourceNode, String path) {
    URI uri = readRequiredAbsoluteUri(sourceNode, path, VALUE_CONSTRAINTS_URI);
    String name = readRequiredString(sourceNode, path, VALUE_CONSTRAINTS_NAME);
    String vsCollection = readRequiredString(sourceNode, path, VALUE_CONSTRAINTS_VS_COLLECTION);
    Optional<Integer> numTerms = readInteger(sourceNode, path, VALUE_CONSTRAINTS_NUM_TERMS);

    return new ValueSetValueConstraint(uri, vsCollection, name, numTerms,
        readIri(sourceNode, path), readSourceSystem(sourceNode, path), readVersionSpec(sourceNode, path), readLinks(sourceNode, path),
        readExclusions(sourceNode, path));
  }

  static final String VALUE_CONSTRAINTS_ENTRY_EXCLUSIONS = "exclusions";

  /** Reads the per-source exclusion list of an ontology or value-set entry. Absent means none. When present it
   *  must be an array of distinct absolute IRIs, as the meta-schema requires, and its order is kept. */
  static List<URI> readExclusions(ObjectNode sourceNode, String path) {
    JsonNode node = sourceNode.get(VALUE_CONSTRAINTS_ENTRY_EXCLUSIONS);
    if (node == null)
      return List.of();
    if (!node.isArray())
      throw new ArtifactParseException("Value must be an array of IRIs", VALUE_CONSTRAINTS_ENTRY_EXCLUSIONS, path);
    String itemsPath = path + "/" + VALUE_CONSTRAINTS_ENTRY_EXCLUSIONS;
    List<URI> exclusions = new ArrayList<>();
    for (int i = 0; i < node.size(); i++) {
      JsonNode item = node.get(i);
      if (!item.isTextual())
        throw new ArtifactParseException("Value must be an IRI", String.valueOf(i), itemsPath);
      URI exclusion;
      try {
        exclusion = IriSyntax.absolute(item.asText());
      } catch (URISyntaxException e) {
        throw new ArtifactParseException("Value " + item.asText() + " must be an absolute IRI", String.valueOf(i),
            itemsPath);
      }
      if (exclusions.contains(exclusion))
        throw new ArtifactParseException("Duplicate exclusion " + exclusion, String.valueOf(i), itemsPath);
      exclusions.add(exclusion);
    }
    return List.copyOf(exclusions);
  }


  static BranchValueConstraint readBranchValueConstraint(ObjectNode sourceNode, String path) {
    URI uri = readRequiredAbsoluteUri(sourceNode, path, VALUE_CONSTRAINTS_URI);
    String source = readRequiredString(sourceNode, path, VALUE_CONSTRAINTS_SOURCE);
    String acronym = readRequiredString(sourceNode, path, VALUE_CONSTRAINTS_ACRONYM);
    String name = readRequiredString(sourceNode, path, VALUE_CONSTRAINTS_NAME);
    int maxDepth = readRequiredInt(sourceNode, path, VALUE_CONSTRAINTS_MAX_DEPTH);

    return new BranchValueConstraint(uri, source, acronym, name, maxDepth,
        readIri(sourceNode, path), readSourceSystem(sourceNode, path), readVersionSpec(sourceNode, path),
        readLinks(sourceNode, path), readBranchOperator(sourceNode, path));
  }

  /** A branch's hierarchy operator. Absent means is-a; a present operator is one of the defined tokens. */
  private static Optional<BranchOperator> readBranchOperator(ObjectNode sourceNode, String path) {
    JsonNode node = sourceNode.get(VALUE_CONSTRAINTS_OPERATOR);
    if (node == null)
      return Optional.empty();
    if (!node.isTextual())
      throw new ArtifactParseException("A branch operator is a string: is-a, descendant-of or descendant-leaf",
          VALUE_CONSTRAINTS_OPERATOR, path);
    return Optional.of(BranchOperator.fromText(node.asText()).orElseThrow(() -> new ArtifactParseException(
        "Unknown branch operator \"" + node.asText() + "\"; should be is-a, descendant-of or descendant-leaf",
        VALUE_CONSTRAINTS_OPERATOR, path)));
  }

  /** A controlled-term field's inactive-term flag. Absent means false; a present flag is a Boolean. */
  private static boolean readIncludeInactive(ObjectNode vcNode, String vcPath) {
    JsonNode node = vcNode.get(VALUE_CONSTRAINTS_INCLUDE_INACTIVE);
    if (node == null)
      return false;
    if (!node.isBoolean())
      throw new ArtifactParseException("Value must be boolean", VALUE_CONSTRAINTS_INCLUDE_INACTIVE, vcPath);
    return node.booleanValue();
  }

  /** The inactive-term flag applies only to a controlled-term field. */
  private static void rejectIncludeInactive(ObjectNode vcNode, String vcPath) {
    if (vcNode.has(VALUE_CONSTRAINTS_INCLUDE_INACTIVE))
      throw new ArtifactParseException("includeInactive applies only to a controlled-term field",
          VALUE_CONSTRAINTS_INCLUDE_INACTIVE, vcPath);
  }

  /* The additive, source-explicit fields (VERSIONING-ROADMAP "The Model" §6). All optional and tolerant: a legacy
   * entry that omits them reads as empty (BioPortal source, latest version, acronym-derived iri). */

  private static Optional<org.metadatacenter.artifacts.model.core.fields.constraints.ConstraintLinks> readLinks(ObjectNode node, String path) {
    if (!node.has("links")) return Optional.empty();
    try { return Optional.of(org.metadatacenter.artifacts.model.core.fields.constraints.ConstraintLinks.read(node.get("links"))); }
    catch (IllegalArgumentException e) { throw new ArtifactParseException(String.valueOf(e.getMessage()), "links", path); }
  }

  private static Optional<URI> readIri(ObjectNode sourceNode, String path) {
    return readUri(sourceNode, path, VALUE_CONSTRAINTS_IRI);
  }

  private static Optional<String> readSourceSystem(ObjectNode sourceNode, String path) {
    return readString(sourceNode, path, VALUE_CONSTRAINTS_SOURCE_SYSTEM);
  }

  /** Reads the version triple. Absent, or the explicit string {@code "latest"}, means latest (empty);
   *  a JSON object is read as a pinned {@link VersionSpec}. Its {@code id} must be a non-empty string,
   *  as the YAML reader and the meta-schema require, and must not be blank, as the YAML reader and
   *  {@link VersionSpec} require. */
  private static Optional<VersionSpec> readVersionSpec(ObjectNode sourceNode, String path) {
    JsonNode versionNode = sourceNode.get(VALUE_CONSTRAINTS_VERSION);
    if (versionNode == null || versionNode.isNull() || !versionNode.isObject()) {
      return Optional.empty(); // absent or "latest" -> latest
    }
    ObjectNode version = (ObjectNode) versionNode;
    String versionPath = path + "/" + VALUE_CONSTRAINTS_VERSION;
    String id = readRequiredString(version, versionPath, VALUE_CONSTRAINTS_VERSION_ID);
    if (id.isEmpty())
      throw new ArtifactParseException("Expecting non-empty string value", VALUE_CONSTRAINTS_VERSION_ID, versionPath);
    if (TextPolicy.isBlank(id))
      throw new ArtifactParseException("A version id must not be blank", VALUE_CONSTRAINTS_VERSION_ID, versionPath);
    Optional<String> effectiveDate = readString(version, versionPath, VALUE_CONSTRAINTS_VERSION_EFFECTIVE_DATE);
    Optional<String> declaredVersion = readString(version, versionPath, VALUE_CONSTRAINTS_VERSION_DECLARED_VERSION);
    return Optional.of(new VersionSpec(id, effectiveDate, declaredVersion));
  }


  static LiteralValueConstraint readLiteralValueConstraint(ObjectNode sourceNode, String path) {
    String label = readRequiredString(sourceNode, path, VALUE_CONSTRAINTS_LABEL);

    if (!sourceNode.has(VALUE_CONSTRAINTS_SELECTED_BY_DEFAULT))
      return new LiteralValueConstraint(label);

    return new LiteralValueConstraint(label,
      readBoolean(sourceNode, path, VALUE_CONSTRAINTS_SELECTED_BY_DEFAULT, false));
  }

}
