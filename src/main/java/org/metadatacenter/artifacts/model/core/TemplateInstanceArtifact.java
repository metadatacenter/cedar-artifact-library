package org.metadatacenter.artifacts.model.core;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static org.metadatacenter.artifacts.model.core.ValidationHelper.*;
import static org.metadatacenter.model.ModelNodeNames.*;
import org.jspecify.annotations.Nullable;

public non-sealed interface TemplateInstanceArtifact extends InstanceArtifact, ParentInstanceArtifact {
  static TemplateInstanceArtifact create(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes,
                                         Optional<URI> jsonLdId, Optional<String> name, Optional<String> description,
                                         Optional<URI> createdBy,
                                         Optional<URI> modifiedBy, Optional<OffsetDateTime> createdOn,
                                         Optional<OffsetDateTime> lastUpdatedOn,
                                         URI isBasedOn, Optional<URI> derivedFrom,
                                         List<String> childKeys,
                                         LinkedHashMap<String, FieldInstanceArtifact> singleInstanceFieldInstances,
                                         LinkedHashMap<String, List<FieldInstanceArtifact>> multiInstanceFieldInstances,
                                         LinkedHashMap<String, ElementInstanceArtifact> singleInstanceElementInstances,
                                         LinkedHashMap<String, List<ElementInstanceArtifact>> multiInstanceElementInstances,
                                         LinkedHashMap<String, Map<String, FieldInstanceArtifact>> attributeValueFieldInstanceGroups,
                                         Optional<Annotations> annotations) {
    return new TemplateInstanceArtifactRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, createdBy,
        modifiedBy, createdOn, lastUpdatedOn, isBasedOn, derivedFrom, childKeys, singleInstanceFieldInstances,
        multiInstanceFieldInstances, singleInstanceElementInstances, multiInstanceElementInstances,
        attributeValueFieldInstanceGroups, annotations);
  }

  URI isBasedOn();

  Optional<URI> derivedFrom();

  Optional<Annotations> annotations();

  default void accept(InstanceArtifactVisitor visitor) {
    String path = "/";

    visitor.visitTemplateInstanceArtifact(this);

    for (Map.Entry<String, ElementInstanceArtifact> entry : singleInstanceElementInstances().entrySet()) {
      String elementKey = entry.getKey();
      String childBasePath = path + elementKey;
      ElementInstanceArtifact elementInstanceArtifact = entry.getValue();

      elementInstanceArtifact.accept(visitor, childBasePath);
    }

    for (Map.Entry<String, List<ElementInstanceArtifact>> entry : multiInstanceElementInstances().entrySet()) {
      String elementKey = entry.getKey();
      String childBasePath = path + elementKey;
      List<ElementInstanceArtifact> elementInstanceArtifacts = entry.getValue();

      int childNumber = 0;
      for (ElementInstanceArtifact elementInstanceArtifact : elementInstanceArtifacts) {
        elementInstanceArtifact.accept(visitor, childBasePath + "[" + childNumber + "]");
        childNumber++;
      }
    }

    for (Map.Entry<String, FieldInstanceArtifact> entry : singleInstanceFieldInstances().entrySet()) {
      String fieldKey = entry.getKey();
      String childBasePath = path + fieldKey;
      FieldInstanceArtifact fieldInstanceArtifact = entry.getValue();

      fieldInstanceArtifact.accept(visitor, childBasePath);
    }

    for (Map.Entry<String, List<FieldInstanceArtifact>> entry : multiInstanceFieldInstances().entrySet()) {
      String fieldKey = entry.getKey();
      String childBasePath = path + fieldKey;
      List<FieldInstanceArtifact> fieldInstanceArtifacts = entry.getValue();

      int childNumber = 0;
      for (FieldInstanceArtifact fieldInstanceArtifact : fieldInstanceArtifacts) {
        fieldInstanceArtifact.accept(visitor, childBasePath + "[" + childNumber + "]");
        childNumber++;
      }
    }

    for (Map.Entry<String, Map<String, FieldInstanceArtifact>> entry : attributeValueFieldInstanceGroups().entrySet()) {
      String attributeValueFieldGroupName = entry.getKey();
      Map<String, FieldInstanceArtifact> perAttributeValueFieldInstances = entry.getValue();

      for (Map.Entry<String, FieldInstanceArtifact> perAttributeValueFieldInstanceNameAndInstance :
          perAttributeValueFieldInstances.entrySet()) {
        String attributeValueFieldInstanceName = perAttributeValueFieldInstanceNameAndInstance.getKey();
        FieldInstanceArtifact fieldInstanceArtifact = perAttributeValueFieldInstanceNameAndInstance.getValue();
        String attributeValueFieldSpecificationPath = path + attributeValueFieldGroupName;
        String attributeValueFieldInstancePath = path + attributeValueFieldInstanceName;

        fieldInstanceArtifact.accept(visitor, attributeValueFieldInstancePath, attributeValueFieldSpecificationPath);
      }
    }
  }

  static Builder builder() {
    return new Builder();
  }

  static Builder builder(TemplateInstanceArtifact templateInstanceArtifact) {
    return new Builder(templateInstanceArtifact);
  }

  class Builder {
    private List<URI> jsonLdTypes = new ArrayList<>();
    private Optional<URI> jsonLdId = Optional.empty();
    private LinkedHashMap<String, URI> jsonLdContext = new LinkedHashMap<>();
    private @Nullable URI isBasedOn;
    private Optional<URI> derivedFrom = Optional.empty();
    private Optional<String> name = Optional.empty();
    private Optional<String> description = Optional.empty();
    private Optional<URI> createdBy = Optional.empty();
    private Optional<URI> modifiedBy = Optional.empty();
    private Optional<OffsetDateTime> createdOn = Optional.empty();
    private Optional<OffsetDateTime> lastUpdatedOn = Optional.empty();
    private List<String> childKeys = new ArrayList<>();
    private LinkedHashMap<String, FieldInstanceArtifact> singleInstanceFieldInstances = new LinkedHashMap<>();
    private LinkedHashMap<String, List<FieldInstanceArtifact>> multiInstanceFieldInstances = new LinkedHashMap<>();
    private LinkedHashMap<String, ElementInstanceArtifact> singleInstanceElementInstances = new LinkedHashMap<>();
    private LinkedHashMap<String, List<ElementInstanceArtifact>> multiInstanceElementInstances = new LinkedHashMap<>();
    private LinkedHashMap<String, Map<String, FieldInstanceArtifact>> attributeValueFieldInstanceGroups =
        new LinkedHashMap<>();
    private Optional<Annotations> annotations = Optional.empty();

    private Builder() {
    }

    private Builder(TemplateInstanceArtifact templateInstanceArtifact) {
      this.jsonLdTypes = new ArrayList<>(templateInstanceArtifact.jsonLdTypes());
      this.jsonLdId = templateInstanceArtifact.jsonLdId();
      this.jsonLdContext = new LinkedHashMap<>(templateInstanceArtifact.jsonLdContext());
      this.isBasedOn = templateInstanceArtifact.isBasedOn();
      this.derivedFrom = templateInstanceArtifact.derivedFrom();
      this.name = templateInstanceArtifact.name();
      this.description = templateInstanceArtifact.description();
      this.createdBy = templateInstanceArtifact.createdBy();
      this.modifiedBy = templateInstanceArtifact.modifiedBy();
      this.createdOn = templateInstanceArtifact.createdOn();
      this.lastUpdatedOn = templateInstanceArtifact.lastUpdatedOn();
      this.childKeys = new ArrayList<>(templateInstanceArtifact.childKeys());
      this.singleInstanceFieldInstances = new LinkedHashMap<>(templateInstanceArtifact.singleInstanceFieldInstances());
      this.multiInstanceFieldInstances = new LinkedHashMap<>(templateInstanceArtifact.multiInstanceFieldInstances());
      this.singleInstanceElementInstances = new LinkedHashMap<>(
          templateInstanceArtifact.singleInstanceElementInstances());
      this.multiInstanceElementInstances = new LinkedHashMap<>(
          templateInstanceArtifact.multiInstanceElementInstances());
      this.attributeValueFieldInstanceGroups = new LinkedHashMap<>(
          templateInstanceArtifact.attributeValueFieldInstanceGroups());
      this.annotations = templateInstanceArtifact.annotations();
    }

    public Builder withJsonLdContextEntry(String name, URI property) {
      this.jsonLdContext.put(name, property);

      return this;
    }

    public Builder withoutJsonLdContextEntry(String name) {
      if (!this.jsonLdContext.containsKey(name)) {
        throw new IllegalArgumentException("Entry " + name + " not present in @context");
      }

      this.jsonLdContext.remove(name);

      return this;
    }

    public Builder withJsonLdType(URI jsonLdType) {
      this.jsonLdTypes.add(jsonLdType);
      return this;
    }

    public Builder withJsonLdId(URI jsonLdId) {
      this.jsonLdId = Optional.ofNullable(jsonLdId);
      return this;
    }

    public Builder withName(String name) {
      this.name = Optional.ofNullable(name);
      return this;
    }

    public Builder withDescription(String description) {
      this.description = Optional.ofNullable(description);
      return this;
    }

    public Builder withCreatedBy(URI createdBy) {
      this.createdBy = Optional.ofNullable(createdBy);
      return this;
    }

    public Builder withModifiedBy(URI modifiedBy) {
      this.modifiedBy = Optional.ofNullable(modifiedBy);
      return this;
    }

    public Builder withCreatedOn(OffsetDateTime createdOn) {
      this.createdOn = Optional.ofNullable(createdOn);
      return this;
    }

    public Builder withLastUpdatedOn(OffsetDateTime lastUpdatedOn) {
      this.lastUpdatedOn = Optional.ofNullable(lastUpdatedOn);
      return this;
    }

    public Builder withIsBasedOn(URI isBasedOn) {
      this.isBasedOn = isBasedOn;
      return this;
    }

    public Builder withDerivedFrom(URI isBasedOn) {
      this.derivedFrom = Optional.ofNullable(isBasedOn);
      return this;
    }

    public Builder withSingleInstanceFieldInstance(String childKey, FieldInstanceArtifact fieldInstance) {
      if (childKeys.contains(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " already present in instance");
      }

      childKeys.add(childKey);

      singleInstanceFieldInstances.put(childKey, fieldInstance);

      return this;
    }

    public Builder withoutSingleInstanceFieldInstance(String childKey) {
      if (!childKeys.contains(childKey) || !singleInstanceFieldInstances.containsKey(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " not present in instance");
      }

      childKeys.remove(childKey);

      singleInstanceFieldInstances.remove(childKey);

      return this;
    }

    public Builder withSingleInstanceElementInstance(String childKey, ElementInstanceArtifact elementInstance) {
      if (childKeys.contains(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " already present in instance");
      }

      childKeys.add(childKey);

      singleInstanceElementInstances.put(childKey, elementInstance);

      return this;
    }

    public Builder withoutSingleInstanceElementInstance(String childKey) {
      if (!childKeys.contains(childKey) || !singleInstanceElementInstances.containsKey(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " not present in instance");
      }

      childKeys.remove(childKey);

      singleInstanceElementInstances.remove(childKey);

      return this;
    }

    public Builder withMultiInstanceFieldInstances(String childKey, List<FieldInstanceArtifact> fieldInstances) {
      if (childKeys.contains(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " already present in instance");
      }

      childKeys.add(childKey);

      this.multiInstanceFieldInstances.put(childKey, List.copyOf(fieldInstances));

      return this;
    }

    public Builder withoutMultiInstanceFieldInstances(String childKey) {
      if (!childKeys.contains(childKey) || !multiInstanceFieldInstances.containsKey(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " not present in instance");
      }

      childKeys.remove(childKey);

      this.multiInstanceFieldInstances.remove(childKey);

      return this;
    }

    public Builder withMultiInstanceElementInstances(String childKey, List<ElementInstanceArtifact> elementInstances) {
      if (childKeys.contains(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " already present in instance");
      }

      childKeys.add(childKey);

      this.multiInstanceElementInstances.put(childKey, List.copyOf(elementInstances));

      return this;
    }

    public Builder withoutMultiInstanceElementInstances(String childKey) {
      if (!childKeys.contains(childKey) || !multiInstanceElementInstances.containsKey(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " not present in instance");
      }

      childKeys.remove(childKey);

      this.multiInstanceElementInstances.remove(childKey);

      return this;
    }

    // The replace* methods swap the value at an existing key without disturbing its
    // position in childKeys. A without/with pair achieves the same data outcome but
    // moves the key to the end of the LinkedHashMap, which leaks into YAML/JSON
    // rendering as a visible reordering after every set_field_value call. Use these
    // when updating an existing child; use the with*/without* pair when adding or
    // removing.

    public Builder replaceSingleInstanceFieldInstance(String childKey, FieldInstanceArtifact fieldInstance) {
      if (!childKeys.contains(childKey) || !singleInstanceFieldInstances.containsKey(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " not present in instance");
      }

      singleInstanceFieldInstances.put(childKey, fieldInstance);

      return this;
    }

    public Builder replaceSingleInstanceElementInstance(String childKey, ElementInstanceArtifact elementInstance) {
      if (!childKeys.contains(childKey) || !singleInstanceElementInstances.containsKey(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " not present in instance");
      }

      singleInstanceElementInstances.put(childKey, elementInstance);

      return this;
    }

    public Builder replaceMultiInstanceFieldInstances(String childKey, List<FieldInstanceArtifact> fieldInstances) {
      if (!childKeys.contains(childKey) || !multiInstanceFieldInstances.containsKey(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " not present in instance");
      }

      this.multiInstanceFieldInstances.put(childKey, List.copyOf(fieldInstances));

      return this;
    }

    public Builder replaceMultiInstanceElementInstances(String childKey, List<ElementInstanceArtifact> elementInstances) {
      if (!childKeys.contains(childKey) || !multiInstanceElementInstances.containsKey(childKey)) {
        throw new IllegalArgumentException("child " + childKey + " not present in instance");
      }

      this.multiInstanceElementInstances.put(childKey, List.copyOf(elementInstances));

      return this;
    }

    public Builder withAttributeValueFieldGroup(String attributeValueFieldGroupName,
                                                LinkedHashMap<String, FieldInstanceArtifact> attributeValueFieldInstances) {
      Set<String> attributeValueFieldInstanceNames = attributeValueFieldInstances.keySet();

      for (String name : attributeValueFieldInstanceNames)
        if (InstanceArtifactInvariants.isReservedAttributeValueName(name))
          throw new IllegalArgumentException("attribute-value field name " + name + " is reserved for instance metadata");

      if (childKeys.contains(attributeValueFieldGroupName)) {
        throw new IllegalArgumentException("child " + attributeValueFieldGroupName + " already present in instance");
      }

      childKeys.add(attributeValueFieldGroupName);

      Set<String> overlappingChildKeys = attributeValueFieldInstanceNames.stream()
          .filter(childKey -> childKeys.contains(childKey)).collect(Collectors.toSet());

      if (!overlappingChildKeys.isEmpty()) {
        throw new IllegalArgumentException(
            "at least one of field instance names " + overlappingChildKeys + " of attribute-value field "
                + attributeValueFieldGroupName + " already present in parent instance");
      }

      childKeys.addAll(attributeValueFieldInstanceNames);

      this.attributeValueFieldInstanceGroups.put(attributeValueFieldGroupName,
          new LinkedHashMap(attributeValueFieldInstances));

      return this;
    }

    public Builder withAnnotations(Annotations annotations) {
      this.annotations = Optional.ofNullable(annotations);
      return this;
    }

    public Builder withoutAttributeValueFieldGroup(String attributeValueFieldGroupName) {
      if (!childKeys.contains(attributeValueFieldGroupName)
          || !attributeValueFieldInstanceGroups.containsKey(attributeValueFieldGroupName)) {
        throw new IllegalArgumentException(
            "attribute-value field group " + attributeValueFieldGroupName + " not present in instance");
      }

      // Remove both the group name itself and each inner field-instance name from childKeys.
      Map<String, FieldInstanceArtifact> groupEntries =
          attributeValueFieldInstanceGroups.get(attributeValueFieldGroupName);
      childKeys.removeAll(groupEntries.keySet());
      childKeys.remove(attributeValueFieldGroupName);

      attributeValueFieldInstanceGroups.remove(attributeValueFieldGroupName);

      return this;
    }

    public TemplateInstanceArtifact build() {
      return new TemplateInstanceArtifactRecord(jsonLdContext, jsonLdTypes, jsonLdId, name, description, createdBy,
          modifiedBy, createdOn, lastUpdatedOn, requireBuilderValue(this, isBasedOn, SCHEMA_IS_BASED_ON), derivedFrom,
          childKeys, singleInstanceFieldInstances,
          multiInstanceFieldInstances, singleInstanceElementInstances, multiInstanceElementInstances,
          attributeValueFieldInstanceGroups, annotations);
    }
  }
}

