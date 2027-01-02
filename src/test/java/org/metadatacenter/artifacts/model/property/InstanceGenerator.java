package org.metadatacenter.artifacts.model.property;

import org.metadatacenter.artifacts.model.core.BooleanFieldInstance;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.FieldInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ReservedNames;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TermProvenance;
import org.metadatacenter.artifacts.model.core.fields.XsdDatatype;
import org.metadatacenter.model.ModelNodeNames;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Generates template and element instances that stand on their own, with no template beside them.
 *
 * <p>The YAML form states only what an instance holds. It leaves out unfilled fields, the property IRI of
 * an ordinary child, the name and provenance of a nested element, and an answer's preferred label, so those are
 * generated for JSON alone.
 * It writes attribute-value groups after the other children, so for YAML they are generated last.
 */
final class InstanceGenerator
{
  private static final int MAX_CHILDREN = 4;
  private static final int MAX_DEPTH = 2;
  private static final List<String> SYSTEMS = List.of("bioportal", "cadsr", "ontology-lookup-2");

  private final Choices choices;
  private final ValueGenerator values;
  private final Form form;

  InstanceGenerator(Choices choices, Form form)
  {
    this.choices = choices;
    this.values = new ValueGenerator(choices);
    this.form = form;
  }

  TemplateInstanceArtifact templateInstance()
  {
    TemplateInstanceArtifact.Builder instance = TemplateInstanceArtifact.builder();
    instance.withName(values.text()).withIsBasedOn(values.iri());
    if (form == Form.JSON) {
      // JSON always states a description and the standard prefixes, so an instance read from it has both.
      instance.withDescription(values.text());
      ModelNodeNames.INSTANCE_ARTIFACT_CONTEXT_PREFIX_MAPPINGS.forEach(instance::withJsonLdContextEntry);
    } else
      values.sometimes(4, values::text, instance::withDescription);
    values.sometimes(3, values::iri, instance::withJsonLdId);
    values.sometimes(8, values::iri, instance::withJsonLdType);
    values.sometimes(6, values::iri, instance::withDerivedFrom);
    values.sometimes(6, values::iri, instance::withCreatedBy);
    values.sometimes(6, values::iri, instance::withModifiedBy);
    values.sometimes(4, values::date, instance::withCreatedOn);
    values.sometimes(4, values::date, instance::withLastUpdatedOn);
    values.sometimes(6, values::annotations, instance::withAnnotations);
    children(0, false, new ChildSetter(instance::withSingleInstanceFieldInstance,
      instance::withMultiInstanceFieldInstances, instance::withSingleInstanceElementInstance,
      instance::withMultiInstanceElementInstances, instance::withAttributeValueFieldGroup,
      instance::withJsonLdContextEntry));
    return instance.build();
  }

  ElementInstanceArtifact elementInstance()
  {
    return elementInstance(false, 0, false);
  }

  private ElementInstanceArtifact elementInstance(boolean nested, int depth, boolean mustHoldSomething)
  {
    ElementInstanceArtifact.Builder instance = ElementInstanceArtifact.builder();
    values.sometimes(3, values::iri, instance::withJsonLdId);
    values.sometimes(8, values::iri, instance::withJsonLdType);
    if (!nested || form == Form.JSON) {
      values.sometimes(6, values::text, instance::withName);
      values.sometimes(6, values::text, instance::withDescription);
      values.sometimes(8, values::iri, instance::withCreatedBy);
      values.sometimes(8, values::iri, instance::withModifiedBy);
      values.sometimes(8, values::date, instance::withCreatedOn);
      values.sometimes(8, values::date, instance::withLastUpdatedOn);
    }
    children(depth, mustHoldSomething, new ChildSetter(
      instance::withSingleInstanceFieldInstance, instance::withMultiInstanceFieldInstances,
      instance::withSingleInstanceElementInstance, instance::withMultiInstanceElementInstances,
      instance::withAttributeValueFieldGroup, instance::withJsonLdContextEntry));
    return instance.build();
  }

  private record ChildSetter(BiConsumer<String, FieldInstanceArtifact> field,
                             BiConsumer<String, List<FieldInstanceArtifact>> fields,
                             BiConsumer<String, ElementInstanceArtifact> element,
                             BiConsumer<String, List<ElementInstanceArtifact>> elements,
                             BiConsumer<String, LinkedHashMap<String, FieldInstanceArtifact>> attributes,
                             BiConsumer<String, URI> propertyIri) {}

