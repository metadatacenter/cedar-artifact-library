package org.metadatacenter.artifacts.model.property;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.Artifact;
import org.metadatacenter.artifacts.model.core.ElementInstanceArtifact;
import org.metadatacenter.artifacts.model.core.ElementSchemaArtifact;
import org.metadatacenter.artifacts.model.core.FieldSchemaArtifact;
import org.metadatacenter.artifacts.model.core.TemplateInstanceArtifact;
import org.metadatacenter.artifacts.model.core.TemplateSchemaArtifact;
import org.metadatacenter.artifacts.model.reader.JsonArtifactReader;
import org.metadatacenter.artifacts.model.reader.YamlArtifactReader;
import org.metadatacenter.artifacts.model.renderer.JsonArtifactRenderer;

import java.util.LinkedHashMap;

/** The kinds of artifact the library writes on their own, with how each is generated, written and read. */
enum ArtifactKind
{
  TEMPLATE {
    @Override Artifact generate(Choices choices, Form form)
    {
      return new SchemaGenerator(choices, form).template();
    }

    @Override ObjectNode toJson(Artifact artifact)
    {
      return new JsonArtifactRenderer().renderTemplateSchemaArtifact((TemplateSchemaArtifact)artifact);
    }

    @Override Artifact fromJson(ObjectNode document)
    {
      return new JsonArtifactReader().readTemplateSchemaArtifact(document);
    }

    @Override Artifact fromYaml(LinkedHashMap<String, Object> document, boolean compact)
    {
      return new YamlArtifactReader(compact).readTemplateSchemaArtifact(document);
    }
  },
  ELEMENT {
    @Override Artifact generate(Choices choices, Form form)
    {
      return new SchemaGenerator(choices, form).element();
    }

    @Override ObjectNode toJson(Artifact artifact)
    {
      return new JsonArtifactRenderer().renderElementSchemaArtifact((ElementSchemaArtifact)artifact);
    }

    @Override Artifact fromJson(ObjectNode document)
    {
      return new JsonArtifactReader().readElementSchemaArtifact(document);
    }

    @Override Artifact fromYaml(LinkedHashMap<String, Object> document, boolean compact)
    {
      return new YamlArtifactReader(compact).readElementSchemaArtifact(document);
    }
  },
  FIELD {
    @Override Artifact generate(Choices choices, Form form)
    {
      return new SchemaGenerator(choices, form).field();
    }

    @Override ObjectNode toJson(Artifact artifact)
    {
      return new JsonArtifactRenderer().renderFieldSchemaArtifact((FieldSchemaArtifact)artifact);
    }

    @Override Artifact fromJson(ObjectNode document)
    {
      return new JsonArtifactReader().readFieldSchemaArtifact(document);
    }

    @Override Artifact fromYaml(LinkedHashMap<String, Object> document, boolean compact)
    {
      return new YamlArtifactReader(compact).readFieldSchemaArtifact(document);
    }
  },
  TEMPLATE_INSTANCE {
    @Override Artifact generate(Choices choices, Form form)
    {
      return new InstanceGenerator(choices, form).templateInstance();
    }

    @Override ObjectNode toJson(Artifact artifact)
    {
      return new JsonArtifactRenderer().renderTemplateInstanceArtifact((TemplateInstanceArtifact)artifact);
    }

    @Override Artifact fromJson(ObjectNode document)
    {
      return new JsonArtifactReader().readTemplateInstanceArtifact(document);
    }

    @Override Artifact fromYaml(LinkedHashMap<String, Object> document, boolean compact)
    {
      return new YamlArtifactReader(compact).readTemplateInstanceArtifact(document);
    }
  },
  ELEMENT_INSTANCE {
    @Override Artifact generate(Choices choices, Form form)
    {
      return new InstanceGenerator(choices, form).elementInstance();
    }

    @Override ObjectNode toJson(Artifact artifact)
    {
      return new JsonArtifactRenderer().renderElementInstanceArtifact((ElementInstanceArtifact)artifact);
    }

    @Override Artifact fromJson(ObjectNode document)
    {
      return new JsonArtifactReader().readElementInstanceArtifact(document);
    }

    @Override Artifact fromYaml(LinkedHashMap<String, Object> document, boolean compact)
    {
      return new YamlArtifactReader(compact).readElementInstanceArtifact(document);
    }
  };

  abstract Artifact generate(Choices choices, Form form);

  abstract ObjectNode toJson(Artifact artifact);

  abstract Artifact fromJson(ObjectNode document);

  abstract Artifact fromYaml(LinkedHashMap<String, Object> document, boolean compact);
}
