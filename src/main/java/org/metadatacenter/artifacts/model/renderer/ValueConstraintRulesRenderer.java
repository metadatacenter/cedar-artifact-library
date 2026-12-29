package org.metadatacenter.artifacts.model.renderer;

import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedOperand;
import org.metadatacenter.artifacts.util.DecimalText;

import org.metadatacenter.model.ModelNodeNames;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.metadatacenter.artifacts.model.yaml.YamlConstants.COARSEST_GRANULARITY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DECIMAL_PLACES;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.FINEST_GRANULARITY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.GRANULARITY;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.INCLUDE_INACTIVE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MAX_LENGTH;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MAX_VALUE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MIN_LENGTH;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.MIN_VALUE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.REGEX;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TIMEZONE_ENABLED;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TYPE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.UNIT;

/**
 * Writes the rules of a standalone value constraint as the mapping both wire forms share: the YAML document's rule
 * keys, or the JSON document's {@code _valueConstraints} object. The datatype comes first, then the rule keys in a
 * fixed order. An ontology, class or branch entry is written by the controlled-term field writer, so it reads back
 * through the field reader unchanged. A reference is written as its type, id and version, followed by its resolved
 * rules when it carries them, as only a bound field's snapshot does. An intersection is written as its type and
 * its operands under {@code of}.
 */
final class ValueConstraintRulesRenderer
{
  private static final String VALUES = ModelNodeNames.VALUE_CONSTRAINTS_VALUES;
  private static final String EXCLUDE = ModelNodeNames.VALUE_CONSTRAINTS_EXCLUDE;

  private ValueConstraintRulesRenderer() {}

  enum Format { JSON, YAML }

  static LinkedHashMap<String, Object> render(ValueConstraintRules rules)
  {
    return render(rules, Format.YAML);
  }

  static LinkedHashMap<String, Object> render(ValueConstraintRules rules, Format format)
  {
    LinkedHashMap<String, Object> rendering = new LinkedHashMap<>();
    rendering.put(ValueConstraintModel.DATATYPE, rules.datatype());
    switch (rules) {
      case ValueConstraintRules.StringRules string -> {
        string.minLength().ifPresent(value -> rendering.put(MIN_LENGTH, value));
        string.maxLength().ifPresent(value -> rendering.put(MAX_LENGTH, value));
        string.regex().ifPresent(value -> rendering.put(REGEX, value));
      }
      case ValueConstraintRules.NumericRules numeric -> {
        numeric.unit().ifPresent(value -> rendering.put(UNIT, value));
        numeric.minValue().ifPresent(value -> rendering.put(MIN_VALUE, DecimalText.number(value)));
        numeric.maxValue().ifPresent(value -> rendering.put(MAX_VALUE, DecimalText.number(value)));
        numeric.decimalPlaces().ifPresent(value -> rendering.put(DECIMAL_PLACES, value));
      }
      case ValueConstraintRules.TemporalRules temporal -> {
        temporal.granularity().ifPresent(value -> rendering.put(GRANULARITY, value.getText()));
        temporal.timezoneEnabled().ifPresent(value -> rendering.put(TIMEZONE_ENABLED, value));
      }
      case ValueConstraintRules.DurationRules duration -> {
        duration.minValue().ifPresent(value -> rendering.put(MIN_VALUE, value));
        duration.maxValue().ifPresent(value -> rendering.put(MAX_VALUE, value));
        duration.coarsestGranularity().ifPresent(value -> rendering.put(COARSEST_GRANULARITY, value.getText()));
        duration.finestGranularity().ifPresent(value -> rendering.put(FINEST_GRANULARITY, value.getText()));
      }
      case ValueConstraintRules.CodedRules coded -> rendering.putAll(renderCoded(coded, format));
      case ValueConstraintRules.BooleanRules ignored -> { }
    }
    return rendering;
  }

  /**
   * A coded rule's {@code values}, then its {@code exclude} when it excludes anything, then {@code includeInactive}
   * when it is true. A bound field's composed snapshot is written this way, in the JSON format.
   */
  static LinkedHashMap<String, Object> renderCoded(ValueConstraintRules.CodedRules coded, Format format)
  {
    LinkedHashMap<String, Object> rendering = new LinkedHashMap<>();
    rendering.put(VALUES, renderOperands(coded.values(), format));
    if (!coded.exclude().isEmpty())
      rendering.put(EXCLUDE, renderOperands(coded.exclude(), format));
    // False is the default and is left out, so a definition that predates the flag writes unchanged.
    if (coded.includeInactive())
      rendering.put(INCLUDE_INACTIVE, true);
    return rendering;
  }

  /**
   * The rules a reference carries in a bound field's snapshot. Unlike a definition's rules, they always state
   * {@code includeInactive}, first; an empty {@code exclude} is left out.
   */
  private static LinkedHashMap<String, Object> renderResolved(ValueConstraintRules.CodedRules resolved, Format format)
  {
    LinkedHashMap<String, Object> rendering = new LinkedHashMap<>();
    rendering.put(INCLUDE_INACTIVE, resolved.includeInactive());
    rendering.put(VALUES, renderOperands(resolved.values(), format));
    if (!resolved.exclude().isEmpty())
      rendering.put(EXCLUDE, renderOperands(resolved.exclude(), format));
    return rendering;
  }

  private static List<Object> renderOperands(List<CodedOperand> operands, Format format)
  {
    List<Object> rendering = new ArrayList<>(operands.size());
    for (CodedOperand operand : operands)
      rendering.add(renderOperand(operand, format));
    return rendering;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> renderOperand(CodedOperand operand, Format format)
  {
    ControlledTermField.ControlledTermFieldBuilder builder = new ControlledTermField.ControlledTermFieldBuilder()
      .withName("Value constraint entry");
    switch (operand) {
      case CodedOperand.IntersectionOperand intersection -> {
        LinkedHashMap<String, Object> rendering = new LinkedHashMap<>();
        rendering.put(TYPE, ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_INTERSECTION);
        List<Object> of = new ArrayList<>(intersection.of().size());
        for (CodedOperand atom : intersection.of())
          of.add(renderOperand(atom, format));
        rendering.put(ModelNodeNames.VALUE_CONSTRAINTS_OF, of);
        return rendering;
      }
      case CodedOperand.ReferenceOperand reference -> {
        LinkedHashMap<String, Object> rendering = new LinkedHashMap<>();
        rendering.put(TYPE, ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_REFERENCE);
        rendering.put(ValueConstraintModel.REFERENCE_ID, reference.reference().id().toString());
        rendering.put(ValueConstraintModel.REFERENCE_VERSION, reference.reference().version().toString());
        reference.resolved().ifPresent(
          resolved -> rendering.put(ModelNodeNames.VALUE_CONSTRAINTS_RESOLVED, renderResolved(resolved, format)));
        return rendering;
      }
      case CodedOperand.OntologyOperand ontology -> builder.withOntologyValueConstraint(ontology.constraint());
      case CodedOperand.ClassOperand cls -> builder.withClassValueConstraint(cls.constraint());
      case CodedOperand.BranchOperand branch -> builder.withBranchValueConstraint(branch.constraint());
    }
    LinkedHashMap<String, Object> field = new YamlArtifactRenderer(true).renderFieldSchemaArtifact(builder.build());
    Object values = field.get("values");
    if (!(values instanceof List<?> list) || list.size() != 1 || !(list.get(0) instanceof Map<?, ?>))
      throw new ArtifactRenderException("A coded entry could not be written");
    Map<String, Object> entry = (Map<String, Object>) list.get(0);
    return entry;
  }
}
