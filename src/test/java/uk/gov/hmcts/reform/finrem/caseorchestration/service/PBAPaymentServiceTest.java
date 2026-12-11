package uk.gov.hmcts.reform.finrem.caseorchestration.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uk.gov.hmcts.reform.authorisation.generators.AuthTokenGenerator;
import uk.gov.hmcts.reform.ccd.client.model.CallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.pba.payment.PaymentResponse;

import java.io.File;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestObjectMapperFactory.createObjectMapper;

@SpringBootTest
class PBAPaymentServiceTest {

    @Autowired
    private PBAPaymentService pbaPaymentService;

    @MockitoBean
    private FeatureToggleService featureToggleService;

    @MockitoBean
    private CaseDataService caseDataService;

    private CallbackRequest callbackRequest;

    @MockitoBean
    private AuthTokenGenerator authTokenGenerator;

    @RegisterExtension
    static WireMockExtension paymentService = WireMockExtension.newInstance()
        .options(wireMockConfig().port(8181))
        .build();

    private static final String PBA_PAYMENT_API = "/credit-account-payments";

    @BeforeEach
    void setupCaseData() throws Exception {
        ObjectMapper mapper = createObjectMapper();
        callbackRequest = mapper.readValue(new File(getClass()
            .getResource("/fixtures/pba-payment.json").toURI()), CallbackRequest.class);

        when(authTokenGenerator.generate()).thenReturn("Bearer test-token");
    }

    @Test
    void paymentSuccessful() {
        setUpPbaPaymentForSiteId("{"
            + " \"reference\": \"RC-1545-2396-5857-4110\","
            + " \"date_created\": \"2018-12-19T17:14:18.572+0000\","
            + " \"status\": \"Success\","
            + " \"status_histories\": ["
            + "   {"
            + "     \"status\": \"success\","
            + "     \"date_created\": \"2018-12-19T17:14:18.572+0000\","
            + "     \"date_updated\": \"2018-12-19T17:14:18.572+0000\""
            + "   }"
            + " ]"
            + "}");

        PaymentResponse paymentResponse = pbaPaymentService.makePayment(AUTH_TOKEN, callbackRequest.getCaseDetails());

        assertEquals("RC-1545-2396-5857-4110", paymentResponse.getReference());
        assertEquals("Success", paymentResponse.getStatus());
        assertTrue(paymentResponse.isPaymentSuccess());
        assertNull(paymentResponse.getPaymentError());
        assertEquals(1, paymentResponse.getStatusHistories().size());
    }

    @Test
    void invalidFunds() {
        setUpPbaPaymentForSiteId("{"
            + " \"reference\": \"RC-1545-2396-5857-4110\","
            + " \"date_created\": \"2018-12-19T17:14:18.572+0000\","
            + " \"status\": \"Failed\","
            + " \"status_histories\": ["
            + "   {"
            + "     \"status\": \"failed\","
            + "     \"error_code\": \"CA-E0001\","
            + "     \"error_message\": \"You have insufficient funds available\","
            + "     \"date_created\": \"2018-12-19T17:14:18.572+0000\","
            + "     \"date_updated\": \"2018-12-19T17:14:18.572+0000\""
            + "   }"
            + " ]"
            + "}");

        PaymentResponse paymentResponse = pbaPaymentService.makePayment(AUTH_TOKEN, callbackRequest.getCaseDetails());

        assertEquals("RC-1545-2396-5857-4110", paymentResponse.getReference());
        assertEquals("Failed", paymentResponse.getStatus());
        assertFalse(paymentResponse.isPaymentSuccess());
        assertEquals("You have insufficient funds available", paymentResponse.getPaymentError());
        assertEquals(1, paymentResponse.getStatusHistories().size());
        assertEquals("CA-E0001", paymentResponse.getStatusHistories().getFirst().getErrorCode());
        assertEquals("You have insufficient funds available",
            paymentResponse.getStatusHistories().getFirst().getErrorMessage());
    }

