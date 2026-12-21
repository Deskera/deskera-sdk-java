package com.deskera.sdk.common.client;

import com.deskera.sdk.common.dto.ENVIRONMENT;
import com.deskera.sdk.common.util.constants.ApiConstants;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.codec.binary.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.PropertySource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

@Data
@Log4j2
@PropertySource(value = {"classpath:/application.properties"})
@NoArgsConstructor
public  class ApiClient extends EnvironmentEndpoints{

  protected static String oAuth2PartnerClientId;

  protected static RestTemplate restTemplate;

  protected static  String oAuth2PartnerSecret;

  protected static ENVIRONMENT environment;

  protected static String deskeraApiHost;

  protected static  String oAuth2PartnerRedirectUrl;

  private static final String COLON = ":";

  /**
   * When true, the partner client id and secret are also sent as a Basic Authorization header on
   * regular API calls. Off by default: the client secret is only needed at the OAuth token
   * endpoint, and sending it on every call spreads it into more logs and proxies than necessary.
   */
  protected static boolean attachClientCredentialsToApiCalls = false;

  public static void setAttachClientCredentialsToApiCalls(final boolean attach) {
    attachClientCredentialsToApiCalls = attach;
  }

  public ApiClient(String oAuth2PartnerClientId,
      RestTemplate restTemplate, String oAuth2PartnerSecret,
      ENVIRONMENT environment, String oAuth2PartnerRedirectUrl) {
    this.oAuth2PartnerClientId = oAuth2PartnerClientId;
    this.restTemplate = restTemplate;
    this.oAuth2PartnerSecret = oAuth2PartnerSecret;
    this.environment = environment;
    this.oAuth2PartnerRedirectUrl = oAuth2PartnerRedirectUrl;
  }

  protected ResponseEntity<?> createUrl(final String endpoint,
      final HttpEntity httpEntity, final Class<?> clazz, final HttpMethod httpMethod) {
    if (log.isDebugEnabled()) {
      log.debug("Calling {} {}", httpMethod, stripQuery(endpoint));
    }
    return this.restTemplate
        .exchange(endpoint, httpMethod, httpEntity, clazz);
  }

  protected HttpEntity<String> createHttpEntityWithHeaders(final String accessToken) {
    final HttpHeaders headers = this.getHttpHeaders(accessToken);
    return new org.springframework.http.HttpEntity<String>(null, headers);
  }

  /**
   * Request entity for the OAuth token endpoint. Grant parameters travel in a form-encoded body
   * (RFC 6749 section 4.1.3 / 6), never in the URL, and this is the only place the client secret
   * is sent.
   */
  protected HttpEntity<MultiValueMap<String, String>> createTokenRequestEntity(
      final MultiValueMap<String, String> form) {
    final org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
    headers.set(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    headers.set(HttpHeaders.AUTHORIZATION,
        ApiConstants.BASIC_CONST + this.getBase64AuthCodeFromClientIdAndSecret());
    return new org.springframework.http.HttpEntity<>(form, headers);
  }

  /** Drops the query string so codes, tokens or ids in it never reach the logs. */
  protected static String stripQuery(final String endpoint) {
    if (endpoint == null) {
      return null;
    }
    final int q = endpoint.indexOf('?');
    return q < 0 ? endpoint : endpoint.substring(0, q) + "?<redacted>";
  }

  protected HttpHeaders getHttpHeaders(final String accessToken) {
    final HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.set(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    headers.set(ApiConstants.X_ACCESS_TOKEN, accessToken);
    if (attachClientCredentialsToApiCalls) {
      headers.set(HttpHeaders.AUTHORIZATION,
          ApiConstants.BASIC_CONST + this.getBase64AuthCodeFromClientIdAndSecret());
    }
    return headers;
  }

  protected String getBase64AuthCodeFromClientIdAndSecret() {
    final String clientId = oAuth2PartnerClientId;
    final String clientSecret = oAuth2PartnerSecret;
    return new String(
        Base64.encodeBase64((clientId + COLON + clientSecret).getBytes()));
  }

  protected HttpEntity<MultiValueMap<String, String>> createHttpEntityWithHeaders(
      final MultiValueMap<String, String> body) {
    final org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.set(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    headers.set(HttpHeaders.AUTHORIZATION,
        ApiConstants.BASIC_CONST + this.getBase64AuthCodeFromClientIdAndSecret());
    return new org.springframework.http.HttpEntity<>(body, headers);
  }

  protected HttpEntity<?> getHttpEntity(final Object body, final String accessToken) {
    final HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.set(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    headers.set(ApiConstants.X_ACCESS_TOKEN, accessToken);
    if (attachClientCredentialsToApiCalls) {
      headers.set(HttpHeaders.AUTHORIZATION,
          ApiConstants.BASIC_CONST + this.getBase64AuthCodeFromClientIdAndSecret());
    }
    return new org.springframework.http.HttpEntity<>(body, headers);
  }

  protected String getEndpoint(String baseEndpoint, Object... args) {
    StringBuilder sb = new StringBuilder();
    sb.append(baseEndpoint);
    for (int i = 0; i < args.length; i++) {
      if (i == 0 && !baseEndpoint.endsWith(ApiConstants.URL_SEPERATOR)) {
        sb.append(ApiConstants.URL_SEPERATOR);
      }
      sb.append(args[i]);
      if (i < args.length - 1) {
        sb.append(ApiConstants.URL_SEPERATOR);
      }
    }
    return String.format(sb.toString());
  }

  protected String getParamFormattedString(Object... params) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < params.length; i++) {
      if (i == 0) {
        sb.append(ApiConstants.PARAM_OPTIONS_IDENTIFIER);
        sb.append(params[i]);
        sb.append(ApiConstants.PARAM_VALUE_SET_IDENTFIER);
      } else if (i % 2 == 0 && i != 0) { // i is even, means its an option
        sb.append(ApiConstants.PARAM_NEXT_OPTION_IDENTIFIER);
        sb.append(params[i]);
        sb.append(ApiConstants.PARAM_VALUE_SET_IDENTFIER);
      } else { // i is odd, means its a value to be set to option
        sb.append(params[i]);
      }
    }
    return String.format(sb.toString());
  }

  protected HttpEntity getHttpEntityWithHeaders(@Nullable final Object body) {
    final org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    return new HttpEntity(body, headers);
  }

}
