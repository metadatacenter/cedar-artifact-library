package org.metadatacenter.artifacts.model;

import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.CheckboxField;
import org.metadatacenter.artifacts.model.core.ControlledTermField;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.LinkField;
import org.metadatacenter.artifacts.model.core.ListField;
import org.metadatacenter.artifacts.model.core.NumericField;
import org.metadatacenter.artifacts.model.core.RadioField;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemporalField;
import org.metadatacenter.artifacts.model.core.TextField;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Repeated children built in code read back from JSON and from full YAML equal to what was built,
 * held by a template and by an element.
 */
public class RepeatedChildRoundTripTest
{
  private static final URI PROP = URI.create("https://example.org/properties/child");
  private final JsonArtifactRenderer jsonRenderer = new JsonArtifactRenderer();
  private final JsonArtifactReader jsonReader = new JsonArtifactReader();
  private final YamlArtifactRenderer yamlRenderer = new YamlArtifactRenderer(false);
  private final YamlArtifactReader yamlReader = new YamlArtifactReader();

  /**
   * A repeated field of any type but a list or a checkbox has no multiple-choice setting, and no
   * writer states one for it. The JSON reader took the setting from whether the field repeats, so a
   * repeated text field read from JSON did not equal the same field built or read from YAML.
   */
  @Test public void testRepeatedFieldWithStatedLowerBoundReadsBackEqual()
  {
    for (int minItems : List.of(0, 1)) {
      List<FieldSchemaArtifact> fields = List.of(
        TextField.builder().withName("Keyword").withPropertyUri(PROP).withIsMultiple(true).withMinItems(minItems).build(),
        NumericField.builder().withName("Dose").withPropertyUri(PROP).withNumericType(XsdNumericDatatype.DECIMAL).withIsMultiple(true)
          .withMinItems(minItems).build(),
        TemporalField.builder().withName("Visit").withPropertyUri(PROP)
          .withTemporalRules(new org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintRules.TemporalRules(
            XsdTemporalDatatype.DATE, Optional.of(TemporalGranularity.DAY), Optional.empty()))
          .withIsMultiple(true).withMinItems(minItems).build(),
        LinkField.builder().withName("Home page").withPropertyUri(PROP).withIsMultiple(true).withMinItems(minItems).build(),
        ControlledTermField.builder().withName("Disease").withPropertyUri(PROP)
          .withOntologyValueConstraint(new OntologyValueConstraint(Optional.empty(), "DOID", "Human Disease Ontology",
          Optional.empty(), Optional.empty(), Optional.of("bioportal"), Optional.empty()))
          .withIsMultiple(true).withMinItems(minItems).build());

      for (FieldSchemaArtifact field : fields) {
        assertFalse(field.valueConstraints().get().multipleChoice());
        assertReadsBackEqual(field);
      }
    }
  }

  /**
   * The meta-schema requires every document to state a repeated child's lower bound, and both
   * writers state zero for a child built without one. A repeated child of any type holds that zero
   * from the start, so it reads back equal to what was built, and the documents state the same zero
   * they stated before.
   */
  @Test public void testRepeatedChildBuiltWithoutLowerBoundReadsBackEqual()
  {
    List<FieldSchemaArtifact> fields = List.of(
      CheckboxField.builder().withName("Symptoms").withPropertyUri(PROP).withOption("cough").withOption("fever").build(),
      ListField.builder().withName("Sites").withPropertyUri(PROP).withMultipleChoice(true).withOption("arm").withOption("leg").build(),
      TextField.builder().withName("Keyword").withPropertyUri(PROP).withIsMultiple(true).build(),
      NumericField.builder().withName("Dose").withPropertyUri(PROP).withNumericType(XsdNumericDatatype.DECIMAL).withIsMultiple(true).build(),
      ControlledTermField.builder().withName("Disease").withPropertyUri(PROP)
        .withOntologyValueConstraint(new OntologyValueConstraint(Optional.empty(), "DOID", "Human Disease Ontology",
          Optional.empty(), Optional.empty(), Optional.of("bioportal"), Optional.empty()))
        .withIsMultiple(true).build());

    for (FieldSchemaArtifact field : fields) {
      assertEquals(Optional.of(0), field.minItems(), field.name());
      TemplateSchemaArtifact template = templateHolding(field);
      assertEquals(0, jsonRenderer.renderTemplateSchemaArtifact(template).get("properties").get(field.name())
        .get("minItems").asInt(), field.name());
      org.junit.jupiter.api.Assertions.assertNull(yamlChildConfiguration(template).get("minItems"), field.name());
      assertReadsBackEqual(field);
    }
  }

