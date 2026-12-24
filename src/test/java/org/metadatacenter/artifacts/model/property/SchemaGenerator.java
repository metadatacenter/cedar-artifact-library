package org.metadatacenter.artifacts.model.property;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.AttributeValueField;
import org.metadatacenter.artifacts.model.core.BooleanField;
import org.metadatacenter.artifacts.model.core.CheckboxField;
import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.core.DoiField;
import org.metadatacenter.artifacts.model.core.DurationField;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.EmailField;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifactBuilder;
import org.metadatacenter.artifacts.model.core.ImageField;
import org.metadatacenter.artifacts.model.core.LinkField;
import org.metadatacenter.artifacts.model.core.ListField;
import org.metadatacenter.artifacts.model.core.NihGrantIdField;
import org.metadatacenter.artifacts.model.core.NumericField;
import org.metadatacenter.artifacts.model.core.OrcidField;
import org.metadatacenter.artifacts.model.core.PageBreakField;
import org.metadatacenter.artifacts.model.core.PfasField;
import org.metadatacenter.artifacts.model.core.PhoneNumberField;
import org.metadatacenter.artifacts.model.core.PubMedField;
import org.metadatacenter.artifacts.model.core.RadioField;
import org.metadatacenter.artifacts.model.core.ReservedNames;
import org.metadatacenter.artifacts.model.core.ReservedNames.AttributeValueFieldParent;
import org.metadatacenter.artifacts.model.core.RichTextField;
import org.metadatacenter.artifacts.model.core.RorField;
import org.metadatacenter.artifacts.model.core.RridField;
import org.metadatacenter.artifacts.model.core.SchemaExtensions;
import org.metadatacenter.artifacts.model.core.SectionBreakField;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemporalField;
import org.metadatacenter.artifacts.model.core.TextAreaField;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.YouTubeField;
import org.metadatacenter.artifacts.model.core.fields.InputTimeFormat;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchOperator;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ConstraintLinks;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueSetValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.model.validation.NumericPolicy;
import org.metadatacenter.model.validation.TextPolicy;

import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Generates templates, elements and fields of every field type, with settings the validator accepts.
 *
 * <p>Some of what the builders take is left out. The validator refuses a child whose name contains a dot or
 * begins with {@code @} or {@code $}, a repeated alternate label, a controlled-term action with no source IRI,
 * and an attribute-value field that is hidden or placed on the line of the field before it. A greatest number
 * of values of zero means there is none, and both writers leave it out. Fields bound to a published value
 * constraint are left out, because their rules belong to the revision they are bound to and not to the field.
 */
final class SchemaGenerator
{
  private static final int MAX_CHILDREN = 4;
  private static final int MAX_DEPTH = 2;

  private static final List<XsdNumericDatatype> FRACTIONAL =
    List.of(XsdNumericDatatype.DECIMAL, XsdNumericDatatype.DOUBLE, XsdNumericDatatype.FLOAT);
  private static final List<String> INTEGERS = List.of("0", "1", "-1", "10", "127", "-128");
  private static final List<String> LONGS = List.of("0", "1", "2147483648", "9007199254740993", "-9223372036854775808");
  private static final List<String> FRACTIONS = List.of("0", "1", "0.5", "-0.25", "1.10", "0.10000000000000001", "1E+3",
    "1.5E-7", "123456789.125");

  /** Durations that days alone can express, from the shortest to the longest. */
  private static final List<String> DURATIONS = List.of("P0D", "P1D", "P2D", "P10D", "P400D");

  private final Choices choices;
  private final ValueGenerator values;
  private final Form form;

  /** The field types, the simplest first. Each takes whether the field is the child of a parent. */
  private final List<Function<Boolean, FieldSchemaArtifactBuilder<?>>> dynamicFieldTypes = List.of(
    this::textField, this::textAreaField, this::numericField, this::temporalField, this::durationField,
    this::booleanField, this::controlledTermField, this::linkField, this::rorField, this::orcidField, this::pfasField,
    this::rridField, this::pubMedField, this::nihGrantIdField, this::doiField, this::listField, this::checkboxField,
    this::radioField, this::emailField, this::phoneNumberField);

