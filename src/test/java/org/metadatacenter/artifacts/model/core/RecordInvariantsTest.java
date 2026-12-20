package org.metadatacenter.artifacts.model.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rules a schema or instance record enforces on the whole of what it is given. The builders keep
 * each one by construction, so a record that breaks one can come only from a caller assembling the
 * components itself. Each test takes a record the model accepts, replaces one component, and requires
 * the record's refusal.
 */
public class RecordInvariantsTest
{
  private static final URI TEMPLATE_ID = URI.create("https://repo.metadatacenter.org/templates/invariants");

  /** The record rebuilt by its canonical constructor with one component replaced. */
  private static Executable rebuilt(Record record, String component, Object value)
  {
    return () -> {
      RecordComponent[] components = record.getClass().getRecordComponents();
      Class<?>[] types = new Class<?>[components.length];
      Object[] values = new Object[components.length];
      for (int i = 0; i < components.length; i++) {
        types[i] = components[i].getType();
        components[i].getAccessor().setAccessible(true);
        values[i] = components[i].getName().equals(component) ? value : components[i].getAccessor().invoke(record);
      }
      Constructor<?> canonical = record.getClass().getDeclaredConstructor(types);
      canonical.setAccessible(true);
      try {
        canonical.newInstance(values);
      } catch (InvocationTargetException e) {
        throw e.getCause();
      }
    };
  }

  private static String refusal(Executable action)
  {
    return requireNonNull(assertThrows(IllegalStateException.class, action).getMessage());
  }

  private static TemplateInstanceArtifact instance()
  {
    LinkedHashMap<String, FieldInstanceArtifact> attributes = new LinkedHashMap<>();
    attributes.put("Colour", TextFieldInstance.builder().withValue("red").build());
    return TemplateInstanceArtifact.builder().withName("Study 1").withIsBasedOn(TEMPLATE_ID)
      .withSingleInstanceFieldInstance("Title", TextFieldInstance.builder().withValue("Heart").build())
      .withMultiInstanceFieldInstances("Tags", List.of(TextFieldInstance.builder().withValue("a").build()))
      .withSingleInstanceElementInstance("Address", ElementInstanceArtifact.builder().build())
      .withMultiInstanceElementInstances("Visits", List.of(ElementInstanceArtifact.builder().build()))
      .withAttributeValueFieldGroup("Extra", attributes)
      .build();
  }

  /** The instance's child keys without one of them. */
  private static List<String> childKeysWithout(String childKey)
  {
    List<String> childKeys = new ArrayList<>(instance().childKeys());
    childKeys.remove(childKey);
    return childKeys;
  }

  @Test public void anInstanceRefusesAChildItsChildKeysDoNotDeclare()
  {
    for (Map.Entry<String, String> child : Map.of("Title", "singleInstanceFieldInstances",
      "Tags", "multiInstanceFieldInstances", "Address", "singleInstanceElementInstances",
      "Visits", "multiInstanceElementInstances", "Extra", "attributeValueFieldInstanceGroups",
      "Colour", "attribute-value group Extra").entrySet())
      assertEquals("child instance " + child.getKey() + " in " + child.getValue()
          + " of TemplateInstanceArtifactRecord is not declared in childKeys",
        refusal(rebuilt((Record) instance(), "childKeys", childKeysWithout(child.getKey()))), child.getKey());
  }

  @Test public void anInstanceRefusesAChildKeyWithNoVisibleCharacter()
  {
    String message = refusal(() -> TemplateInstanceArtifact.builder().withName("Study 1").withIsBasedOn(TEMPLATE_ID)
      .withSingleInstanceFieldInstance("\u2003 ", TextFieldInstance.builder().withValue("Heart").build()).build());

    assertTrue(message.endsWith("must have a visible character"), message);
  }

  // A field's own name may not be blank, so only a caller assembling the children can key one so.
  @Test public void aTemplateRefusesAFieldWhoseKeyHasNoVisibleCharacter()
  {
    LinkedHashMap<String, FieldSchemaArtifact> fields = new LinkedHashMap<>();
    fields.put("\u2003 ", TextField.builder().withName("Title").build());

    String message = refusal(rebuilt((Record) template(), "fieldSchemas", fields));

    assertTrue(message.endsWith("must have a visible character"), message);
  }

  @Test public void aTemplateRefusesAnElementWhoseKeyHasNoVisibleCharacter()
  {
    LinkedHashMap<String, ElementSchemaArtifact> elements = new LinkedHashMap<>();
    elements.put("\u2003 ", ElementSchemaArtifact.builder().withName("Address").build());

    String message = refusal(rebuilt((Record) template(), "elementSchemas", elements));

    assertTrue(message.endsWith("must have a visible character"), message);
  }

  private static TemplateSchemaArtifact template()
  {
    return TemplateSchemaArtifact.builder().withName("Study").withJsonLdId(TEMPLATE_ID)
      .withFieldSchema(TextField.builder().withName("Title").build()).build();
  }

  @Test public void aTemplateRefusesTypesThatDoNotIncludeTheTemplateType()
  {
    String message = refusal(rebuilt((Record) template(), "jsonLdTypes",
      List.of(URI.create("https://schema.metadatacenter.org/core/TemplateElement"))));

    assertTrue(message.startsWith("URI list field @type must contain https://schema.metadatacenter.org/core/Template"),
      message);
  }

  @Test public void aTemplateRefusesAContextMissingOneOfItsPrefixes()
  {
    LinkedHashMap<String, URI> context = new LinkedHashMap<>(template().jsonLdContext());
    context.remove("pav");

    String message = refusal(rebuilt((Record) template(), "jsonLdContext", context));

    assertTrue(message.startsWith("Map field @context must contain all entries"), message);
  }

  @Test public void aFieldRefusesTypesThatNameNoFieldType()
  {
    String message = refusal(rebuilt((Record) TextField.builder().withName("Title").build(), "jsonLdTypes",
      List.of(URI.create("https://schema.metadatacenter.org/core/Template"))));

    assertTrue(message.startsWith("URI list field @type must contain at least one of"), message);
  }

  @Test public void aStaticFieldRefusesTypesThatNameNoFieldType()
  {
    String message = refusal(rebuilt((Record) SectionBreakField.builder().withName("Break").withContent("Two").build(),
      "jsonLdTypes", List.of(URI.create("https://schema.metadatacenter.org/core/Template"))));

    assertTrue(message.startsWith("URI list field @type must contain at least one of"), message);
  }
}