  @Test public void testRepeatedElementBuiltWithoutLowerBoundReadsBackEqual()
  {
    ElementSchemaArtifact element = ElementSchemaArtifact.builder().withName("Visit details")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/visit-details"))
      .withPropertyUri(PROP)
      .withFieldSchema(TextField.builder().withName("Site").withPropertyUri(PROP).build()).withIsMultiple(true).build();
    TemplateSchemaArtifact template = TemplateSchemaArtifact.builder().withName("Study")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/study"))
      .withElementSchema(element).build();
    ElementSchemaArtifact parent = ElementSchemaArtifact.builder().withName("Visits")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/visits"))
      .withElementSchema(element).build();

    assertEquals(Optional.of(0), element.minItems());
    assertEquals(0, jsonRenderer.renderTemplateSchemaArtifact(template).get("properties").get(element.name())
      .get("minItems").asInt());
    org.junit.jupiter.api.Assertions.assertNull(yamlChildConfiguration(template).get("minItems"));
    assertEquals(template, jsonReader.readTemplateSchemaArtifact(jsonRenderer.renderTemplateSchemaArtifact(template)));
    assertEquals(parent, jsonReader.readElementSchemaArtifact(jsonRenderer.renderElementSchemaArtifact(parent)));
    assertEquals(template, yamlReader.readTemplateSchemaArtifact(yamlRenderer.renderTemplateSchemaArtifact(template)));
    assertEquals(parent, yamlReader.readElementSchemaArtifact(yamlRenderer.renderElementSchemaArtifact(parent)));
  }

  /** A child that does not repeat holds no lower bound, and reads back with none. */
  @Test public void testSingleFieldHoldsNoLowerBound()
  {
    TextField field = TextField.builder().withName("Title").withPropertyUri(PROP).build();

    assertEquals(Optional.empty(), field.minItems());
    assertReadsBackEqual(field);
  }

  /**
   * A repeated field built without a lower bound holds zero. A copy of it set not to repeat holds no
   * bound, equals the field built without repeating, and is written as that field is. A copy that
   * still repeats holds zero again.
   */
  @Test public void testCopiedFieldSetNotToRepeatHoldsNoLowerBound()
  {
    TextField repeated = TextField.builder().withName("Keyword").withPropertyUri(PROP).withIsMultiple(true).build();
    TextField single = TextField.builder().withName("Keyword").withPropertyUri(PROP).build();

    TextField copied = TextField.builder(repeated).withIsMultiple(false).build();

    assertEquals(Optional.empty(), copied.minItems());
    assertEquals(single, copied);
    assertEquals(jsonRenderer.renderTemplateSchemaArtifact(templateHolding(single)),
      jsonRenderer.renderTemplateSchemaArtifact(templateHolding(copied)));
    assertReadsBackEqual(copied);
    assertEquals(Optional.of(0), TextField.builder(repeated).build().minItems());
    assertEquals(repeated, TextField.builder(copied).withIsMultiple(true).build());
  }

  /** A lower bound given explicitly is kept as given, whatever multiplicity the copy ends with. */
  @Test public void testCopiedFieldKeepsAnExplicitLowerBound()
  {
    TextField repeated = TextField.builder().withName("Keyword").withIsMultiple(true).build();
    TextField bounded = TextField.builder().withName("Keyword").withIsMultiple(true).withMinItems(2).build();

    assertEquals(Optional.of(0),
      TextField.builder(repeated).withIsMultiple(false).withMinItems(0).build().minItems());
    assertEquals(Optional.of(2), TextField.builder(bounded).withIsMultiple(false).build().minItems());
    assertEquals(Optional.of(2), TextField.builder(bounded).build().minItems());
  }

