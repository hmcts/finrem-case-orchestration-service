package uk.gov.hmcts.reform.finrem.caseorchestration.handler;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.controllers.GenericAboutToStartOrSubmitCallbackResponse;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.notifications.NotificationAuditCollectionItem;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.assigntojudge.consented.AssignToJudgeCorresponder;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.evidencemanagement.EvidenceManagementDeleteService;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.retry.RetryExecutor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames.FR_ASSIGNED_TO_JUDGE;

@Slf4j
@Service
public class ReassignJudgeSubmittedHandler extends FinremSubmittedCallbackHandler {

    protected final AssignToJudgeCorresponder assignToJudgeCorresponder;

    protected final CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService;

    @Autowired
    public ReassignJudgeSubmittedHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                                         EvidenceManagementDeleteService evidenceManagementDeleteService,
                                         RetryExecutor retryExecutor,
                                         AssignToJudgeCorresponder assignToJudgeCorresponder,
                                         CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService) {
        super(finremCaseDetailsMapper, evidenceManagementDeleteService, retryExecutor);
        this.assignToJudgeCorresponder = assignToJudgeCorresponder;
        this.correspondenceEventAuditOrchestrationService = correspondenceEventAuditOrchestrationService;
    }

    @Override
    public boolean canHandle(CallbackType callbackType, CaseType caseType, EventType eventType) {
        return CallbackType.SUBMITTED.equals(callbackType)
            && CaseType.CONSENTED.equals(caseType)
            && EventType.REASSIGN_JUDGE.equals(eventType);
    }

    @Override
    public GenericAboutToStartOrSubmitCallbackResponse<FinremCaseData> handle(FinremCallbackRequest callbackRequest,
                                                                              String userAuthorisation) {
        log.info(CallbackHandlerLogger.submitted(callbackRequest));

        List<String> errors = new ArrayList<>();
        if (!hasAlreadySentApplicationReferredToJudgeNotification(callbackRequest.getFinremCaseData())) {
            errors.addAll(sendIssueApplicationCorrespondences(callbackRequest.getEventType(), callbackRequest.getCaseDetails(),
                userAuthorisation));
        }

        boolean isHavingErrors = !StringUtils.isAllBlank(errors.toArray(new String[0]));
        if (isHavingErrors) {
            return submittedResponse(
                toConfirmationHeader("Reassign Judge with Errors"),
                toConfirmationBody(errors.toArray(new String[0])));
        } else {
            return submittedResponse();
        }
    }

    private boolean hasAlreadySentApplicationReferredToJudgeNotification(FinremCaseData finremCaseData) {
        return emptyIfNull(finremCaseData.getNotificationAuditWrapper().getNotificationsAudits())
            .stream()
            .map(NotificationAuditCollectionItem::getValue)
            .filter(Objects::nonNull)
            .anyMatch(audit -> FR_ASSIGNED_TO_JUDGE.name().equals(audit.getEmailTemplate()));
    }

    private List<String> sendIssueApplicationCorrespondences(EventType eventType,
                                                             FinremCaseDetails caseDetails, String userAuthorisation) {
        List<SendCorrespondenceEvent> events = assignToJudgeCorresponder
            .buildSendCorrespondenceEvents(eventType, caseDetails, userAuthorisation);

        List<String> errors = new ArrayList<>();
        for (SendCorrespondenceEvent event : events) {
            String trackerId = caseDetails.getData().getNotificationAuditWrapper().getNotificationEventId();
            event.setNotificationTrackerId(trackerId);

            correspondenceEventAuditOrchestrationService.publishEvent(
                event,
                "sending application referred to judge notification %s (%s)".formatted(
                    event.getNotificationTrackerId(),
                    event.describeNotificationParties()
                ),
                () -> errors.add("There was a problem sending application referred to judge notification (%s). Please send it manually."
                    .formatted(event.describeNotificationParties()))
            );
        }

        correspondenceEventAuditOrchestrationService.reconcileAndPersistAudits(caseDetails,
            "markPendingNotificationsAsSent", events.toArray(new SendCorrespondenceEvent[0]));
        return errors;
    }
}
