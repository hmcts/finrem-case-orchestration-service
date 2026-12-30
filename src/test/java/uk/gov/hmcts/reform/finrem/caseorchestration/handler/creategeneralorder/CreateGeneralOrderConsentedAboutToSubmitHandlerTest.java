package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.GeneralOrderService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType.ABOUT_TO_SUBMIT;
import static uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder.AboutToSubmitHandlerTestUtils.generalOrderWrapperWithDifferentPreviewAndLatestDocuments;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.GENERAL_ORDER;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType.CONSENTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class CreateGeneralOrderConsentedAboutToSubmitHandlerTest {

    @InjectMocks
    private CreateGeneralOrderConsentedAboutToSubmitHandler handler;

    @Mock
    private GeneralOrderService generalOrderService;

    @Test
    void testCanHandle() {
        assertCanHandle(handler, ABOUT_TO_SUBMIT, CONSENTED, GENERAL_ORDER);
    }

    @Test
    void testHandleConsentedCase() {
        FinremCaseData caseData = FinremCaseData.builder()
                .generalOrderWrapper(generalOrderWrapperWithDifferentPreviewAndLatestDocuments())
                .build();
        FinremCaseDetails caseDetails = FinremCaseDetails.builder()
            .caseType(CONSENTED)
            .data(caseData)
            .build();
        FinremCallbackRequest request = FinremCallbackRequest.builder()
            .eventType(GENERAL_ORDER)
            .caseDetails(caseDetails)
            .build();

        var response = handler.handle(request, AUTH_TOKEN);
        assertThat(response).isNotNull();
        verify(generalOrderService)
            .addConsentedGeneralOrderToCollection(caseData);
        verifyNoMoreInteractions(generalOrderService);
    }
}
