package org.metadatacenter.artifacts.model.reader;

public class ArtifactParseException extends RuntimeException
{
  private final String parseErrorMessage;
  private final String fieldKey;
  private final String path;

  /**
   * A refusal of the key at a path, or of the value at the path itself where the key is empty. The message ends with
   * the whole position, the key included, in place of the period that closes a message which is a sentence.
   */
  public ArtifactParseException(String parseErrorMessage, String fieldKey, String path)
  {
    super(parseErrorMessage.replaceFirst("\\.$", "") + " at " + position(fieldKey, path));
    this.parseErrorMessage = parseErrorMessage;
    this.fieldKey = fieldKey;
    this.path = path;
  }

  private static String position(String fieldKey, String path)
  {
    if (fieldKey.isEmpty())
      return path;
    return path + (path.endsWith("/") ? "" : "/") + fieldKey;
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