  private void children(int depth, boolean mustHoldSomething, ChildSetter setter)
  {
    Set<String> keys = new HashSet<>();
    if (mustHoldSomething)
      setter.field.accept(values.freshName(keys, ReservedNames::isReservedName), fieldValue());
    boolean groupsOnly = false;
    while (keys.size() < MAX_CHILDREN && choices.below(4) != 0) {
      switch (groupsOnly ? 7 : choices.below(8)) {
        case 4 -> {
          String key = child(keys, setter);
          List<FieldInstanceArtifact> repeated = new ArrayList<>();
          do
            repeated.add(fieldValue());
          while (choices.chance(2));
          setter.fields.accept(key, repeated);
        }
        case 5 -> {
          if (depth < MAX_DEPTH)
            setter.element.accept(child(keys, setter), elementInstance(true, depth + 1, form == Form.YAML));
        }
        case 6 -> {
          if (depth < MAX_DEPTH) {
            String key = child(keys, setter);
            List<ElementInstanceArtifact> repeated = new ArrayList<>();
            do
              repeated.add(elementInstance(true, depth + 1, false));
            while (choices.chance(2));
            setter.elements.accept(key, repeated);
          }
        }
        case 7 -> {
          String key = values.freshName(keys, ReservedNames::isReservedName);
          LinkedHashMap<String, FieldInstanceArtifact> attributes = new LinkedHashMap<>();
          do {
            String name = values.freshName(keys, ReservedNames::isReservedAttributeName);
            attributes.put(name, literal(List.of(), Optional.of(values.text())));
            values.sometimes(2, values::iri, iri -> setter.propertyIri.accept(name, iri));
          } while (choices.chance(2));
          setter.attributes.accept(key, attributes);
          groupsOnly = form == Form.YAML;
        }
        default -> setter.field.accept(child(keys, setter), fieldValue());
      }
    }
  }

  private String child(Set<String> keys, ChildSetter setter)
  {
    String key = values.freshName(keys, ReservedNames::isReservedName);
    if (form == Form.JSON)
      values.sometimes(2, values::iri, iri -> setter.propertyIri.accept(key, iri));
    return key;
  }

  private FieldInstanceArtifact fieldValue()
  {
    return switch (choices.below(form == Form.JSON ? 8 : 6)) {
      case 1 -> literal(List.of(XsdDatatype.DECIMAL.toUri()), Optional.of(choices.pick(List.of("1", "1.0", "-0.50", "1e3"))));
      case 2 -> literal(List.of(XsdDatatype.DATETIME.toUri()), Optional.of("2024-02-29T10:20:30-08:00"));
      case 3 -> literal(List.of(XsdDatatype.DURATION.toUri()), Optional.of("P1DT2H"));
      case 4 -> BooleanFieldInstance.create(List.of(BooleanFieldInstance.TYPE), values.optional(2, () -> choices.chance(2)));
      case 5 -> term();
      case 6 -> literal(List.of(), Optional.empty());
      case 7 -> FieldInstanceArtifact.create(List.of(), Optional.empty(), Optional.empty(), Optional.empty(),
        Optional.empty(), Optional.empty(), Optional.empty(), false);
      default -> literal(List.of(), Optional.of(values.text()));
    };
  }

  /** A literal with a datatype has no language: the validator refuses the two together, and so does the YAML reader. */
  private FieldInstanceArtifact literal(List<URI> types, Optional<String> value)
  {
    return FieldInstanceArtifact.createWithIri(types, Optional.empty(), value, values.optional(8, values::text),
      values.optional(8, values::text), preferredLabel(8),
      types.isEmpty() ? values.optional(8, values::language) : Optional.empty(), true);
  }

  private Optional<String> preferredLabel(int oneIn)
  {
    return form == Form.JSON ? values.optional(oneIn, values::text) : Optional.empty();
  }

  private FieldInstanceArtifact term()
  {
    TermProvenance provenance = choices.chance(3)
      ? new TermProvenance(values.optional(2, () -> choices.pick(SYSTEMS)), values.optional(2, () -> values.iri().toString()),
        values.optional(2, values::vocabularyVersion))
      : TermProvenance.NONE;
    return FieldInstanceArtifact.createWithIri(values.optional(6, values::iri).map(List::of).orElse(List.of()),
      Optional.of(choices.chance(6) ? "https://example.org/a\u00a0b" : values.iri().toString()), Optional.empty(),
      values.optional(2, values::text), values.optional(6, values::text), preferredLabel(6),
      Optional.empty(), false, Set.of(), provenance);
  }
}
