package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.SchemaArtifact;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.FieldInputType;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.valueconstraint.ModelVersions;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBinding;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBindings;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintBindings.BindableKind;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintException;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintFailure;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel;
import org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintReference;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads a field's binding to a value constraint and checks the model version a document states against the one its
 * content requires.
 *
 * <p>In YAML a bound field states {@code constraint: {id, version}} in place of its rule keys, and reading it gives
 * an unresolved binding. In JSON a bound field states {@code _valueConstraintRef: {id, version}} beside the
 * {@code _valueConstraints} projection, and reading it gives a snapshot binding. Either way the reference names one
 * exact published revision, by its value-constraint IRI and its full version.
 */
final class ValueConstraintBindingReader
{
  private static final Set<String> BINDABLE_YAML_TYPES = Arrays.stream(BindableKind.values())
    .map(BindableKind::yamlType).collect(Collectors.toUnmodifiableSet());
  private static final Set<String> REJECTED_FIELD_ALIASES = Set.of("value-domain", "valueDomain", "constraintIri");

  private ValueConstraintBindingReader() {}

  /**
   * The binding a YAML field states, or empty when it states none. The checks for a binding never ask for a key a
   * field without one lacks, so an unbound field's keys are read as before.
   */
  static Optional<ValueConstraintBinding> yaml(LinkedHashMap<String, Object> sourceNode, String path)
  {
    for (String alias : REJECTED_FIELD_ALIASES)
      if (YamlKeyTracking.untracked(() -> sourceNode.containsKey(alias)))
        throw new ValueConstraintParseException(ValueConstraintFailure.REJECTED_ALIAS,
          "\"" + alias + "\" is not part of the value-constraint grammar; a field binds with "
            + ValueConstraintModel.YAML_CONSTRAINT, alias, path);
    if (YamlKeyTracking.untracked(() -> sourceNode.get("value")) instanceof Map<?, ?> value
      && YamlKeyTracking.untracked(() -> value.containsKey("constraintId")))
      throw new ValueConstraintParseException(ValueConstraintFailure.REJECTED_ALIAS,
        "value.constraintId is not part of the value-constraint grammar; a field binds with "
          + ValueConstraintModel.YAML_CONSTRAINT, "value", path);
    if (!YamlKeyTracking.untracked(() -> sourceNode.containsKey(ValueConstraintModel.YAML_CONSTRAINT)))
      return Optional.empty();

    Object type = YamlKeyTracking.untracked(() -> sourceNode.get("type"));
    if (!(type instanceof String yamlType) || !BINDABLE_YAML_TYPES.contains(yamlType))
      throw new ValueConstraintParseException(ValueConstraintFailure.UNSUPPORTED_FIELD_TYPE,
        "only a text, numeric, Boolean, duration, temporal or controlled-term field binds to a value constraint, not " + type,
        ValueConstraintModel.YAML_CONSTRAINT, path);
    for (String ruleKey : ValueConstraintRulesReader.RULE_KEYS)
      if (YamlKeyTracking.untracked(() -> sourceNode.containsKey(ruleKey)))
        throw new ValueConstraintParseException(ValueConstraintFailure.MIXED_INLINE_AND_BOUND,
          "a bound field takes its rules from the value constraint and states none of its own", ruleKey, path);

    Object raw = sourceNode.get(ValueConstraintModel.YAML_CONSTRAINT);
    String constraintPath = below(path, ValueConstraintModel.YAML_CONSTRAINT);
    if (!(raw instanceof Map<?, ?> constraint))
      throw malformed("a binding is a mapping with an id and a version", ValueConstraintModel.YAML_CONSTRAINT, path);
    // Every key is read, so a key other than id and version is refused here with its reason rather than as unknown.
    for (Object key : constraint.keySet())
      if (!ValueConstraintModel.REFERENCE_ID.equals(key) && !ValueConstraintModel.REFERENCE_VERSION.equals(key))
        throw malformed("a binding states only an id and a version", String.valueOf(key), constraintPath);
    return Optional.of(ValueConstraintBinding.unresolved(
      reference(constraint.get(ValueConstraintModel.REFERENCE_ID),
        constraint.get(ValueConstraintModel.REFERENCE_VERSION), constraintPath)));
  }

