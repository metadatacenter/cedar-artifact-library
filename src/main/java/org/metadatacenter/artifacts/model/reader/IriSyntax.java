package org.metadatacenter.artifacts.model.reader;

import org.metadatacenter.model.validation.IriReference;
import org.metadatacenter.model.validation.IdentifierPolicy;

import java.net.URI;
import java.net.URISyntaxException;

/** The IRI parse the readers share for every position except a field's value. */
final class IriSyntax
{
  private IriSyntax() {}

  /**
   * The value as a {@link URI}, refused when RFC 3987 does not allow one of its characters or
   * java.net.URI cannot hold it as spelled. java.net.URI alone accepts a private-use character
   * outside a query, an unpaired surrogate and a noncharacter, all of which the validator refuses, so
   * a reader used to open what nothing should have stored. A field's value goes through
   * {@link IriReference} itself, because the model keeps that value's spelling separately.
   */
  static URI uri(String value) throws URISyntaxException
  {
    return IdentifierPolicy.reference(value);
  }

  /**
   * The value as an identifier: an absolute IRI, with no space separator. Every identifier outside
   * a field's value is one. java.net.URI refuses the no-break space and the other space separators
   * RFC 3987 allows, so {@link #uri} already does; this adds that the reference is not relative,
   * which the empty string is.
   */
  static URI absolute(String value) throws URISyntaxException
  {
    return IdentifierPolicy.absolute(value);
  }

  /**
   * The value as the IRI of a property, a term or a class: an identifier written in full, as an
   * annotation's key is. A prefixed name such as {@code schema:name} is an absolute IRI to {@link #absolute}
   * and is refused here.
   */
  static URI standalone(String value) throws URISyntaxException
  {
    return IdentifierPolicy.standalone(value);
  }
}
