package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.managelipaccess;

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
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.AccessCodeCollection;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.AccessCodeEntry;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.YesOrNo;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
        "CITIZEN_APPLICANT, FORMER_CITIZEN_APPLICANT_ONLY, MANAGE_APPLICANT_LIP_ACCESS, applicant@example.com",
        "CITIZEN_RESPONDENT, FORMER_CITIZEN_RESPONDENT_ONLY, MANAGE_RESPONDENT_LIP_ACCESS, respondent@example.com"
    })
    void shouldPublishInviteEventAndReconcileAudits(
        NotificationParty notificationParty,
        NotificationParty formerNotificationParty,
        EventType eventType,
        String currentEmail
    ) {
        final TestHandler handler = new TestHandler(
            finremCaseDetailsMapper,
            evidenceManagementDeleteService,
            retryExecutor,
            manageLipAccessCorresponder,
            citizenPinInPostService,
            correspondenceEventAuditOrchestrationService,
            notificationParty,
            formerNotificationParty
        );

        FinremCaseData caseData = new FinremCaseData();
        caseData.setApplicantAccessCodes(List.of(AccessCodeCollection.builder()
            .value(AccessCodeEntry.builder().accessCode("NEW22222").isValid(YesOrNo.YES).build())
            .build()));
        caseData.setRespondentAccessCodes(List.of(AccessCodeCollection.builder()
            .value(AccessCodeEntry.builder().accessCode("NEW33333").isValid(YesOrNo.YES).build())
            .build()));
        if (NotificationParty.CITIZEN_APPLICANT.equals(notificationParty)) {
            caseData.getContactDetailsWrapper().setApplicantEmail(currentEmail);
        } else {
            caseData.getContactDetailsWrapper().setRespondentEmail(currentEmail);
        }

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            eventType,
            caseData
        );

        when(citizenPinInPostService.findAccessCodeForRecipient(
            eq(caseData),
            eq(NotificationParty.CITIZEN_APPLICANT.equals(notificationParty)
                ? PaperNotificationRecipient.APPLICANT : PaperNotificationRecipient.RESPONDENT)
        )).thenReturn(Optional.of("NEW12345"));

        SendCorrespondenceEvent inviteEvent = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .emailTemplate(EmailTemplateNames.FR_CUI_NEW_ACCESS_CODE_INVITE)
            .build();

        when(manageLipAccessCorresponder.buildNewAccessCodeInviteEvent(
            eq(callbackRequest.getCaseDetails()),
            eq(AUTH_TOKEN),
            eq(notificationParty),
            anyString())
        ).thenReturn(inviteEvent);

        handler.handle(callbackRequest, AUTH_TOKEN);

        verify(manageLipAccessCorresponder).buildNewAccessCodeInviteEvent(
            eq(callbackRequest.getCaseDetails()),
            eq(AUTH_TOKEN),
            eq(notificationParty),
            anyString()
        );
        verify(manageLipAccessCorresponder, never()).buildEmailChangedConfirmationEvent(
            eq(callbackRequest.getCaseDetails()),
            eq(callbackRequest.getCaseDetailsBefore()),
            eq(AUTH_TOKEN),
            eq(formerNotificationParty),
            anyString(),
            anyString()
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
        "CITIZEN_APPLICANT, FORMER_CITIZEN_APPLICANT_ONLY, MANAGE_APPLICANT_LIP_ACCESS, old-applicant@example.com, new-applicant@example.com",
        "CITIZEN_RESPONDENT, FORMER_CITIZEN_RESPONDENT_ONLY, MANAGE_RESPONDENT_LIP_ACCESS, old-respondent@example.com, new-respondent@example.com"
    })
    void shouldPublishInviteAndEmailChangedEventsAndReconcileAudits(
        NotificationParty notificationParty,
        NotificationParty formerNotificationParty,
        EventType eventType,
        String previousEmail,
        String currentEmail
    ) {
        final TestHandler handler = new TestHandler(
            finremCaseDetailsMapper,
            evidenceManagementDeleteService,
            retryExecutor,
            manageLipAccessCorresponder,
            citizenPinInPostService,
            correspondenceEventAuditOrchestrationService,
            notificationParty,
            formerNotificationParty
        );

        FinremCaseData beforeData = new FinremCaseData();
        FinremCaseData caseData = new FinremCaseData();

        if (NotificationParty.CITIZEN_APPLICANT.equals(notificationParty)) {
            beforeData.getContactDetailsWrapper().setApplicantEmail(previousEmail);
            caseData.getContactDetailsWrapper().setApplicantEmail(currentEmail);
            caseData.setApplicantAccessCodes(List.of(AccessCodeCollection.builder()
                .value(AccessCodeEntry.builder().accessCode("NEW22222").isValid(YesOrNo.YES).build())
                .build()));
        } else {
            beforeData.getContactDetailsWrapper().setRespondentEmail(previousEmail);
            caseData.getContactDetailsWrapper().setRespondentEmail(currentEmail);
            caseData.setRespondentAccessCodes(List.of(AccessCodeCollection.builder()
                .value(AccessCodeEntry.builder().accessCode("NEW33333").isValid(YesOrNo.YES).build())
                .build()));
        }

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            eventType,
            caseData,
            beforeData
        );

        when(citizenPinInPostService.findAccessCodeForRecipient(
            eq(caseData),
            eq(NotificationParty.CITIZEN_APPLICANT.equals(notificationParty)
                ? PaperNotificationRecipient.APPLICANT : PaperNotificationRecipient.RESPONDENT)
        )).thenReturn(Optional.of("NEW12345"));

        SendCorrespondenceEvent inviteEvent = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .emailTemplate(EmailTemplateNames.FR_CUI_NEW_ACCESS_CODE_INVITE)
            .build();

        SendCorrespondenceEvent oldEmailEvent = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .caseDetailsBefore(callbackRequest.getCaseDetailsBefore())
            .emailTemplate(EmailTemplateNames.FR_CUI_EMAIL_CHANGED_CONFIRMATION)
            .build();

        when(manageLipAccessCorresponder.buildNewAccessCodeInviteEvent(
            eq(callbackRequest.getCaseDetails()),
            eq(AUTH_TOKEN),
            eq(notificationParty),
            anyString())
        ).thenReturn(inviteEvent);

        when(manageLipAccessCorresponder.buildEmailChangedConfirmationEvent(
            eq(callbackRequest.getCaseDetails()),
            eq(callbackRequest.getCaseDetailsBefore()),
            eq(AUTH_TOKEN),
            eq(formerNotificationParty),
            eq(previousEmail),
            eq(currentEmail)
        )).thenReturn(oldEmailEvent);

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

    @ParameterizedTest
    @CsvSource({
        "CITIZEN_APPLICANT, FORMER_CITIZEN_APPLICANT_ONLY, MANAGE_APPLICANT_LIP_ACCESS, applicant@example.com, citizen applicant",
        "CITIZEN_RESPONDENT, FORMER_CITIZEN_RESPONDENT_ONLY, MANAGE_RESPONDENT_LIP_ACCESS, respondent@example.com, citizen respondent"
    })
    void shouldPopulateConfirmationErrorWhenPublishEventFails(
        NotificationParty notificationParty,
        NotificationParty formerNotificationParty,
        EventType eventType,
        String currentEmail,
        String expectedPartyDescription
    ) {
        final TestHandler handler = new TestHandler(
            finremCaseDetailsMapper,
            evidenceManagementDeleteService,
            retryExecutor,
            manageLipAccessCorresponder,
            citizenPinInPostService,
            correspondenceEventAuditOrchestrationService,
            notificationParty,
            formerNotificationParty
        );

        FinremCaseData caseData = new FinremCaseData();
        if (NotificationParty.CITIZEN_APPLICANT.equals(notificationParty)) {
            caseData.getContactDetailsWrapper().setApplicantEmail(currentEmail);
        } else {
            caseData.getContactDetailsWrapper().setRespondentEmail(currentEmail);
        }

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            eventType,
            caseData
        );

        when(citizenPinInPostService.findAccessCodeForRecipient(
            eq(caseData),
            eq(NotificationParty.CITIZEN_APPLICANT.equals(notificationParty)
                ? PaperNotificationRecipient.APPLICANT : PaperNotificationRecipient.RESPONDENT)
        )).thenReturn(Optional.of("NEW12345"));

        SendCorrespondenceEvent inviteEvent = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .emailTemplate(EmailTemplateNames.FR_CUI_NEW_ACCESS_CODE_INVITE)
            .notificationParties(List.of(notificationParty))
            .build();

        when(manageLipAccessCorresponder.buildNewAccessCodeInviteEvent(
            eq(callbackRequest.getCaseDetails()),
            eq(AUTH_TOKEN),
            eq(notificationParty),
            anyString())
        ).thenReturn(inviteEvent);

        doAnswer(invocation -> {
            Runnable onFailure = invocation.getArgument(2);
            onFailure.run();
            return null;
        }).when(correspondenceEventAuditOrchestrationService)
            .publishEvent(eq(inviteEvent), anyString(), any(Runnable.class));

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getConfirmationHeader()).contains("Manage LiP access completed with error");
        assertThat(response.getConfirmationBody()).contains(
            "Access code invite notification to new email address has failed. Please send this notification manually."
        );
        verify(correspondenceEventAuditOrchestrationService).reconcileAndPersistAudits(
            eq(callbackRequest.getCaseDetails()),
            eq("markPendingNotificationsAsSent"),
            eq(inviteEvent)
        );
    }

    private static final class TestHandler extends ManageLipAccessSubmittedHandler {

        private final NotificationParty notificationParty;
        private final NotificationParty formerNotificationParty;

        private TestHandler(
            FinremCaseDetailsMapper finremCaseDetailsMapper,
            EvidenceManagementDeleteService evidenceManagementDeleteService,
            RetryExecutor retryExecutor,
            ManageLipAccessCorresponder manageLipAccessCorresponder,
            CitizenPinInPostService citizenPinInPostService,
            CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService,
            NotificationParty notificationParty,
            NotificationParty formerNotificationParty
        ) {
            super(
                finremCaseDetailsMapper,
                evidenceManagementDeleteService,
                retryExecutor,
                manageLipAccessCorresponder,
                citizenPinInPostService,
                correspondenceEventAuditOrchestrationService
            );
            this.notificationParty = notificationParty;
            this.formerNotificationParty = formerNotificationParty;
        }

        @Override
        public boolean canHandle(CallbackType callbackType, CaseType caseType, EventType eventType) {
            return true;
        }

        @Override
        protected NotificationParty notificationParty() {
            return notificationParty;
        }

        @Override
        protected NotificationParty formerNotificationParty() {
            return formerNotificationParty;
        }

        @Override
        protected PaperNotificationRecipient paperNotificationRecipient() {
            return NotificationParty.CITIZEN_APPLICANT.equals(notificationParty)
                ? PaperNotificationRecipient.APPLICANT
                : PaperNotificationRecipient.RESPONDENT;
        }

        @Override
        protected String getRecipientEmail(FinremCaseData caseData) {
            return NotificationParty.CITIZEN_APPLICANT.equals(notificationParty)
                ? caseData.getContactDetailsWrapper().getApplicantEmail()
                : caseData.getContactDetailsWrapper().getRespondentEmail();
        }
    }
}

