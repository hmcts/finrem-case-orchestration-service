package uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.notification.NotificationRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;

import java.util.List;

import static uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames.FR_CUI_EMAIL_CHANGED_CONFIRMATION;
import static uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames.FR_CUI_NEW_ACCESS_CODE_INVITE;

@Service
@RequiredArgsConstructor
public class ManageLipAccessCorresponder {

    private final CitizenNotificationRequestFactory citizenNotificationRequestFactory;

    public SendCorrespondenceEvent buildNewAccessCodeInviteEvent(FinremCaseDetails caseDetails,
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

    public SendCorrespondenceEvent buildEmailChangedConfirmationEvent(FinremCaseDetails caseDetails,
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

