package uk.gov.hmcts.reform.finrem.caseorchestration.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.finrem.caseorchestration.config.DocumentConfiguration;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.letterdetails.bulkprint.BulkPrintCoverLetterDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseDocument;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.YesOrNo;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.BulkPrintCoversheetWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.intervener.IntervenerChangeDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.intervener.IntervenerType;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.citizenui.CitizenPinInPostService;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static java.util.Objects.nonNull;
import static uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient.APPLICANT;
import static uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.PaperNotificationRecipient.RESPONDENT;

@Service
@RequiredArgsConstructor
@Slf4j
public class GenerateCoverSheetService {

    private final GenericDocumentService genericDocumentService;
    private final DocumentConfiguration documentConfiguration;
    private final BulkPrintCoverLetterDetailsMapper bulkPrintCoverLetterDetailsMapper;
    private final FeatureToggleService featureToggleService;
    private final CitizenPinInPostService citizenPinInPostService;

    private record IntervenerCoverSheetMapping(
        DocumentHelper.PaperNotificationRecipient recipient,
        Supplier<CaseDocument> oldCoverSheetSupplier,
        Consumer<CaseDocument> setter
    ) {
    }

    public CaseDocument generateApplicantCoverSheet(FinremCaseDetails caseDetails, String authorisationToken) {
        logCoverSheetGeneration(APPLICANT, caseDetails.getCaseIdAsString());

        return generateCoverSheet(caseDetails, authorisationToken, APPLICANT);
    }

    /**
     * Generates an applicant's cover sheet, determines whether it should be public or confidential
     * based on the applicant's address visibility settings, and stores the generated cover sheet
     * accordingly in the case data.
     *
     * @param caseDetails        the {@link FinremCaseDetails} object containing the case information
     * @param authorisationToken the authorization token used to access and store the generated document
     */
    public void generateAndSetApplicantCoverSheet(FinremCaseDetails caseDetails, String authorisationToken) {

        FinremCaseData caseData = caseDetails.getData();
        if (CaseType.CONSENTED.equals(caseDetails.getCaseType())
            && caseData.isApplicantRepresentedByASolicitor()) {
            clearApplicantCoverSheets(caseData);
            return;
        }

        if (featureToggleService.isFinremCitizenUiEnabled()) {
            citizenPinInPostService.generatePinIfNeeded(caseDetails, APPLICANT);
        }

        logCoverSheetGenerationAndStorage(APPLICANT, caseDetails.getCaseIdAsString());

        YesOrNo confidentialFlag = shouldUseCitizenUiCoverSheet(caseDetails, APPLICANT)
            ? YesOrNo.YES
            : caseData.getContactDetailsWrapper().getApplicantAddressHiddenFromRespondent();

        replaceAndStoreCoverSheet(
            caseData,
            generateApplicantCoverSheet(caseDetails, authorisationToken),
            confidentialFlag,
            caseData.getBulkPrintCoversheetWrapper()::getBulkPrintCoverSheetApp,
            caseData.getBulkPrintCoversheetWrapper()::getBulkPrintCoverSheetAppConfidential,
            caseData.getBulkPrintCoversheetWrapper()::setBulkPrintCoverSheetApp,
            caseData.getBulkPrintCoversheetWrapper()::setBulkPrintCoverSheetAppConfidential
        );
    }

    public CaseDocument generateRespondentCoverSheet(FinremCaseDetails caseDetails, String authorisationToken) {
        logCoverSheetGeneration(RESPONDENT, caseDetails.getCaseIdAsString());
        return generateCoverSheet(caseDetails, authorisationToken, RESPONDENT);
    }

    /**
     * Generates a respondent's cover sheet, determines if it should be public or confidential
     * based on the respondent's address visibility settings, and updates the case data with
     * the appropriate cover sheet.
     *
     * @param caseDetails        the {@link FinremCaseDetails} object containing the case information
     * @param authorisationToken the authorization token used to access and store the generated document
     */
    public void generateAndSetRespondentCoverSheet(FinremCaseDetails caseDetails, String authorisationToken) {

        FinremCaseData caseData = caseDetails.getData();
        if (CaseType.CONSENTED.equals(caseDetails.getCaseType())
            && caseData.isRespondentRepresentedByASolicitor()) {
            clearRespondentCoverSheets(caseData);
            return;
        }

        if (featureToggleService.isFinremCitizenUiEnabled()) {
            citizenPinInPostService.generatePinIfNeeded(caseDetails, RESPONDENT);
        }

        logCoverSheetGenerationAndStorage(RESPONDENT, caseDetails.getCaseIdAsString());

        YesOrNo confidentialFlag = shouldUseCitizenUiCoverSheet(caseDetails, RESPONDENT)
            ? YesOrNo.YES
            : caseData.getContactDetailsWrapper().getRespondentAddressHiddenFromApplicant();

        replaceAndStoreCoverSheet(
            caseData,
            generateRespondentCoverSheet(caseDetails, authorisationToken),
            confidentialFlag,
            caseData.getBulkPrintCoversheetWrapper()::getBulkPrintCoverSheetRes,
            caseData.getBulkPrintCoversheetWrapper()::getBulkPrintCoverSheetResConfidential,
            caseData.getBulkPrintCoversheetWrapper()::setBulkPrintCoverSheetRes,
            caseData.getBulkPrintCoversheetWrapper()::setBulkPrintCoverSheetResConfidential
        );
    }

