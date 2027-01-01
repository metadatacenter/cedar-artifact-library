package org.metadatacenter.artifacts.model.reader;

public class ArtifactParseException extends RuntimeException
{
  private final String parseErrorMessage;
  private final String fieldKey;
  private final String path;

  /** A refusal of the key at a path, or of the value at the path itself where the key is empty. */
  public ArtifactParseException(String parseErrorMessage, String fieldKey, String path)
  {
    super(parseErrorMessage + (fieldKey.isEmpty() ? "" : " for field " + fieldKey) + " at " + path);
    this.parseErrorMessage = parseErrorMessage;
    this.fieldKey = fieldKey;
    this.path = path;
  }

  public String getParseErrorMessage()
  {
    return parseErrorMessage;
  }

  public String getFieldKey()
  {
    return fieldKey;
  }

  public String getPath()
  {
    return path;
  }
}