    @Test
    void accountOnHold() {
        setUpPbaPaymentForSiteId("{"
            + " \"reference\": \"RC-1545-2396-5857-4110\","
            + " \"date_created\": \"2018-12-19T17:14:18.572+0000\","
            + " \"status\": \"Failed\","
            + " \"status_histories\": ["
            + "   {"
            + "     \"status\": \"failed\","
            + "     \"error_code\": \"CA-E0003\","
            + "     \"error_message\": \"Your account is on hold\","
            + "     \"date_created\": \"2018-12-19T17:14:18.572+0000\","
            + "     \"date_updated\": \"2018-12-19T17:14:18.572+0000\""
            + "   }"
            + " ]"
            + "}");

        PaymentResponse paymentResponse = pbaPaymentService.makePayment(AUTH_TOKEN, callbackRequest.getCaseDetails());

        assertEquals("RC-1545-2396-5857-4110", paymentResponse.getReference());
        assertEquals("Failed", paymentResponse.getStatus());
        assertFalse(paymentResponse.isPaymentSuccess());
        assertEquals("Your account is on hold", paymentResponse.getPaymentError());
        assertEquals(1, paymentResponse.getStatusHistories().size());
        assertEquals("CA-E0003", paymentResponse.getStatusHistories().getFirst().getErrorCode());
        assertEquals("Your account is on hold",
            paymentResponse.getStatusHistories().getFirst().getErrorMessage());
    }

    @Test
    void accountDeleted() {
        setUpPbaPaymentForSiteId("{"
            + " \"reference\": \"RC-1545-2396-5857-4110\","
            + " \"date_created\": \"2018-12-19T17:14:18.572+0000\","
            + " \"status\": \"Failed\","
            + " \"status_histories\": ["
            + "   {"
            + "     \"status\": \"failed\","
            + "     \"error_code\": \"CA-E0004\","
            + "     \"error_message\": \"Your account is deleted\","
            + "     \"date_created\": \"2018-12-19T17:14:18.572+0000\","
            + "     \"date_updated\": \"2018-12-19T17:14:18.572+0000\""
            + "   }"
            + " ]"
            + "}");

        PaymentResponse paymentResponse = pbaPaymentService.makePayment(AUTH_TOKEN, callbackRequest.getCaseDetails());

        assertEquals("RC-1545-2396-5857-4110", paymentResponse.getReference());
        assertEquals("Failed", paymentResponse.getStatus());
        assertFalse(paymentResponse.isPaymentSuccess());
        assertEquals("Your account is deleted", paymentResponse.getPaymentError());
        assertEquals(1, paymentResponse.getStatusHistories().size());
        assertEquals("CA-E0004", paymentResponse.getStatusHistories().getFirst().getErrorCode());
        assertEquals("Your account is deleted",
            paymentResponse.getStatusHistories().getFirst().getErrorMessage());
    }

    @Test
    void accessIsDenied() {
        setUpPbaPaymentForSiteId("{"
            + "  \"timestamp\": \"2019-01-09T17:59:20.473+0000\","
            + "  \"status\": 403,"
            + "  \"error\": \"Forbidden\","
            + "  \"message\": \"Access Denied\","
            + "  \"path\": \"/credit-account-payments\""
            + "}");

        PaymentResponse paymentResponse = pbaPaymentService.makePayment(AUTH_TOKEN, callbackRequest.getCaseDetails());

        assertNull(paymentResponse.getReference());
        assertEquals("403", paymentResponse.getStatus());
        assertFalse(paymentResponse.isPaymentSuccess());
        assertEquals("Access Denied", paymentResponse.getPaymentError());
        assertNull(paymentResponse.getStatusHistories());
    }

    private void setUpPbaPaymentForSiteId(String response) {
        paymentService.stubFor(post(urlPathEqualTo(PBA_PAYMENT_API))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(response)));
    }
}
