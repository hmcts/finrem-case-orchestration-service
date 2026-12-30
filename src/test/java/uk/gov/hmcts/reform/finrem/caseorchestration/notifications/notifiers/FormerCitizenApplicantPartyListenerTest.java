package uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.notification.NotificationRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class FormerCitizenApplicantPartyListenerTest extends BasePartyListenerTest {

    @InjectMocks
    private FormerCitizenApplicantPartyListener underTest;

    @Test
    void shouldNotHandleIrrelevantNotificationParty() {
        SendCorrespondenceEvent otherEvent = SendCorrespondenceEvent.builder()
            .notificationParties(List.of(NotificationParty.CITIZEN_APPLICANT))
            .build();

        underTest.handleNotification(otherEvent);

        verifyNoInteractions(emailService, notificationService);
        verifyNoLetterSent();
    }

    @Test
    void shouldSendEmailWhenNotificationEmailIsPresent() {
        NotificationRequest request = NotificationRequest.builder()
            .notificationEmail("old-applicant@example.com")
            .name("Applicant Name")
            .build();
        SendCorrespondenceEvent correspondenceEvent = SendCorrespondenceEvent.builder()
            .caseDetails(FinremCaseDetails.builder().id(12345L).build())
            .notificationParties(List.of(NotificationParty.FORMER_CITIZEN_APPLICANT_ONLY))
            .emailNotificationRequest(request)
            .emailTemplate(EmailTemplateNames.FR_CUI_EMAIL_CHANGED_CONFIRMATION)
            .build();

        underTest.handleNotification(correspondenceEvent);

        verify(emailService).sendConfirmationEmail(request, EmailTemplateNames.FR_CUI_EMAIL_CHANGED_CONFIRMATION);
        verifyNoLetterSent();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void shouldNotSendEmailWhenNotificationEmailIsBlank(String email) {
        SendCorrespondenceEvent correspondenceEvent = SendCorrespondenceEvent.builder()
            .caseDetails(FinremCaseDetails.builder().id(12345L).build())
            .notificationParties(List.of(NotificationParty.FORMER_CITIZEN_APPLICANT_ONLY))
            .emailNotificationRequest(NotificationRequest.builder().notificationEmail(email).build())
            .emailTemplate(EmailTemplateNames.FR_CUI_EMAIL_CHANGED_CONFIRMATION)
            .build();

        underTest.handleNotification(correspondenceEvent);

        verifyNoInteractions(emailService);
        verifyNoLetterSent();
    }

    @Test
    void shouldNotSendEmailWhenEmailNotificationRequestIsNull() {
        SendCorrespondenceEvent correspondenceEvent = SendCorrespondenceEvent.builder()
            .caseDetails(FinremCaseDetails.builder().id(12345L).build())
            .notificationParties(List.of(NotificationParty.FORMER_CITIZEN_APPLICANT_ONLY))
            .emailTemplate(EmailTemplateNames.FR_CUI_EMAIL_CHANGED_CONFIRMATION)
            .build();

        underTest.handleNotification(correspondenceEvent);

        verifyNoInteractions(emailService);
        verifyNoLetterSent();
    }
}
