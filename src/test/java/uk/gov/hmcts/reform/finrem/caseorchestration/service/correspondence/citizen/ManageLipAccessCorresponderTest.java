package uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.notification.NotificationRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;

import java.util.List;
import java.util.stream.Stream;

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
    void givenEmailChanged_whenBuildCorrespondenceEvents_thenReturnsEmailChangedAndNewAccessCodeEvents() {
        FinremCallbackRequest callbackRequest = callbackRequest(
            PaperNotificationRecipient.APPLICANT,
            "old-applicant@example.com",
            "new-applicant@example.com"
        );

        List<SendCorrespondenceEvent> events = underTest.buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            PaperNotificationRecipient.APPLICANT,
            "CODE1234"
        );

        assertThat(events).hasSize(2);

        SendCorrespondenceEvent emailChangedEvent = events.get(0);
        assertThat(emailChangedEvent.getEmailTemplate()).isEqualTo(FR_CUI_EMAIL_CHANGED_CONFIRMATION);
        assertThat(emailChangedEvent.getCaseDetailsBefore()).isSameAs(callbackRequest.getCaseDetailsBefore());
        assertThat(emailChangedEvent.getNotificationParties())
            .containsExactly(NotificationParty.FORMER_CITIZEN_APPLICANT_ONLY);
        NotificationRequest emailChangedRequest = emailChangedEvent.getEmailNotificationRequest();
        assertThat(emailChangedRequest.getNotificationEmail()).isEqualTo("old-applicant@example.com");
        assertThat(emailChangedRequest.getUpdatedEmail()).isEqualTo("new-applicant@example.com");
        assertThat(emailChangedRequest.getName()).isEqualTo("Applicant Name");

        SendCorrespondenceEvent inviteEvent = events.get(1);
        assertThat(inviteEvent.getEmailTemplate()).isEqualTo(FR_CUI_NEW_ACCESS_CODE_INVITE);
        assertThat(inviteEvent.getNotificationParties()).containsExactly(NotificationParty.CITIZEN_APPLICANT);
        assertThat(inviteEvent.getEmailNotificationRequest().getAccessCode()).isEqualTo("CODE1234");
    }

    @ParameterizedTest
    @MethodSource("singleInviteScenarios")
    void givenNoChangeFromPreviousEmail_whenBuildCorrespondenceEvents_thenReturnsOnlyNewAccessCodeEvent(
        PaperNotificationRecipient recipient,
        String previousEmail,
        String currentEmail,
        String accessCode,
        NotificationParty expectedParty
    ) {
        FinremCallbackRequest callbackRequest = callbackRequest(recipient, previousEmail, currentEmail);

        List<SendCorrespondenceEvent> events = underTest.buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            recipient,
            accessCode
        );

        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getEmailTemplate()).isEqualTo(FR_CUI_NEW_ACCESS_CODE_INVITE);
        assertThat(events.getFirst().getNotificationParties()).containsExactly(expectedParty);
        assertThat(events.getFirst().getEmailNotificationRequest().getAccessCode()).isEqualTo(accessCode);
    }

    private static Stream<Arguments> singleInviteScenarios() {
        return Stream.of(
            Arguments.of(
                PaperNotificationRecipient.RESPONDENT,
                "  Respondent@Example.com ",
                "respondent@example.com",
                "CODE5678",
                NotificationParty.CITIZEN_RESPONDENT
            ),
            Arguments.of(
                PaperNotificationRecipient.APPLICANT,
                null,
                "new-applicant@example.com",
                "CODE1234",
                NotificationParty.CITIZEN_APPLICANT
            ),
            Arguments.of(
                PaperNotificationRecipient.APPLICANT,
                "   ",
                "new-applicant@example.com",
                "CODE1234",
                NotificationParty.CITIZEN_APPLICANT
            )
        );
    }

    @Test
    void givenUnsupportedRecipient_whenBuildCorrespondenceEvents_thenThrowsIllegalArgumentException() {
        FinremCallbackRequest callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            caseData()
        );

        assertThatThrownBy(() -> underTest.buildCorrespondenceEvents(
            callbackRequest,
            AUTH_TOKEN,
            PaperNotificationRecipient.INTERVENER_ONE,
            "CODE1234"
        )).isInstanceOf(IllegalArgumentException.class);
    }

    private FinremCallbackRequest callbackRequest(PaperNotificationRecipient recipient,
                                                  String previousEmail,
                                                  String currentEmail) {
        FinremCaseData currentData = caseDataWithEmail(recipient, currentEmail);
        EventType eventType = recipient == PaperNotificationRecipient.RESPONDENT
            ? EventType.MANAGE_RESPONDENT_LIP_ACCESS
            : EventType.MANAGE_APPLICANT_LIP_ACCESS;

        if (previousEmail == null) {
            return FinremCallbackRequestFactory.from(CASE_ID_IN_LONG, CaseType.CONTESTED, eventType, currentData);
        }

        FinremCaseData beforeData = caseDataWithEmail(recipient, previousEmail);
        return FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG, CaseType.CONTESTED, eventType, currentData, beforeData
        );
    }

    private FinremCaseData caseDataWithEmail(PaperNotificationRecipient recipient, String email) {
        FinremCaseData data = caseData();
        if (recipient == PaperNotificationRecipient.RESPONDENT) {
            data.getContactDetailsWrapper().setRespondentEmail(email);
        } else {
            data.getContactDetailsWrapper().setApplicantEmail(email);
        }
        return data;
    }

    private FinremCaseData caseData() {
        FinremCaseData caseData = FinremCaseData.builder()
            .ccdCaseId(CASE_ID)
            .ccdCaseType(CaseType.CONTESTED)
            .divorceCaseNumber("divorce-123")
            .build();

        caseData.getContactDetailsWrapper().setApplicantFmName("Applicant");
        caseData.getContactDetailsWrapper().setApplicantLname("Name");
        caseData.getContactDetailsWrapper().setRespondentFmName("Respondent");
        caseData.getContactDetailsWrapper().setRespondentLname("Name");
        caseData.getConsentOrderWrapper().setConsentOrderFrcEmail("frc@test.justice.gov.uk");
        return caseData;
    }
}
