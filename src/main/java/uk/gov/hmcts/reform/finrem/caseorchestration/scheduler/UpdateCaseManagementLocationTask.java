package uk.gov.hmcts.reform.finrem.caseorchestration.scheduler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.LondonCourt;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CcdService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.SystemUserService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.caselocation.CaseManagementLocationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.utils.csv.CaseReferenceCsvLoader;

import java.util.Optional;

import static java.util.Objects.isNull;

/**
 *  Cron task to update case management location for cases which has East London location.
 */
@Component
@Slf4j
public class UpdateCaseManagementLocationTask extends EncryptedCsvFileProcessingTask {


    private static final String TASK_NAME = "UpdateCaseManagementLocationTask";
    private static final String SUMMARY = "DFR-5955";
    @Value("${cron.updateCaseManagementLocation.task.enabled:false}")
    private boolean taskEnabled;
    @Value("${cron.updateCaseManagementLocation.caseTypeId:FinancialRemedyConsented}")
    private String caseTypeId;
    @Value("${cron.updateCaseManagementLocation.batchSize:100}")
    private int batchSize;
    @Value("${cron.updateCaseManagementLocation.caseListFileName:updateCaseManagementLocation-encrypted.csv}")
    private String csvFile;

    private final CaseManagementLocationService caseManagementLocationService;

    protected UpdateCaseManagementLocationTask(CaseReferenceCsvLoader csvLoader, CcdService ccdService,
                                               SystemUserService systemUserService,
                                               FinremCaseDetailsMapper finremCaseDetailsMapper,
                                               CaseManagementLocationService caseManagementLocationService) {
        super(csvLoader, ccdService, systemUserService, finremCaseDetailsMapper);
        this.caseManagementLocationService = caseManagementLocationService;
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

    @Override
    protected void executeTask(FinremCaseDetails finremCaseDetails) {
        FinremCaseData caseData = finremCaseDetails.getData();
        log.info("Case {} Running UpdateCaseManagementLocationTask for this case", finremCaseDetails.getId());

        if (isNull(caseData.getCaseManagementLocation())) {

            Optional<String> eastLondonCourtOptional = Optional.of(caseData)
                .map(FinremCaseData::getSelectedAllocatedCourt)
                .map(String::trim)
                .filter(value -> !value.isEmpty()
                    && value.equalsIgnoreCase(LondonCourt.EAST_LONDON_FAMILY_COURT.getId()));
            if (eastLondonCourtOptional.isPresent()) {
                // Update the case management location field to a valid email address
                log.info("Case {} - Updating case management location: {}",
                    finremCaseDetails.getId(), eastLondonCourtOptional.get());
                caseData.setCaseManagementLocation(caseManagementLocationService.getCaseLocation(caseData));
                log.info("Case {}  - Case management location updated successfully to {}",
                    finremCaseDetails.getId(), caseData.getCaseManagementLocation().getBaseLocation());
            }

        } else {
            log.info("Case {}  - Not updated - May be location is not null or state is CASE_ADDED",
                finremCaseDetails.getId());
        }
    }

    void setSecret(String secret) {
        this.secret = secret;
    }

    void setTaskEnabled(boolean taskEnabled) {
        this.taskEnabled = taskEnabled;
    }

    void setCaseTypeContested(String caseTypeId) {
        this.caseTypeId = caseTypeId;
    }

    public String getCsvFile() {
        return csvFile;
    }

    public void setCsvFile(String csvFile) {
        this.csvFile = csvFile;
    }
}
