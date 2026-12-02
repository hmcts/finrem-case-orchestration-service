package uk.gov.hmcts.reform.finrem.caseorchestration.scheduler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import uk.gov.hmcts.reform.ccd.client.model.CaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CcdService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.SystemUserService;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.csv.CaseReferenceCsvLoader;

import java.time.LocalDate;
import java.util.Objects;

@Component
@Slf4j
public class UpdateIssueDateTask extends EncryptedCsvFileProcessingTask {

    private static final String TASK_NAME = "UpdateIssueDateTask";
    private static final String SUMMARY = "DFR-5867 Update issue date";

    private static final LocalDate NEW_ISSUE_DATE = LocalDate.of(2026, 8, 10);

    private static final String ISSUE_DATE_FIELD = "divorcePetitionIssuedDate";

    @Value("${cron.updateIssueDate.task.enabled:false}")
    private boolean taskEnabled;
    @Value("${cron.updateIssueDate.caseTypeId:FinancialRemedyContested}")
    private String caseTypeId;
    @Value("${cron.updateIssueDate.caseListFileName:updateIssueDate-encrypted.csv}")
    private String csvFile;

    public UpdateIssueDateTask(CaseReferenceCsvLoader csvLoader, CcdService ccdService,
                               SystemUserService systemUserService,
                               FinremCaseDetailsMapper finremCaseDetailsMapper) {
        super(csvLoader, ccdService, systemUserService, finremCaseDetailsMapper);
    }

    @Override
    protected boolean isUpdatedRequired(CaseDetails caseDetails) {
        Object currentIssueDate = caseDetails.getData().get(ISSUE_DATE_FIELD);

        if (Objects.equals(NEW_ISSUE_DATE.toString(), currentIssueDate)) {
            log.info("Case ID: {} - Issue date is already {}, skipping.", caseDetails.getId(), NEW_ISSUE_DATE);
            return false;
        }
        return true;
    }

    @Override
    protected void executeTask(FinremCaseDetails finremCaseDetails) {
        FinremCaseData caseData = finremCaseDetails.getData();

        caseData.setDivorcePetitionIssuedDate(NEW_ISSUE_DATE);

        log.info("Case ID: {} - Issue date changed to {}.",
            finremCaseDetails.getId(), NEW_ISSUE_DATE);
    }

    @Override
    protected String getDescription(FinremCaseDetails finremCaseDetails) {
        return String.format("Issue date set to %s", NEW_ISSUE_DATE);
    }

    @Override
    protected String getCaseListFileName() {
        return csvFile;
    }

    @Override
    protected String getTaskName() {
        return TASK_NAME;
    }

    @Override
    protected boolean isTaskEnabled() {
        return taskEnabled;
    }

    @Override
    protected CaseType getCaseType() {
        return CaseType.forValue(caseTypeId);
    }

    @Override
    protected String getSummary() {
        return SUMMARY;
    }
}
