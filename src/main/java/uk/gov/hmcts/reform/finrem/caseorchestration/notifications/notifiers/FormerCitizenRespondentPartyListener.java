package uk.gov.hmcts.reform.finrem.caseorchestration.notifications.notifiers;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.service.EmailService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.BulkPrintService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.InternationalPostalService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.NotificationService;

@Component
public class FormerCitizenRespondentPartyListener extends EmailNotificationOnlyListener {

    public FormerCitizenRespondentPartyListener(BulkPrintService bulkPrintService,
                                                EmailService emailService,
                                                NotificationService notificationService,
                                                InternationalPostalService internationalPostalService) {
        super(bulkPrintService, emailService, notificationService, internationalPostalService);
    }

    @Override
    protected NotificationParty getNotificationPartyEnum() {
        return NotificationParty.FORMER_CITIZEN_RESPONDENT_ONLY;
    }

    @Override
    protected String getNotificationParty() {
        return "former citizen respondent";
    }

    @Override
    protected boolean shouldSendEmailNotification(SendCorrespondenceEvent event) {
        return event.getEmailNotificationRequest() != null
            && StringUtils.isNotBlank(event.getEmailNotificationRequest().getNotificationEmail());
    }
}
