package uk.gov.hmcts.reform.finrem.caseorchestration.scheduler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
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
import uk.gov.hmcts.reform.finrem.caseorchestration.service.caselocation.CaseManagementLocationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.csv.CaseReference;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.csv.CaseReferenceCsvLoader;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
    private CaseManagementLocationService caseManagementLocationService;

    @InjectMocks
    private UpdateCaseManagementLocationTask task;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void testLoadCaseReferencesFromFile() {
        task = new UpdateCaseManagementLocationTask(caseReferenceCsvLoader, ccdService,
            systemUserService, finremCaseDetailsMapper, caseManagementLocationService);
        task.setSecret("DUMMY_SECRET");
        task.setCsvFile("caserefs-test-encrypted.csv");
        List<CaseReference> caseReferences = task.getCaseReferences();

        assertNotNull(caseReferences);
        assertEquals("1742295478386789", caseReferences.getFirst().getCaseReference());
    }

    @Test
    void testExecuteTaskWhenCaseHasEastLondonCourtAndLocationIsNull() {
        FinremCaseDetails finremCaseDetails = mock(FinremCaseDetails.class);
        FinremCaseData caseData = createCaseData(LondonCourt.EAST_LONDON_FAMILY_COURT);

        when(finremCaseDetails.getData()).thenReturn(caseData);
        when(caseManagementLocationService.getCaseLocation(caseData)).thenReturn(
            CaseLocation.builder().region("region").baseLocation("East London").build());

        task.executeTask(finremCaseDetails);

        assertNotNull(caseData.getCaseManagementLocation());
        verify(caseManagementLocationService, times(1)).getCaseLocation(any());
    }

    @Test
    void testExecuteTaskWhenCaseHasOtherCourtAndLocationIsNull() {
        FinremCaseDetails finremCaseDetails = mock(FinremCaseDetails.class);
        FinremCaseData caseData = createCaseDataWithNoCourtSelection(Region.LONDON);

        when(finremCaseDetails.getData()).thenReturn(caseData);

        task.executeTask(finremCaseDetails);

        verify(caseManagementLocationService, never()).getCaseLocation(any());
    }

    @Test
    void testExecuteTaskWhenCaseHasEastLondonAndLocationIsNotNull() {
        FinremCaseDetails finremCaseDetails = mock(FinremCaseDetails.class);
        FinremCaseData caseData = createCaseData(LondonCourt.EAST_LONDON_FAMILY_COURT);
        caseData.setCaseManagementLocation(CaseLocation.builder().region("region").baseLocation("East London").build());

        when(finremCaseDetails.getData()).thenReturn(caseData);

        task.executeTask(finremCaseDetails);

        verify(caseManagementLocationService, never()).getCaseLocation(any());
    }

    @Test
    void testExecuteTaskWhenCaseHasOtherCourtAndLocationIsNotNull() {
        FinremCaseDetails finremCaseDetails = mock(FinremCaseDetails.class);
        FinremCaseData caseData = createCaseDataWithNoCourtSelection(Region.LONDON);
        caseData.setCaseManagementLocation(CaseLocation.builder().region("region").baseLocation("Other Court").build());

        when(finremCaseDetails.getData()).thenReturn(caseData);

        task.executeTask(finremCaseDetails);

        verify(caseManagementLocationService, never()).getCaseLocation(any());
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
