package org.metadatacenter.artifacts.model.valueconstraint.fhir;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * {@link FhirCodeSystemResolver} backed by a live CEDAR terminology server's
 * {@code POST /code-systems/resolve} endpoint.
 *
 * <p>Automatically splits large batches into chunks of at most {@value #MAX_ITEMS_PER_DIRECTION}
 * items per direction to stay within the terminology server's per-request limit.
 */
public final class HttpFhirCodeSystemResolver implements FhirCodeSystemResolver
{
  public static final int MAX_ITEMS_PER_DIRECTION = 200;

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

  private final URI endpoint;
  private final HttpClient client;
  private final Duration timeout;

  public HttpFhirCodeSystemResolver(String terminologyBaseUrl)
  {
    this(terminologyBaseUrl, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(), DEFAULT_TIMEOUT);
  }

  public HttpFhirCodeSystemResolver(String terminologyBaseUrl, HttpClient client, Duration timeout)
  {
    Objects.requireNonNull(terminologyBaseUrl, "terminologyBaseUrl");
    String base = terminologyBaseUrl.endsWith("/") ? terminologyBaseUrl : terminologyBaseUrl + "/";
    this.endpoint = URI.create(base + "code-systems/resolve");
    this.client = Objects.requireNonNull(client, "client");
    this.timeout = Objects.requireNonNull(timeout, "timeout");
  }

  @Override
  public BatchResponse resolveBatch(BatchRequest request)
  {
    Objects.requireNonNull(request, "request");
    List<FhirToCedarQuery> fQueries = request.fhirToCedar();
    List<CedarToFhirQuery> cQueries = request.cedarToFhir();
    int fSize = fQueries == null ? 0 : fQueries.size();
    int cSize = cQueries == null ? 0 : cQueries.size();
    if (fSize <= MAX_ITEMS_PER_DIRECTION && cSize <= MAX_ITEMS_PER_DIRECTION) {
      return sendSingle(request);
    }

    String registryVersion = null;
    List<FhirToCedarAnswer> mergedF = fQueries == null ? null : new ArrayList<>(fSize);
    List<CedarToFhirAnswer> mergedC = cQueries == null ? null : new ArrayList<>(cSize);
    int maxLen = Math.max(fSize, cSize);
    for (int offset = 0; offset < maxLen; offset += MAX_ITEMS_PER_DIRECTION) {
      List<FhirToCedarQuery> fSlice = (fQueries != null && offset < fSize)
          ? fQueries.subList(offset, Math.min(offset + MAX_ITEMS_PER_DIRECTION, fSize))
          : null;
      List<CedarToFhirQuery> cSlice = (cQueries != null && offset < cSize)
          ? cQueries.subList(offset, Math.min(offset + MAX_ITEMS_PER_DIRECTION, cSize))
          : null;
      BatchResponse part = sendSingle(new BatchRequest(fSlice, cSlice, request.verifyUnheldLive()));
      if (registryVersion == null && part.registryVersion() != null) {
        registryVersion = part.registryVersion();
      }
      if (mergedF != null && fSlice != null) {
        mergedF.addAll(part.fhirToCedarOrEmpty());
      }
      if (mergedC != null && cSlice != null) {
        mergedC.addAll(part.cedarToFhirOrEmpty());
      }
    }
    return new BatchResponse(registryVersion, mergedF, mergedC);
  }

  private BatchResponse sendSingle(BatchRequest request)
  {
    try {
      byte[] payload = JSON.writeValueAsBytes(request);
      HttpRequest httpRequest = HttpRequest.newBuilder(endpoint)
          .timeout(timeout)
          .header("Content-Type", "application/json")
          .header("Accept", "application/json")
          .POST(HttpRequest.BodyPublishers.ofByteArray(payload))
          .build();
      HttpResponse<byte[]> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofByteArray());
      if (response.statusCode() != 200) {
        String snippet = new String(response.body(), StandardCharsets.UTF_8);
        if (snippet.length() > 300) {
          snippet = snippet.substring(0, 300) + "...";
        }
        throw new IllegalStateException("Terminology server /code-systems/resolve returned HTTP "
            + response.statusCode() + ": " + snippet);
      }
      return JSON.readValue(response.body(), BatchResponse.class);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted calling " + endpoint, e);
    } catch (IOException e) {
      throw new IllegalStateException("Failed calling " + endpoint + ": " + e.getMessage(), e);
    }
  }
}
