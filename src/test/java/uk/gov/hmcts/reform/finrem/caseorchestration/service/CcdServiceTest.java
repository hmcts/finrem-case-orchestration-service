package uk.gov.hmcts.reform.finrem.caseorchestration.service;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import uk.gov.hmcts.reform.ccd.client.CaseEventsApi;
import uk.gov.hmcts.reform.ccd.client.CoreCaseDataApi;
import uk.gov.hmcts.reform.ccd.client.model.CaseDetails;
import uk.gov.hmcts.reform.ccd.client.model.SearchResult;
import uk.gov.hmcts.reform.ccd.client.model.StartEventResponse;
import uk.gov.hmcts.reform.finrem.caseorchestration.config.CaseFlagsConfiguration;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.wrapper.IdamToken;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType.CONTESTED;

@RunWith(MockitoJUnitRunner.class)
public class CcdServiceTest {

    public static final String AUTH_TOKEN = "tokien:)";
    public static final String SERVICE_AUTH = "serviceAuth:)";

    @Mock
    private CoreCaseDataApi coreCaseDataApi;
    @Mock
    private CaseEventsApi caseEventsApi;
    @Mock
    private IdamAuthService idamAuthService;
    @Mock
    private CaseFlagsConfiguration caseFlagsConfiguration;
    @InjectMocks
    private CcdService ccdService;

    @Test
    public void givenCallback_WhenExecuteEvent_ThenCcdApiCalled() {
        when(coreCaseDataApi.startEventForCaseWorker(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(StartEventResponse.builder().caseDetails(buildCaseDetails()).build());
        when(idamAuthService.getIdamToken(AUTH_TOKEN)).thenReturn(IdamToken.builder().build());
        FinremCaseDetails caseDetails = buildCallbackRequest().getCaseDetails();
        ccdService.executeCcdEventOnCase(AUTH_TOKEN, caseDetails.getId().toString(),
            caseDetails.getCaseType().getCcdType(), EventType.CLOSE.getCcdType());

        verify(coreCaseDataApi).startEventForCaseWorker(any(), any(), any(), any(), any(), any(), any());
        verify(coreCaseDataApi).submitEventForCaseWorker(any(), any(), any(), any(), any(), any(), anyBoolean(), any());
    }

    @Test
    public void givenCallback_WhenExecuteGetEvents_ThenCcdApiCalled() {
        when(caseEventsApi.findEventDetailsForCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(any());
        when(idamAuthService.getIdamToken(AUTH_TOKEN)).thenReturn(IdamToken.builder().build());

        ccdService.getCcdEventDetailsOnCase(AUTH_TOKEN, buildCaseDetails(), EventType.CLOSE.getCcdType());

        verify(caseEventsApi).findEventDetailsForCase(any(), any(), any(), any(), any(), any());
    }

    @Test
    public void givenFinremCaseData_WhenExecuteGetEvents_ThenCcdApiCalled() {
        FinremCaseDetails finremCaseDetails = FinremCaseDetails.builder().id(123L).caseType(CONTESTED)
            .data(new FinremCaseData()).build();

        when(caseEventsApi.findEventDetailsForCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(any());
        when(idamAuthService.getIdamToken(AUTH_TOKEN)).thenReturn(IdamToken.builder().build());

        ccdService.getCcdEventDetailsOnCase(AUTH_TOKEN, finremCaseDetails);

        verify(caseEventsApi).findEventDetailsForCase(any(), any(), any(), any(), any(), any());
    }

    @Test
    public void shouldReturnCaseDetailsByCaseId() {
        CaseDetails caseDetails = buildCaseDetails();
        when(coreCaseDataApi.searchCases(any(), any(), any(), any())).thenReturn(SearchResult.builder()
            .cases(List.of(caseDetails)).build());
        when(idamAuthService.getIdamToken(AUTH_TOKEN)).thenReturn(IdamToken.builder().build());

        ccdService.getCaseByCaseId("123", CaseType.CONTESTED, AUTH_TOKEN);

        verify(coreCaseDataApi).searchCases(any(), any(), any(), any());
    }

    @Test
    public void shouldAddAddSupplementaryDataForCaseId() {
        String hmctsId = "ABA5";

        when(caseFlagsConfiguration.getHmctsId()).thenReturn(hmctsId);
        when(idamAuthService.getIdamToken(AUTH_TOKEN)).thenReturn(IdamToken.builder().build());
        when(idamAuthService.getIdamToken(AUTH_TOKEN)).thenReturn(IdamToken.builder()
            .serviceAuthorization(SERVICE_AUTH).idamOauth2Token(AUTH_TOKEN)
            .build());
        ccdService.submitSupplementaryDataToCcd(AUTH_TOKEN, "123");
        verify(coreCaseDataApi).submitSupplementaryData(anyString(), anyString(), anyString(),any());
    }

    @Test
    public void shouldReturnTrueWhenContestedCaseExistsWithReference() {
        String contestedCaseReference = "1234123412341234";
        when(idamAuthService.getIdamToken(AUTH_TOKEN)).thenReturn(IdamToken.builder().build());
        when(coreCaseDataApi.searchCases(any(), any(), eq(CONTESTED.getCcdType()), any())).thenReturn(SearchResult.builder()
            .total(1)
            .build());

        boolean result = ccdService.contestedCaseExistsWithReference(contestedCaseReference, AUTH_TOKEN);

        assertThat(result, is(true));
        ArgumentCaptor<String> queryCaptor = ArgumentCaptor.forClass(String.class);
        verify(coreCaseDataApi).searchCases(any(), any(), eq(CONTESTED.getCcdType()), queryCaptor.capture());
        assertThat(queryCaptor.getValue(), containsString("\"reference\""));
        assertThat(queryCaptor.getValue(), not(containsString("data.divorceCaseNumber")));
    }

    private CaseDetails buildCaseDetails() {
        Map<String, Object> caseData = new HashMap<>();
        return CaseDetails.builder().id(123L).data(caseData).build();
    }

    private FinremCallbackRequest buildCallbackRequest() {
        return FinremCallbackRequest
            .builder()
            .eventType(EventType.SEND_ORDER)
            .caseDetailsBefore(FinremCaseDetails.builder().id(123L).caseType(CONTESTED)
                .data(new FinremCaseData()).build())
            .caseDetails(FinremCaseDetails.builder().id(123L).caseType(CONTESTED)
                .data(new FinremCaseData()).build())
            .build();
    }
}
