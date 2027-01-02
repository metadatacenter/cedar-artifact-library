package org.metadatacenter.artifacts.model.reader;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.metadatacenter.artifacts.model.core.AnnotationValue;
import org.metadatacenter.artifacts.model.core.IriAnnotationValue;
import org.metadatacenter.artifacts.model.core.LiteralAnnotationValue;
import org.metadatacenter.artifacts.model.core.Status;
import org.metadatacenter.model.validation.AnnotationPolicy;
import org.metadatacenter.model.validation.IdentifierPolicy;
import org.metadatacenter.artifacts.model.core.Version;
import org.metadatacenter.artifacts.model.core.fields.XsdDatatype;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.metadatacenter.artifacts.model.reader.JsonArtifactShapeChecks.*;
import static org.metadatacenter.artifacts.model.reader.JsonNodeReaders.*;
import static org.metadatacenter.artifacts.model.reader.JsonValueConstraintsReader.*;
import static org.metadatacenter.model.ModelNodeNames.*;
import org.jspecify.annotations.Nullable;

final class JsonNodeReaders {
  private JsonNodeReaders() {}

  static Optional<Integer> readInteger(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null || jsonNode.isNull()) {
      return Optional.empty();
    }

    if (!jsonNode.isInt()) {
      throw new ArtifactParseException("Value must be an integer", fieldKey, path);
    }

