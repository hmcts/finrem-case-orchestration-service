package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder;

import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackHandler;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseDocument;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.GeneralOrderWrapper;

import java.util.List;
import java.util.Objects;

import static java.util.Objects.isNull;
import static java.util.Optional.ofNullable;

public abstract class CreateGeneralOrderAboutToSubmitHandler extends FinremCallbackHandler  {

    public CreateGeneralOrderAboutToSubmitHandler(FinremCaseDetailsMapper finremCaseDetailsMapper) {
        super(finremCaseDetailsMapper);
    }

    protected void ensureNewPreviewDocumentGenerated(FinremCallbackRequest callbackRequest, List<String> errors) {
        GeneralOrderWrapper generalOrderWrapper = callbackRequest.getFinremCaseData().getGeneralOrderWrapper();
        if (isNull(generalOrderWrapper.getGeneralOrderPreviewDocument())
            || Objects.equals(
                getDocumentIdentity(generalOrderWrapper.getGeneralOrderPreviewDocument()),
                getDocumentIdentity(generalOrderWrapper.getGeneralOrderLatestDocument()))) {
            errors.add("The new generated order is missing. Please cancel and restart the event. "
                + "This can happen if the browser was refreshed while previewing the order.");
        }
    }

    private String getDocumentIdentity(CaseDocument caseDocument) {
        return ofNullable(caseDocument).map(CaseDocument::getDocumentBinaryUrl).orElse("");
    }
}