  /** The binding a JSON field states, or empty when it states none. */
  static Optional<ValueConstraintBinding> json(ObjectNode sourceNode, String path)
  {
    JsonNode raw = sourceNode.get(ValueConstraintModel.JSON_VALUE_CONSTRAINT_REF);
    if (raw == null)
      return Optional.empty();
    String refPath = below(path, ValueConstraintModel.JSON_VALUE_CONSTRAINT_REF);
    if (!raw.isObject())
      throw malformed("a binding is an object with an id and a version", ValueConstraintModel.JSON_VALUE_CONSTRAINT_REF,
        path);
    Iterator<String> keys = raw.fieldNames();
    while (keys.hasNext()) {
      String key = keys.next();
      if (!key.equals(ValueConstraintModel.REFERENCE_ID) && !key.equals(ValueConstraintModel.REFERENCE_VERSION))
        throw malformed("a binding states only an id and a version", key, refPath);
    }
    return Optional.of(ValueConstraintBinding.snapshot(reference(scalar(raw.get(ValueConstraintModel.REFERENCE_ID)),
      scalar(raw.get(ValueConstraintModel.REFERENCE_VERSION)), refPath)));
  }

  /**
   * Checks that a JSON field may bind before it is built: its type is bindable, its numeric datatype or its
   * temporal type is stated, the temporal type exactly as a definition spells it, and it states no legacy actions.
   */
  static void checkJsonField(ObjectNode sourceNode, String path, FieldInputType inputType)
  {
    JsonNode constraints = sourceNode.path("_valueConstraints");
    boolean controlledTerm = constraints.has("ontologies") || constraints.has("classes")
      || constraints.has("branches") || constraints.has("valueSets") || constraints.has("values")
      || constraints.has("exclude");
    if (inputType != FieldInputType.TEXTFIELD && inputType != FieldInputType.NUMERIC
      && inputType != FieldInputType.TEMPORAL && inputType != FieldInputType.BOOLEAN && inputType != FieldInputType.DURATION)
      throw new ValueConstraintParseException(ValueConstraintFailure.UNSUPPORTED_FIELD_TYPE,
        "only a text, numeric, Boolean, duration, temporal or controlled-term field binds to a value constraint, not "
          + inputType.getText(), ValueConstraintModel.JSON_VALUE_CONSTRAINT_REF, path);
    if (inputType == FieldInputType.NUMERIC && !constraints.has("numberType"))
      throw new ValueConstraintParseException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
        "a bound numeric field's snapshot states its numberType", "numberType", below(path, "_valueConstraints"));
    if (inputType == FieldInputType.TEMPORAL) {
      JsonNode temporalType = constraints.get("temporalType");
      if (temporalType == null || !temporalType.isTextual()
        || ValueConstraintRulesReader.temporalDatatype(temporalType.textValue()).isEmpty())
        throw new ValueConstraintParseException(ValueConstraintFailure.MALFORMED_SNAPSHOT,
          "a bound temporal field's snapshot states its temporalType as xsd:date, xsd:time or xsd:dateTime",
          "temporalType", below(path, "_valueConstraints"));
    }
    if (controlledTerm && constraints.has("actions"))
      throw new ValueConstraintParseException(ValueConstraintFailure.MIXED_INLINE_AND_BOUND,
        "a bound controlled-term field must not state legacy actions", "actions", below(path, "_valueConstraints"));
  }

  /** The field with its binding, with a model refusal reported as a parse one. */
  static FieldSchemaArtifact bind(FieldSchemaArtifact field, Optional<ValueConstraintBinding> binding, String path)
  {
    return bind(field, binding, field.valueConstraints(), path);
  }

  /**
   * The field with its binding and the given value constraints, with a model refusal reported as a parse one. A
   * composed controlled-term snapshot is valid only on a bound field, so a reader builds that field without
   * constraints and attaches the snapshot here together with its binding.
   */
  static FieldSchemaArtifact bind(FieldSchemaArtifact field, Optional<ValueConstraintBinding> binding,
    Optional<ValueConstraints> valueConstraints, String path)
  {
    if (binding.isEmpty() && valueConstraints.equals(field.valueConstraints()))
      return field;
    if (binding.isPresent() && ValueConstraintBindings.kindOf(field).isEmpty())
      throw new ValueConstraintParseException(ValueConstraintFailure.UNSUPPORTED_FIELD_TYPE,
        "only a text, numeric, Boolean, duration, temporal or controlled-term field binds to a value constraint",
        ValueConstraintModel.YAML_CONSTRAINT, path);
    if (binding.isPresent() && binding.get().isResolved() && valueConstraints.orElse(null)
      instanceof ControlledTermValueConstraints coded && !coded.actions().isEmpty())
      throw new ValueConstraintParseException(ValueConstraintFailure.MIXED_INLINE_AND_BOUND,
        "a bound controlled-term field must not state legacy actions", "actions", path);
    try {
      return field.withValueConstraintBinding(binding, valueConstraints);
    } catch (ValueConstraintException e) {
      throw new ValueConstraintParseException(e.failure(), e.detail(), "", joined(path, e.path()));
    }
  }

  /**
   * A model version the reader knows, read before the artifact is built. The version the content requires is
   * checked afterwards by {@link #checkModelVersion}.
   */
  static boolean isKnownModelVersion(Version declared)
  {
    return ModelVersions.isKnown(declared);
  }

  /** Refuses a stated model version other than the one the artifact's content requires. */
  static void checkModelVersion(Optional<Version> declared, SchemaArtifact artifact, String fieldKey, String path)
  {
    if (declared.isEmpty())
      return;
    Version required = ModelVersions.requiredFor(artifact);
    if (!declared.get().equals(required))
      throw new ValueConstraintParseException(ValueConstraintFailure.MODEL_VERSION_CONFLICT,
        required.equals(ValueConstraintModel.EXTENDED_MODEL_VERSION)
          ? "a document holding a value-constraint binding states model version " + required + ", not " + declared.get()
          : "a document without a value-constraint binding states model version " + required + ", not "
            + declared.get(), fieldKey, path);
  }

  private static ValueConstraintReference reference(@Nullable Object rawId, @Nullable Object rawVersion, String path)
  {
    return reference(rawId, rawVersion, path, "a binding");
  }

  /**
   * The exact revision a binding or a coded rule's reference names, read from its id and version.
   *
   * @param noun how a message names the reference, such as {@code a binding} or {@code a reference}
   */
  static ValueConstraintReference reference(@Nullable Object rawId, @Nullable Object rawVersion, String path,
    String noun)
  {
    if (rawId == null)
      throw malformed(noun + " states the revision's id", ValueConstraintModel.REFERENCE_ID, path);
    if (!(rawId instanceof String idText) || idText.isBlank())
      throw malformed(noun + "'s id is an IRI string", ValueConstraintModel.REFERENCE_ID, path);
    URI id;
    try {
      id = IriSyntax.absolute(idText);
    } catch (URISyntaxException e) {
      throw malformed(noun + "'s id is an absolute IRI, not " + idText, ValueConstraintModel.REFERENCE_ID, path);
    }
    if (!ValueConstraintReference.isValueConstraintIri(id))
      throw new ValueConstraintParseException(ValueConstraintFailure.WRONG_REFERENCE_KIND,
        noun + "'s id identifies a value-constraint revision, not " + id, ValueConstraintModel.REFERENCE_ID, path);
    if (rawVersion == null)
      throw malformed(noun + " states the revision's exact version", ValueConstraintModel.REFERENCE_VERSION, path);
    if (!(rawVersion instanceof String versionText))
      throw malformed(noun + "'s version is a version string such as 1.2.2, not " + describe(rawVersion),
        ValueConstraintModel.REFERENCE_VERSION, path);
    if (!Version.isValidVersion(versionText))
      throw malformed(noun + " names one exact version such as 1.2.2, not \"" + versionText + "\"",
        ValueConstraintModel.REFERENCE_VERSION, path);
    return new ValueConstraintReference(id, Version.fromString(versionText));
  }

  private static @Nullable Object scalar(@Nullable JsonNode node)
  {
    if (node == null || node.isNull())
      return null;
    if (node.isTextual())
      return node.textValue();
    return node;
  }

  private static String describe(Object value)
  {
    if (value instanceof Map<?, ?> || value instanceof ObjectNode)
      return "a mapping";
    if (value instanceof Number || value instanceof JsonNode node && node.isNumber())
      return "a number";
    return value.getClass().getSimpleName();
  }

  private static ValueConstraintParseException malformed(String message, String key, String path)
  {
    return new ValueConstraintParseException(ValueConstraintFailure.MALFORMED_REFERENCE, message, key, path);
  }

  private static String below(String path, String key)
  {
    return path + (path.endsWith("/") ? "" : "/") + key;
  }

  private static String joined(String path, String relative)
  {
    String tail = relative.startsWith("/") ? relative.substring(1) : relative;
    return tail.isEmpty() ? path : below(path, tail);
  }
}