  /**
   * A copy of an element through its builder keeps the element's multiplicity, bounds and property
   * IRI. It equals the original and is written as the original is, in JSON and in full YAML.
   */
  @Test public void testCopiedElementKeepsMultiplicityBoundsAndPropertyIri()
  {
    ElementSchemaArtifact original = ElementSchemaArtifact.builder().withName("Visit details")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/visit-details"))
      .withFieldSchema(TextField.builder().withName("Site").build()).withIsMultiple(true).withMinItems(1)
      .withMaxItems(3).withPropertyUri(URI.create("https://example.org/visitDetails")).build();

    ElementSchemaArtifact copied = ElementSchemaArtifact.builder(original).build();

    assertEquals(original, copied);
    assertTrue(copied.isMultiple());
    assertEquals(Optional.of(1), copied.minItems());
    assertEquals(Optional.of(3), copied.maxItems());
    assertEquals(Optional.of(URI.create("https://example.org/visitDetails")), copied.propertyUri());
    assertEquals(jsonRenderer.renderTemplateSchemaArtifact(templateHolding(original)),
      jsonRenderer.renderTemplateSchemaArtifact(templateHolding(copied)));
    assertEquals(yamlRenderer.renderTemplateSchemaArtifact(templateHolding(original)),
      yamlRenderer.renderTemplateSchemaArtifact(templateHolding(copied)));
    assertEquals(jsonRenderer.renderElementSchemaArtifact(elementHolding(original)),
      jsonRenderer.renderElementSchemaArtifact(elementHolding(copied)));
    assertEquals(yamlRenderer.renderElementSchemaArtifact(elementHolding(original)),
      yamlRenderer.renderElementSchemaArtifact(elementHolding(copied)));
  }

  /**
   * A repeated element built without a lower bound holds zero. A copy of it set not to repeat holds
   * no bound and equals the element built without repeating. A copy that still repeats holds zero
   * again.
   */
  @Test public void testCopiedElementSetNotToRepeatHoldsNoLowerBound()
  {
    ElementSchemaArtifact repeated = ElementSchemaArtifact.builder().withName("Visit details")
      .withFieldSchema(TextField.builder().withName("Site").build()).withIsMultiple(true).build();
    ElementSchemaArtifact single = ElementSchemaArtifact.builder().withName("Visit details")
      .withFieldSchema(TextField.builder().withName("Site").build()).build();

    ElementSchemaArtifact copied = ElementSchemaArtifact.builder(repeated).withIsMultiple(false).build();

    assertEquals(Optional.empty(), copied.minItems());
    assertEquals(single, copied);
    assertEquals(jsonRenderer.renderTemplateSchemaArtifact(templateHolding(single)),
      jsonRenderer.renderTemplateSchemaArtifact(templateHolding(copied)));
    assertEquals(Optional.of(0), ElementSchemaArtifact.builder(repeated).build().minItems());
    assertEquals(repeated, ElementSchemaArtifact.builder(copied).withIsMultiple(true).build());
  }

  /** A field that does not repeat reads back with the multiple-choice setting its type gives it. */
  @Test public void testSingleChoiceFieldReadsBackEqual()
  {
    assertReadsBackEqual(RadioField.builder().withName("Sex").withPropertyUri(PROP).withOption("female").withOption("male").build());
  }

  private void assertReadsBackEqual(FieldSchemaArtifact field)
  {
    TemplateSchemaArtifact template = templateHolding(field);
    ElementSchemaArtifact element = ElementSchemaArtifact.builder().withName("Visit details")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/visit-details"))
      .withFieldSchema(field).build();

    assertEquals(template, jsonReader.readTemplateSchemaArtifact(jsonRenderer.renderTemplateSchemaArtifact(template)),
      field.name());
    assertEquals(element, jsonReader.readElementSchemaArtifact(jsonRenderer.renderElementSchemaArtifact(element)),
      field.name());
    assertEquals(template, yamlReader.readTemplateSchemaArtifact(yamlRenderer.renderTemplateSchemaArtifact(template)),
      field.name());
    assertEquals(element, yamlReader.readElementSchemaArtifact(yamlRenderer.renderElementSchemaArtifact(element)),
      field.name());
  }

  private static TemplateSchemaArtifact templateHolding(FieldSchemaArtifact field)
  {
    return TemplateSchemaArtifact.builder().withName("Study")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/study"))
      .withFieldSchema(field).build();
  }

  private static TemplateSchemaArtifact templateHolding(ElementSchemaArtifact element)
  {
    return TemplateSchemaArtifact.builder().withName("Study")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/study"))
      .withElementSchema(element).build();
  }

  private static ElementSchemaArtifact elementHolding(ElementSchemaArtifact element)
  {
    return ElementSchemaArtifact.builder().withName("Visits")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/template-elements/visits"))
      .withElementSchema(element).build();
  }

  /** The configuration the full YAML states for the template's only child. */
  private Map<?, ?> yamlChildConfiguration(TemplateSchemaArtifact template)
  {
    List<?> children = (List<?>) requireNonNull(yamlRenderer.renderTemplateSchemaArtifact(template).get("children"));
    return (Map<?, ?>) requireNonNull(((Map<?, ?>) children.get(0)).get("configuration"));
  }
}
