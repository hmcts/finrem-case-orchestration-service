package uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen;

import org.junit.jupiter.api.Test;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.notification.NotificationRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;

import static org.assertj.core.api.Assertions.assertThat;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID_IN_LONG;
import static uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames.FR_CUI_EMAIL_CHANGED_CONFIRMATION;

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
