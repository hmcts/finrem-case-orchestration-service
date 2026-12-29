package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder.contested;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.provider.Arguments;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.YesOrNo;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.ConsentOrderWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CaseDataService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.GeneralOrderService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.GENERAL_ORDER;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.GENERAL_ORDER_CONSENT_IN_CONTESTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType.CONTESTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class CreateGeneralOrderAboutToSubmitHandlerTest {

    @InjectMocks
    private CreateGeneralOrderAboutToSubmitHandler handler;

    @Mock
    private CaseDataService caseDataService;

    @Mock
    private GeneralOrderService generalOrderService;

    @Test
    void testCanHandle() {
        assertCanHandle(handler,
            Arguments.of(CallbackType.ABOUT_TO_SUBMIT, CaseType.CONTESTED, EventType.GENERAL_ORDER),
            Arguments.of(CallbackType.ABOUT_TO_SUBMIT, CaseType.CONTESTED, GENERAL_ORDER_CONSENT_IN_CONTESTED));
    }

    @Test
    void testHandleContestedCase() {
        FinremCaseData caseData = new FinremCaseData();
        FinremCaseDetails caseDetails = FinremCaseDetails.builder()
            .caseType(CONTESTED)
            .data(caseData)
            .build();
        FinremCallbackRequest request = FinremCallbackRequest.builder()
            .eventType(GENERAL_ORDER)
            .caseDetails(caseDetails)
            .build();

        var response = handler.handle(request, "some-token");
        assertThat(response).isNotNull();
        verify(generalOrderService, times(1))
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

        var response = handler.handle(request, "some-token");
        assertThat(response).isNotNull();
        verify(generalOrderService, times(1))
            .addConsentedInContestedGeneralOrderToCollection(caseData);
        verifyNoMoreInteractions(generalOrderService);
    }

    private FinremCaseData createCaseWithConsentOrder() {
        ConsentOrderWrapper consentOrderWrapper = new ConsentOrderWrapper();
        consentOrderWrapper.setConsentD81Question(YesOrNo.YES);

        return FinremCaseData.builder()
            .consentOrderWrapper(consentOrderWrapper)
            .build();
    }
}
