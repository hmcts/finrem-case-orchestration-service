package uk.gov.hmcts.reform.finrem.caseorchestration.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Value;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseLocation;

@Builder
@Value
@AllArgsConstructor
public class CourtEnhancedLocationData {
    CaseLocation caseLocation;
    String baseLocationName;
}
