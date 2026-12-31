package org.metadatacenter.artifacts.util;

import org.metadatacenter.model.validation.TextPolicy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.fields.constraints.VersionSpec;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;
import java.util.function.Function;

/**
 * Freeze inline controlled terms at publication. Verify existing pins and reviewed current sources
 * without rewriting bound snapshots. A publishing resolver must reject unresolved required pins. An
 * unpinned class entry that states no usable source or IRI is refused here, since no resolver is asked.
 */
public final class TemplateVersionFreezer {

  private static final String VALUE_CONSTRAINTS = "_valueConstraints";
  private static final String VERSION = "version";

  /** Freezes unpinned inline controlled-term constraints, preserving referenced snapshots. */
  public static void freeze(JsonNode document, ControlledTermVersionFreezer.VersionResolver resolver) {
    if (document == null) {
      return;
    }
    if (document.isObject()) {
      JsonNode vc = document.get(VALUE_CONSTRAINTS);
      if (vc instanceof ObjectNode constraints) {
        boolean bound = document.hasNonNull(
            org.metadatacenter.artifacts.model.valueconstraint.ValueConstraintModel.JSON_VALUE_CONSTRAINT_REF);
        freezeConstraints(constraints, resolver, bound);
      }
      for (JsonNode child : document) {
        freeze(child, resolver); // nested fields live under "properties", elements nest arbitrarily deep
      }
    } else if (document.isArray()) {
      for (JsonNode child : document) {
        freeze(child, resolver);
      }
    }
  }

  private static void freezeConstraints(ObjectNode valueConstraints,
                                        ControlledTermVersionFreezer.VersionResolver resolver, boolean bound) {
    JsonNode reserved = valueConstraints.get("valueSets");
    if (reserved != null && (!reserved.isArray() || !reserved.isEmpty()))
      throw new IllegalStateException("Expected valueSets to be an empty array");
    verifyOperands(valueConstraints, resolver);
    for (String group : java.util.List.of("ontologies", "branches", "classes")) {
      for (JsonNode node : valueConstraints.path(group)) {
        if (!(node instanceof ObjectNode entry)) continue;
        if (group.equals("classes") && isUnpinned(entry) && listed(entry)) continue;
        String system = sourceSystem(entry);
        String acronym = textValue(entry, switch (group) {
          case "classes" -> "source";
          default -> "acronym";
        }).orElse("");
        if (group.equals("classes"))
          acronym = ControlledTermVersionFreezer.classAcronym(acronym);
        if (isUnpinned(entry)
            && ControlledTermVersionFreezer.reviewedSource(system, acronym)
            && resolver.servesUnversioned(system, acronym)) {
          if (entry.has("iri")) throw new IllegalStateException("Unverified source identity for " + acronym);
          requireSupportedOperator(entry, acronym);
          if (!bound) {
            entry.remove(VERSION);
            entry.put("sourceSystem", ControlledTermVersionFreezer.CURRENT_SOURCE);
          }
        } else if (ControlledTermVersionFreezer.CURRENT_SOURCE.equalsIgnoreCase(system.trim())) {
          throw new IllegalStateException("Cannot confirm unversioned source " + acronym);
        } else if (!isUnpinned(entry)) {
          resolver.verifyExistingPin(system, acronym, entry.path(VERSION).path("id").textValue());
        }
      }
    }
    if (bound) return;
    freezeEntries(valueConstraints.get("ontologies"),
        e -> textValue(e, "acronym").flatMap(a -> resolver.currentVersionByAcronym(sourceSystem(e), a)));
    freezeEntries(valueConstraints.get("branches"),
        e -> textValue(e, "acronym").flatMap(a -> resolver.currentVersionByAcronym(sourceSystem(e), a)));
    freezeEntries(valueConstraints.get("classes"),
        e -> listed(e) ? Optional.empty()
            : ControlledTermVersionFreezer.currentClassVersion(classSourceSystem(e),
                textValue(e, "source").orElse(""), classUri(e), resolver));
  }

