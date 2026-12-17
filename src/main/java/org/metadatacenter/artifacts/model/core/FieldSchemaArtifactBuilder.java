package org.metadatacenter.artifacts.model.core;

import org.metadatacenter.artifacts.model.core.fields.constraints.ValueConstraints;
import org.metadatacenter.artifacts.model.core.ui.FieldUi;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import static org.metadatacenter.model.ModelNodeNames.SCHEMA_ORG_NAME;
import static org.metadatacenter.model.ModelNodeNames.UI;

public abstract sealed class FieldSchemaArtifactBuilder<SELF extends FieldSchemaArtifactBuilder<SELF>>
  permits TextField.TextFieldBuilder,
    TextAreaField.TextAreaFieldBuilder, BooleanField.BooleanFieldBuilder, DurationField.DurationFieldBuilder, TemporalField.TemporalFieldBuilder,
    RadioField.RadioFieldBuilder, PhoneNumberField.PhoneNumberFieldBuilder,
    NumericField.NumericFieldBuilder, ListField.ListFieldBuilder,
    EmailField.EmailFieldBuilder,
    CheckboxField.CheckboxFieldBuilder, AttributeValueField.AttributeValueFieldBuilder,
    PageBreakField.PageBreakFieldBuilder, SectionBreakField.SectionBreakFieldBuilder, ImageField.ImageFieldBuilder,
    YouTubeField.YouTubeFieldBuilder, RichTextField.RichTextFieldBuilder,
    ControlledTermField.ControlledTermFieldBuilder,
    LinkField.LinkFieldBuilder, RorField.RorFieldBuilder, OrcidField.OrcidFieldBuilder,
    PfasField.PfasFieldBuilder, RridField.RridFieldBuilder, PubMedField.PubMedFieldBuilder,
    NihGrantIdField.NihGrantIdFieldBuilder, DoiField.DoiFieldBuilder {

  @SuppressWarnings("unchecked")
  protected SELF self() { return (SELF) this; }

  protected LinkedHashMap<String, URI> jsonLdContext = new LinkedHashMap<>();
  protected List<URI> jsonLdTypes = new ArrayList<>();
  protected Optional<URI> jsonLdId = Optional.empty();
  protected Optional<URI> createdBy = Optional.empty();
  protected Optional<URI> modifiedBy = Optional.empty();
  protected Optional<OffsetDateTime> createdOn = Optional.empty();
  protected Optional<OffsetDateTime> lastUpdatedOn = Optional.empty();
  protected String internalName = "";
  protected String internalDescription = "";
  protected @Nullable String name;
  protected String description = "";
  protected Optional<String> identifier = Optional.empty();
  protected Optional<String> preferredLabel = Optional.empty();
  protected List<String> alternateLabels = Collections.emptyList();
  protected Optional<Version> version = Optional.of(Version.DEFAULT);
  protected Optional<Status> status = Optional.of(Status.DRAFT);
  protected Optional<URI> previousVersion = Optional.empty();
  protected Optional<URI> derivedFrom = Optional.empty();
  protected boolean isMultiple = false;
  protected Optional<Integer> minItems = Optional.empty();
  protected Optional<Integer> maxItems = Optional.empty();
  protected Optional<URI> propertyUri = Optional.empty();
  protected Optional<String> language = Optional.empty();
  protected @Nullable FieldUi fieldUi;
  protected Optional<ValueConstraints> valueConstraints = Optional.empty();
  protected Optional<Annotations> annotations = Optional.empty();
  protected SchemaExtensions extensions = SchemaExtensions.empty();

  public SELF withExtensions(SchemaExtensions extensions) {
    this.extensions = java.util.Objects.requireNonNull(extensions);
    return self();
  }

  static public FieldSchemaArtifactBuilder builder(FieldSchemaArtifact fieldSchemaArtifact) {
    // TODO Use sealed pattern switch when adopted (Java 21+)
    if (fieldSchemaArtifact instanceof TextField tf) {
      return new TextField.TextFieldBuilder(tf);
    } else if (fieldSchemaArtifact instanceof TextAreaField tf) {
      return new TextAreaField.TextAreaFieldBuilder(tf);
    } else if (fieldSchemaArtifact instanceof BooleanField tf) {
      return new BooleanField.BooleanFieldBuilder(tf);
    } else if (fieldSchemaArtifact instanceof DurationField tf) {
      return new DurationField.DurationFieldBuilder(tf);
    } else if (fieldSchemaArtifact instanceof TemporalField tf) {
      return new TemporalField.TemporalFieldBuilder(tf);
    } else if (fieldSchemaArtifact instanceof RadioField rf) {
      return new RadioField.RadioFieldBuilder(rf);
    } else if (fieldSchemaArtifact instanceof PhoneNumberField pf) {
      return new PhoneNumberField.PhoneNumberFieldBuilder(pf);
    } else if (fieldSchemaArtifact instanceof NumericField nf) {
      return new NumericField.NumericFieldBuilder(nf);
    } else if (fieldSchemaArtifact instanceof ListField lf) {
      return new ListField.ListFieldBuilder(lf);
    } else if (fieldSchemaArtifact instanceof LinkField lf) {
      return new LinkField.LinkFieldBuilder(lf);
    } else if (fieldSchemaArtifact instanceof EmailField ef) {
      return new EmailField.EmailFieldBuilder(ef);
    } else if (fieldSchemaArtifact instanceof ControlledTermField ctf) {
      return new ControlledTermField.ControlledTermFieldBuilder(ctf);
    } else if (fieldSchemaArtifact instanceof CheckboxField cf) {
      return new CheckboxField.CheckboxFieldBuilder(cf);
    } else if (fieldSchemaArtifact instanceof AttributeValueField avf) {
      return new AttributeValueField.AttributeValueFieldBuilder(avf);
    } else if (fieldSchemaArtifact instanceof PageBreakField pf) {
      return new PageBreakField.PageBreakFieldBuilder(pf);
    } else if (fieldSchemaArtifact instanceof SectionBreakField sf) {
      return new SectionBreakField.SectionBreakFieldBuilder(sf);
    } else if (fieldSchemaArtifact instanceof ImageField imgf) {
      return new ImageField.ImageFieldBuilder(imgf);
    } else if (fieldSchemaArtifact instanceof YouTubeField yf) {
      return new YouTubeField.YouTubeFieldBuilder(yf);
    } else if (fieldSchemaArtifact instanceof RichTextField rtf) {
      return new RichTextField.RichTextFieldBuilder(rtf);
    } else if (fieldSchemaArtifact instanceof RorField rf) {
      return new RorField.RorFieldBuilder(rf);
    } else if (fieldSchemaArtifact instanceof OrcidField of) {
      return new OrcidField.OrcidFieldBuilder(of);
    } else if (fieldSchemaArtifact instanceof PfasField pf) {
      return new PfasField.PfasFieldBuilder(pf);
    } else if (fieldSchemaArtifact instanceof RridField rf) {
      return new RridField.RridFieldBuilder(rf);
    } else if (fieldSchemaArtifact instanceof PubMedField pmf) {
      return new PubMedField.PubMedFieldBuilder(pmf);
    } else if (fieldSchemaArtifact instanceof NihGrantIdField ngf) {
      return new NihGrantIdField.NihGrantIdFieldBuilder(ngf);
    } else if (fieldSchemaArtifact instanceof DoiField df) {
      return new DoiField.DoiFieldBuilder(df);
    } else {
      throw new IllegalArgumentException("class " + fieldSchemaArtifact.getClass().getName() + " has no known builder");
    }
  }

  public abstract FieldSchemaArtifact build();

  /** The name {@code build()} gives the field, refused as the field's record refuses it when none was set. */
  protected String nameToBuild() {
    return ValidationHelper.requireBuilderValue(this, name, SCHEMA_ORG_NAME);
  }

  /** The UI {@code build()} gives the field, refused as the field's record refuses it when none was set. */
  protected FieldUi fieldUiToBuild() {
    if (fieldUi == null)
      throw new IllegalStateException("UI field " + UI + " is null in " + this);
    return fieldUi;
  }

  protected FieldSchemaArtifactBuilder(String jsonSchemaType, URI artifactTypeIri) {
    this.jsonLdTypes.add(artifactTypeIri);
  }

  protected FieldSchemaArtifactBuilder(FieldSchemaArtifact fieldSchemaArtifact) {
    this.jsonLdContext = new LinkedHashMap<>(fieldSchemaArtifact.jsonLdContext());
    this.jsonLdTypes = new ArrayList<>(fieldSchemaArtifact.jsonLdTypes());
    this.jsonLdId = fieldSchemaArtifact.jsonLdId();
    this.createdBy = fieldSchemaArtifact.createdBy();
    this.modifiedBy = fieldSchemaArtifact.modifiedBy();
    this.createdOn = fieldSchemaArtifact.createdOn();
    this.lastUpdatedOn = fieldSchemaArtifact.lastUpdatedOn();
    this.internalName = fieldSchemaArtifact.internalName();
    this.internalDescription = fieldSchemaArtifact.internalDescription();
    this.name = fieldSchemaArtifact.name();
    this.description = fieldSchemaArtifact.description();
    this.identifier = fieldSchemaArtifact.identifier();
    this.preferredLabel = fieldSchemaArtifact.preferredLabel();
    this.alternateLabels = fieldSchemaArtifact.alternateLabels();
    this.version = fieldSchemaArtifact.version();
    this.status = fieldSchemaArtifact.status();
    this.previousVersion = fieldSchemaArtifact.previousVersion();
    this.derivedFrom = fieldSchemaArtifact.derivedFrom();
    this.isMultiple = fieldSchemaArtifact.isMultiple();
    this.minItems = givenMinItems(fieldSchemaArtifact);
    this.maxItems = fieldSchemaArtifact.maxItems();
    this.propertyUri = fieldSchemaArtifact.propertyUri();
    this.language = fieldSchemaArtifact.language();
    this.fieldUi = fieldSchemaArtifact.fieldUi();
    this.valueConstraints = fieldSchemaArtifact.valueConstraints();
    this.annotations = fieldSchemaArtifact.annotations();
    this.extensions = fieldSchemaArtifact.extensions();
  }

  /**
   * The lower bound a copied field was given.
   * <p>
   * A repeated field given no bound holds zero, as {@link FieldSchemaArtifactInvariants#heldMinItems}
   * says, and reads back equal to a repeated field given zero. The builder takes that zero as no
   * bound, so the bound follows the multiplicity the copy ends with. A copy that still repeats holds
   * zero again. A copy set not to repeat holds no bound, which is what a field built without
   * repeating holds. Any other bound is kept as given.
   */
  private static Optional<Integer> givenMinItems(FieldSchemaArtifact fieldSchemaArtifact)
  {
    Optional<Integer> minItems = fieldSchemaArtifact.minItems();
    boolean heldDefault = fieldSchemaArtifact.isMultiple()
      && minItems.equals(Optional.of(ChildSchemaArtifact.DEFAULT_MIN_ITEMS));
    return heldDefault ? Optional.empty() : minItems;
  }

  public abstract SELF withRequiredValue(boolean required);

  public abstract SELF withRecommendedValue(boolean recommendedValue);

  /*
   * No withContinuePreviousLine and no withValueRecommendationEnabled. Both belong to a dynamic
   * field, and the dynamic field builders declare them themselves; a static field's _ui has nowhere
   * to keep either, so asking one of those builders is a compile error rather than a setting that
   * goes nowhere.
   */

  public abstract SELF withHidden(boolean hidden);

  public SELF withJsonLdContext(LinkedHashMap<String, URI> jsonLdContext) {
    if (jsonLdContext == null) {
      throw new IllegalArgumentException("null JSON-LD @context passed to builder");
    }

    this.jsonLdContext = new LinkedHashMap<>(jsonLdContext);
    return self();
  }

  public SELF withJsonLdType(URI jsonLdType) {
    if (jsonLdType == null) {
      throw new IllegalArgumentException("null JSON-LD @type passed to builder");
    }

    this.jsonLdTypes.add(jsonLdType);
    return self();
  }

  public SELF withJsonLdId(URI jsonLdId) {
    this.jsonLdId = Optional.ofNullable(jsonLdId);
    return self();
  }

  /**
   * Sets the field's {@code schema:name}. A null name and a name made only of whitespace are refused.
   * An empty name is accepted here and refused by {@code build()}. The readers construct a field
   * through its record's factory rather than through a builder, and a copy builder keeps the copied
   * field's name without calling this method, so neither meets the whitespace refusal.
   */
  public SELF withName(String name) {
    if (name == null) {
      throw new IllegalArgumentException("null name passed to builder");
    }

    if (!name.isEmpty() && name.isBlank()) {
      throw new IllegalArgumentException("whitespace-only name passed to builder");
    }

    this.name = name;

    if (this.internalName.isEmpty()) {
      this.internalName = name + " field schema";
    }

    if (this.internalDescription.isEmpty()) {
      this.internalDescription = name + " field schema generated by the CEDAR Artifact Library";
    }

    return self();
  }

  public SELF withDescription(String description) {
    if (description == null) {
      throw new IllegalArgumentException("null description passed to builder");
    }

    this.description = description;
    return self();
  }

  public SELF withIdentifier(String identifier) {
    if (identifier == null) {
      throw new IllegalArgumentException("null identifier passed to builder");
    }

    this.identifier = Optional.ofNullable(identifier);
    return self();
  }

  public SELF withPreferredLabel(String preferredLabel) {
    if (preferredLabel == null) {
      throw new IllegalArgumentException("null preferred label passed to builder");
    }

    this.preferredLabel = Optional.ofNullable(preferredLabel);
    return self();
  }

  public SELF withAlternateLabels(List<String> alternateLabels) {
    if (alternateLabels == null) {
      throw new IllegalArgumentException("null alternate labels passed to builder");
    }

    this.alternateLabels = alternateLabels;
    return self();
  }

  public SELF withVersion(Version version) {
    if (version == null) {
      throw new IllegalArgumentException("null artifact version passed to builder");
    }

    this.version = Optional.ofNullable(version);
    return self();
  }

  public SELF withStatus(Status status) {
    this.status = Optional.ofNullable(status);
    return self();
  }

  public SELF withCreatedBy(URI createdBy) {
    this.createdBy = Optional.ofNullable(createdBy);
    return self();
  }

  public SELF withModifiedBy(URI modifiedBy) {
    this.modifiedBy = Optional.ofNullable(modifiedBy);
    return self();
  }

  public SELF withCreatedOn(OffsetDateTime createdOn) {
    this.createdOn = Optional.ofNullable(createdOn);
    return self();
  }

  public SELF withLastUpdatedOn(OffsetDateTime lastUpdatedOn) {
    this.lastUpdatedOn = Optional.ofNullable(lastUpdatedOn);
    return self();
  }

  public SELF withPreviousVersion(URI previousVersion) {
    this.previousVersion = Optional.ofNullable(previousVersion);
    return self();
  }

  public SELF withDerivedFrom(URI derivedFrom) {
    this.derivedFrom = Optional.ofNullable(derivedFrom);
    return self();
  }

  public SELF withIsMultiple(boolean isMultiple) {
    this.isMultiple = isMultiple;
    return self();
  }

  public SELF withMinItems(Integer minItems) {
    this.minItems = Optional.ofNullable(minItems);
    return self();
  }

  public SELF withMaxItems(Integer maxItems) {
    this.maxItems = Optional.ofNullable(maxItems);
    return self();
  }

  public SELF withPropertyUri(URI propertyUri) {
    this.propertyUri = Optional.ofNullable(propertyUri);
    return self();
  }

  public SELF withLanguage(String language) {
    this.language = Optional.ofNullable(language);
    return self();
  }

  public SELF withInternalName(String internalName) {
    if (internalName == null) {
      throw new IllegalArgumentException("null JSON Schema title passed to builder");
    }

    this.internalName = internalName;
    return self();
  }

  public SELF withInternalDescription(String internalDescription) {
    if (internalDescription == null) {
      throw new IllegalArgumentException("null JSON Schema description passed to builder");
    }

    this.internalDescription = internalDescription;
    return self();
  }

  public SELF withAnnotations(Annotations annotations) {
    if (annotations == null) {
      throw new IllegalArgumentException("null annotations passed to builder");
    }

    this.annotations = Optional.ofNullable(annotations);
    return self();
  }

  public SELF withFieldUi(FieldUi fieldUi) {
    if (fieldUi == null) {
      throw new IllegalArgumentException("null field UI passed to builder");
    }

    this.fieldUi = fieldUi;

    return self();
  }

  public SELF withValueConstraints(ValueConstraints valueConstraints) {
    if (valueConstraints == null) {
      throw new IllegalArgumentException("null value constraints passed to builder");
    }

    this.valueConstraints = Optional.ofNullable(valueConstraints);
    return self();
  }
}
