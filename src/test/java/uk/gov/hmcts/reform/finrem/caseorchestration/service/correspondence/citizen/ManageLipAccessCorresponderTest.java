package uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen;

import org.junit.jupiter.api.Test;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.notification.NotificationRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID_IN_LONG;
import static uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames.FR_CUI_EMAIL_CHANGED_CONFIRMATION;
import static uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames.FR_CUI_NEW_ACCESS_CODE_INVITE;

class ManageLipAccessCorresponderTest {

    private final ManageLipAccessCorresponder underTest =
        new ManageLipAccessCorresponder(new CitizenNotificationRequestFactory());

    @Test
    void givenOldAndUpdatedEmails_whenBuildEmailChangedConfirmationEvent_thenSetsUpdatedEmailInNotificationRequest() {
        FinremCaseDetails caseDetails = caseDetails("divorce-123", "frc@test.justice.gov.uk");
        FinremCaseDetails caseDetailsBefore = caseDetails(null, null);

        SendCorrespondenceEvent event = underTest.buildEmailChangedConfirmationEvent(
            caseDetails,
            caseDetailsBefore,
            AUTH_TOKEN,
            NotificationParty.FORMER_CITIZEN_APPLICANT_ONLY,
            "old-applicant@example.com",
            "new-applicant@example.com"
        );

        assertThat(event.getEmailTemplate()).isEqualTo(FR_CUI_EMAIL_CHANGED_CONFIRMATION);
        assertThat(event.getCaseDetailsBefore()).isSameAs(caseDetailsBefore);
        assertThat(event.getNotificationParties()).containsExactly(NotificationParty.FORMER_CITIZEN_APPLICANT_ONLY);

        NotificationRequest request = event.getEmailNotificationRequest();
        assertThat(request.getNotificationEmail()).isEqualTo("old-applicant@example.com");
        assertThat(request.getUpdatedEmail()).isEqualTo("new-applicant@example.com");
        assertThat(request.getName()).isEqualTo("Applicant Name");
    }

    @Test
    void givenEmailChanged_whenBuildCorrespondenceEvents_thenReturnsEmailChangedAndNewAccessCodeEvents() {
        FinremCaseData beforeData = caseDetails("divorce-123", "frc@test.justice.gov.uk").getData();
        beforeData.getContactDetailsWrapper().setApplicantEmail("old-applicant@example.com");

        FinremCaseData currentData = caseDetails("divorce-123", "frc@test.justice.gov.uk").getData();
        currentData.getContactDetailsWrapper().setApplicantEmail("new-applicant@example.com");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            currentData,
            beforeData
        );

