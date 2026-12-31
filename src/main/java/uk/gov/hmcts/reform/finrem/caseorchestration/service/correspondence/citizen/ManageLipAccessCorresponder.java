package uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.notification.NotificationRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;

import java.util.ArrayList;
import java.util.List;

import static uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames.FR_CUI_EMAIL_CHANGED_CONFIRMATION;
import static uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames.FR_CUI_NEW_ACCESS_CODE_INVITE;

/**
 * Builds correspondence events for Manage LiP Access notifications, including email-changed
 * confirmation to a citizen's previous email address and new access code invites.
 */
@Service
@RequiredArgsConstructor
public class ManageLipAccessCorresponder {

    private final CitizenNotificationRequestFactory citizenNotificationRequestFactory;

    /**
     * Builds the correspondence events required for a Manage LiP Access callback.
     *
     * <p>If the citizen email address was not blank before and has changed, an
     * {@code FR_CUI_EMAIL_CHANGED_CONFIRMATION} event for the former email address is included before the
     * {@code FR_CUI_NEW_ACCESS_CODE_INVITE} event for the current email address.</p>
     *
     * @param callbackRequest the callback request containing current and previous case details
     * @param authToken       the user authorisation token
     * @param recipient       the citizen party (applicant or respondent)
     * @param accessCode      the newly generated access code
     * @return list of correspondence events to audit and publish
     */
    public List<SendCorrespondenceEvent> buildCorrespondenceEvents(FinremCallbackRequest callbackRequest,
                                                                   String authToken,
                                                                   PaperNotificationRecipient recipient,
                                                                   String accessCode) {
        FinremCaseData currentCaseData = callbackRequest.getFinremCaseData();
        FinremCaseData previousCaseData = callbackRequest.getFinremCaseDataBefore();

        String currentEmail = getRecipientEmail(currentCaseData, recipient);
        String previousEmail = previousCaseData == null ? null : getRecipientEmail(previousCaseData, recipient);

        List<SendCorrespondenceEvent> events = new ArrayList<>();
        if (hasEmailChanged(previousEmail, currentEmail)) {
            events.add(buildEmailChangedConfirmationEvent(
                callbackRequest.getCaseDetails(),
                callbackRequest.getCaseDetailsBefore(),
                authToken,
                formerNotificationParty(recipient),
                previousEmail,
                currentEmail
            ));
        }

        events.add(buildNewAccessCodeInviteEvent(
            callbackRequest.getCaseDetails(),
            authToken,
            notificationParty(recipient),
            accessCode
        ));

        return events;
    }

    private boolean hasEmailChanged(String previousEmail, String currentEmail) {
        return StringUtils.isNotBlank(previousEmail)
            && !Strings.CI.equals(StringUtils.trimToEmpty(previousEmail), StringUtils.trimToEmpty(currentEmail));
    }

    private NotificationParty notificationParty(PaperNotificationRecipient recipient) {
        return switch (recipient) {
            case APPLICANT -> NotificationParty.CITIZEN_APPLICANT;
            case RESPONDENT -> NotificationParty.CITIZEN_RESPONDENT;
            default -> throw new IllegalArgumentException("Unsupported recipient: " + recipient);
        };
    }

    private NotificationParty formerNotificationParty(PaperNotificationRecipient recipient) {
        return switch (recipient) {
            case APPLICANT -> NotificationParty.FORMER_CITIZEN_APPLICANT_ONLY;
            case RESPONDENT -> NotificationParty.FORMER_CITIZEN_RESPONDENT_ONLY;
            default -> throw new IllegalArgumentException("Unsupported recipient: " + recipient);
        };
    }

    private String getRecipientEmail(FinremCaseData caseData, PaperNotificationRecipient recipient) {
        return switch (recipient) {
            case APPLICANT -> caseData.getContactDetailsWrapper().getApplicantEmail();
            case RESPONDENT -> caseData.getContactDetailsWrapper().getRespondentEmail();
            default -> throw new IllegalArgumentException("Unsupported recipient: " + recipient);
        };
    }

    private SendCorrespondenceEvent buildNewAccessCodeInviteEvent(FinremCaseDetails caseDetails,
                                                                  String authToken,
                                                                  NotificationParty notificationParty,
                                                                  String accessCode) {
        NotificationRequest notificationRequest = citizenNotificationRequestFactory
            .baseCitizenRequest(caseDetails, notificationParty)
            .accessCode(accessCode)
            .build();

        return SendCorrespondenceEvent.builder()
            .caseDetails(caseDetails)
            .authToken(authToken)
            .emailTemplate(FR_CUI_NEW_ACCESS_CODE_INVITE)
            .emailNotificationRequest(notificationRequest)
            .notificationParties(List.of(notificationParty))
            .build();
    }

    private SendCorrespondenceEvent buildEmailChangedConfirmationEvent(FinremCaseDetails caseDetails,
                                                                       FinremCaseDetails caseDetailsBefore,
                                                                       String authToken,
                                                                       NotificationParty notificationParty,
                                                                       String oldEmail,
                                                                       String updatedEmail) {
        NotificationRequest notificationRequest = citizenNotificationRequestFactory
            .baseCitizenRequest(caseDetails, notificationParty)
            .notificationEmail(StringUtils.trimToNull(oldEmail))
            .updatedEmail(updatedEmail)
            .build();

        return SendCorrespondenceEvent.builder()
            .caseDetails(caseDetails)
            .caseDetailsBefore(caseDetailsBefore)
            .authToken(authToken)
            .emailTemplate(FR_CUI_EMAIL_CHANGED_CONFIRMATION)
            .emailNotificationRequest(notificationRequest)
            .notificationParties(List.of(notificationParty))
            .build();
    }
}

