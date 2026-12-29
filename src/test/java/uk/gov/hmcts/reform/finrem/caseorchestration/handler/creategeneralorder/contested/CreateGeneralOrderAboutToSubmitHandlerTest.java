package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder.contested;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.provider.Arguments;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CaseDataService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.GeneralOrderService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.globalsearch.GlobalSearchService;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestSetUpUtils.verifyTemporaryFieldsWereSanitised;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.GENERAL_ORDER;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.GENERAL_ORDER_CONSENT_IN_CONTESTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class CreateGeneralOrderAboutToSubmitHandlerTest {

    @Mock
    private FinremCaseDetailsMapper finremCaseDetailsMapper;

    @InjectMocks
    private CreateGeneralOrderAboutToSubmitHandler handler;

    @Mock
    private CaseDataService caseDataService;

    @Mock
    private GeneralOrderService generalOrderService;

    @Mock
    private GlobalSearchService globalSearchService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(handler, "globalSearchService", globalSearchService);
    }

    @Test
    void testCanHandle() {
        assertCanHandle(handler,
            Arguments.of(CallbackType.ABOUT_TO_SUBMIT, CaseType.CONTESTED, EventType.GENERAL_ORDER),
            Arguments.of(CallbackType.ABOUT_TO_SUBMIT, CaseType.CONTESTED, GENERAL_ORDER_CONSENT_IN_CONTESTED));
    }

    @Test
    void givenCase_whenGeneralOrderEventHandled_shouldAddContestedGeneralOrderToCollection() {
        FinremCaseData caseData = mock(FinremCaseData.class);
        FinremCaseDetails.FinremCaseDetailsBuilder caseDetailsBuilder = FinremCaseDetails.builder().data(caseData);
        var request = FinremCallbackRequestFactory.from(GENERAL_ORDER, caseDetailsBuilder);

        var response = handler.handle(request, AUTH_TOKEN);
        assertThat(response).isNotNull();
        verify(generalOrderService).addContestedGeneralOrderToCollection(caseData);
        verifyNoMoreInteractions(generalOrderService);
    }

    @Test
    void givenCaseHasConsentOrder_whenCreateConsentGeneralOrderHandled_shouldAddConsentedInContestedGeneralOrderToCollection() {
        FinremCaseData caseData = mock(FinremCaseData.class);
        FinremCaseDetails.FinremCaseDetailsBuilder caseDetailsBuilder = FinremCaseDetails.builder().data(caseData);

        when(caseDataService.hasConsentOrder(caseData)).thenReturn(true);
        var request = FinremCallbackRequestFactory.from(GENERAL_ORDER_CONSENT_IN_CONTESTED, caseDetailsBuilder);

        var response = handler.handle(request, AUTH_TOKEN);
        assertThat(response).isNotNull();
        verify(generalOrderService).addConsentedInContestedGeneralOrderToCollection(caseData);
        verifyNoMoreInteractions(generalOrderService);
    }

    @Test
    void givenCaseWithoutConsentOrder_whenCreateConsentGeneralOrderHandled_shouldAddContestedGeneralOrderToCollection() {
        FinremCaseData caseData = mock(FinremCaseData.class);
        FinremCaseDetails.FinremCaseDetailsBuilder caseDetailsBuilder = FinremCaseDetails.builder().data(caseData);

        when(caseDataService.hasConsentOrder(caseData)).thenReturn(false);
        var request = FinremCallbackRequestFactory.from(GENERAL_ORDER_CONSENT_IN_CONTESTED, caseDetailsBuilder);

        var response = handler.handle(request, AUTH_TOKEN);
        assertThat(response).isNotNull();
        verify(generalOrderService).addContestedGeneralOrderToCollection(caseData);
        verifyNoMoreInteractions(generalOrderService);
    }

    @Test
    void shouldClearTemporaryFields() {
        verifyTemporaryFieldsWereSanitised(handler,
            finremCaseDetailsMapper, new HashMap<>(Map.of(
                "generalOrderPreviewDocument", Map.of()
            ))
        );
    }
}
