// SPDX-FileCopyrightText: 2026 Digg - Agency for Digital Government
//
// SPDX-License-Identifier: EUPL-1.2

package se.digg.wallet.attestation.issuer.application.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.context.Scope;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.WebRequest;
import se.digg.wallet.attestation.issuer.api.v0.model.ProblemResponseDto;

class DefaultExceptionHandlerTest {

  private String traceId;
  private Scope scope;
  private DefaultExceptionHandler exceptionHandler;

  @BeforeEach
  public void beforeEach() {
    traceId = UUID.randomUUID().toString().replace("-", "");
    var spanId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);

    SpanContext spanContext = SpanContext.create(
        traceId,
        spanId,
        TraceFlags.getDefault(),
        TraceState.getDefault());

    scope = Span.wrap(spanContext).makeCurrent();
    var httpRequest = new MockHttpServletRequest("GET", "/test");
    exceptionHandler = new DefaultExceptionHandler(httpRequest);
  }

  @AfterEach
  public void afterEach() {
    scope.close();
  }

  @Test
  void outputsTraceIdForAnyException() {
    var response = exceptionHandler.handleAnyException(new Exception());
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().getTransactionId()).contains(traceId);
  }

  @Test
  void outputsTraceIdForExceptionHandledBySpring() throws Exception {
    var webRequest = mock(WebRequest.class);
    var response = exceptionHandler.handleException(
        new HttpMessageNotReadableException("Invalid body", mock(HttpInputMessage.class)),
        webRequest);
    assertThat(response).isNotNull();
    assertThat(response.getBody())
        .isInstanceOfSatisfying(ProblemResponseDto.class,
            body -> assertThat(body.getTransactionId()).contains(traceId));
  }

  @Test
  void omitsTransactionIdWhenNoValidSpanExists() {
    try (@SuppressWarnings("unused")
    var ignored = Span.getInvalid().makeCurrent()) {
      var httpRequest = new MockHttpServletRequest("GET", "/test");
      var exceptionHandler = new DefaultExceptionHandler(httpRequest);
      var response = exceptionHandler.handleAnyException(new Exception());

      assertThat(response.getBody()).isNotNull();
      assertThat(response.getBody().getTransactionId()).isEmpty();
    }
  }

}