record TemplateInstanceArtifactRecord(LinkedHashMap<String, URI> jsonLdContext, List<URI> jsonLdTypes,
                                      Optional<URI> jsonLdId, Optional<String> name, Optional<String> description,
                                      Optional<URI> createdBy, Optional<URI> modifiedBy,
                                      Optional<OffsetDateTime> createdOn, Optional<OffsetDateTime> lastUpdatedOn,
                                      URI isBasedOn, Optional<URI> derivedFrom, List<String> childKeys,
                                      LinkedHashMap<String, FieldInstanceArtifact> singleInstanceFieldInstances,
                                      LinkedHashMap<String, List<FieldInstanceArtifact>> multiInstanceFieldInstances,
                                      LinkedHashMap<String, ElementInstanceArtifact> singleInstanceElementInstances,
                                      LinkedHashMap<String, List<ElementInstanceArtifact>> multiInstanceElementInstances,
                                      LinkedHashMap<String, Map<String, FieldInstanceArtifact>> attributeValueFieldInstanceGroups,
                                      Optional<Annotations> annotations) implements TemplateInstanceArtifact {
  public TemplateInstanceArtifactRecord {
    InstanceArtifactInvariants.validate(this, jsonLdContext, jsonLdTypes, jsonLdId, name, description, createdBy,
      modifiedBy, createdOn, lastUpdatedOn, childKeys, singleInstanceFieldInstances, multiInstanceFieldInstances,
      singleInstanceElementInstances, multiInstanceElementInstances, attributeValueFieldInstanceGroups);
    InstanceArtifactInvariants.validateAttributeValueFieldNames(this, attributeValueFieldInstanceGroups.keySet(),
      ReservedNames.AttributeValueFieldParent.TEMPLATE);
    validateOptionalFieldNotNull(this, derivedFrom, PAV_DERIVED_FROM);
    validateUriFieldNotNull(this, isBasedOn, SCHEMA_IS_BASED_ON);
    validateOptionalFieldNotNull(this, annotations, "annotations");

    InstanceArtifactInvariants.validateChildKeyConsistency(this, childKeys, singleInstanceFieldInstances,
      multiInstanceFieldInstances, singleInstanceElementInstances, multiInstanceElementInstances,
      attributeValueFieldInstanceGroups);

    jsonLdContext = ModelCollections.copyMap(jsonLdContext);
    jsonLdTypes = List.copyOf(jsonLdTypes);
    childKeys = List.copyOf(childKeys);
    singleInstanceFieldInstances = ModelCollections.copyMap(singleInstanceFieldInstances);
    multiInstanceFieldInstances = ModelCollections.copyListValuedMap(multiInstanceFieldInstances);
    singleInstanceElementInstances = ModelCollections.copyMap(singleInstanceElementInstances);
    multiInstanceElementInstances = ModelCollections.copyListValuedMap(multiInstanceElementInstances);
    attributeValueFieldInstanceGroups = ModelCollections.copyMapValuedMap(attributeValueFieldInstanceGroups);
  }

  @Override public LinkedHashMap<String, URI> jsonLdContext()
  {
    return ModelCollections.copyMap(jsonLdContext);
  }

  @Override public LinkedHashMap<String, FieldInstanceArtifact> singleInstanceFieldInstances()
  {
    return ModelCollections.copyMap(singleInstanceFieldInstances);
  }

  @Override public LinkedHashMap<String, List<FieldInstanceArtifact>> multiInstanceFieldInstances()
  {
    return ModelCollections.copyListValuedMap(multiInstanceFieldInstances);
  }

  @Override public LinkedHashMap<String, ElementInstanceArtifact> singleInstanceElementInstances()
  {
    return ModelCollections.copyMap(singleInstanceElementInstances);
  }

  @Override public LinkedHashMap<String, List<ElementInstanceArtifact>> multiInstanceElementInstances()
  {
    return ModelCollections.copyListValuedMap(multiInstanceElementInstances);
  }

  @Override public LinkedHashMap<String, Map<String, FieldInstanceArtifact>> attributeValueFieldInstanceGroups()
  {
    return ModelCollections.copyMapValuedMap(attributeValueFieldInstanceGroups);
  }
}
