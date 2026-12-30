package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.managelipaccess;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.citizenui.CitizenPinInPostService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.ManageLipAccessCorresponder;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.evidencemanagement.EvidenceManagementDeleteService;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.retry.RetryExecutor;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID_IN_LONG;

@ExtendWith(MockitoExtension.class)
class ManageLipAccessSubmittedHandlerTest {

    @Mock
    private EvidenceManagementDeleteService evidenceManagementDeleteService;

    @Mock
    private RetryExecutor retryExecutor;

    @Mock
    private FinremCaseDetailsMapper finremCaseDetailsMapper;

    @Mock
    private ManageLipAccessCorresponder manageLipAccessCorresponder;

    @Mock
    private CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService;

    @Mock
    private CitizenPinInPostService citizenPinInPostService;

    @ParameterizedTest
    @CsvSource({
        "APPLICANT, MANAGE_APPLICANT_LIP_ACCESS",
        "RESPONDENT, MANAGE_RESPONDENT_LIP_ACCESS"
    })
    void shouldPublishInviteEventAndReconcileAudits(
        PaperNotificationRecipient recipient,
        EventType eventType
    ) {
        TestHandler handler = createHandler(recipient);

        FinremCaseData caseData = new FinremCaseData();
        caseData.getNotificationAuditWrapper().setNotificationEventId("tracker-123");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            eventType,
            caseData
        );

        when(citizenPinInPostService.findAccessCodeForRecipient(caseData, recipient))
            .thenReturn(Optional.of("NEW12345"));

        SendCorrespondenceEvent inviteEvent = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .emailTemplate(EmailTemplateNames.FR_CUI_NEW_ACCESS_CODE_INVITE)
            .build();

