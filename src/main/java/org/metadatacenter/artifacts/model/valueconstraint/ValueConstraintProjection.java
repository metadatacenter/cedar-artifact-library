package org.metadatacenter.artifacts.model.valueconstraint;

import org.metadatacenter.artifacts.model.core.fields.constraints.BooleanValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.DurationValueConstraints;
import org.metadatacenter.artifacts.model.core.ChildSchemaArtifact;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.ParentSchemaArtifact;
import org.metadatacenter.artifacts.model.core.SchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.fields.ControlledTermDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.NumericDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.TemporalDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.TextDefaultValue;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.NumericValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.TemporalValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.TextValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBindings.BindableKind;

import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Builds a bound field's effective rules from the exact revision it identifies, and checks stored rules against it.
 *
 * <p>A projection copies the revision's rules into the field's value constraints and keeps everything the field
 * says of itself: requiredness, recommendation and default, as well as name, description, labels and UI. A numeric
 * rule's {@code datatype}, {@code unit} and {@code decimalPlaces} become the field's {@code numberType},
 * {@code unitOfMeasure} and {@code decimalPlace}. A temporal rule's {@code datatype} becomes the field's
 * {@code temporalType}. Legacy revisions leave precision and zone on the field. New revisions own both,
 * while clock formatting stays on the field. Duration rules project their datatype as {@code durationType}. A flat
 * coded rule's entries become the field's grouped ontologies, classes and branches, with every pin intact. A
 * composed coded rule keeps its {@code values} and {@code exclude} operands as stated, and each reference among
 * them carries the referenced revision's rules, themselves resolved. The snapshot is therefore self-contained: it
 * can be evaluated without access to any referenced revision, including one the template's readers cannot see.
 *
 * <p>Resolution never fetches anything. It asks the supplied {@link ValueConstraintResolver} once per distinct
 * revision, refuses a revision that is not the exact published one the binding or reference identifies, refuses a
 * reference to a value constraint that is not coded or that refers back to itself, and refuses a stored snapshot
 * that differs from the projection. A field with no binding passes through unchanged.
 */
public final class ValueConstraintProjection
{
  private ValueConstraintProjection() {}

  /**
   * The bounds a single resolution respects: the number of distinct value constraints it uses, bindings and
   * references together, and the depth to which schemas, and references within coded rules, nest.
   */
  public record Limits(int maxDependencies, int maxDepth)
  {
    public static final Limits DEFAULT = new Limits(256, 32);

    public Limits
    {
      if (maxDependencies < 0 || maxDepth < 0)
        throw new IllegalArgumentException("limits must not be negative");
    }
  }

