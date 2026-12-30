package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.managelipaccess;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.ManageLipAccessCorresponder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.notNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID_IN_LONG;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class ManageRespondentLipAccessAboutToSubmitHandlerTest {

    @Mock
    private FinremCaseDetailsMapper finremCaseDetailsMapper;

    @Mock
    private ManageLipAccessCorresponder manageLipAccessCorresponder;

    @Mock
    private CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService;

    @InjectMocks
    private ManageRespondentLipAccessAboutToSubmitHandler handler;

    @Test
    void shouldHandleAboutToSubmitForContestedManageRespondentLipAccess() {
        assertCanHandle(
            handler,
            CallbackType.ABOUT_TO_SUBMIT,
            CaseType.CONTESTED,
            EventType.MANAGE_RESPONDENT_LIP_ACCESS
        );
    }

    @Test
    void shouldGenerateRespondentAccessCodeAndCreatePendingNotificationAudit() {
        FinremCaseData caseData = FinremCaseData.builder().build();
        caseData.getContactDetailsWrapper().setRespondentEmail("respondent@example.com");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_RESPONDENT_LIP_ACCESS,
            caseData
        );

        SendCorrespondenceEvent event = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .build();

        when(manageLipAccessCorresponder.buildCorrespondenceEvents(
            eq(callbackRequest),
            eq(AUTH_TOKEN),
            eq(PaperNotificationRecipient.RESPONDENT),
            notNull())
        ).thenReturn(List.of(event));

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getErrors()).isNullOrEmpty();
        assertThat(response.getData().getRespondentAccessCodes()).hasSize(1);

        verify(manageLipAccessCorresponder).buildCorrespondenceEvents(
            eq(callbackRequest),
            eq(AUTH_TOKEN),
            eq(PaperNotificationRecipient.RESPONDENT),
            notNull()
        );

        verify(correspondenceEventAuditOrchestrationService).createPendingAudits(
            List.of(event),
            EventType.MANAGE_RESPONDENT_LIP_ACCESS
        );
    }

    @Test
    void shouldReturnErrorWhenRespondentEmailIsMissing() {
        FinremCaseData caseData = FinremCaseData.builder().build();
        caseData.getContactDetailsWrapper().setRespondentEmail(" ");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_RESPONDENT_LIP_ACCESS,
            caseData
        );

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getErrors())
            .containsExactly("No email address is recorded on the case for the citizen. Update the email address and try again.");
        verifyNoInteractions(manageLipAccessCorresponder, correspondenceEventAuditOrchestrationService);
    }
}

