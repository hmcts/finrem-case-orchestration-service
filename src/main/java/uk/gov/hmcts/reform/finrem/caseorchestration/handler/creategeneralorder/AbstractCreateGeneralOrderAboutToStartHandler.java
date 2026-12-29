package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder;

import org.slf4j.Logger;
import uk.gov.hmcts.reform.finrem.caseorchestration.controllers.GenericAboutToStartOrSubmitCallbackResponse;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.CallbackHandlerLogger;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackHandler;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.GeneralOrderWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.IdamService;

import java.time.Clock;
import java.time.LocalDate;

public abstract class AbstractCreateGeneralOrderAboutToStartHandler extends FinremCallbackHandler {

    private final IdamService idamService;
    private final Clock clock;

    public AbstractCreateGeneralOrderAboutToStartHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                                                         IdamService idamService, Clock clock) {
        super(finremCaseDetailsMapper);
        this.idamService = idamService;
        this.clock = clock;
    }

    @Override
    public GenericAboutToStartOrSubmitCallbackResponse<FinremCaseData> handle(
        FinremCallbackRequest callbackRequest, String userAuthorisation) {
        getLogger().info(CallbackHandlerLogger.aboutToStart(callbackRequest));

        FinremCaseData caseData = callbackRequest.getFinremCaseData();
        GeneralOrderWrapper generalOrderWrapper = caseData.getGeneralOrderWrapper();
        initGeneralOrder(generalOrderWrapper, userAuthorisation);

        return response(caseData);
    }

    protected void initGeneralOrder(GeneralOrderWrapper generalOrderWrapper, String userAuthorisation) {
        generalOrderWrapper.setGeneralOrderCreatedBy(idamService.getIdamFullName(userAuthorisation));
        generalOrderWrapper.setGeneralOrderRecitals(null);
        generalOrderWrapper.setGeneralOrderJudgeType(null);
        generalOrderWrapper.setGeneralOrderJudgeName(idamService.getIdamSurname(userAuthorisation));
        generalOrderWrapper.setGeneralOrderDate(LocalDate.now(clock));
        generalOrderWrapper.setGeneralOrderBodyText(null);
        generalOrderWrapper.setGeneralOrderPreviewDocument(null);
        generalOrderWrapper.setGeneralOrderAddressTo(null);
    }

    protected abstract Logger getLogger();
}