  /**
   * A field's value constraints with the revision's rules in place of any it held, and its own settings kept.
   */
  public static ValueConstraints effectiveConstraints(BindableKind kind, ValueConstraintRules rules,
    Optional<ValueConstraints> local)
  {
    boolean required = local.map(ValueConstraints::requiredValue).orElse(false);
    boolean recommended = local.map(ValueConstraints::recommendedValue).orElse(false);
    boolean multipleChoice = local.map(ValueConstraints::multipleChoice).orElse(false);
    return switch (kind) {
      case TEXT -> {
        ValueConstraintRules.StringRules string = (ValueConstraintRules.StringRules) rules;
        Optional<TextDefaultValue> defaultValue = local.map(ValueConstraints::asTextValueConstraints)
          .flatMap(TextValueConstraints::defaultValue);
        yield TextValueConstraints.create(string.minLength(), string.maxLength(), defaultValue, List.of(), required,
          recommended, multipleChoice, string.regex());
      }
      case NUMERIC -> {
        ValueConstraintRules.NumericRules numeric = (ValueConstraintRules.NumericRules) rules;
        Optional<NumericDefaultValue> defaultValue = local.map(ValueConstraints::asNumericValueConstraints)
          .flatMap(NumericValueConstraints::defaultValue);
        yield NumericValueConstraints.create(numeric.numberType(), numeric.minValue(), numeric.maxValue(),
          numeric.decimalPlaces(), numeric.unit(), defaultValue, required, recommended, multipleChoice);
      }
      case BOOLEAN -> BooleanValueConstraints.create((ValueConstraintRules.BooleanRules) rules,
        local.map(ValueConstraints::asBooleanValueConstraints).flatMap(BooleanValueConstraints::defaultValue),
        required, recommended, multipleChoice);
      case DURATION -> DurationValueConstraints.create((ValueConstraintRules.DurationRules) rules,
        local.map(ValueConstraints::asDurationValueConstraints).flatMap(DurationValueConstraints::defaultValue),
        required, recommended, multipleChoice);
      case TEMPORAL -> {
        ValueConstraintRules.TemporalRules temporal = (ValueConstraintRules.TemporalRules) rules;
        Optional<TemporalDefaultValue> defaultValue = local.map(ValueConstraints::asTemporalValueConstraints)
          .flatMap(TemporalValueConstraints::defaultValue);
        yield TemporalValueConstraints.create(temporal, defaultValue, required, recommended,
          multipleChoice);
      }
      case CONTROLLED_TERM -> {
        ValueConstraintRules.CodedRules coded = (ValueConstraintRules.CodedRules) rules;
        if (coded.isComposed()) {
          if (!coded.isSelfContained())
            throw new ValueConstraintException(ValueConstraintFailure.UNRESOLVED_REFERENCE,
              "a composed rule's references are resolved before it is projected", "/values");
          yield ControlledTermValueConstraints.createComposed(coded,
            local.map(ValueConstraints::asControlledTermValueConstraints)
              .flatMap(ControlledTermValueConstraints::defaultValue), required, recommended, multipleChoice);
        }
        List<OntologyValueConstraint> ontologies = new ArrayList<>();
        List<ClassValueConstraint> classes = new ArrayList<>();
        List<BranchValueConstraint> branches = new ArrayList<>();
        for (ValueConstraintRules.CodedOperand operand : coded.values()) {
          switch (operand) {
            case ValueConstraintRules.CodedOperand.OntologyOperand o -> ontologies.add(o.constraint());
            case ValueConstraintRules.CodedOperand.ClassOperand c -> classes.add(c.constraint());
            case ValueConstraintRules.CodedOperand.BranchOperand b -> branches.add(b.constraint());
            default -> { }
          }
        }
        Optional<ControlledTermDefaultValue> defaultValue = local.map(ValueConstraints::asControlledTermValueConstraints)
          .flatMap(ControlledTermValueConstraints::defaultValue);
        yield ControlledTermValueConstraints.create(ontologies, List.of(), classes, branches, defaultValue, List.of(),
          required, recommended, multipleChoice, coded.includeInactive());
      }
    };
  }

  /**
   * The bound field with its effective rules from {@code revision}. A field that already holds a snapshot is
   * returned unchanged when the snapshot matches, and refused when it does not.
   */
  public static FieldSchemaArtifact project(FieldSchemaArtifact field, ValueConstraintArtifact revision)
  {
    return project(field, revision, ValueConstraintResolver.none());
  }

  /**
   * The bound field with its effective rules from {@code revision}, with each reference of a composed coded rule
   * resolved through {@code resolver}.
   */
  public static FieldSchemaArtifact project(FieldSchemaArtifact field, ValueConstraintArtifact revision,
    ValueConstraintResolver resolver)
  {
    return new Session(resolver, Limits.DEFAULT).project(field, revision, "/");
  }

  /** Explicitly replace a resolved binding, validating the field's own default against the new revision. */
  public static FieldSchemaArtifact rebind(FieldSchemaArtifact field, ValueConstraintReference reference,
    ValueConstraintArtifact revision)
  {
    return rebind(field, reference, revision, ValueConstraintResolver.none());
  }

  /**
   * Explicitly replace a resolved binding, with each reference of a composed coded rule resolved through
   * {@code resolver}.
   */
  public static FieldSchemaArtifact rebind(FieldSchemaArtifact field, ValueConstraintReference reference,
    ValueConstraintArtifact revision, ValueConstraintResolver resolver)
  {
    requireResolved(field);
    if (field.valueConstraintBinding().isEmpty())
      throw new IllegalArgumentException("Expected a bound field");
    BindableKind kind = ValueConstraintBindings.kindOf(field).orElseThrow();
    checkRevision(reference, revision, kind, "/");
    if (field.valueConstraintBinding().get().reference().equals(reference))
      return project(field, revision, resolver);
    // Only a change of revision can introduce a new datatype while inheriting the old precision.
    // Continue reading stored datatype-only bindings with their original presentation.
    if (revision.rules() instanceof ValueConstraintRules.TemporalRules target && target.granularity().isEmpty()
      && !ValueConstraintRules.TemporalRules.compatible(target.temporalType(), field.fieldUi().asTemporalFieldUi().temporalGranularity()))
      throw new ValueConstraintException(ValueConstraintFailure.INCOMPATIBLE_DATATYPE,
        "The existing granularity is incompatible with " + target.datatype(), "/granularity");
    ValueConstraintRules rules = new Session(resolver, Limits.DEFAULT).rulesOf(reference, revision, "/");
    ValueConstraints effective = effectiveConstraints(kind, rules, field.valueConstraints());
    return field.withValueConstraintBinding(Optional.of(ValueConstraintBinding.snapshot(reference)),
      Optional.of(effective));
  }