  private final List<Function<Boolean, FieldSchemaArtifactBuilder<?>>> staticFieldTypes = List.of(
    this::richTextField, this::sectionBreakField, this::pageBreakField, this::imageField, this::youTubeField);

  SchemaGenerator(Choices choices, Form form)
  {
    this.choices = choices;
    this.values = new ValueGenerator(choices);
    this.form = form;
  }

  TemplateSchemaArtifact template()
  {
    TemplateSchemaArtifact.Builder template = TemplateSchemaArtifact.builder().withName(values.text());
    values.sometimes(4, values::text, template::withDescription);
    values.sometimes(4, values::text, template::withIdentifier);
    values.sometimes(3, values::iri, template::withJsonLdId);
    values.sometimes(3, values::version, template::withVersion);
    values.sometimes(3, () -> Status.PUBLISHED, template::withStatus);
    values.sometimes(6, values::iri, template::withPreviousVersion);
    values.sometimes(6, values::iri, template::withDerivedFrom);
    values.sometimes(6, values::iri, template::withCreatedBy);
    values.sometimes(6, values::iri, template::withModifiedBy);
    values.sometimes(4, values::date, template::withCreatedOn);
    values.sometimes(4, values::date, template::withLastUpdatedOn);
    values.sometimes(6, values::language, template::withLanguage);
    values.sometimes(6, values::text, template::withHeader);
    values.sometimes(6, values::text, template::withFooter);
    values.sometimes(6, this::instanceTypes, template::withInstanceJsonLdTypes);
    values.sometimes(6, values::annotations, template::withAnnotations);
    values.sometimes(8, this::extensions, template::withExtensions);
    children(AttributeValueFieldParent.TEMPLATE, 0, new ChildSetter(template::withFieldSchema,
      template::withFieldSchema, template::withFieldSchema, template::withElementSchema, template::withElementSchema,
      template::withElementSchema));
    return template.build();
  }

  ElementSchemaArtifact element()
  {
    return element(false, 0);
  }

  FieldSchemaArtifact field()
  {
    return switch (choices.below(8)) {
      case 6 -> attributeValueField(false).build();
      case 7 -> choices.pick(staticFieldTypes).apply(false).build();
      default -> choices.pick(dynamicFieldTypes).apply(false).build();
    };
  }

  private ElementSchemaArtifact element(boolean nested, int depth)
  {
    ElementSchemaArtifact.Builder element = ElementSchemaArtifact.builder().withName(values.text());
    values.sometimes(4, values::text, element::withDescription);
    values.sometimes(4, values::text, element::withIdentifier);
    values.sometimes(3, values::iri, element::withJsonLdId);
    values.sometimes(3, values::version, element::withVersion);
    values.sometimes(3, () -> Status.PUBLISHED, element::withStatus);
    values.sometimes(6, values::iri, element::withPreviousVersion);
    values.sometimes(6, values::iri, element::withDerivedFrom);
    values.sometimes(6, values::iri, element::withCreatedBy);
    values.sometimes(6, values::iri, element::withModifiedBy);
    values.sometimes(4, values::date, element::withCreatedOn);
    values.sometimes(4, values::date, element::withLastUpdatedOn);
    values.sometimes(6, values::language, element::withLanguage);
    values.sometimes(6, values::text, element::withPreferredLabel);
    values.sometimes(6, this::distinctTexts, element::withAlternateLabels);
    values.sometimes(6, values::text, element::withHeader);
    values.sometimes(6, values::text, element::withFooter);
    values.sometimes(6, this::instanceTypes, element::withInstanceJsonLdTypes);
    values.sometimes(6, values::annotations, element::withAnnotations);
    values.sometimes(8, this::extensions, element::withExtensions);
    if (nested) {
      values.sometimes(4, values::iri, element::withPropertyUri);
      multiplicity(element::withIsMultiple, element::withMinItems, element::withMaxItems);
    }
    children(AttributeValueFieldParent.ELEMENT, depth, new ChildSetter(element::withFieldSchema,
      element::withFieldSchema, element::withFieldSchema, element::withElementSchema, element::withElementSchema,
      element::withElementSchema));
    return element.build();
  }

  private interface WithLabel<C>
  {
    void set(String key, C child, String label);
  }

