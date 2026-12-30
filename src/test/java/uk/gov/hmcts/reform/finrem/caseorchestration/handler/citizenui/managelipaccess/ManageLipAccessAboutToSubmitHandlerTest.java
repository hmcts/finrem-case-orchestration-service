package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.managelipaccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.AccessCodeCollection;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.AccessCodeEntry;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.YesOrNo;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers.SendCorrespondenceEvent;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CorrespondenceEventAuditOrchestrationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.ManageLipAccessCorresponder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID_IN_LONG;

@ExtendWith(MockitoExtension.class)
class ManageLipAccessAboutToSubmitHandlerTest {

    @Mock
    private FinremCaseDetailsMapper finremCaseDetailsMapper;

    @Mock
    private ManageLipAccessCorresponder manageLipAccessCorresponder;

    @Mock
    private CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService;

    private TestHandler handler;

    @BeforeEach
    void setUp() {
        handler = new TestHandler(
            finremCaseDetailsMapper,
            manageLipAccessCorresponder,
            correspondenceEventAuditOrchestrationService
        );
    }

    @Test
    void shouldGenerateNewAccessCodeAndCreatePendingNotificationAudits() {
        FinremCaseData caseData = FinremCaseData.builder().build();
        caseData.getContactDetailsWrapper().setApplicantEmail("citizen@example.com");
        caseData.setApplicantAccessCodes(List.of(
            AccessCodeCollection.builder()
                .value(AccessCodeEntry.builder()
                    .accessCode("OLDCODE1")
                    .isValid(YesOrNo.YES)
                    .build())
                .build()
        ));

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            caseData
        );

        List<SendCorrespondenceEvent> events = List.of(
            SendCorrespondenceEvent.builder().caseDetails(callbackRequest.getCaseDetails()).build(),
            SendCorrespondenceEvent.builder().build()
        );

        when(manageLipAccessCorresponder.buildCorrespondenceEvents(
            eq(callbackRequest),
            eq(AUTH_TOKEN),
            eq(PaperNotificationRecipient.APPLICANT),
            anyString())
        ).thenReturn(events);

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getErrors()).isNullOrEmpty();
        List<AccessCodeCollection> accessCodes = response.getData().getApplicantAccessCodes();
        assertThat(accessCodes).hasSize(2);
        assertThat(accessCodes.getFirst().getValue().getIsValid()).isEqualTo(YesOrNo.NO);

        AccessCodeEntry newestEntry = accessCodes.getLast().getValue();
        assertThat(newestEntry.getIsValid()).isEqualTo(YesOrNo.YES);
        assertThat(newestEntry.getAccessCode()).hasSize(8);

        ArgumentCaptor<String> accessCodeCaptor = ArgumentCaptor.forClass(String.class);
        verify(manageLipAccessCorresponder).buildCorrespondenceEvents(
            eq(callbackRequest),
            eq(AUTH_TOKEN),
            eq(PaperNotificationRecipient.APPLICANT),
            accessCodeCaptor.capture()
        );
        assertThat(accessCodeCaptor.getValue()).isEqualTo(newestEntry.getAccessCode());

        verify(correspondenceEventAuditOrchestrationService).createPendingAudits(
            events,
            EventType.MANAGE_APPLICANT_LIP_ACCESS
        );
    }

    @Test
    void shouldReturnErrorWhenRecipientEmailIsMissing() {
        FinremCaseData caseData = FinremCaseData.builder().build();
        caseData.getContactDetailsWrapper().setApplicantEmail(" ");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            EventType.MANAGE_APPLICANT_LIP_ACCESS,
            caseData
        );

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getErrors())
            .containsExactly(
                "No email address is recorded on the case for the citizen. Update the email address and try again."
            );
        verifyNoInteractions(manageLipAccessCorresponder, correspondenceEventAuditOrchestrationService);
    }

    private static final class TestHandler extends ManageLipAccessAboutToSubmitHandler {

        private TestHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                            ManageLipAccessCorresponder manageLipAccessCorresponder,
                            CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService) {
            super(finremCaseDetailsMapper, manageLipAccessCorresponder, correspondenceEventAuditOrchestrationService);
        }

        @Override
        protected EventType handledEventType() {
            return EventType.MANAGE_APPLICANT_LIP_ACCESS;
        }

        @Override
        protected String getRecipientEmail(FinremCaseData caseData) {
            return caseData.getContactDetailsWrapper().getApplicantEmail();
        }

        @Override
        protected PaperNotificationRecipient paperNotificationRecipient() {
            return PaperNotificationRecipient.APPLICANT;
        }
    }
}
