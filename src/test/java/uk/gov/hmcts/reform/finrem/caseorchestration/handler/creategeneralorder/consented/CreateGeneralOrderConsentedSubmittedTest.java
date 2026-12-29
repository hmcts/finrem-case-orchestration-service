package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder.consented;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.generalorder.FinremGeneralOrderRaisedConsentedCorresponder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType.CONSENTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class CreateGeneralOrderConsentedSubmittedTest {

    @InjectMocks
    private CreateGeneralOrderConsentedSubmittedHandler handler;

    @Mock
    private FinremGeneralOrderRaisedConsentedCorresponder corresponder;

    @Test
    void testCanHandle() {
        assertCanHandle(handler, CallbackType.SUBMITTED, CONSENTED, EventType.GENERAL_ORDER);
    }

    @Test
    void testHandle() {
        FinremCaseDetails caseDetails = new FinremCaseDetails();
        FinremCallbackRequest request = FinremCallbackRequest.builder()
            .caseDetails(caseDetails)
            .build();

        var response = handler.handle(request, "some-token");

        assertThat(response).isNotNull();
        verify(corresponder, times(1)).sendCorrespondence(caseDetails);
    }
}