    /**
     * Generates a cover sheet document for the specified intervener.
     *
     * @param caseDetails         the {@link FinremCaseDetails} object containing the case information
     * @param authorisationToken  the authorisation token used to authenticate the request
     * @param intervenerRecipient the recipient information for the intervener, specifying the paper notification details
     * @return the generated cover sheet document as a {@code CaseDocument}
     */
    public CaseDocument generateIntervenerCoverSheet(FinremCaseDetails caseDetails,
                                                     String authorisationToken,
                                                     DocumentHelper.PaperNotificationRecipient intervenerRecipient) {
        logCoverSheetGeneration(intervenerRecipient, caseDetails.getCaseIdAsString());
        return generateCoverSheet(caseDetails, authorisationToken, intervenerRecipient);
    }

    /**
     * Generates and stores an intervener coversheet for a specified case and intervener type.
     *
     * @param caseDetails        the {@link FinremCaseDetails} object containing the case information
     * @param intervenerType     the type of the intervener for whom the coversheet is being generated
     * @param authorisationToken the authorization token to be used for generating and storing the coversheet
     */
    public void generateAndStoreIntervenerCoversheet(FinremCaseDetails caseDetails,
                                                     IntervenerType intervenerType,
                                                     String authorisationToken) {
        FinremCaseData caseData = caseDetails.getData();
        BulkPrintCoversheetWrapper wrapper = caseData.getBulkPrintCoversheetWrapper();

        IntervenerCoverSheetMapping mapping = resolveIntervenerCoverSheetMapping(wrapper, intervenerType);

        logCoverSheetGenerationAndStorage(mapping.recipient(), caseDetails.getCaseIdAsString());
        replaceAndStoreIntervenerCoverSheet(
            caseData,
            generateIntervenerCoverSheet(caseDetails, authorisationToken, mapping.recipient()),
            mapping.oldCoverSheetSupplier(),
            mapping.setter()
        );
    }

    /**
     * Removes the intervener cover sheet with specified intervener change details. Old Coversheet is added to Bin.
     *
     * @param finremCaseDetails       the {@link FinremCaseDetails} object containing the case information
     * @param intervenerChangeDetails The details of the intervener change, including the type of intervener.
     * @param authorisationToken      The authorisation token required to authenticate the operation.
     */
    public void removeIntervenerCoverSheet(FinremCaseDetails finremCaseDetails,
                                           IntervenerChangeDetails intervenerChangeDetails,
                                           String authorisationToken) {
        IntervenerCoverSheetMapping mapping =
            resolveIntervenerCoverSheetMapping(
                finremCaseDetails.getData().getBulkPrintCoversheetWrapper(),
                intervenerChangeDetails.getIntervenerType()
            );

        CaseDocument oldCoverSheet = mapping.oldCoverSheetSupplier().get();
        if (nonNull(oldCoverSheet) && StringUtils.isNotBlank(oldCoverSheet.getDocumentUrl())) {
            finremCaseDetails.getData().getBin().binCaseDocument(oldCoverSheet);
        } else {
            log.info("{} - old cover sheet does not exist. Skip deleting it.", finremCaseDetails.getId());
        }
        mapping.setter().accept(null);
    }

    private IntervenerCoverSheetMapping resolveIntervenerCoverSheetMapping(BulkPrintCoversheetWrapper wrapper,
                                                                           IntervenerType intervenerType) {
        if (IntervenerType.INTERVENER_ONE.equals(intervenerType)) {
            return new IntervenerCoverSheetMapping(
                DocumentHelper.PaperNotificationRecipient.INTERVENER_ONE,
                wrapper::getBulkPrintCoverSheetIntv1,
                wrapper::setBulkPrintCoverSheetIntv1
            );
        }
        if (IntervenerType.INTERVENER_TWO.equals(intervenerType)) {
            return new IntervenerCoverSheetMapping(
                DocumentHelper.PaperNotificationRecipient.INTERVENER_TWO,
                wrapper::getBulkPrintCoverSheetIntv2,
                wrapper::setBulkPrintCoverSheetIntv2
            );
        }
        if (IntervenerType.INTERVENER_THREE.equals(intervenerType)) {
            return new IntervenerCoverSheetMapping(
                DocumentHelper.PaperNotificationRecipient.INTERVENER_THREE,
                wrapper::getBulkPrintCoverSheetIntv3,
                wrapper::setBulkPrintCoverSheetIntv3
            );
        }
        if (IntervenerType.INTERVENER_FOUR.equals(intervenerType)) {
            return new IntervenerCoverSheetMapping(
                DocumentHelper.PaperNotificationRecipient.INTERVENER_FOUR,
                wrapper::getBulkPrintCoverSheetIntv4,
                wrapper::setBulkPrintCoverSheetIntv4
            );
        }

        throw new IllegalArgumentException("Invalid intervener type: " + intervenerType);
    }

