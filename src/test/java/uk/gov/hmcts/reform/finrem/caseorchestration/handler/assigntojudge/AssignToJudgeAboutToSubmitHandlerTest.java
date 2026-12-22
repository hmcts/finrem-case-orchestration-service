package uk.gov.hmcts.reform.finrem.caseorchestration.handler.assigntojudge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.provider.Arguments;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.assigntojudge.consented.AssignToJudgeCorresponder;

import static org.mockito.Mockito.verify;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.REFER_TO_JUDGE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.REFER_TO_JUDGE_FROM_AWAITING_RESPONSE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.REFER_TO_JUDGE_FROM_CLOSE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.REFER_TO_JUDGE_FROM_CONSENT_ORDER_APPROVED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.REFER_TO_JUDGE_FROM_CONSENT_ORDER_MADE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.REFER_TO_JUDGE_FROM_ORDER_MADE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.REFER_TO_JUDGE_FROM_RESPOND_TO_ORDER;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType.CONSENTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class AssignToJudgeAboutToSubmitHandlerTest {

    @InjectMocks
    private AssignToJudgeAboutToSubmitHandler handlerUnderTest;

    @Mock
    private AssignToJudgeCorresponder assignToJudgeCorresponder;

    @Test
    void testCanHandle() {
        assertCanHandle(handlerUnderTest,
            Arguments.of(CallbackType.ABOUT_TO_SUBMIT, CONSENTED, REFER_TO_JUDGE),
            Arguments.of(CallbackType.ABOUT_TO_SUBMIT, CONSENTED, REFER_TO_JUDGE_FROM_ORDER_MADE),
            Arguments.of(CallbackType.ABOUT_TO_SUBMIT, CONSENTED, REFER_TO_JUDGE_FROM_CONSENT_ORDER_APPROVED),
            Arguments.of(CallbackType.ABOUT_TO_SUBMIT, CONSENTED, REFER_TO_JUDGE_FROM_CONSENT_ORDER_MADE),
            Arguments.of(CallbackType.ABOUT_TO_SUBMIT, CONSENTED, REFER_TO_JUDGE_FROM_AWAITING_RESPONSE),
            Arguments.of(CallbackType.ABOUT_TO_SUBMIT, CONSENTED, REFER_TO_JUDGE_FROM_RESPOND_TO_ORDER),
            Arguments.of(CallbackType.ABOUT_TO_SUBMIT, CONSENTED, REFER_TO_JUDGE_FROM_CLOSE)
        );
    }

    @Test
    void givenAnyCase_whenHandled_shouldCreateAuditsForCorrespondence() {
        FinremCallbackRequest request = FinremCallbackRequestFactory.from(EventType.REFER_TO_JUDGE,
            FinremCaseDetails.builder());
        handlerUnderTest.handle(request, AUTH_TOKEN);

        verify(assignToJudgeCorresponder).createAuditsForCorrespondence(REFER_TO_JUDGE, request.getCaseDetails(),
            AUTH_TOKEN);
    }
}
