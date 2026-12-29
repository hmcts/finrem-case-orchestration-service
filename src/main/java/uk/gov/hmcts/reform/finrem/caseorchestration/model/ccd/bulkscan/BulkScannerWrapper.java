package uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.bulkscan;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class BulkScannerWrapper {
    private List<BulkScanEnvelopeCollectionItem> bulkScanEnvelopes;
    private String bulkScanCaseReference;
}
