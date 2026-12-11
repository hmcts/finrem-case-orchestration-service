package uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.managehearings;

import com.fasterxml.jackson.annotation.JsonValue;
import lombok.RequiredArgsConstructor;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.DynamicList;

@RequiredArgsConstructor
public enum HearingType {
    MPS("Maintenance Pending Suit (MPS)"),
    FDA("First Directions Appointment (FDA)"),
    ADJOURNED_FDA("Adjourned First Directions Appointment (FDA)"),
    FDR("Financial Dispute Resolution (FDR)"),
    ADJOURNED_FDR("Adjourned Financial Dispute Resolution (FDR)"),
    FH("Final Hearing (FH)"),
    DIR("Directions (DIR)"),
    MENTION("Mention"),
    PERMISSION_TO_APPEAL("Permission to Appeal"),
    APPEAL_HEARING("Appeal Hearing (Financial Remedy)"),
    APPLICATION_HEARING("Application Hearing"),
    RETRIAL_HEARING("Retrial Hearing"),
    PTR("Pre-Trial Review (PTR)"),
    PRELIMINARY_ISSUES("Preliminary Issues"),
    NON_COMPLIANCE("Non-Compliance"),
    JUDGEMENT("Judgement"),
    ON_PAPERS("On Papers");

    private final String id;

    @JsonValue
    public String getId() {
        return id;
    }

    public static HearingType getHearingType(DynamicList hearingTypeDynamicList) {
        return HearingType.valueOf(hearingTypeDynamicList.getValue().getCode());
    }
}
