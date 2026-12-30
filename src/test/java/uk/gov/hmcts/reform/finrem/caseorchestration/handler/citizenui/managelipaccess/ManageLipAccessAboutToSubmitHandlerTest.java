package uk.gov.hmcts.reform.finrem.caseorchestration.handler.citizenui.managelipaccess;

import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

import java.time.LocalDateTime;
import java.time.ZoneOffset;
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

    @ParameterizedTest
    @CsvSource({
        "APPLICANT, MANAGE_APPLICANT_LIP_ACCESS",
        "RESPONDENT, MANAGE_RESPONDENT_LIP_ACCESS"
    })
    void shouldGenerateNewAccessCodeAndCreatePendingNotificationAudit(
        PaperNotificationRecipient recipient,
        EventType eventType
    ) {
        TestHandler handler = createHandler(recipient, eventType);

        FinremCaseData caseData = FinremCaseData.builder().build();
        setRecipientEmail(caseData, recipient, "citizen@example.com");
        setRecipientAccessCodes(
            caseData,
            recipient,
            List.of(AccessCodeCollection.builder()
                .value(AccessCodeEntry.builder()
                    .accessCode("OLDCODE1")
                    .isValid(YesOrNo.YES)
                    .createdAt(LocalDateTime.now(ZoneOffset.UTC).minusDays(1))
                    .build())
                .build())
        );

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            eventType,
            caseData
        );

        SendCorrespondenceEvent event = SendCorrespondenceEvent.builder()
            .caseDetails(callbackRequest.getCaseDetails())
            .build();

        when(manageLipAccessCorresponder.buildCorrespondenceEvents(
            eq(callbackRequest),
            eq(AUTH_TOKEN),
            eq(recipient),
            anyString())
        ).thenReturn(List.of(event));

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getErrors()).isNullOrEmpty();
        List<AccessCodeCollection> recipientAccessCodes = getRecipientAccessCodes(response.getData(), recipient);
        assertThat(recipientAccessCodes).hasSize(2);
        assertThat(recipientAccessCodes.getFirst().getValue().getIsValid()).isEqualTo(YesOrNo.NO);

        AccessCodeEntry newestEntry = recipientAccessCodes.getLast().getValue();
        assertThat(newestEntry.getIsValid()).isEqualTo(YesOrNo.YES);
        assertThat(newestEntry.getAccessCode()).hasSize(8);

        ArgumentCaptor<String> accessCodeCaptor = ArgumentCaptor.forClass(String.class);

        verify(manageLipAccessCorresponder).buildCorrespondenceEvents(
            eq(callbackRequest),
            eq(AUTH_TOKEN),
            eq(recipient),
            accessCodeCaptor.capture()
        );

        assertThat(accessCodeCaptor.getValue()).isEqualTo(newestEntry.getAccessCode());

        verify(correspondenceEventAuditOrchestrationService).createPendingAudits(
            List.of(event),
            eventType
        );
    }

    @ParameterizedTest
    @CsvSource({
        "APPLICANT, MANAGE_APPLICANT_LIP_ACCESS",
        "RESPONDENT, MANAGE_RESPONDENT_LIP_ACCESS"
    })
    void shouldCreatePendingAuditsForAllCorrespondenceEventsReturnedByCorresponder(
        PaperNotificationRecipient recipient,
        EventType eventType
    ) {
        TestHandler handler = createHandler(recipient, eventType);

        FinremCaseData beforeData = FinremCaseData.builder().build();
        setRecipientEmail(beforeData, recipient, "old-citizen@example.com");

        FinremCaseData caseData = FinremCaseData.builder().build();
        setRecipientEmail(caseData, recipient, "new-citizen@example.com");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            eventType,
            caseData,
            beforeData
        );

        SendCorrespondenceEvent inviteEvent = SendCorrespondenceEvent.builder().build();
        SendCorrespondenceEvent oldEmailEvent = SendCorrespondenceEvent.builder().build();

        when(manageLipAccessCorresponder.buildCorrespondenceEvents(
            eq(callbackRequest),
            eq(AUTH_TOKEN),
            eq(recipient),
            anyString())
        ).thenReturn(List.of(oldEmailEvent, inviteEvent));

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getErrors()).isNullOrEmpty();

        verify(correspondenceEventAuditOrchestrationService).createPendingAudits(
            List.of(oldEmailEvent, inviteEvent),
            eventType
        );
    }

    @ParameterizedTest
    @CsvSource({
        "APPLICANT, MANAGE_APPLICANT_LIP_ACCESS",
        "RESPONDENT, MANAGE_RESPONDENT_LIP_ACCESS"
    })
    void shouldReturnErrorWhenRecipientEmailIsMissing(
        PaperNotificationRecipient recipient,
        EventType eventType
    ) {
        TestHandler handler = createHandler(recipient, eventType);

        FinremCaseData caseData = FinremCaseData.builder().build();
        setRecipientEmail(caseData, recipient, " ");

        var callbackRequest = FinremCallbackRequestFactory.from(
            CASE_ID_IN_LONG,
            CaseType.CONTESTED,
            eventType,
            caseData
        );

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        assertThat(response.getErrors())
            .containsExactly(
                "No email address is recorded on the case for the citizen. Update the email address and try again."
            );
        verifyNoInteractions(manageLipAccessCorresponder, correspondenceEventAuditOrchestrationService);
    }

    private TestHandler createHandler(PaperNotificationRecipient recipient, EventType eventType) {
        return new TestHandler(
            finremCaseDetailsMapper,
            manageLipAccessCorresponder,
            correspondenceEventAuditOrchestrationService,
            recipient,
            eventType
        );
    }

    private static void setRecipientEmail(FinremCaseData caseData,
                                          PaperNotificationRecipient recipient,
                                          String email) {
        switch (recipient) {
            case APPLICANT -> caseData.getContactDetailsWrapper().setApplicantEmail(email);
            case RESPONDENT -> caseData.getContactDetailsWrapper().setRespondentEmail(email);
            default -> throw new IllegalArgumentException("Unsupported recipient: " + recipient);
        }
    }

    private static void setRecipientAccessCodes(FinremCaseData caseData,
                                                PaperNotificationRecipient recipient,
                                                List<AccessCodeCollection> accessCodes) {
        switch (recipient) {
            case APPLICANT -> caseData.setApplicantAccessCodes(accessCodes);
            case RESPONDENT -> caseData.setRespondentAccessCodes(accessCodes);
            default -> throw new IllegalArgumentException("Unsupported recipient: " + recipient);
        }
    }

    private static List<AccessCodeCollection> getRecipientAccessCodes(FinremCaseData caseData,
                                                                      PaperNotificationRecipient recipient) {
        return switch (recipient) {
            case APPLICANT -> caseData.getApplicantAccessCodes();
            case RESPONDENT -> caseData.getRespondentAccessCodes();
            default -> throw new IllegalArgumentException("Unsupported recipient: " + recipient);
        };
    }

    private static final class TestHandler extends ManageLipAccessAboutToSubmitHandler {

        private final PaperNotificationRecipient recipient;
        private final EventType eventType;

        private TestHandler(FinremCaseDetailsMapper finremCaseDetailsMapper,
                            ManageLipAccessCorresponder manageLipAccessCorresponder,
                            CorrespondenceEventAuditOrchestrationService correspondenceEventAuditOrchestrationService,
                            PaperNotificationRecipient recipient,
                            EventType eventType) {
            super(finremCaseDetailsMapper, manageLipAccessCorresponder, correspondenceEventAuditOrchestrationService);
            this.recipient = recipient;
            this.eventType = eventType;
        }

        @Override
        protected EventType handledEventType() {
            return eventType;
        }

        @Override
        protected String getRecipientEmail(FinremCaseData caseData) {
            return switch (recipient) {
                case APPLICANT -> caseData.getContactDetailsWrapper().getApplicantEmail();
                case RESPONDENT -> caseData.getContactDetailsWrapper().getRespondentEmail();
                default -> throw new IllegalArgumentException("Unsupported recipient: " + recipient);
            };
        }

        @Override
        protected PaperNotificationRecipient paperNotificationRecipient() {
            return recipient;
        }
    }
}
