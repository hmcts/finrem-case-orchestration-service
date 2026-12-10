package uk.gov.hmcts.reform.finrem.caseorchestration.handler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.FinremCallbackRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.Schedule1OrMatrimonialAndCpList;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.TypeOfApplication;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.ScheduleOneWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.OnlineFormDocumentService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.issueapplication.IssueApplicationService;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID_IN_LONG;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestSetUpUtils.caseDocument;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class IssueApplicationContestedAboutToSubmitHandlerTest {

    private final LocalDate fixedLocalDate = LocalDate.of(2026, 12, 10);

    @InjectMocks
    private IssueApplicationContestedAboutToSubmitHandler handler;
    @Mock
    private OnlineFormDocumentService service;
    @Mock
    private IssueApplicationService issueApplicationService;
    @Spy
    private Clock cLock = Clock.fixed(
        fixedLocalDate.atStartOfDay(ZoneId.of("Europe/London")).toInstant(),
        ZoneId.of("Europe/London")
    );

    @Test
    void testCanHandle() {
        assertCanHandle(handler, CallbackType.ABOUT_TO_SUBMIT, CaseType.CONTESTED, EventType.ISSUE_APPLICATION);
    }

    @Test
    void givenCase_whenIssueApplication_thenGenerateAppropriateCaseDocument_andGenerateCoverSheets_andSetDefaultIfValueIsMissing() {
        FinremCaseDetails caseDetails = FinremCaseDetails.builder()
            .id(CASE_ID_IN_LONG).data(FinremCaseData.builder().scheduleOneWrapper(ScheduleOneWrapper.builder().build()).build()).build();
        FinremCallbackRequest callbackRequest
            = FinremCallbackRequest.builder().eventType(EventType.ISSUE_APPLICATION).caseDetails(caseDetails).build();

        when(service.generateContestedMiniForm(AUTH_TOKEN, callbackRequest.getCaseDetails())).thenReturn(caseDocument());

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        FinremCaseData data = response.getData();

        assertEquals(CASE_ID, data.getDivorceCaseNumber());
        assertEquals(TypeOfApplication.MATRIMONIAL_CIVILPARTNERSHIP.getTypeOfApplication(),
            data.getScheduleOneWrapper().getTypeOfApplication().getValue());
        assertEquals(caseDocument(), data.getMiniFormA());

        verify(issueApplicationService).generateCoverSheets(callbackRequest.getCaseDetails(), AUTH_TOKEN);
        verifyNoMoreInteractions(issueApplicationService);
    }

    @Test
    void givenCase_whenIssueApplication_thenGenerateAppropriateCaseDocumentDoNotSetIfAlreadySetValue() {
        FinremCaseDetails caseDetails = FinremCaseDetails.builder()
            .id(CASE_ID_IN_LONG).data(FinremCaseData.builder().divorceCaseNumber("897901").scheduleOneWrapper(ScheduleOneWrapper.builder()
                .typeOfApplication(Schedule1OrMatrimonialAndCpList.SCHEDULE_1_CHILDREN_ACT_1989)
                .build()).build()).build();
        FinremCallbackRequest callbackRequest
            = FinremCallbackRequest.builder().eventType(EventType.ISSUE_APPLICATION).caseDetails(caseDetails).build();

        when(service.generateContestedMiniForm(AUTH_TOKEN, callbackRequest.getCaseDetails())).thenReturn(caseDocument());

        var response = handler.handle(callbackRequest, AUTH_TOKEN);
        FinremCaseData data = response.getData();

        assertEquals("897901", data.getDivorceCaseNumber());
        assertEquals(TypeOfApplication.SCHEDULE_ONE.getTypeOfApplication(),
            data.getScheduleOneWrapper().getTypeOfApplication().getValue());
        assertEquals(caseDocument(), data.getMiniFormA());
    }

    @Test
    void givenCase_whenIssueDateAbsent_thenPopulateIssueDate() {
        FinremCaseData finremCaseData = FinremCaseData.builder().build();
        FinremCallbackRequest request = FinremCallbackRequestFactory.from(CASE_ID_IN_LONG, finremCaseData);

        var response = handler.handle(request,AUTH_TOKEN);
        assertEquals(fixedLocalDate, response.getData().getIssueDate());
    }
}
