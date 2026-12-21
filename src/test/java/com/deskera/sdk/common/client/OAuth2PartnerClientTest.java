package com.deskera.sdk.common.client;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

import com.deskera.sdk.common.dto.ENVIRONMENT;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestTemplate;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

public class OAuth2PartnerClientTest {

  private URI lastUri;
  private HttpHeaders lastHeaders;
  private String lastBody;
  private OAuth2PartnerClient client;

  @BeforeMethod
  public void setUp() {
    RestTemplate restTemplate = new RestTemplate();
    restTemplate.setInterceptors(Collections.singletonList((request, body, execution) -> {
      lastUri = request.getURI();
      lastHeaders = request.getHeaders();
      lastBody = new String(body, StandardCharsets.UTF_8);
      return okJson("{\"access_token\":\"a\",\"refresh_token\":\"r\",\"deskera-token\":\"d\"}");
    }));
    new ApiClient("client-id", restTemplate, "client-secret", ENVIRONMENT.DEV,
        "https://partner.example/callback");
    ApiClient.deskeraApiHost = "https://api.example";
    ApiClient.setAttachClientCredentialsToApiCalls(false);
    client = new OAuth2PartnerClient();
  }

  @Test
  public void authCodeExchangeSendsGrantInBodyNotUrl() {
    client.connectWithDeskera("the-code");

    assertEquals(lastUri.toString(), "https://api.example/oauth/token");
    assertNull(lastUri.getQuery());
    assertTrue(lastBody.contains("grant_type=authorization_code"), lastBody);
    assertTrue(lastBody.contains("code=the-code"), lastBody);
    assertTrue(MediaType.APPLICATION_FORM_URLENCODED.includes(lastHeaders.getContentType()));
    assertTrue(lastHeaders.getFirst(HttpHeaders.AUTHORIZATION).startsWith("Basic "));
  }

  @Test
  public void refreshSendsTokenInBodyNotUrl() {
    client.getRefreshToken("old-refresh");

    assertNull(lastUri.getQuery());
    assertTrue(lastBody.contains("grant_type=refresh_token"), lastBody);
    assertTrue(lastBody.contains("refresh_token=old-refresh"), lastBody);
  }

  @Test
  public void apiCallsDoNotCarryClientSecretByDefault() {
    HttpHeaders headers = client.getHttpHeaders("user-token");
    assertEquals(headers.getFirst("x-access-token"), "user-token");
    assertFalse(headers.containsKey(HttpHeaders.AUTHORIZATION));
  }

  @Test
  public void apiCallsCanOptBackIntoClientCredentials() {
    ApiClient.setAttachClientCredentialsToApiCalls(true);
    assertTrue(client.getHttpHeaders("user-token").containsKey(HttpHeaders.AUTHORIZATION));
  }

  @Test
  public void stripQueryRedactsParameters() {
    assertEquals(ApiClient.stripQuery("https://h/oauth/token?code=x&refresh_token=y"),
        "https://h/oauth/token?<redacted>");
    assertEquals(ApiClient.stripQuery("https://h/v1/products"), "https://h/v1/products");
  }

  @Test(expectedExceptions = IllegalArgumentException.class)
  public void authenticateRejectsEmptyState() {
    client.authenticate(null, "");
  }

  private static ClientHttpResponse okJson(String json) {
    return new ClientHttpResponse() {
      public HttpStatus getStatusCode() { return HttpStatus.OK; }
      public int getRawStatusCode() { return 200; }
      public String getStatusText() { return "OK"; }
      public void close() { }
      public InputStream getBody() {
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
      }
      public HttpHeaders getHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
      }
    };
  }
}
