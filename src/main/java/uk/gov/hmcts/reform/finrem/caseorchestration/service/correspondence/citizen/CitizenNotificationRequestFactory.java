package uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.ConsentOrderWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.notification.NotificationRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;

import static java.util.Optional.ofNullable;

/**
 * Builds common citizen email notification content as a {@link NotificationRequest.NotificationRequestBuilder}.
 */
@Service
public class CitizenNotificationRequestFactory {

    /**
     * Creates a {@link NotificationRequest.NotificationRequestBuilder} pre-populated with
     * common citizen notification fields for the given case and party.
     *
     * @param caseDetails       the case details
     * @param notificationParty the target citizen notification party
     * @return a pre-populated notification request builder
     */
    public NotificationRequest.NotificationRequestBuilder baseCitizenRequest(FinremCaseDetails caseDetails,
                                                                                  NotificationParty notificationParty) {
        return NotificationRequest.builder()
            .caseReferenceNumber(caseDetails.getCaseIdAsString())
            .caseType(CaseType.CONTESTED.name().toLowerCase())
            .contactCourtEmail(resolveCitizenUploadCourtEmail(caseDetails))
            .hasDivorceAccount(StringUtils.isNotBlank(caseDetails.getData().getDivorceCaseNumber()))
            .name(resolvePartyName(caseDetails.getData(), notificationParty));
    }

    private String resolveCitizenUploadCourtEmail(FinremCaseDetails caseDetails) {
        return ofNullable(caseDetails)
            .map(FinremCaseDetails::getData)
            .map(FinremCaseData::getConsentOrderWrapper)
            .map(ConsentOrderWrapper::getConsentOrderFrcEmail)
            .orElse("");
    }

    private String resolvePartyName(FinremCaseData caseData, NotificationParty notificationParty) {
        return switch (notificationParty) {
            case CITIZEN_APPLICANT, FORMER_CITIZEN_APPLICANT_ONLY -> caseData.getFullApplicantName();
            case CITIZEN_RESPONDENT, FORMER_CITIZEN_RESPONDENT_ONLY -> caseData.getRespondentFullName();
            default -> "";
        };
    }
}