    private void replaceAndStoreIntervenerCoverSheet(FinremCaseData caseData, CaseDocument coverSheet,
                                                     Supplier<CaseDocument> oldCoverSheetSupplier,
                                                     Consumer<CaseDocument> publicSetter) {
        replaceAndStoreCoverSheet(
            caseData,
            coverSheet,
            null,
            oldCoverSheetSupplier,
            () -> null,
            publicSetter,
            caseDocument -> {}
        );
    }

    private void replaceAndStoreCoverSheet(FinremCaseData caseData,
                                           CaseDocument coverSheet,
                                           YesOrNo hiddenFlag,
                                           Supplier<CaseDocument> oldCoverSheetSupplier,
                                           Supplier<CaseDocument> oldCoverSheetConfidentialSupplier,
                                           Consumer<CaseDocument> publicSetter,
                                           Consumer<CaseDocument> confidentialSetter) {
        boolean isHiddenFromPublic = YesOrNo.isYes(hiddenFlag);
        Optional<CaseDocument> oldCoverSheet = Optional.ofNullable(isHiddenFromPublic
            ? oldCoverSheetConfidentialSupplier.get()
            : oldCoverSheetSupplier.get());

        if (featureToggleService.isDeleteOldBpCoversheetEnabled() && oldCoverSheet.isPresent()) {
            log.info("Adding old cover sheet to deletion bin with url: {}", oldCoverSheet.get().getDocumentUrl());
            caseData.getBin().binCaseDocument(oldCoverSheet.get());
        }

        publicSetter.accept(isHiddenFromPublic ? null : coverSheet);
        confidentialSetter.accept(isHiddenFromPublic ? coverSheet : null);
    }

    private CaseDocument generateCoverSheet(FinremCaseDetails caseDetails,
                                            String authorisationToken,
                                            DocumentHelper.PaperNotificationRecipient recipient) {
        String template = shouldUseCitizenUiCoverSheet(caseDetails, recipient)
            ? documentConfiguration.getBulkPrintCitizenUiTemplate()
            : documentConfiguration.getBulkPrintTemplate();

        Map<String, Object> placeholdersMap = bulkPrintCoverLetterDetailsMapper.getLetterDetailsAsMap(
            caseDetails,
            recipient,
            caseDetails.getData().getRegionWrapper().getDefaultCourtList()
        );

        return genericDocumentService.generateDocumentFromPlaceholdersMap(
            authorisationToken,
            placeholdersMap,
            template,
            documentConfiguration.getBulkPrintFileName(),
            caseDetails.getCaseType()
        );
    }

    public boolean shouldUseCitizenUiCoverSheet(
        FinremCaseDetails caseDetails,
        DocumentHelper.PaperNotificationRecipient recipient) {

        if (!featureToggleService.isFinremCitizenUiEnabled()
            || caseDetails.getCaseType() != CaseType.CONTESTED) {
            return false;
        }

        FinremCaseData caseData = caseDetails.getData();

        return switch (recipient) {
            case APPLICANT -> !caseData.isApplicantRepresentedByASolicitor();
            case RESPONDENT -> !caseData.isRespondentRepresentedByASolicitor();
            default -> false;
        };
    }

    private void logCoverSheetGeneration(DocumentHelper.PaperNotificationRecipient recipient, String caseId) {
        log.info("Generating {} Bulkprint cover sheet on Case ID: {}",
            recipient,
            caseId);
    }

    private void logCoverSheetGenerationAndStorage(DocumentHelper.PaperNotificationRecipient recipient, String caseId) {
        log.info("Generating and storing {} Bulkprint cover sheet on Case ID: {}",
            recipient,
            caseId);
    }

    private void clearApplicantCoverSheets(FinremCaseData caseData) {
        BulkPrintCoversheetWrapper wrapper = caseData.getBulkPrintCoversheetWrapper();
        if (featureToggleService.isDeleteOldBpCoversheetEnabled()) {
            Stream.of(wrapper.getBulkPrintCoverSheetApp(), wrapper.getBulkPrintCoverSheetAppConfidential())
                .filter(Objects::nonNull)
                .forEach(caseData.getBin()::binCaseDocument);
        }
        wrapper.setBulkPrintCoverSheetApp(null);
        wrapper.setBulkPrintCoverSheetAppConfidential(null);
    }

    private void clearRespondentCoverSheets(FinremCaseData caseData) {
        BulkPrintCoversheetWrapper wrapper = caseData.getBulkPrintCoversheetWrapper();
        if (featureToggleService.isDeleteOldBpCoversheetEnabled()) {
            Stream.of(wrapper.getBulkPrintCoverSheetRes(), wrapper.getBulkPrintCoverSheetResConfidential())
                .filter(Objects::nonNull)
                .forEach(caseData.getBin()::binCaseDocument);
        }
        wrapper.setBulkPrintCoverSheetRes(null);
        wrapper.setBulkPrintCoverSheetResConfidential(null);
    }
}
