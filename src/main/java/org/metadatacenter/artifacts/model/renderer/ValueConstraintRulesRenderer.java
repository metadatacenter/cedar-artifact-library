package org.metadatacenter.artifacts.model.renderer;

import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.CodedOperand;

import org.metadatacenter.model.ModelNodeNames;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.metadatacenter.artifacts.model.yaml.YamlConstants.DERIVED_ONTOLOGY_ADDRESS_PREFIX;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.INCLUDE_INACTIVE;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.SOURCE_URI;
import static org.metadatacenter.artifacts.model.yaml.YamlConstants.TYPE;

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
    if (rules instanceof ValueConstraintRules.StringRules string) {
      string.minLength().ifPresent(value -> rendering.put("minLength", value));
      string.maxLength().ifPresent(value -> rendering.put("maxLength", value));
      string.regex().ifPresent(value -> rendering.put("regex", value));
    } else if (rules instanceof ValueConstraintRules.NumericRules numeric) {
      numeric.unit().ifPresent(value -> rendering.put("unit", value));
      numeric.minValue().ifPresent(value -> rendering.put("minValue", plain(value)));
      numeric.maxValue().ifPresent(value -> rendering.put("maxValue", plain(value)));
      numeric.decimalPlaces().ifPresent(value -> rendering.put("decimalPlaces", value));
    } else if (rules instanceof ValueConstraintRules.TemporalRules temporal) {
      temporal.granularity().ifPresent(value -> rendering.put("granularity", value.getText()));
      temporal.timezoneEnabled().ifPresent(value -> rendering.put("timezoneEnabled", value));
    } else if (rules instanceof ValueConstraintRules.DurationRules duration) {
      duration.minValue().ifPresent(value -> rendering.put("minValue", value));
      duration.maxValue().ifPresent(value -> rendering.put("maxValue", value));
      duration.coarsestGranularity().ifPresent(value -> rendering.put("coarsestGranularity", value.getText()));
      duration.finestGranularity().ifPresent(value -> rendering.put("finestGranularity", value.getText()));
    } else if (rules instanceof ValueConstraintRules.CodedRules coded) {
      rendering.putAll(renderCoded(coded, format));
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

  /** A whole number as an integer and any other number as written, so that {@code 0} is not written {@code 0.0}. */
  private static Number plain(Number value)
  {
    if (value instanceof Integer || value instanceof Long)
      return value;
    BigDecimal decimal = new BigDecimal(value.toString());
    if (decimal.signum() == 0 || decimal.stripTrailingZeros().scale() <= 0) {
      try {
        return decimal.intValueExact();
      } catch (ArithmeticException e) {
        try {
          return decimal.longValueExact();
        } catch (ArithmeticException tooLarge) {
          return decimal;
        }
      }
    }
    return value;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> renderOperand(CodedOperand operand, Format format)
  {
    if (operand instanceof CodedOperand.IntersectionOperand intersection) {
      LinkedHashMap<String, Object> rendering = new LinkedHashMap<>();
      rendering.put(TYPE, ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_INTERSECTION);
      List<Object> of = new ArrayList<>(intersection.of().size());
      for (CodedOperand atom : intersection.of())
        of.add(renderOperand(atom, format));
      rendering.put(ModelNodeNames.VALUE_CONSTRAINTS_OF, of);
      return rendering;
    }
    if (operand instanceof CodedOperand.ReferenceOperand reference) {
      LinkedHashMap<String, Object> rendering = new LinkedHashMap<>();
      rendering.put(TYPE, ModelNodeNames.VALUE_CONSTRAINTS_OPERAND_REFERENCE);
      rendering.put(ValueConstraintModel.REFERENCE_ID, reference.reference().id().toString());
      rendering.put(ValueConstraintModel.REFERENCE_VERSION, reference.reference().version().toString());
      reference.resolved().ifPresent(
        resolved -> rendering.put(ModelNodeNames.VALUE_CONSTRAINTS_RESOLVED, renderResolved(resolved, format)));
      return rendering;
    }
    ControlledTermField.ControlledTermFieldBuilder builder = new ControlledTermField.ControlledTermFieldBuilder()
      .withName("Value constraint entry");
    if (operand instanceof CodedOperand.OntologyOperand ontology)
      builder.withOntologyValueConstraint(ontology.constraint());
    else if (operand instanceof CodedOperand.ClassOperand cls)
      builder.withClassValueConstraint(cls.constraint());
    else if (operand instanceof CodedOperand.BranchOperand branch)
      builder.withBranchValueConstraint(branch.constraint());
    LinkedHashMap<String, Object> field = new YamlArtifactRenderer(true).renderFieldSchemaArtifact(builder.build());
    Object values = field.get("values");
    if (!(values instanceof List<?> list) || list.size() != 1 || !(list.get(0) instanceof Map<?, ?>))
      throw new ArtifactRenderException("A coded entry could not be written");
    Map<String, Object> entry = (Map<String, Object>) list.get(0);
    // Standalone JSON requires the service URI. YAML may omit it only if the acronym recovers it exactly.
    if (operand instanceof CodedOperand.OntologyOperand ontology) {
      String uri = ontology.constraint().uri().toString();
      if (format == Format.JSON || !uri.equals(DERIVED_ONTOLOGY_ADDRESS_PREFIX + ontology.constraint().acronym()))
        entry.put(SOURCE_URI, uri);
    }
    return entry;
  }
}