  // Published references carry immutable composed caches. Check both sides of a rule, including
  // resolved references and intersections, without treating a reference revision as a source pin.
  private static void verifyOperands(JsonNode node, ControlledTermVersionFreezer.VersionResolver resolver) {
    if (node.isArray()) {
      for (JsonNode child : node) verifyOperands(child, resolver);
    } else if (node instanceof ObjectNode entry) {
      if (entry.has("sourceAcronym")) {
        String acronym = entry.path("sourceAcronym").asText("");
        String system = sourceSystem(entry);
        if (ControlledTermVersionFreezer.CURRENT_SOURCE.equalsIgnoreCase(system.trim())) {
          if (!isUnpinned(entry) || entry.has("sourceIri")
              || !ControlledTermVersionFreezer.reviewedSource(system, acronym)
              || !resolver.servesUnversioned(system, acronym))
            throw new IllegalStateException("Cannot confirm unversioned source " + acronym);
          requireSupportedOperator(entry, acronym);
        } else if (!isUnpinned(entry)) {
          resolver.verifyExistingPin(system, acronym, entry.path(VERSION).path("id").textValue());
        }
      }
      for (String key : java.util.List.of("values", "of", "exclude", "resolved"))
        if (entry.has(key)) verifyOperands(entry.get(key), resolver);
    }
  }

  static void requireSupportedOperator(ObjectNode entry, String acronym) {
    if ("HHEARVS".equals(acronym) && "descendant-leaf".equals(entry.path("operator").textValue()))
      throw new IllegalStateException("Incomplete HHEARVS coverage cannot establish leaf status");
  }

  private static String sourceSystem(ObjectNode entry) {
    return textValue(entry, "sourceSystem").orElse("bioportal");
  }

  private static void freezeEntries(JsonNode entries, Function<ObjectNode, Optional<VersionSpec>> resolve) {
    if (entries == null || !entries.isArray()) {
      return;
    }
    for (JsonNode entry : entries) {
      if (entry.isObject() && isUnpinned((ObjectNode) entry)
          && !ControlledTermVersionFreezer.CURRENT_SOURCE.equals(sourceSystem((ObjectNode) entry))) {
        resolve.apply((ObjectNode) entry)
            .ifPresent(v -> ((ObjectNode) entry).set(VERSION, versionNode((ObjectNode) entry, v)));
      }
    }
  }

  /** Missing, explicit null, and the legacy latest sentinel all name mutable current content. */
  private static boolean isUnpinned(ObjectNode entry) {
    JsonNode version = entry.get(VERSION);
    return version == null || version.isNull()
        || version.isTextual() && "latest".equalsIgnoreCase(version.asText());
  }

  /** Serializes a triple as {@code {id, effectiveDate?, declaredVersion?}}, omitting absent parts. */
  private static ObjectNode versionNode(ObjectNode parent, VersionSpec spec) {
    ObjectNode version = parent.objectNode();
    version.put("id", spec.id());
    spec.effectiveDate().ifPresent(d -> version.put("effectiveDate", d));
    spec.declaredVersion().ifPresent(d -> version.put("declaredVersion", d));
    return version;
  }

  private static Optional<String> textValue(ObjectNode entry, String field) {
    JsonNode node = entry.get(field);
    return node != null && node.isTextual() && !TextPolicy.isBlank(node.asText())
        ? Optional.of(node.asText()) : Optional.empty();
  }

  private static boolean listed(ObjectNode entry) {
    return ControlledTermVersionFreezer.definedByTheList(classSourceSystem(entry),
        "Value".equalsIgnoreCase(entry.path("type").asText()), entry.hasNonNull("iri"));
  }

  /** A stated source system that is not text selects no source, so it is not read as the default one. */
  private static String classSourceSystem(ObjectNode entry) {
    JsonNode system = entry.get("sourceSystem");
    if (system != null && !system.isNull() && !system.isTextual())
      throw new IllegalStateException("Malformed source system for class " + entry.path("uri").asText());
    return sourceSystem(entry);
  }

  /** The class an entry names. Without a readable absolute IRI, no release can be shown to hold it. */
  private static URI classUri(ObjectNode entry) {
    String value = textValue(entry, "uri")
        .orElseThrow(() -> new IllegalStateException("A class entry has no IRI"));
    try {
      URI uri = new URI(value);
      if (uri.isAbsolute()) return uri;
    } catch (URISyntaxException malformed) {
      throw new IllegalStateException("Malformed class IRI " + value, malformed);
    }
    throw new IllegalStateException("Malformed class IRI " + value);
  }

  private TemplateVersionFreezer() {}
}
