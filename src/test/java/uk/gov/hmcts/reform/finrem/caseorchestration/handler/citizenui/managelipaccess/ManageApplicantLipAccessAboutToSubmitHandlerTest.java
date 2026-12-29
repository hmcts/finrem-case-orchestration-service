package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.managelipaccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.AccessCodeCollection;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.AccessCodeEntry;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.YesOrNo;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.ManageLipAccessCorresponder;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID_IN_LONG;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class ManageApplicantLipAccessAboutToSubmitHandlerTest {

    @Mock
    private FinremCaseDetailsMapper finremCaseDetailsMapper;

    @Mock
    private ManageLipAccessCorresponder manageLipAccessCorresponder;

    @Mock
    private CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService;

    private ManageApplicantLipAccessAboutToSubmitHandler handler;

    @BeforeEach
    void setUp() {
        handler = new ManageApplicantLipAccessAboutToSubmitHandler(
            finremCaseDetailsMapper,
            manageLipAccessCorresponder,
            correspondenceEventAuditOrchestrationService
        );
    }

    @Test
    void shouldHandleAboutToSubmitForContestedManageApplicantLipAccess() {
        assertCanHandle(
            handler,
            CallbackType.ABOUT_TO_SUBMIT,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS
        );
    }

    @Test
    void shouldGenerateAccessCodeInvalidateExistingCodesAndCreatePendingNotificationAudit() {
        FinremCaseData caseData = FinremCaseData.builder().build();
        caseData.getContactDetailsWrapper().setApplicantEmail("applicant@example.com");
        caseData.setApplicantAccessCodes(List.of(AccessCodeCollection.builder()
            .value(AccessCodeEntry.builder()
                .accessCode("OLDCODE1")
                .isValid(YesOrNo.YES)
                .createdAt(LocalDateTime.now(ZoneOffset.UTC).minusDays(1))
                .build())
            .build()));

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            caseData
        );

        SendCorrespondenceEvent event = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .build();

        when(manageLipAccessCorresponder.buildNewAccessCodeInviteEvent(
            eq(callbackRequest.getCaseDetails()),
            eq(AUTH_TOKEN),
            eq(NotificationParty.CITIZEN_APPLICANT),
            anyString())
        ).thenReturn(event);

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getErrors()).isNullOrEmpty();
        assertThat(response.getData().getApplicantAccessCodes()).hasSize(2);
        assertThat(response.getData().getApplicantAccessCodes().getFirst().getValue().getIsValid()).isEqualTo(YesOrNo.NO);

        AccessCodeEntry newestEntry = response.getData().getApplicantAccessCodes().getLast().getValue();
        assertThat(newestEntry.getIsValid()).isEqualTo(YesOrNo.YES);
        assertThat(newestEntry.getAccessCode()).hasSize(8);

        ArgumentCaptor<String> accessCodeCaptor = ArgumentCaptor.forClass(String.class);

        verify(manageLipAccessCorresponder).buildNewAccessCodeInviteEvent(
            eq(callbackRequest.getCaseDetails()),
            eq(AUTH_TOKEN),
            eq(NotificationParty.CITIZEN_APPLICANT),
            accessCodeCaptor.capture()
        );

        assertThat(accessCodeCaptor.getValue()).isEqualTo(newestEntry.getAccessCode());

        ArgumentCaptor<List<SendCorrespondenceEvent>> eventListCaptor = ArgumentCaptor.forClass(List.class);

        verify(correspondenceEventAuditOrchestrationService).createPendingAudits(
            eventListCaptor.capture(),
            eq(EventType.MANAGE_APPLICANT_LIP_ACCESS)
        );
        assertThat(eventListCaptor.getValue()).containsExactly(event);
    }

    @Test
    void shouldCreateOldEmailNotificationWhenApplicantEmailChanges() {
        FinremCaseData beforeData = FinremCaseData.builder().build();
        beforeData.getContactDetailsWrapper().setApplicantEmail("old-applicant@example.com");

        FinremCaseData caseData = FinremCaseData.builder().build();
        caseData.getContactDetailsWrapper().setApplicantEmail("new-applicant@example.com");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            caseData,
            beforeData
        );

        SendCorrespondenceEvent inviteEvent = SendCorrespondenceEvent.builder().build();
        SendCorrespondenceEvent oldEmailEvent = SendCorrespondenceEvent.builder().build();

        when(manageLipAccessCorresponder.buildNewAccessCodeInviteEvent(
            eq(callbackRequest.getCaseDetails()),
            eq(AUTH_TOKEN),
            eq(NotificationParty.CITIZEN_APPLICANT),
            anyString())
        ).thenReturn(inviteEvent);

        when(manageLipAccessCorresponder.buildEmailChangedConfirmationEvent(
            eq(callbackRequest.getCaseDetails()),
            eq(callbackRequest.getCaseDetailsBefore()),
            eq(AUTH_TOKEN),
            eq(NotificationParty.FORMER_CITIZEN_APPLICANT_ONLY),
            eq("old-applicant@example.com"),
            eq("new-applicant@example.com")
        )).thenReturn(oldEmailEvent);

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getErrors()).isNullOrEmpty();

        ArgumentCaptor<List<SendCorrespondenceEvent>> eventListCaptor = ArgumentCaptor.forClass(List.class);
        verify(correspondenceEventAuditOrchestrationService).createPendingAudits(
            eventListCaptor.capture(),
            eq(EventType.MANAGE_APPLICANT_LIP_ACCESS)
        );

        assertThat(eventListCaptor.getValue()).containsExactly(oldEmailEvent, inviteEvent);
    }

    @Test
    void shouldReturnErrorWhenApplicantEmailIsMissing() {
        FinremCaseData caseData = FinremCaseData.builder().build();
        caseData.getContactDetailsWrapper().setApplicantEmail(" ");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            caseData
        );

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getErrors())
            .containsExactly("No email address is recorded on the case for the citizen. Update the email address and try again.");
        verifyNoInteractions(manageLipAccessCorresponder, correspondenceEventAuditOrchestrationService);
    }
}

