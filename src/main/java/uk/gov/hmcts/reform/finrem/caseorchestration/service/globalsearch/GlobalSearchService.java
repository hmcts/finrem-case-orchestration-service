package uk.gov.hmcts.reform.finrem.caseorchestration.service.globalsearch;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.CourtRefData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseLocation;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.DynamicList;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.DynamicListElement;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.FeatureToggleService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.caselocation.CourtReferenceDataService;

import java.util.List;

/**
 * Service responsible for populating global search related fields on case data.
 * It checks the feature toggle before mutating the provided case data map.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GlobalSearchService {

    private static final String FINANCIAL_REMEDY = "Financial Remedy";
    private static final String FR_CONSENTED = "FR Consented";
    private final FeatureToggleService featureToggleService;
    private final CourtReferenceDataService courtReferenceDataService;
    private final DynamicListElement element = DynamicListElement.builder().code(FR_CONSENTED).label(FR_CONSENTED).build();

    /**
     * Sets the fields required for global search on the provided case data map.
     * If the global search feature is disabled, this method does nothing.
     *
     * @param finremCaseData -  the case data map to update
     */
    public void setGlobalSearchData(FinremCaseData finremCaseData) {
        if (featureToggleService.isGlobalSearchEnabled() && finremCaseData != null && finremCaseData.isConsentedApplication()) {
            log.info("setGlobalSearchData::Received request to set global search fields "
                + "for {} case type with CCD ID: {}", finremCaseData.getCcdCaseType(), finremCaseData.getCcdCaseId());
            finremCaseData.getGlobalSearchWrapper()
                .setCaseManagementCategory(DynamicList.builder().value(element).listItems(List.of(element)).build());
            finremCaseData.getGlobalSearchWrapper().setCaseNameHmctsInternal(getCaseNameHmctsInternal(finremCaseData));
            CourtRefData courtRefData = courtReferenceDataService.getCourtRefData(finremCaseData);
            if (courtRefData != null) {
                CaseLocation caseLocation = CaseLocation.builder().baseLocation(courtRefData.getEpimmsId())
                    .region(courtRefData.getRegionId()).build();
                finremCaseData.getGlobalSearchWrapper().setCaseManagementLocation(caseLocation);
                finremCaseData.getGlobalSearchWrapper().setBaseLocationName(courtRefData.getCourtName());
            }
            log.info("setGlobalSearchData::global search fields are set for {} case type with CCD ID: {}",
                finremCaseData.getCcdCaseType(), finremCaseData.getCcdCaseId());
        }
    }

    private String getCaseNameHmctsInternal(FinremCaseData finremCaseData) {
        if (finremCaseData.getContactDetailsWrapper() != null
            && StringUtils.isNotBlank(finremCaseData.getApplicantLastName())
            && StringUtils.isNotBlank(finremCaseData.getContactDetailsWrapper().getAppRespondentLName())) {
            return String.format("%s vs %s",
                finremCaseData.getApplicantLastName(), finremCaseData.getContactDetailsWrapper().getAppRespondentLName());
        }
        return FINANCIAL_REMEDY;
    }
}
