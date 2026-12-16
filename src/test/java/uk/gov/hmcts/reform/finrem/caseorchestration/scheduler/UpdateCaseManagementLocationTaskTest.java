package uk.gov.hmcts.reform.finrem.caseorchestration.scheduler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import uk.gov.hmcts.reform.ccd.client.model.CaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.CourtRefData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseLocation;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.Court;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.LondonCourt;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.Region;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.RegionLondonFrc;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.managehearings.WorkingHearing;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.AllocatedRegionWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.DefaultCourtListWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.ManageHearingsWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.RegionWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CcdService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.SystemUserService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.caselocation.CourtReferenceDataService;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.csv.CaseReferenceCsvLoader;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UpdateCaseManagementLocationTaskTest {

    @Mock
    private CcdService ccdService;

    @Mock
    private SystemUserService systemUserService;

    @Mock
    private FinremCaseDetailsMapper finremCaseDetailsMapper;

    @Mock
    private CaseReferenceCsvLoader caseReferenceCsvLoader;

    @Mock
    private CourtReferenceDataService courtReferenceDataService;

    @Mock
    private FinremCaseDetails finremCaseDetails;

    @Mock
    private CaseDetails caseDetails;

    @InjectMocks
    private UpdateCaseManagementLocationTask task;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(caseDetails.getData()).thenReturn(Map.of());
        when(finremCaseDetailsMapper.mapToFinremCaseDetails(caseDetails)).thenReturn(finremCaseDetails);
    }

    @Test
    void testExecuteTaskWhenCaseHasEastLondonCourtAndLocationIsNull() {
        FinremCaseData caseData = createCaseData(LondonCourt.EAST_LONDON_FAMILY_COURT);
        when(finremCaseDetails.getData()).thenReturn(caseData);
        when(courtReferenceDataService.getCourtRefData(caseData)).thenReturn(
            CourtRefData.builder().regionId("region").epimmsId("East London").courtName("East London Court").build());

        task.executeTask(finremCaseDetails);
        assertNotNull(caseData.getGlobalSearchWrapper().getCaseManagementLocation());
        assertEquals("East London", caseData.getGlobalSearchWrapper().getCaseManagementLocation().getBaseLocation());
        verify(courtReferenceDataService, times(1)).getCourtRefData(any());
    }

    @Test
    void testExecuteTaskWhenCaseHasEastLondonCourtAndLocationIsNotNull() {
        FinremCaseData caseData = createCaseData(LondonCourt.EAST_LONDON_FAMILY_COURT);
        when(finremCaseDetails.getData()).thenReturn(caseData);
        when(courtReferenceDataService.getCourtRefData(caseData)).thenReturn(
            CourtRefData.builder().regionId("region").epimmsId("East London").courtName("East London Court").build());

        task.executeTask(finremCaseDetails);

        verify(courtReferenceDataService, times(0)).getCourtRefData(any());
    }

    @Test
    void testExecuteTaskWhenCaseHasOtherLondonCourtAndLocationIsNull() {
        FinremCaseData caseData = createCaseDataWithNoCourtSelection(Region.LONDON);
        when(finremCaseDetails.getData()).thenReturn(caseData);
        assertFalse(task.isUpdatedRequired(caseDetails));
    }

    @Test
    void testExecuteTaskWhenCaseHasLiverpoolAndLocationIsNull() {
        FinremCaseData caseData = createCaseDataWithNoCourtSelection(Region.NORTHWEST);
        when(finremCaseDetails.getData()).thenReturn(caseData);
        assertFalse(task.isUpdatedRequired(caseDetails));
    }

    @Test
    void testExecuteTaskWhenCaseHasEastLondonAndLocationIsNotNull() {
        FinremCaseData caseData = createCaseData(LondonCourt.EAST_LONDON_FAMILY_COURT);
        caseData.getGlobalSearchWrapper().setCaseManagementLocation(CaseLocation.builder().region("region").baseLocation("East London").build());
        when(finremCaseDetails.getData()).thenReturn(caseData);
        assertFalse(task.isUpdatedRequired(caseDetails));
    }

    @Test
    void testExecuteTaskWhenCaseHasOtherLondonCourtAndLocationIsNotNull() {
        FinremCaseData caseData = createCaseDataWithNoCourtSelection(Region.LONDON);
        caseData.getGlobalSearchWrapper().setCaseManagementLocation(CaseLocation.builder().region("region").baseLocation("Other Court").build());
        when(finremCaseDetails.getData()).thenReturn(caseData);
        assertFalse(task.isUpdatedRequired(caseDetails));
    }

    @Test
    void testExecuteTaskWhenCaseHasOtherCourtAndLocationIsNotNull() {
        FinremCaseData caseData = createCaseDataWithNoCourtSelection(Region.NORTHWEST);
        caseData.getGlobalSearchWrapper().setCaseManagementLocation(CaseLocation.builder().region("region").baseLocation("Other Court").build());
        when(finremCaseDetails.getData()).thenReturn(caseData);
        assertFalse(task.isUpdatedRequired(caseDetails));
    }

    private FinremCaseData createCaseData(LondonCourt londonCourt) {
        Court court = Court.builder()
            .region(Region.LONDON)
            .londonList(RegionLondonFrc.LONDON_CONSENTED_COURT)
            .courtListWrapper(DefaultCourtListWrapper.builder()
                .londonCourtList(londonCourt)
                .build())
            .build();

        return buildCaseDataWithCourt(court);
    }

    private FinremCaseData createCaseDataWithNoCourtSelection(Region region) {
        Court court = Court.builder()
            .region(region)
            .build();

        return buildCaseDataWithCourt(court);
    }

    private FinremCaseData buildCaseDataWithCourt(Court court) {
        DefaultCourtListWrapper defaultCourtListWrapper = court.getDefaultCourtListWrapper();
        return FinremCaseData.builder()
            .ccdCaseId("1234")
            .regionWrapper(RegionWrapper.builder()
                .allocatedRegionWrapper(AllocatedRegionWrapper.builder()
                    .regionList(court.getRegion())
                    .londonFrcList(RegionLondonFrc.LONDON_CONSENTED_COURT)
                    .courtListWrapper(defaultCourtListWrapper)
                    .build())
                .build())
            .manageHearingsWrapper(ManageHearingsWrapper.builder()
                .workingHearing(WorkingHearing.builder()
                    .hearingCourtSelection(court)
                    .build())
                .build())
            .build();
    }
}
