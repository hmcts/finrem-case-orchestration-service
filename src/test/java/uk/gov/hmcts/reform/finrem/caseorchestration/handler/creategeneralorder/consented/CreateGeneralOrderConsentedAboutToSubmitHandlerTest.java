package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder.consented;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.GeneralOrderService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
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
        assertCanHandle(handler, CallbackType.ABOUT_TO_SUBMIT, CONSENTED, EventType.GENERAL_ORDER);
    }

    @Test
    void testHandleConsentedCase() {
        FinremCaseData caseData = new FinremCaseData();
        FinremCaseDetails caseDetails = FinremCaseDetails.builder()
            .caseType(CONSENTED)
            .data(caseData)
            .build();
        FinremCallbackRequest request = FinremCallbackRequest.builder()
            .eventType(GENERAL_ORDER)
            .caseDetails(caseDetails)
            .build();

        var response = handler.handle(request, "some-token");
        assertThat(response).isNotNull();
        verify(generalOrderService, times(1))
            .addConsentedGeneralOrderToCollection(caseData);
        verifyNoMoreInteractions(generalOrderService);
    }
}
