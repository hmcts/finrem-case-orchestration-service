package uk.gov.hmcts.reform.finrem.caseorchestration.handler;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.controllers.GenericAboutToStartOrSubmitCallbackResponse;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseDocument;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.Schedule1OrMatrimonialAndCpList;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.ScheduleOneWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.OnlineFormDocumentService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.issueapplication.IssueApplicationService;

import java.time.Clock;
import java.time.LocalDate;

import static java.util.Objects.isNull;

@Slf4j
@Service
public class IssueApplicationContestedAboutToSubmitHandler extends FinremAboutToSubmitCallbackHandler {

    private final OnlineFormDocumentService onlineFormDocumentService;
    private final IssueApplicationService issueApplicationService;
    private final Clock clock;

    public IssueApplicationContestedAboutToSubmitHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                                                         OnlineFormDocumentService onlineFormDocumentService,
                                                         IssueApplicationService issueApplicationService,
                                                         Clock clock) {
        super(finremCaseDetailsMapper);
        this.onlineFormDocumentService = onlineFormDocumentService;
        this.issueApplicationService = issueApplicationService;
        this.clock = clock;
    }

    @Override
    public boolean canHandle(CallbackType callbackType, CaseType caseType, EventType eventType) {
        return CallbackType.ABOUT_TO_SUBMIT.equals(callbackType)
            && CaseType.CONTESTED.equals(caseType)
            && EventType.ISSUE_APPLICATION.equals(eventType);
    }

    @Override
    public GenericAboutToStartOrSubmitCallbackResponse<FinremCaseData> handle(FinremCallbackRequest callbackRequest,
                                                                              String userAuthorisation) {
        log.info(CallbackHandlerLogger.aboutToSubmit(callbackRequest));

        FinremCaseDetails caseDetails = callbackRequest.getCaseDetails();
        Long caseId = caseDetails.getId();

        FinremCaseData caseData = callbackRequest.getCaseDetails().getData();

        CaseDocument document = onlineFormDocumentService.generateContestedMiniForm(userAuthorisation, callbackRequest.getCaseDetails());
        log.info("{} - Generated contested mini form A {}", caseId, document);
        caseData.setMiniFormA(document);

        if (ObjectUtils.isEmpty(caseData.getDivorceCaseNumber())) {
            caseData.setDivorceCaseNumber(caseId.toString());
        }
        if (ObjectUtils.isEmpty(caseData.getScheduleOneWrapper().getTypeOfApplication())) {
            caseData.setScheduleOneWrapper(ScheduleOneWrapper.builder()
                .typeOfApplication(Schedule1OrMatrimonialAndCpList.MATRIMONIAL_AND_CIVIL_PARTNERSHIP_PROCEEDINGS).build());
        }

        generateCoverSheets(caseDetails, userAuthorisation);
        setIssueDateIfAbsent(caseData);

        return response(caseData);
    }

    private void generateCoverSheets(FinremCaseDetails caseDetails, String userAuthorisation) {
        issueApplicationService.generateCoverSheets(caseDetails, userAuthorisation);
    }

    private void setIssueDateIfAbsent(FinremCaseData caseData) {
        if (isNull(caseData.getIssueDate())) {
            caseData.setIssueDate(LocalDate.now(clock));
        }
    }
}
