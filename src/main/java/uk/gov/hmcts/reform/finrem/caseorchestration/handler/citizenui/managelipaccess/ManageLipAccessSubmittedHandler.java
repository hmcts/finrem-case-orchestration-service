package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.managelipaccess;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import uk.gov.hmcts.reform.finrem.caseorchestration.controllers.GenericAboutToStartOrSubmitCallbackResponse;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.CallbackHandlerLogger;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremSubmittedCallbackHandler;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.citizenui.CitizenPinInPostService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.ManageLipAccessCorresponder;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.evidencemanagement.EvidenceManagementDeleteService;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.retry.RetryExecutor;

import java.util.ArrayList;
import java.util.List;

@Slf4j
public abstract class ManageLipAccessSubmittedHandler extends FinremSubmittedCallbackHandler {

    private final ManageLipAccessCorresponder manageLipAccessCorresponder;
    private final CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService;
    private final CitizenPinInPostService citizenPinInPostService;

    protected ManageLipAccessSubmittedHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                                              EvidenceManagementDeleteService evidenceManagementDeleteService,
                                              RetryExecutor retryExecutor,
                                              ManageLipAccessCorresponder manageLipAccessCorresponder,
                                              CitizenPinInPostService citizenPinInPostService,
                                              CorrespondenceEventAuditOrchestrationService
                                                  correspondenceEventAuditOrchestrationService) {
        super(finremCaseDetailsMapper, evidenceManagementDeleteService, retryExecutor);
        this.manageLipAccessCorresponder = manageLipAccessCorresponder;
        this.citizenPinInPostService = citizenPinInPostService;
        this.correspondenceEventAuditOrchestrationService = correspondenceEventAuditOrchestrationService;
    }

    @Override
    public GenericAboutToStartOrSubmitCallbackResponse<FinremCaseData> handle(FinremCallbackRequest callbackRequest,
                                                                               String userAuthorisation) {
        log.info(CallbackHandlerLogger.submitted(callbackRequest));

        List<SendCorrespondenceEvent> correspondenceEvents =
            buildCorrespondenceEvents(callbackRequest, userAuthorisation);

        if (correspondenceEvents.isEmpty()) {
            return submittedResponse();
        }

        String notificationTrackerId = callbackRequest.getCaseDetails()
            .getData()
            .getNotificationAuditWrapper()
            .getNotificationEventId();

        List<String> errors = new ArrayList<>();
        correspondenceEvents.forEach(event -> {
            event.setEventId(callbackRequest.getEventType().getCcdType());
            event.setNotificationTrackerId(notificationTrackerId);

            correspondenceEventAuditOrchestrationService.publishEvent(
                event,
                "Send manage LiP access correspondence: %s".formatted(event.getEmailTemplate().name()),
                () -> errors.add(formatFailureMessage(event))
            );
        });

        correspondenceEventAuditOrchestrationService.reconcileAndPersistAudits(
            callbackRequest.getCaseDetails(),
            "markPendingNotificationsAsSent",
            correspondenceEvents.toArray(new SendCorrespondenceEvent[0])
        );

        if (errors.isEmpty()) {
            return submittedResponse();
        }
        return submittedResponse(
            toConfirmationHeader("Manage LiP access completed with error"),
            toConfirmationBody(errors.toArray(new String[0]))
        );
    }

    private String formatFailureMessage(SendCorrespondenceEvent event) {
        String notificationType = switch (event.getEmailTemplate()) {
            case FR_CUI_EMAIL_CHANGED_CONFIRMATION -> "Email changed confirmation notification to old email address";
            case FR_CUI_NEW_ACCESS_CODE_INVITE -> "Access code invite notification to new email address";
            default -> "Notification";
        };
        return "%s has failed. Please send this notification manually."
            .formatted(notificationType);
    }

    private List<SendCorrespondenceEvent> buildCorrespondenceEvents(FinremCallbackRequest callbackRequest,
                                                                     String userAuthorisation) {
        FinremCaseData caseData = callbackRequest.getFinremCaseData();
        String accessCode = citizenPinInPostService
            .findAccessCodeForRecipient(caseData, paperNotificationRecipient())
            .orElse(null);
        if (StringUtils.isBlank(accessCode)) {
            log.warn("{} - No valid LiP access code found for party {} during submitted callback.",
                callbackRequest.getCaseDetails().getCaseIdAsString(),
                notificationParty().getRole());
        }

        String currentEmail = getRecipientEmail(caseData);
        FinremCaseData previousCaseData = callbackRequest.getFinremCaseDataBefore();
        String previousEmail = previousCaseData == null ? null : getRecipientEmail(previousCaseData);

        List<SendCorrespondenceEvent> events = new ArrayList<>();
        if (hasEmailChanged(previousEmail, currentEmail)) {
            events.add(manageLipAccessCorresponder.buildEmailChangedConfirmationEvent(
                callbackRequest.getCaseDetails(),
                callbackRequest.getCaseDetailsBefore(),
                userAuthorisation,
                formerNotificationParty(),
                previousEmail,
                currentEmail
            ));
        }

        events.add(manageLipAccessCorresponder.buildNewAccessCodeInviteEvent(
            callbackRequest.getCaseDetails(),
            userAuthorisation,
            notificationParty(),
            accessCode
        ));

        return events;
    }

    private boolean hasEmailChanged(String previousEmail, String currentEmail) {
        return StringUtils.isNotBlank(previousEmail)
            && !StringUtils.equalsIgnoreCase(previousEmail.trim(), StringUtils.trimToEmpty(currentEmail));
    }

    protected abstract NotificationParty notificationParty();

    protected abstract NotificationParty formerNotificationParty();

    protected abstract PaperNotificationRecipient paperNotificationRecipient();

    protected abstract String getRecipientEmail(FinremCaseData caseData);
}

