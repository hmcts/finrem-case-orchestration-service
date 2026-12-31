package uk.gov.hmcts.reform.finrem.caseorchestration.handler.creategeneralorder;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.provider.Arguments;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.handler.FinremCallbackRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseDocument;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.GeneralOrderAddressTo;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.JudgeType;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.IdamService;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.FinremDateUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.ccd.callback.CallbackType.ABOUT_TO_START;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.GENERAL_ORDER;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType.GENERAL_ORDER_CONSENT_IN_CONTESTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType.CONTESTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.test.Assertions.assertCanHandle;

@ExtendWith(MockitoExtension.class)
class CreateGeneralOrderContestedAboutToStartHandlerTest {
    @InjectMocks
    private CreateGeneralOrderContestedAboutToStartHandler handler;

    @Mock
    private IdamService idamService;

    @Spy
    private Clock clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);

    @Test
    void testCanHandle() {
        assertCanHandle(handler,
            Arguments.of(ABOUT_TO_START, CONTESTED, GENERAL_ORDER),
            Arguments.of(ABOUT_TO_START, CONTESTED, GENERAL_ORDER_CONSENT_IN_CONTESTED));
    }

    @Test
    void testHandle() {
        String judgeFullName = "Judge Daisy Nixon";
        String judgeSurname = "Nixon";
        when(idamService.getIdamFullName(AUTH_TOKEN)).thenReturn(judgeFullName);
        when(idamService.getIdamSurname(AUTH_TOKEN)).thenReturn(judgeSurname);
        FinremCallbackRequest callbackRequest = createRequest(createCaseData());

        var response = handler.handle(callbackRequest, AUTH_TOKEN);

        FinremCaseData caseData = response.getData();
        assertThat(caseData.getGeneralOrderWrapper().getGeneralOrderCreatedBy()).isEqualTo(judgeFullName);
        assertThat(caseData.getGeneralOrderWrapper().getGeneralOrderRecitals()).isNull();
        assertThat(caseData.getGeneralOrderWrapper().getGeneralOrderJudgeType()).isNull();
        assertThat(caseData.getGeneralOrderWrapper().getGeneralOrderJudgeName()).isEqualTo(judgeSurname);
        assertThat(FinremDateUtils.getDateFormatter().format(caseData.getGeneralOrderWrapper().getGeneralOrderDate()))
            .isEqualTo("1970-01-01");
        assertThat(caseData.getGeneralOrderWrapper().getGeneralOrderBodyText()).isNull();
        assertThat(caseData.getGeneralOrderWrapper().getGeneralOrderPreviewDocument()).isNull();
        assertThat(caseData.getGeneralOrderWrapper().getGeneralOrderAddressTo()).isNull();
    }

    private FinremCaseData createCaseData() {
        String testData = "Test data";
        FinremCaseData caseData = FinremCaseData.builder().build();
        caseData.getGeneralOrderWrapper().setGeneralOrderCreatedBy(testData);
        caseData.getGeneralOrderWrapper().setGeneralOrderRecitals(testData);
        caseData.getGeneralOrderWrapper().setGeneralOrderJudgeType(JudgeType.DEPUTY_DISTRICT_JUDGE);
        caseData.getGeneralOrderWrapper().setGeneralOrderJudgeName(testData);
        caseData.getGeneralOrderWrapper().setGeneralOrderDate(null);
        caseData.getGeneralOrderWrapper().setGeneralOrderBodyText(testData);
        caseData.getGeneralOrderWrapper().setGeneralOrderPreviewDocument(mock(CaseDocument.class));
        caseData.getGeneralOrderWrapper().setGeneralOrderAddressTo(mock(GeneralOrderAddressTo.class));

        return caseData;
    }

    private FinremCallbackRequest createRequest(FinremCaseData caseData) {
        return FinremCallbackRequest.builder()
            .caseDetails(FinremCaseDetails.builder()
                .caseType(CONTESTED)
                .data(caseData)
                .build())
            .build();
    }
}
