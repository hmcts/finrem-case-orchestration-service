package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.managelipaccess;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.ManageLipAccessCorresponder;

import static org.assertj.core.api.Assertions.assertThat;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class ManageApplicantLipAccessAboutToSubmitHandlerTest {

    @Mock
    private FinremCaseDetailsMapper finremCaseDetailsMapper;

    @Mock
    private ManageLipAccessCorresponder manageLipAccessCorresponder;

    @Mock
    private CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService;

    @InjectMocks
    private ManageApplicantLipAccessAboutToSubmitHandler handler;

    @Test
    void testCanHandle() {
        assertCanHandle(
            handler,
            CallbackType.ABOUT_TO_SUBMIT,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS
        );
    }

    @Test
    void shouldUseApplicantRecipient() {
        assertThat(handler.paperNotificationRecipient())
            .isEqualTo(PaperNotificationRecipient.APPLICANT);
    }
}

