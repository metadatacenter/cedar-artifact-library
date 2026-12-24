package org.metadatacenter.artifacts.model.property;

/**
 * The written form an artifact is generated for.
 *
 * <p>Each form leaves out some of what the model holds, by design. A generator is told the form so that it
 * builds only what the form can state, and any loss is then a defect.
 */
enum Form
{
  JSON, YAML
}
