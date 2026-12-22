package uk.gov.hmcts.reform.finrem.caseorchestration.handler.assigntojudge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.provider.Arguments;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.assigntojudge.consented.AssignToJudgeCorresponder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID_IN_LONG;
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
class AssignToJudgeSubmittedHandlerTest {

    @InjectMocks
    private AssignToJudgeSubmittedHandler handlerUnderTest;

    @Mock
    private CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService;

    @Mock
    private AssignToJudgeCorresponder assignToJudgeCorresponder;

    @Test
    void testCanHandle() {
        assertCanHandle(handlerUnderTest,
            Arguments.of(CallbackType.SUBMITTED, CONSENTED, REFER_TO_JUDGE),
            Arguments.of(CallbackType.SUBMITTED, CONSENTED, REFER_TO_JUDGE_FROM_ORDER_MADE),
            Arguments.of(CallbackType.SUBMITTED, CONSENTED, REFER_TO_JUDGE_FROM_CONSENT_ORDER_APPROVED),
            Arguments.of(CallbackType.SUBMITTED, CONSENTED, REFER_TO_JUDGE_FROM_CONSENT_ORDER_MADE),
            Arguments.of(CallbackType.SUBMITTED, CONSENTED, REFER_TO_JUDGE_FROM_AWAITING_RESPONSE),
            Arguments.of(CallbackType.SUBMITTED, CONSENTED, REFER_TO_JUDGE_FROM_RESPOND_TO_ORDER),
            Arguments.of(CallbackType.SUBMITTED, CONSENTED, REFER_TO_JUDGE_FROM_CLOSE)
        );
    }

    @Test
    void givenSendAssignToJudgeCorrespondencesFailed_thenPopulateErrorToConfirmationBody() {
        // Arrange
        FinremCallbackRequest callbackRequest = FinremCallbackRequestFactory.from(CASE_ID_IN_LONG, CONSENTED,
            REFER_TO_JUDGE);

        SendCorrespondenceEvent event = stubSingleSendCorrespondenceEvent(callbackRequest.getCaseDetails());

        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(2)).run();
            return null;
        }).when(correspondenceEventAuditOrchestrationService).publishEvent(
            eq(event),
            eq("sending application referred to judge notification TRACKER-ID (APPLICANT AND RESPONDENT)"),
            any(Runnable.class)
        );

        // Act
        var response = handlerUnderTest.handle(callbackRequest, AUTH_TOKEN);

        // then
        assertAll(
            () -> assertThat(response.getConfirmationHeader()).contains("Assign To Judge with Errors"),
            () -> assertThat(response.getConfirmationBody())
                .containsOnlyOnce("There was a problem sending application referred to judge notification (%s). Please send it manually."
                    .formatted("APPLICANT AND RESPONDENT"))
        );
    }

    @Test
    void givenCase_whenHandled_shouldPublishSendCorrespondenceEvent() {
        // Arrange
        FinremCallbackRequest callbackRequest = FinremCallbackRequestFactory.from(CASE_ID_IN_LONG, REFER_TO_JUDGE);

        final SendCorrespondenceEvent event = stubSingleSendCorrespondenceEvent(callbackRequest.getCaseDetails());
        // Act
        handlerUnderTest.handle(callbackRequest, AUTH_TOKEN);

        verify(correspondenceEventAuditOrchestrationService).publishEvent(eq(event),
            eq("sending application referred to judge notification TRACKER-ID (APPLICANT AND RESPONDENT)"),
            any(Runnable.class));
    }

    @Test
    void givenCase_whenHandled_shouldPublishMultipleSendCorrespondenceEvents() {
        // Arrange
        FinremCallbackRequest callbackRequest = FinremCallbackRequestFactory.from(CASE_ID_IN_LONG, REFER_TO_JUDGE);

        final List<SendCorrespondenceEvent> events = stubMultipleSendCorrespondenceEvents(callbackRequest.getCaseDetails());
        // Act
        handlerUnderTest.handle(callbackRequest, AUTH_TOKEN);

        verify(correspondenceEventAuditOrchestrationService).publishEvent(
            eq(events.getFirst()),
            eq("sending application referred to judge notification TRACKER-ID-1 (APPLICANT)"),
            any(Runnable.class));
        verify(correspondenceEventAuditOrchestrationService).publishEvent(
            eq(events.getLast()),
            eq("sending application referred to judge notification TRACKER-ID-2 (RESPONDENT)"),
            any(Runnable.class));
    }

    @Test
    void givenCase_whenHandled_shouldReconcileNotifications() {
        // Arrange
        FinremCallbackRequest callbackRequest = FinremCallbackRequestFactory.from(CASE_ID_IN_LONG, CONSENTED,
            REFER_TO_JUDGE);

        final List<SendCorrespondenceEvent> events = stubMultipleSendCorrespondenceEvents(callbackRequest.getCaseDetails());
        SendCorrespondenceEvent[] eventInArray = events.toArray(new SendCorrespondenceEvent[0]);

        // Act
        handlerUnderTest.handle(callbackRequest, AUTH_TOKEN);

        InOrder inOrder = Mockito.inOrder(correspondenceEventAuditOrchestrationService);

        assertAll(
            () -> inOrder.verify(correspondenceEventAuditOrchestrationService).publishEvent(
                eq(events.getFirst()),
                eq("sending application referred to judge notification TRACKER-ID-1 (APPLICANT)"),
                any(Runnable.class)),
            () -> inOrder.verify(correspondenceEventAuditOrchestrationService).publishEvent(
                eq(events.getLast()),
                eq("sending application referred to judge notification TRACKER-ID-2 (RESPONDENT)"),
                any(Runnable.class)),

            () -> inOrder.verify(correspondenceEventAuditOrchestrationService).reconcileAndPersistAudits(
                callbackRequest.getCaseDetails(), "markPendingNotificationsAsSent", eventInArray)
        );
    }

    private SendCorrespondenceEvent stubSingleSendCorrespondenceEvent(FinremCaseDetails caseDetails) {
        SendCorrespondenceEvent event = mock(SendCorrespondenceEvent.class);
        when(event.getNotificationTrackerId()).thenReturn("TRACKER-ID");
        when(event.describeNotificationParties()).thenReturn("APPLICANT AND RESPONDENT");
        List<SendCorrespondenceEvent> events = List.of(event);
        when(assignToJudgeCorresponder.buildSendCorrespondenceEvents(REFER_TO_JUDGE, caseDetails,
            AUTH_TOKEN)).thenReturn(events);
        return event;
    }

    private List<SendCorrespondenceEvent> stubMultipleSendCorrespondenceEvents(FinremCaseDetails caseDetails) {
        SendCorrespondenceEvent event = mock(SendCorrespondenceEvent.class);
        when(event.getNotificationTrackerId()).thenReturn("TRACKER-ID-1");
        when(event.describeNotificationParties()).thenReturn("APPLICANT");

        SendCorrespondenceEvent event2 = mock(SendCorrespondenceEvent.class);
        when(event2.getNotificationTrackerId()).thenReturn("TRACKER-ID-2");
        when(event2.describeNotificationParties()).thenReturn("RESPONDENT");

        List<SendCorrespondenceEvent> events = List.of(event, event2);
        when(assignToJudgeCorresponder.buildSendCorrespondenceEvents(REFER_TO_JUDGE, caseDetails,
            AUTH_TOKEN)).thenReturn(events);

        return events;
    }
}