  /**
   * The rules with every reference of a composed coded rule, at any depth, carrying the referenced revision's
   * rules. Rules that hold no reference are returned unchanged.
   */
  public static ValueConstraintRules resolveRules(ValueConstraintRules rules, ValueConstraintResolver resolver)
  {
    return resolveRules(rules, resolver, Limits.DEFAULT);
  }

  public static ValueConstraintRules resolveRules(ValueConstraintRules rules, ValueConstraintResolver resolver,
    Limits limits)
  {
    Objects.requireNonNull(rules, "rules");
    Objects.requireNonNull(resolver, "resolver");
    Objects.requireNonNull(limits, "limits");
    if (!(rules instanceof ValueConstraintRules.CodedRules coded))
      return rules;
    return new Session(resolver, limits).resolveCoded(coded, "/", new LinkedHashSet<>(), 1);
  }

  /** Refuses a revision that is not exactly the published one the reference identifies or does not suit the field. */
  public static void checkRevision(ValueConstraintReference reference, ValueConstraintArtifact revision,
    BindableKind kind, String path)
  {
    if (!revision.jsonLdId().map(reference.id()::equals).orElse(false))
      throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_UNAVAILABLE,
        "the supplied revision is not " + reference.id(), path + "constraint/id");
    if (!revision.version().map(reference.version()::equals).orElse(false))
      throw new ValueConstraintException(ValueConstraintFailure.VERSION_MISMATCH,
        "the binding states version " + reference.version() + " but the revision is "
          + revision.version().map(Object::toString).orElse("unversioned"), path + "constraint/version");
    if (!revision.status().map(status -> status.isPublished()).orElse(false))
      throw new ValueConstraintException(ValueConstraintFailure.NOT_PUBLISHED,
        "a binding must identify a published revision", path + "constraint/id");
    if (!ValueConstraintBindings.suits(kind, revision.rules()))
      throw new ValueConstraintException(ValueConstraintFailure.INCOMPATIBLE_DATATYPE,
        "a " + kind.yamlType() + " cannot use a value constraint of datatype " + revision.datatype(),
        path + "constraint");
  }

  /** Whether two value constraints of one kind state the same rules, whatever their field-local settings. */
  public static boolean sameRules(BindableKind kind, @Nullable ValueConstraints stored,
    @Nullable ValueConstraints effective)
  {
    if (stored == null || effective == null)
      return stored == effective;
    return switch (kind) {
      case TEXT -> {
        TextValueConstraints a = stored.asTextValueConstraints();
        TextValueConstraints b = effective.asTextValueConstraints();
        yield a.minLength().equals(b.minLength()) && a.maxLength().equals(b.maxLength()) && a.regex()
          .equals(b.regex()) && a.literals().equals(b.literals());
      }
      case NUMERIC -> {
        NumericValueConstraints a = stored.asNumericValueConstraints();
        NumericValueConstraints b = effective.asNumericValueConstraints();
        yield a.numberType() == b.numberType() && a.unitOfMeasure().equals(b.unitOfMeasure())
          && a.decimalPlace().equals(b.decimalPlace()) && sameNumber(a.minValue(), b.minValue())
          && sameNumber(a.maxValue(), b.maxValue());
      }
      case BOOLEAN, DURATION, TEMPORAL -> storedRules(kind, stored).equals(storedRules(kind, effective));
      case CONTROLLED_TERM -> {
        ControlledTermValueConstraints a = stored.asControlledTermValueConstraints();
        ControlledTermValueConstraints b = effective.asControlledTermValueConstraints();
        yield a.ontologies().equals(b.ontologies()) && a.classes().equals(b.classes())
          && a.branches().equals(b.branches()) && a.valueSets().equals(b.valueSets())
          && a.actions().equals(b.actions()) && a.includeInactive() == b.includeInactive()
          && a.values().equals(b.values()) && a.exclude().equals(b.exclude());
      }
    };
  }

  private static boolean sameNumber(Optional<Number> a, Optional<Number> b)
  {
    if (a.isEmpty() || b.isEmpty())
      return a.isEmpty() && b.isEmpty();
    return new BigDecimal(a.get().toString()).compareTo(new BigDecimal(b.get().toString())) == 0;
  }

  /**
   * The artifact with every unresolved binding, at any depth, projected from the resolver's revisions, and every
   * snapshot checked against them. Each distinct revision is looked up once.
   */
  public static <T extends SchemaArtifact> T resolve(T artifact, ValueConstraintResolver resolver)
  {
    return resolve(artifact, resolver, Limits.DEFAULT);
  }

  @SuppressWarnings("unchecked")
  public static <T extends SchemaArtifact> T resolve(T artifact, ValueConstraintResolver resolver, Limits limits)
  {
    Objects.requireNonNull(resolver, "resolver");
    Objects.requireNonNull(limits, "limits");
    Session session = new Session(resolver, limits);
    return (T) session.walk(artifact, "/", 0);
  }

  /**
   * Resolve a write against the trusted, revision-checked preimage of this same document.
   * Only the same occurrence with a stable field IRI and the same exact binding may reuse
   * its rules. A pasted occurrence, a new document or a changed reference calls the resolver.
   */
  @SuppressWarnings("unchecked")
  public static <T extends SchemaArtifact> T resolveForUpdate(T submitted, SchemaArtifact stored,
                                                             ValueConstraintResolver resolver)
  {
    requireResolved(stored);
    requireRetainedBindings(stored, submitted);
    Session session = new Session(resolver, Limits.DEFAULT);
    session.retained.putAll(occurrences(stored));
    return (T) session.walk(submitted, "/", 0);
  }

  private static ValueConstraintRules storedRules(BindableKind kind, ValueConstraints constraints)
  {
    return switch (kind) {
      case TEXT -> {
        var text = constraints.asTextValueConstraints();
        yield new ValueConstraintRules.StringRules(text.minLength(), text.maxLength(), text.regex());
      }
      case NUMERIC -> {
        var number = constraints.asNumericValueConstraints();
        yield new ValueConstraintRules.NumericRules(number.numberType(), number.unitOfMeasure(),
          number.minValue(), number.maxValue(), number.decimalPlace());
      }
      case BOOLEAN -> constraints.asBooleanValueConstraints().rules();
      case DURATION -> constraints.asDurationValueConstraints().rules();
      case TEMPORAL -> constraints.asTemporalValueConstraints().rules();
      case CONTROLLED_TERM -> {
        var terms = constraints.asControlledTermValueConstraints();
        if (terms.isComposed())
          yield terms.composedRules().orElseThrow();
        List<ValueConstraintRules.CodedOperand> values = new ArrayList<>();
        terms.ontologies().forEach(v -> values.add(new ValueConstraintRules.CodedOperand.OntologyOperand(v)));
        terms.classes().forEach(v -> values.add(new ValueConstraintRules.CodedOperand.ClassOperand(v)));
        terms.branches().forEach(v -> values.add(new ValueConstraintRules.CodedOperand.BranchOperand(v)));
        yield new ValueConstraintRules.CodedRules(values, terms.includeInactive());
      }
    };
  }

  /**
   * Refuses an artifact that holds, at any depth, a binding whose rules are not present. Such an artifact can be
   * inspected and rendered as YAML, but its JSON form and its instances need the dependency.
   */
  public static void requireResolved(SchemaArtifact artifact)
  {
    walkBindings(artifact, "/", (field, path) -> {
      if (!field.valueConstraintBinding().orElseThrow().isResolved())
        throw new ValueConstraintException(ValueConstraintFailure.UNRESOLVED_REFERENCE,
          "the field's rules come from " + field.valueConstraintBinding().get().reference()
            + ", which has not been supplied", path + "constraint");
    });
  }

  /** Every distinct reference the artifact holds, at any depth, in document order. */
  public static Set<ValueConstraintReference> references(SchemaArtifact artifact)
  {
    Set<ValueConstraintReference> references = new LinkedHashSet<>();
    walkBindings(artifact, "/", (field, path) -> references.add(field.valueConstraintBinding().get().reference()));
    return references;
  }

  /**
   * Guard the binding on a retained field, even if its key or enclosing element changed. First
   * reserve unchanged occurrences. A remaining occurrence may be matched by its field IRI, never
   * by label or ordinal. Removing a field is allowed. New, moved and rebound uses need resolution.
   */
  public static List<String> requireRetainedBindings(SchemaArtifact prior, SchemaArtifact updated)
  {
    Map<String, FieldSchemaArtifact> before = occurrences(prior);
    Map<String, FieldSchemaArtifact> after = occurrences(updated);
    // Preserve the exact IRI spelling used by both the stored JSON and TypeScript model.
    Map<String, FieldSchemaArtifact> unmatched = new HashMap<>();
    Set<String> ambiguous = new LinkedHashSet<>();
    List<String> newUses = new ArrayList<>();
    for (var entry : before.entrySet()) {
      String path = entry.getKey();
      FieldSchemaArtifact old = entry.getValue();
      FieldSchemaArtifact now = after.get(path);
      if (now != null && (old.jsonLdId().isEmpty() || now.jsonLdId().isEmpty()
          || old.jsonLdId().get().toString().equals(now.jsonLdId().get().toString()))) {
        requireBinding(old, now, path);
        if (now.valueConstraintBinding().isPresent() && !now.valueConstraintBinding().map(b -> b.reference())
            .equals(old.valueConstraintBinding().map(b -> b.reference())))
          newUses.add(path);
        after.remove(path);
      } else if (old.jsonLdId().isPresent()) {
        String id = old.jsonLdId().get().toString();
        FieldSchemaArtifact other = unmatched.putIfAbsent(id, old);
        if (other != null && (other.valueConstraintBinding().isPresent() || old.valueConstraintBinding().isPresent()))
          ambiguous.add(id);
      }
    }
    for (var entry : after.entrySet()) {
      String path = entry.getKey();
      FieldSchemaArtifact now = entry.getValue();
      if (now.jsonLdId().isPresent()) {
        String id = now.jsonLdId().get().toString();
        if (ambiguous.contains(id))
          throw new ValueConstraintException(ValueConstraintFailure.AMBIGUOUS_BINDING,
            "multiple prior occurrences of " + id + " could have this binding", path + "constraint");
        FieldSchemaArtifact old = unmatched.get(id);
        if (old != null)
          requireBinding(old, now, path);
      }
      if (now.valueConstraintBinding().isPresent())
        newUses.add(path);
    }
    return newUses;
  }

  private static void requireBinding(FieldSchemaArtifact old, FieldSchemaArtifact now, String path)
  {
    if (old.valueConstraintBinding().isPresent() && now.valueConstraintBinding().isEmpty())
      throw new ValueConstraintException(ValueConstraintFailure.DETACHED_BINDING,
        "the update removes the binding to " + old.valueConstraintBinding().get().reference()
          + "; replacing it needs an explicit operation", path + "constraint");
  }

  private static Map<String, FieldSchemaArtifact> occurrences(SchemaArtifact artifact)
  {
    Map<String, FieldSchemaArtifact> occurrences = new LinkedHashMap<>();
    collectOccurrences(artifact, "/", occurrences);
    return occurrences;
  }

  private static void collectOccurrences(SchemaArtifact artifact, String path, Map<String, FieldSchemaArtifact> into)
  {
    switch (artifact) {
      case FieldSchemaArtifact field -> into.put(path, field);
      case ParentSchemaArtifact parent -> {
        for (Map.Entry<String, ChildSchemaArtifact> child : parent.getChildSchemas().entrySet())
          collectOccurrences(child.getValue(), path + "children/" + escape(child.getKey()) + "/", into);
      }
      default -> { }
    }
  }

  private interface BindingVisitor
  {
    void visit(FieldSchemaArtifact field, String path);
  }

  private static void walkBindings(SchemaArtifact artifact, String path, BindingVisitor visitor)
  {
    switch (artifact) {
      case FieldSchemaArtifact field -> {
        if (field.valueConstraintBinding().isPresent())
          visitor.visit(field, path);
      }
      case ParentSchemaArtifact parent -> {
        for (Map.Entry<String, ChildSchemaArtifact> child : parent.getChildSchemas().entrySet())
          walkBindings(child.getValue(), path + "children/" + escape(child.getKey()) + "/", visitor);
      }
      default -> { }
    }
  }

  private static String escape(String key)
  {
    return key.replace("~", "~0").replace("/", "~1");
  }

  /** One resolution: its resolver, bounds and the revisions already looked up. */
  private static final class Session
  {
    private final Map<String, FieldSchemaArtifact> retained = new HashMap<>();
    private final ValueConstraintResolver resolver;
    private final Limits limits;
    private final Map<URI, Optional<ValueConstraintArtifact>> looked = new HashMap<>();
    private final Set<ValueConstraintReference> distinct = new LinkedHashSet<>();
    private final Map<ValueConstraintReference, ValueConstraintRules.CodedRules> resolvedRules = new HashMap<>();
    /** For each resolved reference, how deep the references within its rules nest: 0 when there are none. */
    private final Map<ValueConstraintReference, Integer> heights = new HashMap<>();

    Session(ValueConstraintResolver resolver, Limits limits)
    {
      this.resolver = resolver;
      this.limits = limits;
    }

    SchemaArtifact walk(SchemaArtifact artifact, String path, int depth)
    {
      if (depth > limits.maxDepth())
        throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_LIMIT,
          "the schema nests deeper than " + limits.maxDepth(), path);
      return switch (artifact) {
        case FieldSchemaArtifact field -> field(field, path);
        case TemplateSchemaArtifact template -> template(template, path, depth);
        case ElementSchemaArtifact element -> element(element, path, depth);
        case null, default -> artifact;
      };
    }

    private FieldSchemaArtifact field(FieldSchemaArtifact field, String path)
    {
      if (field.valueConstraintBinding().isEmpty())
        return field;
      ValueConstraintReference reference = field.valueConstraintBinding().get().reference();
      if (distinct.add(reference) && distinct.size() > limits.maxDependencies())
        throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_LIMIT,
          "the schema uses more than " + limits.maxDependencies() + " distinct value constraints", path);
      FieldSchemaArtifact prior = retained.get(path);
      if (prior != null && prior.jsonLdId().isPresent() && field.jsonLdId().isPresent()
        && prior.jsonLdId().get().toString().equals(field.jsonLdId().get().toString())
        && prior.valueConstraintBinding().map(b -> b.reference().id().toString().equals(reference.id().toString())
          && b.reference().version().equals(reference.version())).orElse(false)) {
        var kind = ValueConstraintBindings.kindOf(field).orElseThrow();
        if (!ValueConstraintBindings.kindOf(prior).equals(Optional.of(kind)))
          throw new ValueConstraintException(ValueConstraintFailure.INCOMPATIBLE_DATATYPE,
            "the retained field changed its kind", path + "constraint");
        ValueConstraints rules = prior.valueConstraints().orElseThrow();
        if (field.valueConstraintBinding().get().isResolved()) {
          if (!sameRules(kind, field.valueConstraints().orElse(null), rules))
            throw new ValueConstraintException(ValueConstraintFailure.SNAPSHOT_MISMATCH,
              "the field changed its retained rules", path + "_valueConstraints");
          return field;
        }
        ValueConstraints effective = effectiveConstraints(kind, storedRules(kind, rules), field.valueConstraints());
        return field.withValueConstraintBinding(Optional.of(ValueConstraintBinding.snapshot(reference)),
          Optional.of(effective));
      }
      Optional<ValueConstraintArtifact> revision = looked.computeIfAbsent(reference.id(), resolver::lookup);
      if (revision.isEmpty())
        throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_UNAVAILABLE,
          "the value constraint " + reference + " is not available", path + "constraint/id");
      return project(field, revision.get(), path);
    }

    FieldSchemaArtifact project(FieldSchemaArtifact field, ValueConstraintArtifact revision, String path)
    {
      ValueConstraintBinding binding = field.valueConstraintBinding().orElseThrow(
        () -> new IllegalArgumentException("the field has no binding to project"));
      BindableKind kind = ValueConstraintBindings.kindOf(field).orElseThrow(() -> new ValueConstraintException(
        ValueConstraintFailure.UNSUPPORTED_FIELD_TYPE, "the field type cannot bind", path));
      checkRevision(binding.reference(), revision, kind, path);
      ValueConstraints effective = effectiveConstraints(kind, rulesOf(binding.reference(), revision, path),
        field.valueConstraints());
      if (binding.isResolved()) {
        if (!sameRules(kind, field.valueConstraints().orElse(null), effective))
          throw new ValueConstraintException(ValueConstraintFailure.SNAPSHOT_MISMATCH,
            "the field's stored rules differ from those of " + binding.reference(), path + "_valueConstraints");
        return field;
      }
      return field.withValueConstraintBinding(Optional.of(ValueConstraintBinding.snapshot(binding.reference())),
        Optional.of(effective));
    }

    /** The bound revision's rules, with every reference of a coded rule resolved. */
    ValueConstraintRules rulesOf(ValueConstraintReference bound, ValueConstraintArtifact revision, String path)
    {
      if (!(revision.rules() instanceof ValueConstraintRules.CodedRules coded)
        || coded.references().findAny().isEmpty())
        return revision.rules();
      Set<ValueConstraintReference> chain = new LinkedHashSet<>();
      chain.add(bound);
      return resolveCoded(coded, path + "_valueConstraints/", chain, 1);
    }

    /**
     * The coded rule with each of its references carrying the referenced revision's rules, resolved in turn.
     *
     * @param chain the references being resolved, outermost first, which no nested reference may repeat
     * @param depth the nesting of this rule's own references: 1 for a reference the root rule states
     */
    ValueConstraintRules.CodedRules resolveCoded(ValueConstraintRules.CodedRules rules, String path,
      Set<ValueConstraintReference> chain, int depth)
    {
      if (rules.references().findAny().isEmpty())
        return rules;
      return new ValueConstraintRules.CodedRules(resolveOperands(rules.values(), path + "values/", chain, depth),
        resolveOperands(rules.exclude(), path + "exclude/", chain, depth), rules.includeInactive());
    }

    private List<ValueConstraintRules.CodedOperand> resolveOperands(List<ValueConstraintRules.CodedOperand> operands,
      String prefix, Set<ValueConstraintReference> chain, int depth)
    {
      List<ValueConstraintRules.CodedOperand> resolved = new ArrayList<>(operands.size());
      for (int i = 0; i < operands.size(); i++) {
        ValueConstraintRules.CodedOperand operand = operands.get(i);
        if (operand instanceof ValueConstraintRules.CodedOperand.IntersectionOperand intersection) {
          List<ValueConstraintRules.AtomicCodedOperand> atoms = new ArrayList<>(intersection.of().size());
          for (int j = 0; j < intersection.of().size(); j++)
            atoms.add(resolveAtom(intersection.of().get(j), prefix + i + "/of/" + j + "/", chain, depth));
          resolved.add(new ValueConstraintRules.CodedOperand.IntersectionOperand(atoms));
        } else
          resolved.add(resolveAtom((ValueConstraintRules.AtomicCodedOperand)operand, prefix + i + "/", chain,
            depth));
      }
      return resolved;
    }

    private ValueConstraintRules.AtomicCodedOperand resolveAtom(ValueConstraintRules.AtomicCodedOperand atom,
      String path, Set<ValueConstraintReference> chain, int depth)
    {
      if (!(atom instanceof ValueConstraintRules.CodedOperand.ReferenceOperand reference))
        return atom;
      return reference.withoutResolvedRules().withResolved(resolveReference(reference.reference(), path, chain,
        depth));
    }

    /**
     * The referenced revision's rules, resolved in turn. A reference this resolution has already resolved reuses its
     * rules, provided their own nested references stay within the depth limit at this position.
     */
    private ValueConstraintRules.CodedRules resolveReference(ValueConstraintReference reference, String path,
      Set<ValueConstraintReference> chain, int depth)
    {
      if (chain.contains(reference))
        throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_CYCLE,
          reference + " refers, directly or through others, to itself", path + "id");
      ValueConstraintRules.CodedRules known = resolvedRules.get(reference);
      int height = known == null ? 0 : heights.getOrDefault(reference, 0);
      if (depth + height > limits.maxDepth())
        throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_LIMIT,
          "references nest deeper than " + limits.maxDepth(), operand(path));
      if (known != null)
        return known;
      if (distinct.add(reference) && distinct.size() > limits.maxDependencies())
        throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_LIMIT,
          "the resolution uses more than " + limits.maxDependencies() + " distinct value constraints", operand(path));
      Optional<ValueConstraintArtifact> revision = looked.computeIfAbsent(reference.id(), resolver::lookup);
      if (revision.isEmpty())
        throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_UNAVAILABLE,
          "the value constraint " + reference + " is not available", path + "id");
      ValueConstraintRules.CodedRules rules = checkReferenced(reference, revision.get(), path);
      chain.add(reference);
      try {
        ValueConstraintRules.CodedRules resolved = resolveCoded(rules, path + "resolved/", chain, depth + 1);
        resolvedRules.put(reference, resolved);
        heights.put(reference, resolved.references()
          .mapToInt(nested -> 1 + heights.getOrDefault(nested.reference(), 0)).max().orElse(0));
        return resolved;
      } finally {
        chain.remove(reference);
      }
    }

    /** The rules of the exact published coded revision a reference identifies, or a refusal. */
    private static ValueConstraintRules.CodedRules checkReferenced(ValueConstraintReference reference,
      ValueConstraintArtifact revision, String path)
    {
      if (!revision.jsonLdId().map(reference.id()::equals).orElse(false))
        throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_UNAVAILABLE,
          "the supplied revision is not " + reference.id(), path + "id");
      if (!revision.version().map(reference.version()::equals).orElse(false))
        throw new ValueConstraintException(ValueConstraintFailure.VERSION_MISMATCH,
          "the reference states version " + reference.version() + " but the revision is "
            + revision.version().map(Object::toString).orElse("unversioned"), path + "version");
      if (!revision.status().map(status -> status.isPublished()).orElse(false))
        throw new ValueConstraintException(ValueConstraintFailure.NOT_PUBLISHED,
          "a reference must identify a published revision", path + "id");
      if (!(revision.rules() instanceof ValueConstraintRules.CodedRules rules))
        throw new ValueConstraintException(ValueConstraintFailure.INCOMPATIBLE_DATATYPE,
          "a coded rule refers only to a coded value constraint, not one of datatype " + revision.datatype(),
          operand(path));
      return rules;
    }

    /** The pointer to an operand, from the prefix its own keys extend. */
    private static String operand(String path)
    {
      return path.endsWith("/") && path.length() > 1 ? path.substring(0, path.length() - 1) : path;
    }

    private LinkedHashMap<String, FieldSchemaArtifact> fields(ParentSchemaArtifact parent,
      Map<String, FieldSchemaArtifact> fields, String path)
    {
      LinkedHashMap<String, FieldSchemaArtifact> resolved = new LinkedHashMap<>();
      for (Map.Entry<String, FieldSchemaArtifact> entry : fields.entrySet())
        resolved.put(entry.getKey(), field(entry.getValue(), path + "children/" + escape(entry.getKey()) + "/"));
      return resolved;
    }

    private LinkedHashMap<String, ElementSchemaArtifact> elements(Map<String, ElementSchemaArtifact> elements,
      String path, int depth)
    {
      LinkedHashMap<String, ElementSchemaArtifact> resolved = new LinkedHashMap<>();
      for (Map.Entry<String, ElementSchemaArtifact> entry : elements.entrySet())
        resolved.put(entry.getKey(),
          element(entry.getValue(), path + "children/" + escape(entry.getKey()) + "/", depth + 1));
      return resolved;
    }

    private TemplateSchemaArtifact template(TemplateSchemaArtifact t, String path, int depth)
    {
      if (!ModelVersions.holdsBinding(t))
        return t;
      LinkedHashMap<String, FieldSchemaArtifact> fields = fields(t, t.fieldSchemas(), path);
      LinkedHashMap<String, ElementSchemaArtifact> elements = elements(t.elementSchemas(), path, depth);
      if (unchanged(t.fieldSchemas(), fields) && unchanged(t.elementSchemas(), elements))
        return t;
      return TemplateSchemaArtifact.create(t.jsonLdContext(), t.jsonLdTypes(), t.jsonLdId(), t.instanceJsonLdTypes(),
          t.name(), t.description(), t.identifier(), t.version(), t.status(), t.previousVersion(), t.derivedFrom(),
          t.createdBy(), t.modifiedBy(), t.createdOn(), t.lastUpdatedOn(), fields, elements, t.language(),
          t.templateUi(), t.annotations(), t.internalName(), t.internalDescription())
        .withExtensions(t.extensions()).withStoredValueRequirements(t.storedValueRequirements());
    }

    private ElementSchemaArtifact element(ElementSchemaArtifact e, String path, int depth)
    {
      if (depth > limits.maxDepth())
        throw new ValueConstraintException(ValueConstraintFailure.DEPENDENCY_LIMIT,
          "the schema nests deeper than " + limits.maxDepth(), path);
      if (!ModelVersions.holdsBinding(e))
        return e;
      LinkedHashMap<String, FieldSchemaArtifact> fields = fields(e, e.fieldSchemas(), path);
      LinkedHashMap<String, ElementSchemaArtifact> elements = elements(e.elementSchemas(), path, depth);
      if (unchanged(e.fieldSchemas(), fields) && unchanged(e.elementSchemas(), elements))
        return e;
      return ElementSchemaArtifact.create(e.internalName(), e.internalDescription(), e.jsonLdContext(),
          e.jsonLdTypes(), e.jsonLdId(), e.instanceJsonLdTypes(), e.name(), e.description(), e.identifier(),
          e.version(), e.status(), e.previousVersion(), e.derivedFrom(), e.createdBy(), e.modifiedBy(),
          e.createdOn(), e.lastUpdatedOn(), e.preferredLabel(), e.alternateLabels(), fields, elements,
          e.isMultiple(), e.minItems(), e.maxItems(), e.propertyUri(), e.language(), e.elementUi(),
          e.annotations())
        .withExtensions(e.extensions()).withStoredValueRequirements(e.storedValueRequirements());
    }

    /** Whether resolution returned every child unchanged, so the parent itself can be kept. */
    private static <C> boolean unchanged(Map<String, C> before, Map<String, C> after)
    {
      for (Map.Entry<String, C> entry : before.entrySet())
        if (after.get(entry.getKey()) != entry.getValue())
          return false;
      return true;
    }
  }
}