  private interface WithLabelAndDescription<C>
  {
    void set(String key, C child, String label, String description);
  }

  /** The three ways a parent takes a field and the three it takes an element. */
  private record ChildSetter(BiConsumer<String, FieldSchemaArtifact> field, WithLabel<FieldSchemaArtifact> labelledField,
                             WithLabelAndDescription<FieldSchemaArtifact> describedField,
                             BiConsumer<String, ElementSchemaArtifact> element,
                             WithLabel<ElementSchemaArtifact> labelledElement,
                             WithLabelAndDescription<ElementSchemaArtifact> describedElement) {}

  private void children(AttributeValueFieldParent parent, int depth, ChildSetter setter)
  {
    Set<String> keys = new HashSet<>();
    while (keys.size() < MAX_CHILDREN && choices.below(4) != 0) {
      switch (choices.below(8)) {
        case 5 -> add(key(keys, ReservedNames::isReservedName), choices.pick(staticFieldTypes).apply(true).build(),
          setter.field, setter.labelledField, setter.describedField);
        case 6 -> add(key(keys, name -> ReservedNames.isReservedAttributeValueFieldName(name, parent)),
          attributeValueField(true).build(), setter.field, setter.labelledField, setter.describedField);
        case 7 -> {
          if (depth < MAX_DEPTH)
            add(key(keys, ReservedNames::isReservedName), element(true, depth + 1), setter.element,
              setter.labelledElement, setter.describedElement);
        }
        default -> add(key(keys, ReservedNames::isReservedName), choices.pick(dynamicFieldTypes).apply(true).build(),
          setter.field, setter.labelledField, setter.describedField);
      }
    }
  }

  private String key(Set<String> taken, Predicate<String> reserved)
  {
    return values.freshName(taken, name -> reserved.test(name) || name.startsWith("@") || name.startsWith("$"),
      name -> name.replace('.', '_'));
  }

  /** The YAML form fills an absent description in the parent with the child's own, so JSON alone goes without one. */
  private <C> void add(String key, C child, BiConsumer<String, C> plain, WithLabel<C> labelled,
    WithLabelAndDescription<C> described)
  {
    switch (choices.below(form == Form.JSON ? 3 : 2)) {
      case 1 -> described.set(key, child, values.text(), values.text());
      case 2 -> labelled.set(key, child, values.text());
      default -> plain.accept(key, child);
    }
  }

  private void multiplicity(Consumer<Boolean> isMultiple, Consumer<Integer> minItems, Consumer<Integer> maxItems)
  {
    if (!choices.chance(3))
      return;
    isMultiple.accept(true);
    int least = choices.below(3);
    values.sometimes(2, () -> least, minItems);
    values.sometimes(2, () -> least + 1 + choices.below(3), maxItems);
  }

  /** The settings every field type has. */
  private <B extends FieldSchemaArtifactBuilder<B>> B common(B field)
  {
    field.withName(values.text());
    values.sometimes(4, values::text, field::withDescription);
    values.sometimes(6, values::text, field::withIdentifier);
    values.sometimes(3, values::iri, field::withJsonLdId);
    values.sometimes(4, values::version, field::withVersion);
    values.sometimes(4, () -> Status.PUBLISHED, field::withStatus);
    values.sometimes(8, values::iri, field::withPreviousVersion);
    values.sometimes(8, values::iri, field::withDerivedFrom);
    values.sometimes(8, values::iri, field::withCreatedBy);
    values.sometimes(8, values::iri, field::withModifiedBy);
    values.sometimes(6, values::date, field::withCreatedOn);
    values.sometimes(6, values::date, field::withLastUpdatedOn);
    values.sometimes(6, values::language, field::withLanguage);
    values.sometimes(6, values::text, field::withPreferredLabel);
    values.sometimes(6, this::distinctTexts, field::withAlternateLabels);
    values.sometimes(6, values::annotations, field::withAnnotations);
    values.sometimes(10, this::extensions, field::withExtensions);
    return field;
  }

  /** The settings of a field a user fills in. Whether a value is required is the parent's to say. */
  private <B extends FieldSchemaArtifactBuilder<B>> B dynamic(B field, boolean nested)
  {
    common(field);
    values.sometimes(6, () -> true, field::withHidden);
    if (nested) {
      values.sometimes(3, () -> true, field::withRequiredValue);
      values.sometimes(4, () -> true, field::withRecommendedValue);
      values.sometimes(4, values::iri, field::withPropertyUri);
    }
    return field;
  }

