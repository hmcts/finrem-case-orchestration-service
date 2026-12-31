package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.GeneralOrderWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CaseDataService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.GeneralOrderService;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType.ABOUT_TO_SUBMIT;
import static uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder.AboutToSubmitHandlerTestUtils.generalOrderWrapperWithDifferentPreviewAndLatestDocuments;
import static uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder.AboutToSubmitHandlerTestUtils.generalOrderWrapperWithLatestDocumentOnly;
import static uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder.AboutToSubmitHandlerTestUtils.generalOrderWrapperWithSamePreviewAndLatestDocument;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.GENERAL_ORDER;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.GENERAL_ORDER_CONSENT_IN_CONTESTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType.CONTESTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class CreateGeneralOrderContestedAboutToSubmitHandlerTest {

    @InjectMocks
    private CreateGeneralOrderContestedAboutToSubmitHandler handler;

    @Mock
    private CaseDataService caseDataService;

    @Mock
    private GeneralOrderService generalOrderService;

    @Test
    void testCanHandle() {
        assertCanHandle(handler,
            Arguments.of(ABOUT_TO_SUBMIT, CONTESTED, GENERAL_ORDER),
            Arguments.of(ABOUT_TO_SUBMIT, CONTESTED, GENERAL_ORDER_CONSENT_IN_CONTESTED)
        );
    }

    @Test
    void testHandleContestedCase() {
        FinremCaseData caseData = FinremCaseData.builder()
            .generalOrderWrapper(generalOrderWrapperWithDifferentPreviewAndLatestDocuments())
            .build();
        FinremCaseDetails caseDetails = FinremCaseDetails.builder()
            .caseType(CONTESTED)
            .data(caseData)
            .build();
        FinremCallbackRequest request = FinremCallbackRequest.builder()
            .eventType(GENERAL_ORDER)
            .caseDetails(caseDetails)
            .build();

        var response = handler.handle(request, AUTH_TOKEN);
        assertThat(response).isNotNull();
        verify(generalOrderService)
            .addContestedGeneralOrderToCollection(caseData);
        verifyNoMoreInteractions(generalOrderService);
    }

    @Test
    void testHandleConsentedInContestedCase() {
        FinremCaseData caseData = createCaseWithConsentOrder();
        FinremCaseDetails caseDetails = FinremCaseDetails.builder()
            .caseType(CONTESTED)
            .data(caseData)
            .build();
        FinremCallbackRequest request = FinremCallbackRequest.builder()
            .eventType(GENERAL_ORDER_CONSENT_IN_CONTESTED)
            .caseDetails(caseDetails)
            .build();
        when(caseDataService.hasConsentOrder(caseData)).thenReturn(true);

        var response = handler.handle(request, AUTH_TOKEN);
        assertThat(response).isNotNull();
        verify(generalOrderService)
            .addConsentedInContestedGeneralOrderToCollection(caseData);
        verifyNoMoreInteractions(generalOrderService);
    }

    @ParameterizedTest
    @MethodSource
    void givenPreviewDocumentNotGenerated_whenHandled_shouldPopulateError(GeneralOrderWrapper generalOrderWrapper) {
        var request = FinremCallbackRequestFactory.from(FinremCaseData.builder()
            .generalOrderWrapper(generalOrderWrapper)
            .build());

        var response = handler.handle(request, AUTH_TOKEN);
        assertThat(response.getErrors()).contains("The new generated order is missing. Please cancel and restart the event. "
            + "This can happen if the browser was refreshed while previewing the order.");
    }

    private static Stream<Arguments> givenPreviewDocumentNotGenerated_whenHandled_shouldPopulateError() {
        return Stream.of(
            Arguments.of(generalOrderWrapperWithLatestDocumentOnly()),
            Arguments.of(generalOrderWrapperWithSamePreviewAndLatestDocument())
        );
    }

    private FinremCaseData createCaseWithConsentOrder() {
        return FinremCaseData.builder()
            .generalOrderWrapper(generalOrderWrapperWithDifferentPreviewAndLatestDocuments())
            .build();
    }
}
