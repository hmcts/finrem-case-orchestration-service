package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder;

import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.GeneralOrderWrapper;

import static uk.gov.hmcts.reform.finrem.caseorchestration.TestSetUpUtils.caseDocument;

public abstract class AboutToSubmitHandlerTestUtils {

    public static GeneralOrderWrapper generalOrderWrapperWithLatestDocumentOnly() {
        return GeneralOrderWrapper.builder()
            .generalOrderLatestDocument(caseDocument("latest.pdf", "latest.pdf"))
            .build();
    }

    public static GeneralOrderWrapper generalOrderWrapperWithSamePreviewAndLatestDocument() {
        return GeneralOrderWrapper.builder()
            .generalOrderPreviewDocument(caseDocument("latest.pdf", "latest.pdf"))
            .generalOrderLatestDocument(caseDocument("latest.pdf", "latest.pdf"))
            .build();
    }

    public static GeneralOrderWrapper generalOrderWrapperWithDifferentPreviewAndLatestDocuments() {
        return GeneralOrderWrapper.builder()
            .generalOrderPreviewDocument(caseDocument("new-generated.pdf", "new-generated.pdf"))
            .generalOrderLatestDocument(caseDocument("latest.pdf", "latest.pdf"))
            .build();
    }
}
