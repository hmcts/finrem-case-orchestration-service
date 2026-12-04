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
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.YesOrNo;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.notifications.NotificationAudit;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.notifications.NotificationAuditCollectionItem;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.assigntojudge.consented.AssignToJudgeCorresponder;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.evidencemanagement.EvidenceManagementDeleteService;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.retry.RetryExecutor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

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

        List<SendCorrespondenceEvent> assignedToJudgeEvents = assignToJudgeCorresponder
            .buildSendCorrespondenceEvents(callbackRequest.getEventType(), callbackRequest.getCaseDetails(),
                userAuthorisation);

        eliminateSentNotifications(callbackRequest, assignedToJudgeEvents);

        List<String> errors = new ArrayList<>();
        if (!assignedToJudgeEvents.isEmpty()) {
            errors.addAll(
                sendIssueApplicationCorrespondences(assignedToJudgeEvents, callbackRequest.getCaseDetails())
            );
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

    private void eliminateSentNotifications(FinremCallbackRequest callbackRequest,
                                            List<SendCorrespondenceEvent> events) {
        FinremCaseData finremCaseData = callbackRequest.getFinremCaseData();

        // Parties that have already been successfully sent an FR_ASSIGNED_TO_JUDGE notification
        Set<String> alreadyNotifiedParties = emptyIfNull(
            finremCaseData.getNotificationAuditWrapper().getNotificationsAudits())
            .stream()
            .map(NotificationAuditCollectionItem::getValue)
            .filter(Objects::nonNull)
            .filter(audit -> FR_ASSIGNED_TO_JUDGE.name().equals(audit.getNotificationIdentifier()))
            .filter(audit -> YesOrNo.isYes(audit.getWasSent()))
            .map(NotificationAudit::getParty)
            .collect(Collectors.toSet());

        // for all events, for all parties: drop those already notified
        events.forEach(event -> event.getNotificationParties()
            .removeIf(party -> alreadyNotifiedParties.contains(party.name())));

        // nothing left to send for the event, so drop it
        events.removeIf(event -> event.getNotificationParties().isEmpty());
    }

    private List<String> sendIssueApplicationCorrespondences(List<SendCorrespondenceEvent> events,
                                                             FinremCaseDetails caseDetails) {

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
