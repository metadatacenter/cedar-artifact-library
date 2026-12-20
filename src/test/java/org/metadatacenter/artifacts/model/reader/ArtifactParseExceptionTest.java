package org.metadatacenter.artifacts.model.reader;

import org.junit.jupiter.api.Test;

import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ArtifactParseExceptionTest
{
  @Test public void testPreservesFieldKey()
  {
    ArtifactParseException ex = new ArtifactParseException("bad value", "schema:name", "/template/foo");
    assertEquals("schema:name", ex.getFieldKey());
  }

  @Test public void testPreservesPath()
  {
    ArtifactParseException ex = new ArtifactParseException("bad value", "schema:name", "/template/foo");
    assertEquals("/template/foo", ex.getPath());
  }

  @Test public void testMessageContainsBothFieldKeyAndPath()
  {
    // Consumers display ex.getMessage() to humans; both the offending field name and the path
    // to it must appear so the message is actionable.
    ArtifactParseException ex = new ArtifactParseException("bad value", "schema:name", "/template/foo");
    String message = Objects.requireNonNull(ex.getMessage());
    assertTrue(message.contains("schema:name"),
      "exception message missing field key. Got: " + message);
    assertTrue(message.contains("/template/foo"),
      "exception message missing path. Got: " + message);
    assertTrue(message.contains("bad value"),
      "exception message missing root cause. Got: " + message);
    // And the raw parse-error message is recoverable separately.
    assertEquals("bad value", ex.getParseErrorMessage());
  }
}
