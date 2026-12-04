package uk.gov.hmcts.reform.finrem.caseorchestration.handler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.notifications.NotificationAudit;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.notifications.NotificationAuditCollectionItem;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.NotificationAuditWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.assigntojudge.consented.AssignToJudgeCorresponder;

import java.util.List;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType.SUBMITTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.REASSIGN_JUDGE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType.CONSENTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames.FR_ASSIGNED_TO_JUDGE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames.FR_CONTESTED_APPLICATION_ISSUED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames.FR_HWF_SUCCESSFUL;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class ReassignJudgeSubmittedHandlerTest {

    @InjectMocks
    private ReassignJudgeSubmittedHandler underTest;

    @Mock
    protected AssignToJudgeCorresponder assignToJudgeCorresponder;

    @Mock
    protected CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService;

    private static final String TRACKER_ID = "trackerId";

    @Test
    void testCanHandle() {
        assertCanHandle(underTest, SUBMITTED, CONSENTED, REASSIGN_JUDGE);
    }

    @Test
    void giveApplicationReferredToJudgeNotificationAlreadySent_whenHandled_thenDoNotSendNotification() {
        FinremCallbackRequest callbackRequest = FinremCallbackRequestFactory.from(
            FinremCaseData.builder()
                .notificationAuditWrapper(NotificationAuditWrapper.builder()
                    .notificationsAudits(List.of(
                        NotificationAuditCollectionItem.builder()
                            .value(NotificationAudit.builder().emailTemplate(FR_ASSIGNED_TO_JUDGE.name()).build())
                            .build()
                    ))
                    .build())
                .build()
        );

        underTest.handle(callbackRequest, AUTH_TOKEN);

        verifyNoInteractions(assignToJudgeCorresponder, correspondenceEventAuditOrchestrationService);
    }

    static Stream<List<NotificationAuditCollectionItem>> notYetSentAudits() {
        return Stream.of(
            List.of(),
            List.of(NotificationAuditCollectionItem.builder()
                .value(NotificationAudit.builder()
                    .emailTemplate(String.valueOf(FR_HWF_SUCCESSFUL))
                    .build())
                .build()),
            List.of(
                NotificationAuditCollectionItem.builder()
                    .value(NotificationAudit.builder()
                        .emailTemplate(String.valueOf(FR_HWF_SUCCESSFUL))
                        .build())
                    .build(),
                NotificationAuditCollectionItem.builder()
                    .value(NotificationAudit.builder()
                        .emailTemplate(String.valueOf(FR_CONTESTED_APPLICATION_ISSUED))
                        .build())
                    .build()
            )
        );
    }

    @ParameterizedTest
    @MethodSource("notYetSentAudits")
    void giveApplicationReferredToJudgeNotificationNotYetSent_whenHandled_thenSendNotification(
        List<NotificationAuditCollectionItem> notificationsAudits) {

        FinremCallbackRequest callbackRequest = FinremCallbackRequestFactory.from(REASSIGN_JUDGE,
            FinremCaseDetails.builder()
                .data(FinremCaseData.builder()
                    .notificationAuditWrapper(NotificationAuditWrapper.builder()
                        .notificationEventId(TRACKER_ID)
                        .notificationsAudits(notificationsAudits)
                        .build())
                    .build())
        );

        SendCorrespondenceEvent event = mock(SendCorrespondenceEvent.class);
        when(event.getNotificationTrackerId()).thenReturn(TRACKER_ID);
        when(event.describeNotificationParties()).thenReturn("applicant");

        when(assignToJudgeCorresponder.buildSendCorrespondenceEvents(REASSIGN_JUDGE, callbackRequest.getCaseDetails(), AUTH_TOKEN))
            .thenReturn(List.of(event));

        underTest.handle(callbackRequest, AUTH_TOKEN);

        verify(event).setNotificationTrackerId(TRACKER_ID);
        String expectedActionName = "sending application referred to judge notification %s (%s)".formatted(
            TRACKER_ID, "applicant");
        verify(correspondenceEventAuditOrchestrationService).publishEvent(
            eq(event),
            eq(expectedActionName),
            any(Runnable.class)
        );
        verify(correspondenceEventAuditOrchestrationService).reconcileAndPersistAudits(eq(callbackRequest.getCaseDetails()),
            eq("markPendingNotificationsAsSent"), eq(event));
    }
}
