package uk.gov.hmcts.reform.finrem.caseorchestration.model.notification;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder(toBuilder = true)
@JsonIgnoreProperties(ignoreUnknown = true)
public class NotificationRequest {
    @JsonProperty("caseReferenceNumber")
    private String caseReferenceNumber;
    @JsonProperty("solicitorReferenceNumber")
    private String solicitorReferenceNumber;
    @JsonProperty("divorceCaseNumber")
    private String divorceCaseNumber;
    @JsonProperty("name")
    private String name;
    @JsonProperty("notificationEmail")
    private String notificationEmail;
    @JsonProperty("updatedEmail")
    private String updatedEmail;
    @JsonProperty("selectedCourt")
    private String selectedCourt;
    @JsonProperty("caseType")
    private String caseType;
    @JsonProperty("generalEmailBody")
    private String generalEmailBody;
    @JsonProperty("phoneOpeningHours")
    private String phoneOpeningHours;
    @JsonProperty("caseOrderType")
    private String caseOrderType;
    @JsonProperty("camelCaseOrderType")
    private String camelCaseOrderType;
    @JsonProperty("generalApplicationRejectionReason")
    private String generalApplicationRejectionReason;
    @JsonProperty("applicantName")
    private String applicantName;
    @JsonProperty("respondentName")
    private String respondentName;
    @JsonProperty("barristerReferenceNumber")
    private String barristerReferenceNumber;
    @JsonProperty("hearingType")
    private String hearingType;
    @JsonProperty("intervenerSolicitorReferenceNumber")
    private String intervenerSolicitorReferenceNumber;
    @JsonProperty("intervenerFullName")
    private String intervenerFullName;
    @JsonProperty("intervenerSolicitorFirm")
    private String intervenerSolicitorFirm;
    @JsonProperty("isNotDigital")
    private Boolean isNotDigital;
    @JsonProperty("hearingDate")
    private String hearingDate;
    @JsonProperty("judgeName")
    private String judgeName;
    @JsonProperty("oldestDraftOrderDate")
    private String oldestDraftOrderDate;
    @JsonProperty("judgeFeedback")
    private String judgeFeedback;
    @JsonProperty("documentName")
    private String documentName;
    private String contactCourtName;
    private String contactCourtEmail;
    private String emailReplyToId;
    private String vacatedHearingDateTime;
    private String vacatedHearingType;
    private String dateOfIssue;
    private String timeOfSubmission;
    private String accessCode;
    private List<byte[]> documentContentsList;
    private Boolean hasDivorceAccount;
}
