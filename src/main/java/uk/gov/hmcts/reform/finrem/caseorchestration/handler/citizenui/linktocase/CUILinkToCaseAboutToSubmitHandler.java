package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.linktocase;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.controllers.GenericAboutToStartOrSubmitCallbackResponse;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.CallbackHandlerLogger;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackHandler;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.AccessCodeCollection;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.AccessCodeEntry;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.NotificationParty;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.AssignCaseAccessService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.InvalidateAccessCodeService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.SignInConfirmationCorresponder;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static org.apache.commons.collections4.ListUtils.emptyIfNull;

@Slf4j
public abstract class CUILinkToCaseAboutToSubmitHandler extends FinremCallbackHandler {

    private final InvalidateAccessCodeService invalidateAccessCodeService;
    private final AssignCaseAccessService assignCaseAccessService;
    private final SignInConfirmationCorresponder signInConfirmationCorresponder;
    private final CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService;

    protected CUILinkToCaseAboutToSubmitHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                                                InvalidateAccessCodeService invalidateAccessCodeService,
                                                AssignCaseAccessService assignCaseAccessService,
                                                SignInConfirmationCorresponder signInConfirmationCorresponder,
                                                CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService) {
        super(finremCaseDetailsMapper);
        this.invalidateAccessCodeService = invalidateAccessCodeService;
        this.assignCaseAccessService = assignCaseAccessService;
        this.signInConfirmationCorresponder = signInConfirmationCorresponder;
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

        FinremCaseData data = callbackRequest.getFinremCaseData();
        FinremCaseData dataBefore = callbackRequest.getFinremCaseDataBefore();
        List<AccessCodeCollection> currentAccessCodes = emptyIfNull(getAccessCodes(data));

        List<AccessCodeCollection> merged =
            invalidateAccessCodeService.mergeForInvalidation(
                emptyIfNull(getAccessCodes(dataBefore)),
                currentAccessCodes
            );

        setAccessCodes(data, merged);

        assignCitizenCaseRole(callbackRequest, merged);

        createNotificationAuditRows(callbackRequest, userAuthorisation);

        return response(data);
    }

    private void createNotificationAuditRows(FinremCallbackRequest callbackRequest,
                                             String userAuthorisation) {
        correspondenceEventAuditOrchestrationService.createPendingAudits(
            buildSendCorrespondenceEvent(callbackRequest, userAuthorisation),
            handledEventType()
        );
    }

    private SendCorrespondenceEvent buildSendCorrespondenceEvent(
        FinremCallbackRequest callbackRequest,
        String userAuthorisation) {
        return signInConfirmationCorresponder.buildCorrespondenceEvent(
            callbackRequest.getCaseDetails(),
            userAuthorisation,
            notificationParty()
        );
    }

    private void assignCitizenCaseRole(FinremCallbackRequest callbackRequest,
                                         List<AccessCodeCollection> mergedAccessCodes) {
        Long caseId = callbackRequest.getCaseDetails().getId();
        String userId = getCitizenIdamUserIdFromAccessCode(mergedAccessCodes)
            .orElseThrow(() -> new IllegalStateException("No userId found in access code collection"));
        String citizenCaseRole = citizenCaseRole();

        try {
            assignCaseAccessService.findAndRevokeRole(caseId.toString(), citizenCaseRole);

            assignCaseAccessService.grantCaseRoleToUser(caseId, userId, citizenCaseRole, null);

            log.info("Successfully linked citizen user to case. caseId: {}, userId: {}, caseRole: {}",
                caseId, userId, citizenCaseRole);
        } catch (RuntimeException error) {
            log.error("Error linking citizen user to case. caseId: {}, userId: {}, caseRole: {}, error: {}",
                caseId, userId, citizenCaseRole, error.getMessage());
            throw error;
        }
    }

    private Optional<String> getCitizenIdamUserIdFromAccessCode(List<AccessCodeCollection> mergedAccessCodes) {
        return mergedAccessCodes.stream()
            .map(AccessCodeCollection::getValue)
            .filter(Objects::nonNull)
            .filter(entry -> StringUtils.isNotBlank(entry.getUserIdamID()))
            .max(Comparator.comparing(AccessCodeEntry::getUsedAt, Comparator.nullsFirst(Comparator.naturalOrder())))
            .map(AccessCodeEntry::getUserIdamID);
    }

    protected abstract NotificationParty notificationParty();

    protected abstract EventType handledEventType();

    protected abstract String citizenCaseRole();

    protected abstract List<AccessCodeCollection> getAccessCodes(FinremCaseData data);

    protected abstract void setAccessCodes(FinremCaseData data, List<AccessCodeCollection> accessCodes);
}
