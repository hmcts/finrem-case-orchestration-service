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
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.citizenui.CitizenPinInPostService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.ManageLipAccessCorresponder;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.evidencemanagement.EvidenceManagementDeleteService;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.retry.RetryExecutor;

import java.util.ArrayList;
import java.util.List;

/**
 * Base submitted callback handler for Manage LiP Access events.
 *
 * <p>Dispatches email correspondence events for the new access code invite and reconciles notification audits. If
 * the citizen's email address has been changed, a confirmation email is also triggered to their previous email address.</p>
 */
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

        String accessCode = citizenPinInPostService
            .findAccessCodeForRecipient(callbackRequest.getFinremCaseData(), paperNotificationRecipient())
            .orElse(null);
        if (StringUtils.isBlank(accessCode)) {
            log.warn("{} - No valid LiP access code found for {} during submitted callback.",
                callbackRequest.getCaseDetails().getCaseIdAsString(),
                paperNotificationRecipient());
        }

        List<SendCorrespondenceEvent> correspondenceEvents = manageLipAccessCorresponder.buildCorrespondenceEvents(
            callbackRequest, userAuthorisation, paperNotificationRecipient(), accessCode
        );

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
            case FR_CUI_EMAIL_CHANGED_CONFIRMATION -> "Email change confirmation to the previous email address";
            case FR_CUI_NEW_ACCESS_CODE_INVITE -> "New access code notification to the current email address";
            default -> "Notification";
        };
        return "%s has failed. Please send this notification manually."
            .formatted(notificationType);
    }

    protected abstract PaperNotificationRecipient paperNotificationRecipient();
}

