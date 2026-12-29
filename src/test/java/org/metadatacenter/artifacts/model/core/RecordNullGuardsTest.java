package org.metadatacenter.artifacts.model.core;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.fields.InputTimeFormat;
import org.metadatacenter.artifacts.model.core.fields.TemporalGranularity;
import org.metadatacenter.artifacts.model.core.fields.XsdNumericDatatype;
import org.metadatacenter.artifacts.model.core.fields.XsdTemporalDatatype;
import org.metadatacenter.artifacts.model.core.fields.constraints.BranchValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ClassValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ConstraintLinks;
import org.metadatacenter.artifacts.model.core.fields.constraints.ControlledTermValueConstraintsAction;
import org.metadatacenter.artifacts.model.core.fields.constraints.EmailValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.LiteralValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.OntologyValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.PhoneNumberValueConstraints;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraintsActionType;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueSetValueConstraint;
import org.metadatacenter.artifacts.model.core.fields.constraints.ValueType;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every record of the model refuses a null component. A record is built by its builder, by a reader, or
 * by a public {@code create} method or constructor that takes each component as it is given. The guard
 * keeps the last from making a record whose accessors return null where they promise a value, an
 * Optional, a list or a map.
 *
 * <p>The samples are records the model accepts. Every record they hold is collected, one sample for each
 * record class, and every record class of the model package must have one. Each sample's canonical
 * constructor is called once for each reference component, with that component null and every other as
 * the sample holds it. A guard throws either an {@link IllegalStateException} that says the component is
 * null or a {@link NullPointerException} that names it. The components in {@link #NULLABLE} hold null by
 * design, and the test fails when one of them gains a guard, so the list stays exact.
 */
public class RecordNullGuardsTest
{
  private static final URI TERM = URI.create("http://purl.obolibrary.org/obo/DOID_4");
  private static final URI TEMPLATE = URI.create("https://repo.metadatacenter.org/templates/null-guards");
  private static final String MODEL_PACKAGE = "org/metadatacenter/artifacts/model/core";

  /**
   * The components that hold null by design. Each is accepted as null, and the test fails if it is not.
   */
  private static final Set<String> NULLABLE = Set.of(
    // A literal choice that states no default selection holds null there, and the writers leave the key out.
    "LiteralValueConstraint.selectedByDefault",
    // Each link is optional on the wire. The writers and the terminology server's responses leave out a
    // null one.
    "ConstraintLinks.landingPage", "ConstraintLinks.icon");

  private static List<Object> roots()
  {
    VersionSpec version = new VersionSpec("2024-01", Optional.of("2024-01-01"), Optional.of("v1"));
    ConstraintLinks links = new ConstraintLinks("https://example.org/doid", "https://example.org/doid.png");
    OntologyValueConstraint ontology = new OntologyValueConstraint(Optional.of(URI.create("https://data.bioontology.org/ontologies/DOID")),
      "DOID", "Human Disease Ontology", Optional.of(10), Optional.of(URI.create("http://purl.obolibrary.org/obo/doid.owl")),
      Optional.of("BioPortal"), Optional.of(version), Optional.of(links));
    ClassValueConstraint term = new ClassValueConstraint(TERM, "DOID", "disease", "disease", ValueType.ONTOLOGY_CLASS,
      Optional.of(TERM), Optional.of("BioPortal"), Optional.of(version), Optional.empty());
    ValueSetValueConstraint valueSet = new ValueSetValueConstraint(URI.create("https://example.org/value-sets/units"),
      "CADSR-VS", "Units", Optional.of(3), Optional.of(URI.create("https://example.org/value-sets/units")),
      Optional.of("BioPortal"), Optional.of(version), Optional.empty());
    BranchValueConstraint branch = new BranchValueConstraint(TERM, "DOID", "DOID", "disease", 2, Optional.of(TERM),
      Optional.of("BioPortal"), Optional.of(version), Optional.empty());
    ControlledTermValueConstraintsAction action = new ControlledTermValueConstraintsAction(TERM, "DOID",
      ValueType.ONTOLOGY_CLASS, ValueConstraintsActionType.MOVE, Optional.of(URI.create("https://example.org/source")),
      Optional.of(1));
    Annotations annotations = Annotations.builder().withLiteralAnnotation("https://example.org/note", "checked")
      .withIriAnnotation("http://www.w3.org/2000/01/rdf-schema#seeAlso",URI.create("https://example.org/see-also")).build();

    TextField text = TextField.builder().withName("Title").withMinLength(1).withMaxLength(10)
      .withDefaultValue("Heart").withAnnotations(annotations).build();
    List<FieldSchemaArtifact> fields = List.of(text,
      ControlledTermField.builder().withName("Disease").withOntologyValueConstraint(ontology)
        .withClassValueConstraint(term).withValueSetValueConstraint(valueSet).withBranchValueConstraint(branch)
        .withValueConstraintsAction(action.termUri(), action.source(), action.type(), action.action(),
          action.sourceUri().orElseThrow(), action.to().orElseThrow()).withDefaultValue(TERM, "disease").build(),
      TextAreaField.builder().withName("Notes").build(),
      NumericField.builder().withName("Count").withNumericType(XsdNumericDatatype.DECIMAL).withMinValue(1)
        .withDefaultValue(2).build(),
      BooleanField.builder().withName("Frozen").withDefaultValue(false).build(),
      DurationField.builder().withName("Elapsed").withDefaultValue("PT1H").build(),
      TemporalField.builder().withName("When").withTemporalType(XsdTemporalDatatype.DATETIME)
        .withTemporalGranularity(TemporalGranularity.SECOND).withInputTimeFormat(InputTimeFormat.TWENTY_FOUR_HOUR)
        .withTimeZoneEnabled(true).withDefaultValue("2024-01-01T00:00:00Z").build(),
      EmailField.builder().withName("Email").withDefaultValue("someone@example.org").build(),
      PhoneNumberField.builder().withName("Phone").withDefaultValue("+1 650 555 0100").build(),
      LinkField.builder().withName("Page").withDefaultValue(URI.create("https://example.org")).build(),
      RadioField.builder().withName("Answer").withOption("Yes", true).withOption("No").build(),
      CheckboxField.builder().withName("Boxes").withOption("A").withOption("B").build(),
      ListField.builder().withName("Pick").withOption("A").withOption("B").build(),
      AttributeValueField.builder().withName("Extra").build(),
      RorField.builder().withName("Ror").build(), OrcidField.builder().withName("Orcid").build(),
      PfasField.builder().withName("Pfas").build(), RridField.builder().withName("Rrid").build(),
      PubMedField.builder().withName("PubMed").build(), NihGrantIdField.builder().withName("Grant").build(),
      DoiField.builder().withName("Doi").build(),
      SectionBreakField.builder().withName("Break").withContent("Part two").build(),
      PageBreakField.builder().withName("Page break").build(),
      ImageField.builder().withName("Image").withContent("https://example.org/image.png").build(),
      YouTubeField.builder().withName("Video").withContent("dQw4w9WgXcQ").build(),
      RichTextField.builder().withName("Rich").withContent("<p>Text</p>").build());

    ElementSchemaArtifact element = ElementSchemaArtifact.builder().withName("Address")
      .withFieldSchema(TextField.builder().withName("Street").build()).build();
    TemplateSchemaArtifact.Builder template = TemplateSchemaArtifact.builder().withName("Study")
      .withJsonLdId(TEMPLATE).withIdentifier("study").withCreatedBy(URI.create("https://example.org/users/1"))
      .withModifiedBy(URI.create("https://example.org/users/2")).withCreatedOn(OffsetDateTime.parse("2024-01-01T00:00:00Z"))
      .withLastUpdatedOn(OffsetDateTime.parse("2024-01-02T00:00:00Z")).withElementSchema(element);
    fields.forEach(template::withFieldSchema);

    List<FieldInstanceArtifact> fieldInstances = List.of(
      TextFieldInstance.builder().withValue("Heart").withLanguage("en").build(),
      TextAreaFieldInstance.builder().withValue("Long").build(),
      NumericFieldInstance.builder().withValue(2).withType(XsdNumericDatatype.DECIMAL).build(),
      BooleanFieldInstance.builder().withValue(false).build(),
      DurationFieldInstance.builder().withValue("PT1H").build(),
      TemporalFieldInstance.builder().withValue("2024-01-01").withType(XsdTemporalDatatype.DATE).build(),
      EmailFieldInstance.builder().withValue("someone@example.org").build(),
      PhoneNumberFieldInstance.builder().withValue("+1 650 555 0100").build(),
      RadioFieldInstance.builder().withValue("Yes").build(),
      CheckboxFieldInstance.builder().withValue("A").build(),
      ListFieldInstance.builder().withValue("A").build(),
      ControlledTermFieldInstance.builder().withValue(TERM).withLabel("disease").build(),
      LinkFieldInstance.builder().withValue(URI.create("https://example.org")).build(),
      RorFieldInstance.builder().withValue(URI.create("https://ror.org/00f54p054")).build(),
      OrcidFieldInstance.builder().withValue(URI.create("https://orcid.org/0000-0002-1825-0097")).build(),
      PfasFieldInstance.builder().withValue(URI.create("https://example.org/pfas/1")).build(),
      RridFieldInstance.builder().withValue(URI.create("https://identifiers.org/RRID:AB_123")).build(),
      PubMedFieldInstance.builder().withValue(URI.create("https://pubmed.ncbi.nlm.nih.gov/1")).build(),
      NihGrantIdFieldInstance.builder().withValue(URI.create("https://example.org/grants/1")).build(),
      DoiFieldInstance.builder().withValue(URI.create("https://doi.org/10.1000/1")).build(),
      FieldInstanceArtifact.create(List.of(), Optional.empty(), Optional.of("value"), Optional.empty(),
        Optional.empty(), Optional.empty(), Optional.empty()));
    TemplateInstanceArtifact templateInstance = TemplateInstanceArtifact.builder().withName("Study 1")
      .withIsBasedOn(TEMPLATE)
      .withSingleInstanceFieldInstance("Title", TextFieldInstance.builder().withValue("Heart").build()).build();
    ElementInstanceArtifact elementInstance = ElementInstanceArtifact.builder().withName("Address 1")
      .withSingleInstanceFieldInstance("Street", TextFieldInstance.builder().withValue("Main St").build()).build();

    List<Object> roots = new ArrayList<>(List.of(template.build(), templateInstance, elementInstance,
      new LiteralValueConstraint("Yes", true), new StatedNulls(Set.of("a", "b"), Set.of("a")),
      new StoredValueRequirements(Map.of("Title", List.of("@value"))),
      EmailValueConstraints.builder().withDefaultValue("someone@example.org").build(),
      PhoneNumberValueConstraints.builder().withDefaultValue("+1 650 555 0100").build()));
    roots.addAll(fieldInstances);
    return roots;
  }

  @Test public void everyModelRecordHasASample() throws Exception
  {
    Map<Class<?>, Record> samples = samples();
    List<String> unsampled = new ArrayList<>();
    for (Class<?> recordClass : modelRecordClasses())
      if (!samples.containsKey(recordClass))
        unsampled.add(recordClass.getName());
    assertEquals(List.of(), unsampled);
  }

  @Test public void eachRecordRefusesANullComponentExceptWhereTheModelHoldsNull() throws Exception
  {
    List<String> misjudged = new ArrayList<>();
    for (Record sample : samples().values()) {
      RecordComponent[] components = sample.getClass().getRecordComponents();
      Class<?>[] types = Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
      Constructor<?> canonical = sample.getClass().getDeclaredConstructor(types);
      canonical.setAccessible(true);
      Object[] values = componentValues(sample);
      canonical.newInstance(values);

      for (int i = 0; i < components.length; i++) {
        if (types[i].isPrimitive())
          continue;
        Object[] withNull = values.clone();
        withNull[i] = null;
        String name = components[i].getName();
        String component = sample.getClass().getSimpleName() + "." + name;
        boolean guarded;
        try {
          canonical.newInstance(withNull);
          guarded = false;
        } catch (InvocationTargetException refused) {
          Throwable cause = refused.getCause();
          guarded = cause instanceof IllegalStateException && cause.getMessage() != null
              && cause.getMessage().contains(" is null in ")
            || cause instanceof NullPointerException
              && (name.equals(cause.getMessage()) || (name + " must not be null").equals(cause.getMessage()));
          if (!guarded)
            misjudged.add(component + " is refused without a guard: " + cause);
          continue;
        }
        if (guarded == NULLABLE.contains(component))
          misjudged.add(component + " is not guarded");
      }
    }
    assertEquals(List.of(), misjudged);
  }

  /** One sample of each record class the roots hold, at any depth. */
  private static Map<Class<?>, Record> samples() throws Exception
  {
    Map<Class<?>, Record> samples = new TreeMap<>(Comparator.comparing(Class::getName));
    IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<>();
    for (Object root : roots())
      collect(root, samples, seen);
    return samples;
  }

  private static void collect(@Nullable Object value, Map<Class<?>, Record> samples, IdentityHashMap<Object, Boolean> seen)
    throws Exception
  {
    if (value == null || seen.put(value, Boolean.TRUE) != null)
      return;
    if (value instanceof Optional<?> optional)
      collect(optional.orElse(null), samples, seen);
    else if (value instanceof Collection<?> collection)
      for (Object element : collection)
        collect(element, samples, seen);
    else if (value instanceof Map<?, ?> map)
      for (Object element : map.values())
        collect(element, samples, seen);
    else if (value instanceof Record record) {
      samples.putIfAbsent(record.getClass(), record);
      for (Object component : componentValues(record))
        collect(component, samples, seen);
    }
  }

  private static Object[] componentValues(Record record) throws Exception
  {
    RecordComponent[] components = record.getClass().getRecordComponents();
    Object[] values = new Object[components.length];
    for (int i = 0; i < components.length; i++) {
      components[i].getAccessor().setAccessible(true);
      values[i] = components[i].getAccessor().invoke(record);
    }
    return values;
  }

  /** Every record class compiled into the model package and the packages below it. */
  private static List<Class<?>> modelRecordClasses() throws Exception
  {
    Path classes = Path.of(TextField.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    List<Class<?>> records = new ArrayList<>();
    try (Stream<Path> files = Files.walk(classes.resolve(MODEL_PACKAGE))) {
      for (Path file : files.filter(f -> f.toString().endsWith(".class")).sorted().toList()) {
        String name = classes.relativize(file).toString().replace(file.getFileSystem().getSeparator(), ".");
        Class<?> loaded = Class.forName(name.substring(0, name.length() - ".class".length()), false,
          RecordNullGuardsTest.class.getClassLoader());
        if (loaded.isRecord())
          records.add(loaded);
      }
    }
    return records;
  }
}
