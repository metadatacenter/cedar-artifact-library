package org.metadatacenter.artifacts.model.reader;

import org.junit.jupiter.api.Test;
import org.metadatacenter.artifacts.model.core.AttributeValueField;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.PageBreakField;
import org.metadatacenter.artifacts.model.core.RichTextField;
import org.metadatacenter.artifacts.model.core.SectionBreakField;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.renderer.YamlArtifactRenderer;

import java.net.URI;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A static or attribute-value field records no requirement and carries no value constraints. The
 * builders and the JSON reader give it none, and the YAML reader must agree, or the same field read
 * from YAML is a different model from the one it was written from.
 */
public class YamlFieldsWithoutConstraintsTest
{
  private static final YamlArtifactRenderer RENDERER = new YamlArtifactRenderer(false);

  private static TemplateSchemaArtifact template()
  {
    return TemplateSchemaArtifact.builder().withName("Study")
      .withJsonLdId(URI.create("https://repo.metadatacenter.org/templates/no-constraints"))
      .withFieldSchema(AttributeValueField.builder().withName("Extra").build())
      .withFieldSchema(SectionBreakField.builder().withName("Break").withContent("Part two").build())
      .withFieldSchema(RichTextField.builder().withName("Note").withContent("Read this").build())
      .withFieldSchema(PageBreakField.builder().withName("Page").build())
      .build();
  }

  @Test public void staticAndAttributeValueChildrenReadFromYamlCarryNoValueConstraints()
  {
    TemplateSchemaArtifact original = template();
    TemplateSchemaArtifact read = new YamlArtifactReader()
      .readTemplateSchemaArtifact(RENDERER.renderTemplateSchemaArtifact(original));

    for (String child : new String[] {"Extra", "Break", "Note", "Page"})
      assertEquals(Optional.empty(), read.getFieldSchemaArtifact(child).valueConstraints(), child);
    for (String child : new String[] {"Break", "Note", "Page"})
      assertEquals(original.getFieldSchemaArtifact(child), read.getFieldSchemaArtifact(child), child);
  }

  @Test public void aStandaloneAttributeValueFieldReadFromYamlIsTheFieldItWasWrittenFrom()
  {
    FieldSchemaArtifact original = AttributeValueField.builder().withName("Extra").build();

    assertEquals(original, new YamlArtifactReader().readFieldSchemaArtifact(RENDERER.renderFieldSchemaArtifact(original)));
  }

  @Test public void aStandaloneStaticFieldReadFromYamlIsTheFieldItWasWrittenFrom()
  {
    FieldSchemaArtifact original = SectionBreakField.builder().withName("Break").withContent("Part two").build();

    assertEquals(original, new YamlArtifactReader().readFieldSchemaArtifact(RENDERER.renderFieldSchemaArtifact(original)));
  }
}
