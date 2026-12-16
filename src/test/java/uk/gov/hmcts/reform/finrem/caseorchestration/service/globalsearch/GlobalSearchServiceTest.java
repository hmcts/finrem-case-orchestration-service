package uk.gov.hmcts.reform.finrem.caseorchestration.service.globalsearch;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.CourtRefData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.FeatureToggleService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.caselocation.CourtReferenceDataService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GlobalSearchServiceTest {

    @Mock
    private FeatureToggleService featureToggleService;

    @Mock
    private CourtReferenceDataService courtReferenceDataService;

    @InjectMocks
    private GlobalSearchService globalSearchService;

    @Test
    void shouldSetGlobalSearchFieldsForConsentedCaseWhenFeatureIsEnabled() {
        FinremCaseData caseData = createConsentedCaseData();
        CourtRefData courtRefData = CourtRefData.builder().regionId("6").epimmsId("438850").courtName("Court Name").build();

        when(featureToggleService.isGlobalSearchEnabled()).thenReturn(true);
        when(courtReferenceDataService.getCourtRefData(caseData)).thenReturn(courtRefData);

        globalSearchService.setGlobalSearchData(caseData);

        assertEquals("Jane vs Doe", caseData.getGlobalSearchWrapper().getCaseNameHmctsInternal());
        assertEquals("FR Consented", caseData.getGlobalSearchWrapper().getCaseManagementCategory().getValue().getCode());
        assertEquals(caseData.getGlobalSearchWrapper().getCaseManagementLocation().getRegion(), courtRefData.getRegionId());
        assertEquals(caseData.getGlobalSearchWrapper().getCaseManagementLocation().getBaseLocation(), courtRefData.getEpimmsId());
        assertEquals(caseData.getGlobalSearchWrapper().getBaseLocationName(), courtRefData.getCourtName());

        verify(courtReferenceDataService).getCourtRefData(caseData);
    }

    @Test
    void shouldNotSetGlobalSearchFieldsWhenFeatureIsDisabled() {
        FinremCaseData caseData = createConsentedCaseData();
        when(featureToggleService.isGlobalSearchEnabled()).thenReturn(false);

        globalSearchService.setGlobalSearchData(caseData);

        assertNull(caseData.getGlobalSearchWrapper().getCaseNameHmctsInternal());
        assertNull(caseData.getGlobalSearchWrapper().getCaseManagementCategory());
        assertNull(caseData.getGlobalSearchWrapper().getCaseManagementLocation());
        verifyNoInteractions(courtReferenceDataService);
    }

    @Test
    void shouldNotSetGlobalSearchFieldsForContestedCase() {
        FinremCaseData caseData = createConsentedCaseData().toBuilder()
            .ccdCaseType(CaseType.CONTESTED)
            .build();
        when(featureToggleService.isGlobalSearchEnabled()).thenReturn(true);

        globalSearchService.setGlobalSearchData(caseData);

        assertNull(caseData.getGlobalSearchWrapper().getCaseNameHmctsInternal());
        assertNull(caseData.getGlobalSearchWrapper().getCaseManagementCategory());
        assertNull(caseData.getGlobalSearchWrapper().getCaseManagementLocation());
        verifyNoInteractions(courtReferenceDataService);
    }

    @Test
    void shouldUseFinancialRemedyWhenEitherNameIsMissing() {
        FinremCaseData caseData = createConsentedCaseData();
        caseData.getContactDetailsWrapper().setAppRespondentLName(null);
        when(featureToggleService.isGlobalSearchEnabled()).thenReturn(true);
        when(courtReferenceDataService.getCourtRefData(caseData)).thenReturn(null);

        globalSearchService.setGlobalSearchData(caseData);

        assertEquals("Financial Remedy", caseData.getGlobalSearchWrapper().getCaseNameHmctsInternal());
        assertEquals("FR Consented", caseData.getGlobalSearchWrapper().getCaseManagementCategory().getValue().getCode());
        assertNull(caseData.getGlobalSearchWrapper().getCaseManagementLocation());
    }

    private FinremCaseData createConsentedCaseData() {
        FinremCaseData caseData = FinremCaseData.builder()
            .ccdCaseId("12345")
            .ccdCaseType(CaseType.CONSENTED)
            .build();
        caseData.getContactDetailsWrapper().setApplicantLname("Jane");
        caseData.getContactDetailsWrapper().setAppRespondentLName("Doe");
        return caseData;
    }
}