        List<SendCorrespondenceEvent> events = underTest.buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            PaperNotificationRecipient.APPLICANT,
            "CODE1234"
        );

        assertThat(events).hasSize(2);
        assertThat(events.get(0).getEmailTemplate()).isEqualTo(FR_CUI_EMAIL_CHANGED_CONFIRMATION);
        assertThat(events.get(0).getNotificationParties()).containsExactly(NotificationParty.FORMER_CITIZEN_APPLICANT_ONLY);
        assertThat(events.get(1).getEmailTemplate()).isEqualTo(FR_CUI_NEW_ACCESS_CODE_INVITE);
        assertThat(events.get(1).getNotificationParties()).containsExactly(NotificationParty.CITIZEN_APPLICANT);
        assertThat(events.get(1).getEmailNotificationRequest().getAccessCode()).isEqualTo("CODE1234");
    }

    @Test
    void givenEmailUnchangedIgnoringCaseAndWhitespace_whenBuildCorrespondenceEvents_thenReturnsOnlyNewAccessCodeEvent() {
        FinremCaseData beforeData = caseDetails("divorce-123", "frc@test.justice.gov.uk").getData();
        beforeData.getContactDetailsWrapper().setRespondentEmail("  Respondent@Example.com ");

        FinremCaseData currentData = caseDetails("divorce-123", "frc@test.justice.gov.uk").getData();
        currentData.getContactDetailsWrapper().setRespondentEmail("respondent@example.com");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_RESPONDENT_LIP_ACCESS,
            currentData,
            beforeData
        );

        List<SendCorrespondenceEvent> events = underTest.buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            PaperNotificationRecipient.RESPONDENT,
            "CODE5678"
        );

        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getEmailTemplate()).isEqualTo(FR_CUI_NEW_ACCESS_CODE_INVITE);
        assertThat(events.getFirst().getNotificationParties()).containsExactly(NotificationParty.CITIZEN_RESPONDENT);
        assertThat(events.getFirst().getEmailNotificationRequest().getAccessCode()).isEqualTo("CODE5678");
    }

    @Test
    void givenNoCaseDetailsBefore_whenBuildCorrespondenceEvents_thenReturnsOnlyNewAccessCodeEvent() {
        FinremCaseData currentData = caseDetails("divorce-123", "frc@test.justice.gov.uk").getData();
        currentData.getContactDetailsWrapper().setApplicantEmail("new-applicant@example.com");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            currentData
        );

        List<SendCorrespondenceEvent> events = underTest.buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            PaperNotificationRecipient.APPLICANT,
            "CODE1234"
        );

        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getEmailTemplate()).isEqualTo(FR_CUI_NEW_ACCESS_CODE_INVITE);
        assertThat(events.getFirst().getNotificationParties()).containsExactly(NotificationParty.CITIZEN_APPLICANT);
        assertThat(events.getFirst().getEmailNotificationRequest().getAccessCode()).isEqualTo("CODE1234");
    }

    @Test
    void givenBlankPreviousEmail_whenBuildCorrespondenceEvents_thenReturnsOnlyNewAccessCodeEvent() {
        FinremCaseData beforeData = caseDetails("divorce-123", "frc@test.justice.gov.uk").getData();
        beforeData.getContactDetailsWrapper().setApplicantEmail("   ");

        FinremCaseData currentData = caseDetails("divorce-123", "frc@test.justice.gov.uk").getData();
        currentData.getContactDetailsWrapper().setApplicantEmail("new-applicant@example.com");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            currentData,
            beforeData
        );

        List<SendCorrespondenceEvent> events = underTest.buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            PaperNotificationRecipient.APPLICANT,
            "CODE1234"
        );

        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getEmailTemplate()).isEqualTo(FR_CUI_NEW_ACCESS_CODE_INVITE);
        assertThat(events.getFirst().getNotificationParties()).containsExactly(NotificationParty.CITIZEN_APPLICANT);
        assertThat(events.getFirst().getEmailNotificationRequest().getAccessCode()).isEqualTo("CODE1234");
    }

    @Test
    void givenUnsupportedRecipient_whenBuildCorrespondenceEvents_thenThrowsIllegalArgumentException() {
        FinremCaseData currentData = caseDetails("divorce-123", "frc@test.justice.gov.uk").getData();
        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            currentData
        );

        assertThatThrownBy(() -> underTest.buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            PaperNotificationRecipient.INTERVENER_ONE,
            "CODE1234"
        )).isInstanceOf(IllegalArgumentException.class);
    }

    private FinremCaseDetails caseDetails(String divorceCaseNumber, String consentOrderFrcEmail) {
        FinremCaseData caseData = FinremCaseData.builder()
            .ccdCaseId(CASE_ID)
            .ccdCaseType(CaseType.CONTESTED)
            .divorceCaseNumber(divorceCaseNumber)
            .build();

        caseData.getContactDetailsWrapper().setApplicantFmName("Applicant");
        caseData.getContactDetailsWrapper().setApplicantLname("Name");
        caseData.getContactDetailsWrapper().setRespondentFmName("Respondent");
        caseData.getContactDetailsWrapper().setRespondentLname("Name");

        caseData.getConsentOrderWrapper().setConsentOrderFrcEmail(consentOrderFrcEmail);

        FinremCaseDetails caseDetails = FinremCaseDetails.builder()
            .id(CASE_ID_IN_LONG)
            .data(caseData)
            .build();
        caseDetails.setCaseType(CaseType.CONTESTED);
        return caseDetails;
    }
}
