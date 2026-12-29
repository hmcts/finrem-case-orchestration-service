package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.managelipaccess;

import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.citizenui.CitizenPinInPostService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.ManageLipAccessCorresponder;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.evidencemanagement.EvidenceManagementDeleteService;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.retry.RetryExecutor;

@Service
public class ManageApplicantLipAccessSubmittedHandler extends ManageLipAccessSubmittedHandler {

    public ManageApplicantLipAccessSubmittedHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                                                    EvidenceManagementDeleteService evidenceManagementDeleteService,
                                                    RetryExecutor retryExecutor,
                                                    ManageLipAccessCorresponder manageLipAccessCorresponder,
                                                    CitizenPinInPostService citizenPinInPostService,
                                                    CorrespondenceEventAuditOrchestrationService
                                                        correspondenceEventAuditOrchestrationService) {
        super(finremCaseDetailsMapper, evidenceManagementDeleteService, retryExecutor,
            manageLipAccessCorresponder, citizenPinInPostService, correspondenceEventAuditOrchestrationService);
    }

    @Override
    public boolean canHandle(CallbackType callbackType, CaseType caseType, EventType eventType) {
        return CallbackType.SUBMITTED.equals(callbackType)
            && CaseType.CONTESTED.equals(caseType)
            && EventType.MANAGE_APPLICANT_LIP_ACCESS.equals(eventType);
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
    protected PaperNotificationRecipient paperNotificationRecipient() {
        return PaperNotificationRecipient.APPLICANT;
    }

    @Override
    protected String getRecipientEmail(FinremCaseData caseData) {
        return caseData.getContactDetailsWrapper().getApplicantEmail();
    }
}

