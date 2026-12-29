package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder.consented;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder.AbstractCreateGeneralOrderAboutToStartHandler;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.IdamService;

import java.time.Clock;

import static uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType.ABOUT_TO_START;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.GENERAL_ORDER;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType.CONSENTED;

@Service("consentedCreateGeneralOrderAboutToStartHandler")
@Slf4j
public class CreateGeneralOrderAboutToStartHandler extends AbstractCreateGeneralOrderAboutToStartHandler {

    public CreateGeneralOrderAboutToStartHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                                                 IdamService idamService, Clock clock) {
        super(finremCaseDetailsMapper, idamService, clock);
    }

    @Override
    protected Logger getLogger() {
        return log;
    }

    @Override
    public boolean canHandle(CallbackType callbackType, CaseType caseType, EventType eventType) {
        return ABOUT_TO_START.equals(callbackType) && CONSENTED.equals(caseType) && GENERAL_ORDER.equals(eventType);
    }
}
