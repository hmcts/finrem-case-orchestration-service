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
public class ManageRespondentLipAccessAboutToSubmitHandler extends ManageLipAccessAboutToSubmitHandler {

    public ManageRespondentLipAccessAboutToSubmitHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                                                         ManageLipAccessCorresponder manageLipAccessCorresponder,
                                                         CorrespondenceEventAuditOrchestrationService
                                                             correspondenceEventAuditOrchestrationService) {
        super(finremCaseDetailsMapper, manageLipAccessCorresponder, correspondenceEventAuditOrchestrationService);
    }

    @Override
    protected EventType handledEventType() {
        return EventType.MANAGE_RESPONDENT_LIP_ACCESS;
    }

    @Override
    protected NotificationParty notificationParty() {
        return NotificationParty.CITIZEN_RESPONDENT;
    }

    @Override
    protected NotificationParty formerNotificationParty() {
        return NotificationParty.FORMER_CITIZEN_RESPONDENT_ONLY;
    }

    @Override
    protected String getRecipientEmail(FinremCaseData caseData) {
        return caseData.getContactDetailsWrapper().getRespondentEmail();
    }

    @Override
    protected PaperNotificationRecipient paperNotificationRecipient() {
        return PaperNotificationRecipient.RESPONDENT;
    }
}