        when(manageLipAccessCorresponder.buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            recipient,
            "NEW12345"
        )).thenReturn(List.of(inviteEvent));

        handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(inviteEvent.getEventId()).isEqualTo(eventType.getCcdType());
        assertThat(inviteEvent.getNotificationTrackerId()).isEqualTo("tracker-123");

        verify(manageLipAccessCorresponder).buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            recipient,
            "NEW12345"
        );

        verify(correspondenceEventAuditOrchestrationService).publishEvent(
            eq(inviteEvent),
            anyString(),
            any(Runnable.class)
        );

        verify(correspondenceEventAuditOrchestrationService).reconcileAndPersistAudits(
            eq(callbackRequest.getCaseDetails()),
            eq("markPendingNotificationsAsSent"),
            eq(inviteEvent)
        );
    }

    @ParameterizedTest
    @CsvSource({
        "APPLICANT, MANAGE_APPLICANT_LIP_ACCESS",
        "RESPONDENT, MANAGE_RESPONDENT_LIP_ACCESS"
    })
    void shouldPublishInviteAndEmailChangedEventsAndReconcileAudits(
        PaperNotificationRecipient recipient,
        EventType eventType
    ) {
        TestHandler handler = createHandler(recipient);

        FinremCaseData caseData = new FinremCaseData();
        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            eventType,
            caseData
        );

        when(citizenPinInPostService.findAccessCodeForRecipient(caseData, recipient))
            .thenReturn(Optional.of("NEW12345"));

        SendCorrespondenceEvent inviteEvent = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .emailTemplate(EmailTemplateNames.FR_CUI_NEW_ACCESS_CODE_INVITE)
            .build();

        SendCorrespondenceEvent oldEmailEvent = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .caseDetailsBefore(callbackRequest.getCaseDetailsBefore())
            .emailTemplate(EmailTemplateNames.FR_CUI_EMAIL_CHANGED_CONFIRMATION)
            .build();

        when(manageLipAccessCorresponder.buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            recipient,
            "NEW12345"
        )).thenReturn(List.of(oldEmailEvent, inviteEvent));

        handler.handle(callbackRequest, AUTH_TOKEN);

        verify(correspondenceEventAuditOrchestrationService).publishEvent(
            eq(inviteEvent),
            anyString(),
            any(Runnable.class)
        );
        verify(correspondenceEventAuditOrchestrationService).publishEvent(
            eq(oldEmailEvent),
            anyString(),
            any(Runnable.class)
        );

        verify(correspondenceEventAuditOrchestrationService).reconcileAndPersistAudits(
            eq(callbackRequest.getCaseDetails()),
            eq("markPendingNotificationsAsSent"),
            eq(oldEmailEvent),
            eq(inviteEvent)
        );
    }

    @Test
    void shouldPassNullAccessCodeWhenNoValidAccessCodeFound() {
        TestHandler handler = createHandler(PaperNotificationRecipient.APPLICANT);
        FinremCaseData caseData = new FinremCaseData();
        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            caseData
        );

        when(citizenPinInPostService.findAccessCodeForRecipient(caseData, PaperNotificationRecipient.APPLICANT))
            .thenReturn(Optional.empty());
        when(manageLipAccessCorresponder.buildCorrespondenceEvents(
            callbackRequest, AUTH_TOKEN, PaperNotificationRecipient.APPLICANT, null
        )).thenReturn(List.of());

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getConfirmationHeader()).isNull();
        verifyNoInteractions(correspondenceEventAuditOrchestrationService);
    }

    @Test
    void shouldPopulateConfirmationErrorWhenPublishEventsFail() {
        TestHandler handler = createHandler(PaperNotificationRecipient.APPLICANT);

        FinremCaseData caseData = new FinremCaseData();
        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            caseData
        );

        when(citizenPinInPostService.findAccessCodeForRecipient(caseData, PaperNotificationRecipient.APPLICANT))
            .thenReturn(Optional.of("NEW12345"));

        SendCorrespondenceEvent oldEmailEvent = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .emailTemplate(EmailTemplateNames.FR_CUI_EMAIL_CHANGED_CONFIRMATION)
            .build();

        SendCorrespondenceEvent inviteEvent = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .emailTemplate(EmailTemplateNames.FR_CUI_NEW_ACCESS_CODE_INVITE)
            .build();

        when(manageLipAccessCorresponder.buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            PaperNotificationRecipient.APPLICANT,
            "NEW12345"
        )).thenReturn(List.of(oldEmailEvent, inviteEvent));

        doAnswer(invocation -> {
            Runnable onFailure = invocation.getArgument(2);
            onFailure.run();
            return null;
        }).when(correspondenceEventAuditOrchestrationService)
            .publishEvent(any(SendCorrespondenceEvent.class), anyString(), any(Runnable.class));

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getConfirmationHeader()).contains("Manage LiP access completed with error");
        assertThat(response.getConfirmationBody())
            .contains("Notification to old citizen email address confirming their email address changed has failed. "
                + "Please send this notification manually.")
            .contains("Notification to current citizen email address containing the new access code has failed. "
                + "Please send this notification manually.");
        verify(correspondenceEventAuditOrchestrationService).reconcileAndPersistAudits(
            eq(callbackRequest.getCaseDetails()),
            eq("markPendingNotificationsAsSent"),
            eq(oldEmailEvent),
            eq(inviteEvent)
        );
    }

    private TestHandler createHandler(PaperNotificationRecipient recipient) {
        return new TestHandler(
            finremCaseDetailsMapper,
            evidenceManagementDeleteService,
            retryExecutor,
            manageLipAccessCorresponder,
            citizenPinInPostService,
            correspondenceEventAuditOrchestrationService,
            recipient
        );
    }

    private static final class TestHandler extends ManageLipAccessSubmittedHandler {

        private final PaperNotificationRecipient recipient;

        private TestHandler(
            FinremCaseDetailsMapper finremCaseDetailsMapper,
            EvidenceManagementDeleteService evidenceManagementDeleteService,
            RetryExecutor retryExecutor,
            ManageLipAccessCorresponder manageLipAccessCorresponder,
            CitizenPinInPostService citizenPinInPostService,
            CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService,
            PaperNotificationRecipient recipient
        ) {
            super(
                finremCaseDetailsMapper,
                evidenceManagementDeleteService,
                retryExecutor,
                manageLipAccessCorresponder,
                citizenPinInPostService,
                correspondenceEventAuditOrchestrationService
            );
            this.recipient = recipient;
        }

        @Override
        public boolean canHandle(CallbackType callbackType, CaseType caseType, EventType eventType) {
            return true;
        }

        @Override
        protected PaperNotificationRecipient paperNotificationRecipient() {
            return recipient;
        }
    }
}