    return Optional.of(jsonNode.asInt());
  }


  static Optional<Number> readNumber(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null || jsonNode.isNull()) {
      return Optional.empty();
    }

    if (!jsonNode.isNumber()) {
      throw new ArtifactParseException("Value must be a number", fieldKey, path);
    }

    // Retain BigInteger/BigDecimal nodes; narrowing to long/double loses their bounds.
    return Optional.of(jsonNode.numberValue());
  }


  static boolean readBoolean(ObjectNode sourceNode, String path, String fieldKey, boolean defaultValue) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null || jsonNode.isNull()) {
      return defaultValue;
    }

    if (!jsonNode.isBoolean()) {
      throw new ArtifactParseException("Value must be boolean", fieldKey, path);
    }

    return jsonNode.asBoolean();
  }


  static Optional<Boolean> readOptionalBoolean(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null || jsonNode.isNull()) {
      return Optional.empty();
    }

    if (!jsonNode.isBoolean()) {
      throw new ArtifactParseException("Value must be boolean", fieldKey, path);
    }

    return Optional.of(jsonNode.asBoolean());
  }


  static ObjectNode readChildNode(ObjectNode parentNode, String path, String fieldKey) {
    JsonNode childNode = parentNode.get(fieldKey);

    if (childNode == null) {
      throw new ArtifactParseException("No " + fieldKey + " field", fieldKey, path);
    } else if (childNode.isNull()) {
      throw new ArtifactParseException("Null " + fieldKey + " field", fieldKey, path);
    } else if (!childNode.isObject()) {
      throw new ArtifactParseException("Value must be an object", fieldKey, path);
    }

    return (ObjectNode) childNode;
  }


  static @Nullable ObjectNode readValueConstraintsNode(ObjectNode parentNode, String path, String fieldKey) {
    JsonNode childNode = parentNode.get(fieldKey);

    if (childNode == null) {
      return null;
    } else if (childNode.isNull()) {
      return null;
    } else if (!childNode.isObject()) {
      throw new ArtifactParseException("Value must be an object", fieldKey, path);
    }

    return (ObjectNode) childNode;
  }


  static AnnotationValue<?> readAnnotationValue(String key, JsonNode value, String path) {
    if (!AnnotationPolicy.isValidKey(key))
      throw new ArtifactParseException("An annotation key must be an absolute IRI", key, path);
    if (!(value instanceof ObjectNode body) || body.size() != 1 || !(body.has(JSON_LD_VALUE) || body.has(JSON_LD_ID)))
      throw new ArtifactParseException("An annotation must contain exactly one of @id or @value", key, path);
    String location = path + "/" + key.replace("~", "~0").replace("/", "~1");
    if (body.has(JSON_LD_VALUE))
      return new LiteralAnnotationValue(readRequiredString(body, location, JSON_LD_VALUE));
    return new IriAnnotationValue(readRequiredStandaloneUri(body, location, JSON_LD_ID));
  }

  static @Nullable ObjectNode readAnnotationsNode(ObjectNode parentNode, String path, String fieldKey) {
    JsonNode childNode = parentNode.get(fieldKey);

    if (childNode == null) {
      return null;
    } else if (!childNode.isObject()) {
      throw new ArtifactParseException("Value must be an object", fieldKey, path);
    }

    return (ObjectNode) childNode;
  }


  static LinkedHashMap<String, String> readString2StringMap(ObjectNode parentNode, String path, String fieldKey) {
    LinkedHashMap<String, String> string2StringMap = new LinkedHashMap<>();

    JsonNode childNode = parentNode.get(fieldKey);

    if (childNode != null && !childNode.isNull()) {

      if (!childNode.isObject()) {
        throw new ArtifactParseException("Value of field must be an object", fieldKey, path);
      }

      Iterator<Map.Entry<String, JsonNode>> fieldEntries = childNode.fields();

      while (fieldEntries.hasNext()) {
        var fieldEntry = fieldEntries.next();

        if (fieldEntry.getValue().isTextual()) {
          String currentFieldKey = fieldEntry.getKey();
          String currentFieldValue = fieldEntry.getValue().textValue();

          if (currentFieldValue != null) {
            string2StringMap.put(currentFieldKey, currentFieldValue);
          }
        } else {
          throw new ArtifactParseException("Object in field must contain string values", fieldKey, path);
        }
      }
    }
    return string2StringMap;
  }


  static LinkedHashMap<String, String> readSimpleContextEntries(ObjectNode parentNode, String path) {
    LinkedHashMap<String, String> string2StringMap = new LinkedHashMap<>();

    JsonNode childNode = parentNode.get(JSON_LD_CONTEXT);

    if (childNode != null && !childNode.isNull()) {

      if (!childNode.isObject()) {
        throw new ArtifactParseException("Value of field must be an object", JSON_LD_CONTEXT, path);
      }

      Iterator<Map.Entry<String, JsonNode>> fieldEntries = childNode.fields();

      while (fieldEntries.hasNext()) {
        var fieldEntry = fieldEntries.next();

        if (fieldEntry.getValue().isTextual()) {
          String currentFieldKey = fieldEntry.getKey();
          String currentFieldValue = fieldEntry.getValue().textValue();

          if (currentFieldValue != null) {
            string2StringMap.put(currentFieldKey, currentFieldValue);
          }
        }
      }
    }
    return string2StringMap;
  }


  static LinkedHashMap<String, URI> readString2UriMap(ObjectNode parentNode, String path, String fieldKey) {
    return readString2UriMap(parentNode, path, fieldKey, java.util.Set.of());
  }

  /**
   * The term-to-IRI entries of a {@code @context}. Its {@code "_annotations": "@nest"} entry maps the
   * annotations container to a JSON-LD keyword, not to an IRI, and the model holds it as the presence
   * of annotations. It is left out, so a writer emits it exactly when the artifact has annotations,
   * and never a stale copy after they are removed.
   */
  static LinkedHashMap<String, URI> readContextTerms(ObjectNode parentNode, String path) {
    return readString2UriMap(parentNode, path, JSON_LD_CONTEXT, java.util.Set.of(ANNOTATIONS));
  }

  /**
   * The term-to-IRI entries of the {@code @context} of an instance or an element occurrence. Each maps a
   * child, an attribute or a prefix to a standalone IRI. {@code @language} states a language instead.
   */
  static LinkedHashMap<String, URI> readInstanceContextTerms(ObjectNode parentNode, String path) {
    LinkedHashMap<String, URI> terms = readContextTerms(parentNode, path);
    terms.forEach((key, iri) -> {
      if (!key.equals(JSON_LD_LANGUAGE) && !IdentifierPolicy.isStandalone(iri.toString()))
        throw new ArtifactParseException("Property IRI " + iri + " " + IdentifierPolicy.standaloneRequirement(iri.toString()),
            key, path + (path.endsWith("/") ? "" : "/") + JSON_LD_CONTEXT);
    });
    return terms;
  }

  private static LinkedHashMap<String, URI> readString2UriMap(ObjectNode parentNode, String path, String fieldKey,
      java.util.Set<String> skipped) {
    LinkedHashMap<String, URI> string2UriMap = new LinkedHashMap<>();

    JsonNode childNode = parentNode.get(fieldKey);

    if (childNode != null) {

      if (!childNode.isObject()) {
        throw new ArtifactParseException("Value of field must be an object", fieldKey, path);
      }

      Iterator<Map.Entry<String, JsonNode>> fieldEntries = childNode.fields();

      while (fieldEntries.hasNext()) {
        var fieldEntry = fieldEntries.next();

        if (skipped.contains(fieldEntry.getKey())) {
          continue;
        }

        if (fieldEntry.getValue().isTextual()) { // We only record simple term->term URI entries
          String currentFieldKey = fieldEntry.getKey();
          String currentFieldValue = fieldEntry.getValue().textValue();

          try {
            URI currentFieldUriValue = IriSyntax.uri(currentFieldValue);
            string2UriMap.put(currentFieldKey, currentFieldUriValue);
          } catch (URISyntaxException e) {
            throw new ArtifactParseException("Object in field must contain URI values", fieldKey, path);
          }
        }
      }
    }
    return string2UriMap;
  }


  static Optional<Version> readVersion(ObjectNode sourceNode, String path, String fieldKey) {
    Optional<String> version = readString(sourceNode, path, fieldKey);

    if (version.isEmpty())
      return Optional.empty();

    if (!Version.isValidVersion(version.get()))
      throw new ArtifactParseException("Invalid version " + version.get(), fieldKey, path);

    return Optional.of(Version.fromString(version.get()));
  }


  static Optional<Status> readStatus(ObjectNode sourceNode, String path, String fieldKey) {
    Optional<String> status = readString(sourceNode, path, fieldKey);

    if (status.isPresent()) {
      // A status matches ignoring case, as Status.fromString does.
      try {
        return Optional.of(Status.fromString(status.get()));
      } catch (IllegalArgumentException e) {
        throw new ArtifactParseException("Invalid status \"" + status.get() + "\"; should be "
            + alternatives(Arrays.stream(Status.values()).map(Status::getText).toList()), fieldKey, path);
      }
    } else {
      return Optional.empty();
    }
  }


  /** The spellings a refusal offers in place of the one it refuses: "a or b", or "a, b or c". */
  static String alternatives(List<String> spellings) {
    int last = spellings.size() - 1;
    return last == 0
        ? spellings.get(0)
        : String.join(", ", spellings.subList(0, last)) + " or " + spellings.get(last);
  }


  static Optional<OffsetDateTime> readOffsetDateTime(ObjectNode sourceNode, String path, String fieldKey) {
    Optional<String> dateTimeValue = readString(sourceNode, path, fieldKey);
    try {
      if (dateTimeValue.isPresent()) {
        return Optional.of(OffsetDateTimes.parse(dateTimeValue.get()));
      } else {
        return Optional.empty();
      }
    } catch (DateTimeParseException e) {
      throw new ArtifactParseException("Invalid offset datetime value " + dateTimeValue + ": " + e.getMessage(),
          fieldKey, path);
    }
  }


  static Optional<URI> readUri(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null || jsonNode.isNull()) {
      return Optional.empty();
    }

    if (!jsonNode.isTextual()) {
      throw new ArtifactParseException("Value of URI field must be textual", fieldKey, path);
    }

    String uriValue = jsonNode.asText();

    if (uriValue.isEmpty()) {
      return Optional.empty();
    }

    if (XsdDatatype.isKnownXsdDatatype(uriValue)) {
      return Optional.of(XsdDatatype.fromString(uriValue).toUri());
    } else {
      try {
        return Optional.of(IriSyntax.uri(uriValue));
      } catch (URISyntaxException e) {
        throw new ArtifactParseException("Value " + uriValue + " in URI field must be a valid URI", fieldKey, path);
      }
    }
  }


  /**
   * An identifier-valued key: absent or null reads as no value, and a stated value must be a
   * standalone IRI. Unlike {@link #readUri}, the empty string is refused rather than read as absent.
   */
  static Optional<URI> readStandaloneUri(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null || jsonNode.isNull())
      return Optional.empty();

    return Optional.of(readRequiredStandaloneUri(sourceNode, path, fieldKey));
  }

  /**
   * An identifier-valued key: absent or null reads as no value, and a stated value must be an
   * absolute IRI. Unlike {@link #readUri}, the empty string is refused rather than read as absent.
   */
  static Optional<URI> readAbsoluteUri(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null || jsonNode.isNull())
      return Optional.empty();

    return Optional.of(readRequiredAbsoluteUri(sourceNode, path, fieldKey));
  }


  /** The IRI of a term, which is a standalone IRI. */
  static URI readRequiredStandaloneUri(ObjectNode sourceNode, String path, String fieldKey) {
    URI uri = readRequiredAbsoluteUri(sourceNode, path, fieldKey);
    if (!IdentifierPolicy.isStandalone(uri.toString()))
      throw new ArtifactParseException("Value " + uri + " " + IdentifierPolicy.standaloneRequirement(uri.toString()),
          fieldKey, path);
    return uri;
  }


  static URI readRequiredAbsoluteUri(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null)
      throw new ArtifactParseException("No URI value present", fieldKey, path);
    if (jsonNode.isNull())
      throw new ArtifactParseException("Null value present", fieldKey, path);
    if (!jsonNode.isTextual())
      throw new ArtifactParseException("Value must be a URI", fieldKey, path);

    try {
      return IriSyntax.absolute(jsonNode.asText());
    } catch (URISyntaxException e) {
      throw new ArtifactParseException("Value " + jsonNode.asText() + " must be an absolute IRI", fieldKey, path);
    }
  }


  static Optional<String> readString(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null || jsonNode.isNull()) {
      return Optional.empty();
    } else if (!jsonNode.isTextual()) {
      throw new ArtifactParseException("Value of text field must be textual", fieldKey, path);
    } else {
      return Optional.of(jsonNode.asText());
    }
  }


  static Optional<String> readPossiblyNullString(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null) {
      return Optional.empty();
    } else if (jsonNode.isNull()) {
      return Optional.empty();
    } else if (!jsonNode.isTextual()) {
      throw new ArtifactParseException("Value of text field must be textual", fieldKey, path);
    } else {
      return Optional.of(jsonNode.asText());
    }
  }


  static String readString(ObjectNode sourceNode, String path, String fieldKey, String defaultValue) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null || jsonNode.isNull()) {
      return defaultValue;
    } else if (!jsonNode.isTextual()) {
      throw new ArtifactParseException("Value of text field must be textual", fieldKey, path);
    } else {
      return jsonNode.asText();
    }
  }


  static String readRequiredString(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null) {
      throw new ArtifactParseException("No text value present", fieldKey, path);
    } else if (jsonNode.isNull()) {
      throw new ArtifactParseException("Null value present", fieldKey, path);
    } else {
      if (!jsonNode.isTextual()) {
        throw new ArtifactParseException("Value must be textual", fieldKey, path);
      }

      return jsonNode.asText();
    }
  }


  /** A required string that must not be empty, as a schema artifact's name must not be. */
  static String readRequiredNonEmptyString(ObjectNode sourceNode, String path, String fieldKey) {
    String value = readRequiredString(sourceNode, path, fieldKey);

    if (value.isEmpty()) {
      throw new ArtifactParseException("Expecting non-empty string value", fieldKey, path);
    }

    return value;
  }


  static int readRequiredInt(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);

    if (jsonNode == null) {
      throw new ArtifactParseException("No int value present", fieldKey, path);
    } else if (jsonNode.isNull()) {
      throw new ArtifactParseException("Null value present", fieldKey, path);
    } else {
      if (!jsonNode.isInt()) {
        throw new ArtifactParseException("Value must be an int", fieldKey, path);
      }

      return jsonNode.asInt();
    }
  }


  static List<String> readStringArray(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);
    List<String> stringValues = new ArrayList<>();

    if (jsonNode != null && !jsonNode.isNull()) {
      if (jsonNode.isArray()) {
        Iterator<JsonNode> nodeIterator = jsonNode.iterator();

        int arrayIndex = 0;
        while (nodeIterator.hasNext()) {
          JsonNode jsonValueNode = nodeIterator.next();
          if (jsonValueNode != null) {
            if (!jsonValueNode.isTextual()) {
              throw new ArtifactParseException("Value in array at index " + arrayIndex + " must be a string", fieldKey,
                  path);
            }
            String stringValue = jsonValueNode.asText();
            if (!stringValue.isEmpty()) {
              stringValues.add(stringValue);
            }
          }
          arrayIndex++;
        }
      } else {
        String textValue = readString(sourceNode, path, fieldKey, "");
        if (textValue != null && !textValue.isEmpty()) {
          stringValues.add(textValue);
        }
      }
    }
    return stringValues;
  }


  static List<URI> readUriArray(ObjectNode sourceNode, String path, String fieldKey) {
    JsonNode jsonNode = sourceNode.get(fieldKey);
    List<URI> uriValues = new ArrayList<>();

    if (jsonNode != null && !jsonNode.isNull()) {
      if (jsonNode.isArray()) {
        Iterator<JsonNode> nodeIterator = jsonNode.iterator();

        int arrayIndex = 0;
        while (nodeIterator.hasNext()) {
          JsonNode itemNode = nodeIterator.next();
          if (itemNode != null) {
            if (!itemNode.isTextual()) {
              throw new ArtifactParseException("Value in URI array at index " + arrayIndex + " must be textual",
                  fieldKey, path);
            }
            // A known XSD name is expanded as readUri expands it, so a one-element array names the same IRI
            // as the string it holds.
            String itemValue = itemNode.asText();
            if (XsdDatatype.isKnownXsdDatatype(itemValue)) {
              uriValues.add(XsdDatatype.fromString(itemValue).toUri());
            } else {
              try {
                URI uriValue = IriSyntax.uri(itemValue);
                uriValues.add(uriValue);
              } catch (URISyntaxException e) {
                throw new ArtifactParseException("Value in URI array at index " + arrayIndex + " must a valid URI",
                    fieldKey, path);
              }
            }
          }
          arrayIndex++;
        }
      } else {
        Optional<URI> uriValue = readUri(sourceNode, path, fieldKey);
        if (uriValue.isPresent()) {
          uriValues.add(uriValue.get());
        }
      }
    }
    return uriValues;
  }


  static Optional<Version> readModelVersion(ObjectNode sourceNode, String path) {
    Optional<String> versionString = readString(sourceNode, path, SCHEMA_ORG_SCHEMA_VERSION);

    if (versionString.isEmpty())
      return Optional.empty();

    if (!Version.isValidVersion(versionString.get()))
      throw new ArtifactParseException("Invalid model version " + versionString.get(),
        SCHEMA_ORG_SCHEMA_VERSION, path);

    return Optional.of(Version.fromString(versionString.get()));
  }


  static Optional<String> readLanguage(ObjectNode sourceNode, String path) {
    Map<String, String> contextEntries = readSimpleContextEntries(sourceNode, path);

    if (contextEntries.containsKey(JSON_LD_LANGUAGE)) {
      return Optional.of(contextEntries.get(JSON_LD_LANGUAGE));
    } else {
      return Optional.empty();
    }
  }


  static boolean hasJsonLdContextField(ObjectNode sourceNode) {
    return sourceNode.get(JSON_LD_CONTEXT) != null;
  }

}
