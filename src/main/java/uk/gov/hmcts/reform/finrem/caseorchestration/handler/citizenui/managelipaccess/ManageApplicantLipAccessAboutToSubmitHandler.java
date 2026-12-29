package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.managelipaccess;

import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.ManageLipAccessCorresponder;

@Service
public class ManageApplicantLipAccessAboutToSubmitHandler extends ManageLipAccessAboutToSubmitHandler {

    public ManageApplicantLipAccessAboutToSubmitHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                                                        ManageLipAccessCorresponder manageLipAccessCorresponder,
                                                        CorrespondenceEventAuditOrchestrationService
                                                            correspondenceEventAuditOrchestrationService) {
        super(finremCaseDetailsMapper, manageLipAccessCorresponder, correspondenceEventAuditOrchestrationService);
    }

    @Override
    protected EventType handledEventType() {
        return EventType.MANAGE_APPLICANT_LIP_ACCESS;
    }

    @Override
    protected NotificationParty notificationParty() {
        return NotificationParty.CITIZEN_APPLICANT;
    }

    @Override
    protected NotificationParty formerNotificationParty() {
        return NotificationParty.FORMER_CITIZEN_APPLICANT_ONLY;
    }

    @Override
    protected String getRecipientEmail(FinremCaseData caseData) {
        return caseData.getContactDetailsWrapper().getApplicantEmail();
    }

    @Override
    protected PaperNotificationRecipient paperNotificationRecipient() {
        return PaperNotificationRecipient.APPLICANT;
    }
}

