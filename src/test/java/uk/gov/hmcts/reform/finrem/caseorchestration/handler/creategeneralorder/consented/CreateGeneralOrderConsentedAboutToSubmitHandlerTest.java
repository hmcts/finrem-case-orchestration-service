package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder.consented;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.GeneralOrderService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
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
    void givenCase_whenHandled_shouldAddConsentedGeneralOrderToCollection() {
        FinremCaseData caseData = mock(FinremCaseData.class);
        var request = FinremCallbackRequestFactory.from(caseData);

        var response = handler.handle(request, AUTH_TOKEN);
        assertThat(response).isNotNull();
        assertThat(response.getData()).isEqualTo(caseData);
        verify(generalOrderService).addConsentedGeneralOrderToCollection(caseData);
        verifyNoMoreInteractions(generalOrderService);
    }
}
