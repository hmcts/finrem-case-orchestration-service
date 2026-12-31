package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.managelipaccess;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.controllers.GenericAboutToStartOrSubmitCallbackResponse;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.CallbackHandlerLogger;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremAboutToSubmitCallbackHandler;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.ManageLipAccessCorresponder;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.AccessCodeGenerator;

import java.util.List;

/**
 * Base about-to-submit callback handler for Manage LiP Access events.
 *
 * <p>Validates that a citizen email address is present, regenerates the recipient's access code,
 * and creates pending notification audit records.</p>
 */
@Slf4j
public abstract class ManageLipAccessAboutToSubmitHandler extends FinremAboutToSubmitCallbackHandler {

    private final ManageLipAccessCorresponder manageLipAccessCorresponder;
    private final CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService;

    private static final String EMAIL_MISSING_VALIDATION_ERROR =
        "No email address is recorded on the case for the citizen. Update the email address and try again.";

    protected ManageLipAccessAboutToSubmitHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                                                  ManageLipAccessCorresponder manageLipAccessCorresponder,
                                                  CorrespondenceEventAuditOrchestrationService
                                                      correspondenceEventAuditOrchestrationService) {
        super(finremCaseDetailsMapper);
        this.manageLipAccessCorresponder = manageLipAccessCorresponder;
        this.correspondenceEventAuditOrchestrationService = correspondenceEventAuditOrchestrationService;
    }

    @Override
    public boolean canHandle(CallbackType callbackType, CaseType caseType, EventType eventType) {
        return CallbackType.ABOUT_TO_SUBMIT.equals(callbackType)
            && CaseType.CONTESTED.equals(caseType)
            && handledEventType().equals(eventType);
    }

    @Override
    public GenericAboutToStartOrSubmitCallbackResponse<FinremCaseData> handle(FinremCallbackRequest callbackRequest,
                                                                               String userAuthorisation) {
        log.info(CallbackHandlerLogger.aboutToSubmit(callbackRequest));

        FinremCaseData caseData = callbackRequest.getFinremCaseData();

        if (StringUtils.isBlank(getRecipientEmail(caseData))) {
            return responseWithoutWarnings(caseData, List.of(EMAIL_MISSING_VALIDATION_ERROR));
        }

        String newAccessCode = AccessCodeGenerator.regenerateAccessCode(caseData, paperNotificationRecipient());

        List<SendCorrespondenceEvent> events = manageLipAccessCorresponder.buildCorrespondenceEvents(
            callbackRequest, userAuthorisation, paperNotificationRecipient(), newAccessCode
        );
        correspondenceEventAuditOrchestrationService.createPendingAudits(events, handledEventType());

        return response(caseData);
    }

    protected abstract EventType handledEventType();

    protected abstract String getRecipientEmail(FinremCaseData caseData);

    protected abstract PaperNotificationRecipient paperNotificationRecipient();
}