  private <B extends FieldSchemaArtifactBuilder<B>> B repeatable(B field, boolean nested)
  {
    dynamic(field, nested);
    if (nested)
      multiplicity(field::withIsMultiple, field::withMinItems, field::withMaxItems);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> textField(boolean nested)
  {
    TextField.TextFieldBuilder field = repeatable(TextField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    values.sometimes(6, () -> true, field::withValueRecommendationEnabled);
    if (choices.chance(5))
      field.withRegex(choices.pick(List.of("^[a-z]+$", "\\d{3}-\\d{4}", "a|b", "[^\"']*")));
    else
      lengthsAround(values.optional(3, values::text), field::withDefaultValue, field::withMinLength, field::withMaxLength);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> textAreaField(boolean nested)
  {
    TextAreaField.TextAreaFieldBuilder field = repeatable(TextAreaField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    lengthsAround(values.optional(3, values::text), field::withDefaultValue, field::withMinLength, field::withMaxLength);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> emailField(boolean nested)
  {
    EmailField.EmailFieldBuilder field = repeatable(EmailField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    lengthsAround(values.optional(3, () -> choices.pick(List.of("a@example.org", "a.b+c@sub.example.org"))),
      field::withDefaultValue, field::withMinLength, field::withMaxLength);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> phoneNumberField(boolean nested)
  {
    PhoneNumberField.PhoneNumberFieldBuilder field = repeatable(PhoneNumberField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    lengthsAround(values.optional(3, () -> choices.pick(List.of("5550100", "+1 (650) 555-0100", "0123"))),
      field::withDefaultValue, field::withMinLength, field::withMaxLength);
    return field;
  }

  private void lengthsAround(Optional<String> defaultValue, Consumer<String> setDefault,
    Consumer<Integer> setMin, Consumer<Integer> setMax)
  {
    defaultValue.ifPresent(setDefault);
    int length = defaultValue.map(TextPolicy::codePointLength).orElse(3);
    values.sometimes(4, () -> Math.max(0, length - choices.below(3)), setMin);
    values.sometimes(4, () -> length + choices.below(3), setMax);
  }

  private FieldSchemaArtifactBuilder<?> numericField(boolean nested)
  {
    NumericField.NumericFieldBuilder field = repeatable(NumericField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    XsdNumericDatatype type = choices.pick(List.of(XsdNumericDatatype.values()));
    field.withNumericType(type);
    boolean fractional = FRACTIONAL.contains(type);
    List<String> pool = fractional ? FRACTIONS : type == XsdNumericDatatype.LONG ? LONGS : INTEGERS;
    // Of three numbers in order, the outer two bound the field and the middle one is its default.
    List<BigDecimal> ordered = List.of(new BigDecimal(choices.pick(pool)), new BigDecimal(choices.pick(pool)),
      new BigDecimal(choices.pick(pool))).stream().sorted().toList();
    List<BigDecimal> used = new ArrayList<>();
    values.sometimes(3, () -> number(ordered.get(0), used), field::withMinValue);
    values.sometimes(3, () -> number(ordered.get(1), used), field::withDefaultValue);
    values.sometimes(3, () -> number(ordered.get(2), used), field::withMaxValue);
    int places = used.stream().mapToInt(value -> Math.max(0, value.stripTrailingZeros().scale())).max().orElse(0);
    values.sometimes(4, () -> fractional ? places + choices.below(3) : 0, field::withDecimalPlaces);
    values.sometimes(4, values::text, field::withUnitOfMeasure);
    return field;
  }

  private static Number number(BigDecimal value, List<BigDecimal> used)
  {
    used.add(value);
    return NumericPolicy.number(value.toString());
  }

  private FieldSchemaArtifactBuilder<?> temporalField(boolean nested)
  {
    TemporalField.TemporalFieldBuilder field = repeatable(TemporalField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    XsdTemporalDatatype type = choices.pick(List.of(XsdTemporalDatatype.values()));
    Map<TemporalGranularity, String> examples = temporalExamples(type);
    TemporalGranularity granularity = choices.pick(List.copyOf(examples.keySet()));
    field.withTemporalType(type).withTemporalGranularity(granularity);
    String example = examples.get(granularity);
    boolean hasTime = granularity.compareTo(TemporalGranularity.DAY) > 0;
    if (hasTime) {
      values.sometimes(3, () -> choices.pick(List.of(InputTimeFormat.values())), field::withInputTimeFormat);
      switch (choices.below(4)) {
        case 2 -> field.withTimeZoneEnabled(false);
        case 3 -> {
          field.withTimeZoneEnabled(true);
          example += choices.pick(List.of("", "Z", "-08:00"));
        }
        default -> {}
      }
    }
    if (choices.chance(3))
      field.withDefaultValue(example);
    return field;
  }

  /** Each granularity a temporal type allows, with a default written to that granularity. */
  private static Map<TemporalGranularity, String> temporalExamples(XsdTemporalDatatype type)
  {
    Map<TemporalGranularity, String> examples = new LinkedHashMap<>();
    String date = switch (type) {
      case DATE -> {
        examples.put(TemporalGranularity.DAY, "2024-02-29");
        examples.put(TemporalGranularity.MONTH, "2024-02");
        examples.put(TemporalGranularity.YEAR, "2024");
        yield "";
      }
      case DATETIME -> {
        examples.put(TemporalGranularity.DAY, "2024-02-29");
        yield "2024-02-29T";
      }
      case TIME -> "";
    };
    if (type != XsdTemporalDatatype.DATE) {
      examples.put(TemporalGranularity.HOUR, date + "09");
      examples.put(TemporalGranularity.MINUTE, date + "09:30");
      examples.put(TemporalGranularity.SECOND, date + "09:30:15");
      examples.put(TemporalGranularity.DECIMAL_SECOND, date + "09:30:15.250");
    }
    return examples;
  }

  private FieldSchemaArtifactBuilder<?> durationField(boolean nested)
  {
    DurationField.DurationFieldBuilder field = repeatable(DurationField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    List<Integer> ordered = List.of(choices.below(DURATIONS.size()), choices.below(DURATIONS.size()),
      choices.below(DURATIONS.size())).stream().sorted().toList();
    values.sometimes(3, () -> DURATIONS.get(ordered.get(0)), field::withMinValue);
    values.sometimes(3, () -> DURATIONS.get(ordered.get(1)), field::withDefaultValue);
    values.sometimes(3, () -> DURATIONS.get(ordered.get(2)), field::withMaxValue);
    values.sometimes(3, () -> choices.pick(List.of(TemporalGranularity.DAY, TemporalGranularity.MONTH,
      TemporalGranularity.YEAR)), field::withCoarsestGranularity);
    values.sometimes(3, () -> choices.pick(List.of(TemporalGranularity.DAY, TemporalGranularity.HOUR,
      TemporalGranularity.SECOND, TemporalGranularity.DECIMAL_SECOND)), field::withFinestGranularity);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> booleanField(boolean nested)
  {
    BooleanField.BooleanFieldBuilder field = repeatable(BooleanField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    values.sometimes(3, () -> choices.chance(2), field::withDefaultValue);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> controlledTermField(boolean nested)
  {
    ControlledTermField.ControlledTermFieldBuilder field = repeatable(ControlledTermField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    values.sometimes(6, () -> true, field::withValueRecommendationEnabled);
    values.sometimes(6, () -> true, field::withIncludeInactive);
    do {
      switch (choices.below(4)) {
        case 1 -> field.withValueSetValueConstraint(new ValueSetValueConstraint(values.iri(), values.iri().toString(),
          values.text(), values.optional(3, () -> choices.below(100)), values.optional(4, values::iri),
          values.optional(4, values::text), values.optional(4, values::vocabularyVersion),
          values.optional(5, this::links), exclusions()));
        case 2 -> field.withClassValueConstraint(new ClassValueConstraint(values.iri(), values.text(), values.text(),
          values.text(), choices.pick(List.of(ValueType.values())), values.optional(4, values::iri),
          values.optional(4, values::text), values.optional(4, values::vocabularyVersion),
          values.optional(5, this::links)));
        case 3 -> field.withBranchValueConstraint(new BranchValueConstraint(values.iri(), values.text(), values.text(),
          values.text(), choices.below(5), values.optional(4, values::iri), values.optional(4, values::text),
          values.optional(4, values::vocabularyVersion), values.optional(5, this::links),
          values.optional(4, () -> choices.pick(List.of(BranchOperator.values())))));
        default -> field.withOntologyValueConstraint(new OntologyValueConstraint(values.optional(3, values::iri),
          values.text(), values.text(), values.optional(3, () -> choices.below(100)), values.optional(4, values::iri),
          values.optional(4, values::text), values.optional(4, values::vocabularyVersion),
          values.optional(5, this::links), exclusions()));
      }
    } while (choices.chance(3));
    while (choices.chance(5)) {
      field.withValueConstraintsAction(values.iri(), values.text(), choices.pick(List.of(ValueType.values())),
        choices.pick(List.of(ValueConstraintsActionType.values())), values.iri(), choices.below(5));
    }
    if (choices.chance(4))
      field.withDefaultValue(values.iri(), values.text());
    return field;
  }

  private List<URI> exclusions()
  {
    List<URI> exclusions = new ArrayList<>();
    while (choices.chance(5)) {
      URI exclusion = values.iri();
      if (!exclusions.contains(exclusion))
        exclusions.add(exclusion);
    }
    return exclusions;
  }

  private ConstraintLinks links()
  {
    return new ConstraintLinks("https://example.org/page", choices.chance(2) ? "https://example.org/icon.png" : null);
  }

  private FieldSchemaArtifactBuilder<?> linkField(boolean nested)
  {
    LinkField.LinkFieldBuilder field = repeatable(LinkField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    values.sometimes(3, values::iri, field::withDefaultValue);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> rorField(boolean nested)
  {
    RorField.RorFieldBuilder field = repeatable(RorField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    values.sometimes(3, () -> URI.create("https://ror.org/00f54p054"), field::withDefaultValue);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> orcidField(boolean nested)
  {
    OrcidField.OrcidFieldBuilder field = repeatable(OrcidField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    values.sometimes(3, () -> URI.create("https://orcid.org/0000-0002-1825-0097"), field::withDefaultValue);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> pfasField(boolean nested)
  {
    PfasField.PfasFieldBuilder field = repeatable(PfasField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    values.sometimes(3, () -> URI.create("https://comptox.epa.gov/dashboard/chemical/details/DTXSID8031865"),
      field::withDefaultValue);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> rridField(boolean nested)
  {
    RridField.RridFieldBuilder field = repeatable(RridField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    values.sometimes(3, () -> URI.create("https://identifiers.org/RRID:AB_90755"), field::withDefaultValue);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> pubMedField(boolean nested)
  {
    PubMedField.PubMedFieldBuilder field = repeatable(PubMedField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    values.sometimes(3, () -> URI.create("https://pubmed.ncbi.nlm.nih.gov/12345678"), field::withDefaultValue);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> nihGrantIdField(boolean nested)
  {
    NihGrantIdField.NihGrantIdFieldBuilder field = repeatable(NihGrantIdField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    values.sometimes(3, () -> URI.create("https://reporter.nih.gov/project-details/10000001"), field::withDefaultValue);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> doiField(boolean nested)
  {
    DoiField.DoiFieldBuilder field = repeatable(DoiField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    values.sometimes(3, () -> URI.create("https://doi.org/10.82658/8vc1-abcd"), field::withDefaultValue);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> listField(boolean nested)
  {
    ListField.ListFieldBuilder field = dynamic(ListField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    boolean several = choices.chance(2);
    field.withMultipleChoice(several);
    options(several, field::withOption, field::withOption, field::withDefaultValue);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> checkboxField(boolean nested)
  {
    CheckboxField.CheckboxFieldBuilder field = dynamic(CheckboxField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    options(true, field::withOption, field::withOption, field::withDefaultValue);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> radioField(boolean nested)
  {
    RadioField.RadioFieldBuilder field = dynamic(RadioField.builder(), nested);
    values.sometimes(5, () -> true, field::withContinuePreviousLine);
    options(false, field::withOption, field::withOption, field::withDefaultValue);
    return field;
  }

  private void options(boolean several, Consumer<String> unstated,
    BiConsumer<String, Boolean> stated, Consumer<String> setDefault)
  {
    Set<String> labels = new LinkedHashSet<>();
    boolean selected = false;
    do {
      String label = values.freshName(labels, name -> false);
      switch (choices.below(4)) {
        case 2 -> stated.accept(label, false);
        case 3 -> {
          stated.accept(label, several || !selected);
          selected = true;
        }
        default -> unstated.accept(label);
      }
    } while (labels.size() < 4 && choices.chance(2));
    if (!selected && choices.chance(4))
      setDefault.accept(choices.pick(List.copyOf(labels)));
  }

  private FieldSchemaArtifactBuilder<?> attributeValueField(boolean nested)
  {
    AttributeValueField.AttributeValueFieldBuilder field = common(AttributeValueField.builder());
    if (nested)
      values.sometimes(4, values::iri, field::withPropertyUri);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> richTextField(boolean nested)
  {
    RichTextField.RichTextFieldBuilder field = common(RichTextField.builder());
    values.sometimes(6, () -> true, field::withHidden);
    values.sometimes(2, this::markup, field::withContent);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> sectionBreakField(boolean nested)
  {
    SectionBreakField.SectionBreakFieldBuilder field = common(SectionBreakField.builder());
    values.sometimes(6, () -> true, field::withHidden);
    values.sometimes(2, this::markup, field::withContent);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> pageBreakField(boolean nested)
  {
    PageBreakField.PageBreakFieldBuilder field = common(PageBreakField.builder());
    values.sometimes(6, () -> true, field::withHidden);
    values.sometimes(2, this::markup, field::withContent);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> imageField(boolean nested)
  {
    ImageField.ImageFieldBuilder field = common(ImageField.builder());
    values.sometimes(6, () -> true, field::withHidden);
    values.sometimes(2, () -> "https://example.org/a.png", field::withContent);
    values.sometimes(3, () -> 1 + choices.below(800), field::withWidth);
    values.sometimes(3, () -> 1 + choices.below(800), field::withHeight);
    return field;
  }

  private FieldSchemaArtifactBuilder<?> youTubeField(boolean nested)
  {
    YouTubeField.YouTubeFieldBuilder field = common(YouTubeField.builder());
    values.sometimes(6, () -> true, field::withHidden);
    values.sometimes(2, () -> "dQw4w9WgXcQ", field::withContent);
    values.sometimes(3, () -> 1 + choices.below(800), field::withWidth);
    values.sometimes(3, () -> 1 + choices.below(800), field::withHeight);
    return field;
  }

  private String markup()
  {
    return choices.chance(2) ? "<p class=\"a\">b &amp; c</p>\n<br/>" : values.text();
  }

  private List<String> distinctTexts()
  {
    Set<String> texts = new LinkedHashSet<>();
    do
      texts.add(values.text());
    while (choices.chance(3));
    return List.copyOf(texts);
  }

  private List<URI> instanceTypes()
  {
    List<URI> types = new ArrayList<>(List.of(values.iri()));
    while (choices.chance(3)) {
      URI type = values.iri();
      if (!types.contains(type))
        types.add(type);
    }
    return types;
  }

  private SchemaExtensions extensions()
  {
    LinkedHashMap<String, URI> prefixes = new LinkedHashMap<>();
    prefixes.put("ex", URI.create("https://example.org/ns#"));
    ObjectNode properties = JsonNodeFactory.instance.objectNode();
    do
      properties.set("ex:" + choices.pick(List.of("note", "rank", "a.b")), extensionValue(0));
    while (choices.chance(3));
    return new SchemaExtensions(prefixes, properties);
  }

  private JsonNode extensionValue(int depth)
  {
    JsonNodeFactory json = JsonNodeFactory.instance;
    return switch (choices.below(depth < 2 ? 5 : 3)) {
      case 1 -> json.booleanNode(choices.chance(2));
      case 2 -> json.numberNode(choices.below(1000));
      case 3 -> json.arrayNode().add(extensionValue(depth + 1));
      case 4 -> json.objectNode().set(values.text(), extensionValue(depth + 1));
      default -> json.textNode(values.text());
    };
  }
}
