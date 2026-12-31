package uk.gov.hmcts.reform.finrem.caseorchestration.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import uk.gov.hmcts.reform.ccd.client.model.CaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.config.DocumentConfiguration;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.ConsentedApplicationHelper;
import uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.letterdetails.bulkprint.BulkPrintCoverLetterDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.ApprovedOrder;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseDocument;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.ConsentOrderCollection;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.PensionDocumentType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.PensionType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.PensionTypeCollection;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.wrapper.ConsentOrderWrapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.document.BulkPrintDocument;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.documentcatergory.ApprovedConsentOrderDocumentCategoriser;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.CONSENT;
import static uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.ORDER_TYPE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.helper.DocumentHelper.VARIATION;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.APPROVED_ORDER_COLLECTION;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CONSENTED_ORDER_DIRECTION_DATE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CONSENTED_ORDER_DIRECTION_JUDGE_NAME;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CONSENTED_ORDER_DIRECTION_JUDGE_TITLE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CONSENTED_RESPONDENT_FIRST_MIDDLE_NAME;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CONSENTED_RESPONDENT_LAST_NAME;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CONTESTED_CONSENT_ORDER_COLLECTION;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CONTESTED_ORDER_DIRECTION_DATE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CONTESTED_ORDER_DIRECTION_JUDGE_NAME;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CONTESTED_ORDER_DIRECTION_JUDGE_TITLE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CONTESTED_RESPONDENT_FIRST_MIDDLE_NAME;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CONTESTED_RESPONDENT_LAST_NAME;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConsentOrderApprovedDocumentService {

    private final GenericDocumentService genericDocumentService;
    private final DocumentOrderingService documentOrderingService;
    private final DocumentConfiguration documentConfiguration;
    private final DocumentHelper documentHelper;
    private final ObjectMapper mapper;
    private final CaseDataService caseDataService;
    private final ConsentedApplicationHelper consentedApplicationHelper;
    private final FinremCaseDetailsMapper finremCaseDetailsMapper;
    private final BulkPrintCoverLetterDetailsMapper bulkPrintLetterDetailsMapper;
    private final ApprovedConsentOrderDocumentCategoriser approvedConsentOrderCategoriser;
    private final PensionAnnexDateStampService pensionAnnexDateStampService;

    /**
     * Generates an approved consent order letter document for the given case.
     *
     * <p>
     * Determines the appropriate document template and file name based on
     * the application type and whether the case is a variation order.
     * For variation orders, the order type is set to {@code VARIATION};
     * otherwise, it is set to {@code CONSENT}.
     *
     * <p>
     * A deep copy of the case details is created before modifying the case data
     * used for document generation. For contested applications, additional
     * contested-specific fields are prepared before sending the request to the
     * document generator service.
     *
     * @param finremCaseDetails the financial remedy case details used to generate the document
     * @param authToken the authorisation token used to invoke the document generation service
     * @return the generated approved consent order letter as a {@link CaseDocument}
     */
    public CaseDocument generateApprovedConsentOrderLetter(FinremCaseDetails finremCaseDetails, String authToken) {
        CaseDetails caseDetails = finremCaseDetailsMapper.mapToCaseDetails(finremCaseDetails);

        String fileName;
        CaseDetails detailsCopy = documentHelper.deepCopy(caseDetails, CaseDetails.class);
        Map<String, Object> caseData = detailsCopy.getData();

        if (finremCaseDetails.isConsentedApplication()
            && consentedApplicationHelper.isVariationOrder(finremCaseDetails.getData())) {
            fileName = documentConfiguration.getApprovedVariationOrderFileName();
            caseData.put(ORDER_TYPE, VARIATION);
        } else {
            fileName = documentConfiguration.getApprovedConsentOrderFileName();
            caseData.put(ORDER_TYPE, CONSENT);
        }

        String template = documentConfiguration.getApprovedConsentOrderTemplate(detailsCopy);
        log.info("Generating Approved {} Order Letter {} from {} for bulk print, Case ID: {}",
            caseData.get(ORDER_TYPE),
            fileName,
            template,
            detailsCopy.getId());

        return genericDocumentService.generateDocument(authToken,
            finremCaseDetails.isContestedApplication()
                ? prepareCaseDetailsCopyForDocumentGeneratorWithContestedFields(detailsCopy)
                : detailsCopy,
            template,
            fileName);
    }

    private CaseDocument generateApprovedConsentOrderCoverLetter(FinremCaseDetails caseDetails, String authToken,
                                                                 DocumentHelper.PaperNotificationRecipient recipient) {
        CaseDetails caseDetailsForBulkPrint = documentHelper.prepareLetterTemplateData(caseDetails, recipient);
        String approvedOrderNotificationFileName;

        if (consentedApplicationHelper.isVariationOrder(caseDetails.getData())) {
            approvedOrderNotificationFileName = documentConfiguration.getApprovedVariationOrderNotificationFileName();
            caseDetailsForBulkPrint.getData().put(ORDER_TYPE, VARIATION);
        } else {
            approvedOrderNotificationFileName = documentConfiguration.getApprovedConsentOrderNotificationFileName();
            caseDetailsForBulkPrint.getData().put(ORDER_TYPE, CONSENT);
        }
        CaseDocument generatedApprovedConsentOrderNotificationLetter = genericDocumentService
            .generateDocument(authToken, caseDetailsForBulkPrint,
                documentConfiguration.getApprovedConsentOrderNotificationTemplate(),
                approvedOrderNotificationFileName);

        log.info("Generated Approved Consent Order Cover Letter for {}: {} for Case ID: {}", recipient,
            generatedApprovedConsentOrderNotificationLetter, caseDetails.getId());

        return generatedApprovedConsentOrderNotificationLetter;
    }

    public List<PensionTypeCollection> stampPensionDocuments(List<PensionTypeCollection> pensionList,
                                                             String authToken,
                                                             StampType stampType,
                                                             LocalDate approvalDate,
                                                             CaseType caseType) {
        return pensionList.stream()
            .filter(pensionCollectionData -> pensionCollectionData.getTypedCaseDocument().getPensionDocument() != null)
            .map(pensionCollectionData -> stampPensionDocuments(pensionCollectionData, authToken, stampType,
                approvalDate, caseType))
            .toList();
    }

    private PensionTypeCollection stampPensionDocuments(PensionTypeCollection pensionDocument,
                                                        String authToken,
                                                        StampType stampType,
                                                        LocalDate approvalDate,
                                                        CaseType caseType) {
        CaseDocument document = pensionDocument.getTypedCaseDocument().getPensionDocument();
        CaseDocument finalDocument = null;
        try {
            // Try date append first (can fail for flattened PDFs)
            CaseDocument dateStampedDocument = pensionAnnexDateStampService.appendApprovedDateToDocument(
                document, authToken, approvalDate, caseType);
            finalDocument = genericDocumentService.stampDocument(dateStampedDocument, authToken, stampType, caseType);
        } catch (Exception ex) {
            log.info("Failed to add date stamp to Pension Sharing Annex document. Case type: {} Exception: {}",
                caseType, ex.getMessage());
        } finally {
            if (finalDocument == null) {
                finalDocument = genericDocumentService.stampDocument(document, authToken, stampType, caseType);
            }
        }
        PensionTypeCollection stampedPensionData = documentHelper.deepCopy(pensionDocument, PensionTypeCollection.class);
        stampedPensionData.getTypedCaseDocument().setPensionDocument(finalDocument);
        return stampedPensionData;
    }

    /**
     * Generates the approved consent order cover letter for the given recipient as bulk print documents.
     * Returns an empty list when the case is not a paper application.
     *
     * @param caseDetails        the case details
     * @param authorisationToken the authorisation token
     * @param recipient          the party the letter is addressed to
     * @return a list containing the cover letter, or an empty list if the case is not a paper application
     * @deprecated use {@link #getApprovedConsentOrderCoverLetter(FinremCaseDetails, String, DocumentHelper.PaperNotificationRecipient)}.
     */
    @Deprecated(since = "27-october-2026")
    public List<BulkPrintDocument> addApprovedConsentOrderCoverLetter(FinremCaseDetails caseDetails, String authorisationToken,
                                                                      DocumentHelper.PaperNotificationRecipient recipient) {
        FinremCaseData caseData = caseDetails.getData();
        List<BulkPrintDocument> bulkPrintDocuments = new ArrayList<>();
        if (caseDataService.isPaperApplication(caseData)) {
            log.info("Adding Approved Consent Order Cover Letter for {} / solicitor for Bulk Print, Case ID: {}", recipient, caseDetails.getId());
            CaseDocument coverLetter = generateApprovedConsentOrderCoverLetter(caseDetails, authorisationToken, recipient);
            bulkPrintDocuments.add(documentHelper.mapToBulkPrintDocument(coverLetter));
        }
        return bulkPrintDocuments;
    }

    /**
     * Generates the approved consent order cover letter for the given recipient, for paper applications only.
     *
     * @param caseDetails        the case details used to generate the letter
     * @param authorisationToken the authorisation token
     * @param recipient          the party the cover letter is addressed to
     * @return the generated cover letter, or {@code null} if the case is not a paper application
     */
    public CaseDocument getApprovedConsentOrderCoverLetter(FinremCaseDetails caseDetails, String authorisationToken,
                                                           DocumentHelper.PaperNotificationRecipient recipient) {
        FinremCaseData caseData = caseDetails.getData();

        if (caseDataService.isPaperApplication(caseData)) {
            log.info("Generating Approved Consent Order Cover Letter for {} / solicitor, Case ID: {}", recipient, caseDetails.getId());
            return generateApprovedConsentOrderCoverLetter(caseDetails, authorisationToken, recipient);
        }
        return null;
    }

    public void stampAndPopulateContestedConsentApprovedOrderCollection(FinremCaseDetails caseDetails, String authToken) {
        CaseDocument stampedAndAnnexedDoc = stampAndAnnexContestedConsentOrder(caseDetails, authToken);
        List<PensionTypeCollection> pensionDocs = consentInContestedStampPensionDocuments(caseDetails, authToken);
        populateContestedConsentOrderCaseDetails(caseDetails.getData(), stampedAndAnnexedDoc, pensionDocs);
    }

    public void generateAndPopulateConsentOrderLetter(FinremCaseDetails finremCaseDetails, String authToken) {
        FinremCaseData caseData = finremCaseDetails.getData();

        CaseDocument orderLetter = generateApprovedConsentOrderLetter(finremCaseDetails, authToken);
        List<ConsentOrderCollection> approvedOrders = getConsentInContestedApprovedOrderCollection(caseData);
        if (approvedOrders != null && !approvedOrders.isEmpty()) {
            ApprovedOrder approvedOrder = approvedOrders.getLast().getApprovedOrder();
            approvedOrder.setOrderLetter(orderLetter);
            caseData.getConsentOrderWrapper().setContestedConsentedApprovedOrders(approvedOrders);
        }
        approvedConsentOrderCategoriser.categorise(caseData);
    }

    private CaseDocument stampAndAnnexContestedConsentOrder(FinremCaseDetails caseDetails,
                                                            String authToken) {
        CaseDocument latestConsentOrder = getLatestConsentInContestedConsentOrder(caseDetails.getData());
        CaseDocument pdfDocument = genericDocumentService.convertDocumentIfNotPdfAlready(latestConsentOrder, authToken,
            caseDetails.getCaseType());
        caseDetails.getData().setConsentOrder(pdfDocument);
        StampType stampType = documentHelper.getStampType(caseDetails.getData());
        CaseDocument stampedDoc = genericDocumentService.stampDocument(pdfDocument, authToken, stampType, caseDetails.getCaseType());
        CaseDocument stampedAndAnnexedDoc =
            genericDocumentService.annexStampDocument(stampedDoc, authToken, stampType, caseDetails.getCaseType());
        log.info("Stamped Document and Annex doc = {} for Case ID: {}", stampedAndAnnexedDoc, caseDetails.getCaseIdAsString());
        return stampedAndAnnexedDoc;
    }

    private void populateContestedConsentOrderCaseDetails(FinremCaseData caseData, CaseDocument stampedDoc,
                                                          List<PensionTypeCollection> pensionDocs) {
        caseData.setConsentOrder(stampedDoc);
        caseData.setConsentPensionCollection(pensionDocs);

        List<ConsentOrderCollection> approvedOrders = getConsentInContestedApprovedOrderCollection(caseData);

        ApprovedOrder approvedOrder = ApprovedOrder.builder()
            .consentOrder(stampedDoc)
            .pensionDocuments(pensionDocs)
            .build();

        approvedOrders.add(ConsentOrderCollection.builder().approvedOrder(approvedOrder).build());
        caseData.getConsentOrderWrapper().setContestedConsentedApprovedOrders(approvedOrders);
    }

    private CaseDocument getLatestConsentInContestedConsentOrder(FinremCaseData caseData) {
        return caseData.getConsentOrder();
    }

    private List<PensionTypeCollection> consentInContestedStampPensionDocuments(FinremCaseDetails caseDetails,
                                                                                String authToken) {
        FinremCaseData caseData = caseDetails.getData();
        List<PensionTypeCollection> pensionDocs = getContestedConsentPensionDocuments(caseData);
        StampType stampType = documentHelper.getStampType(caseData);
        LocalDate approvalDate = caseData.getConsentOrderWrapper().getConsentDateOfOrder();
        return stampPensionDocuments(pensionDocs, authToken, stampType, approvalDate, caseDetails.getCaseType());
    }

    private List<PensionTypeCollection> getContestedConsentPensionDocuments(FinremCaseData caseData) {
        return Optional.ofNullable(caseData.getConsentPensionCollection()).orElse(new ArrayList<>());
    }

    List<ConsentOrderCollection> getConsentInContestedApprovedOrderCollection(FinremCaseData caseData) {
        return Optional.ofNullable(caseData.getConsentOrderWrapper().getContestedConsentedApprovedOrders())
            .orElse(new ArrayList<>());
    }

    private CaseDetails prepareCaseDetailsCopyForDocumentGeneratorWithContestedFields(CaseDetails detailsCopy) {
        Map<String, Object> caseData = detailsCopy.getData();

        caseData.put(CONSENTED_RESPONDENT_FIRST_MIDDLE_NAME, caseData.get(CONTESTED_RESPONDENT_FIRST_MIDDLE_NAME));
        caseData.put(CONSENTED_RESPONDENT_LAST_NAME, caseData.get(CONTESTED_RESPONDENT_LAST_NAME));

        caseData.put(CONSENTED_ORDER_DIRECTION_JUDGE_TITLE, caseData.get(CONTESTED_ORDER_DIRECTION_JUDGE_TITLE));
        caseData.put(CONSENTED_ORDER_DIRECTION_JUDGE_NAME, caseData.get(CONTESTED_ORDER_DIRECTION_JUDGE_NAME));
        caseData.put(CONSENTED_ORDER_DIRECTION_DATE, caseData.get(CONTESTED_ORDER_DIRECTION_DATE));

        return detailsCopy;
    }

    public List<CaseDocument> approvedOrderDocuments(FinremCaseDetails finremCaseDetails, String authorisationToken) {
        CaseDetails caseDetails = finremCaseDetailsMapper.mapToCaseDetails(finremCaseDetails);
        Map<String, Object> caseData = caseDetails.getData();
        List<CaseDocument> documents = new ArrayList<>();
        String approvedOrderCollectionFieldName = caseDataService.isConsentedInContestedCase(caseDetails)
            ? CONTESTED_CONSENT_ORDER_COLLECTION : APPROVED_ORDER_COLLECTION;

        List<ConsentOrderCollection> convertedData = new ArrayList<>();
        Object approveOrderColl = caseData.get(approvedOrderCollectionFieldName);
        List<ConsentOrderCollection> approvedOrderList = mapper.registerModule(new JavaTimeModule())
            .convertValue(approveOrderColl != null ? approveOrderColl : Collections.emptyList(), new TypeReference<>() {
            });

        if (!approvedOrderList.isEmpty()) {
            approvedOrderList.forEach(order -> bulkPrintDocuments(order,
                caseData, documents, convertedData, approvedOrderCollectionFieldName,
                authorisationToken, finremCaseDetails.getCaseType()));
        }

        return documents;
    }

    private void bulkPrintDocuments(ConsentOrderCollection order, Map<String, Object> caseData,
                                    List<CaseDocument> documents,
                                    List<ConsentOrderCollection> convertedData,
                                    String approvedOrderCollectionFieldName,
                                    String authorisationToken, CaseType caseType) {

        ApprovedOrder.ApprovedOrderBuilder consentOrderHolder = ApprovedOrder.builder();

        CaseDocument consentOrder = order.getApprovedOrder().getConsentOrder();
        if (consentOrder != null) {
            CaseDocument pdfCaseDocument =
                genericDocumentService.convertDocumentIfNotPdfAlready(consentOrder, authorisationToken, caseType);
            documents.add(pdfCaseDocument);
            consentOrderHolder.consentOrder(pdfCaseDocument);
        }
        CaseDocument orderLetter = order.getApprovedOrder().getOrderLetter();
        if (orderLetter != null) {
            CaseDocument pdfCaseDocument =
                genericDocumentService.convertDocumentIfNotPdfAlready(orderLetter, authorisationToken, caseType);
            documents.add(pdfCaseDocument);
            consentOrderHolder.orderLetter(pdfCaseDocument);
        }

        List<PensionTypeCollection> pensionTypeDocuments = new ArrayList<>();
        List<PensionTypeCollection> pensionTypeDocs = covertPensionType(order.getApprovedOrder().getPensionDocuments());
        if (!pensionTypeDocs.isEmpty()) {
            pensionTypeDocs.forEach(pd -> {
                PensionDocumentType typeOfDocument = pd.getTypedCaseDocument().getTypeOfDocument();
                CaseDocument uploadedDocument = pd.getTypedCaseDocument().getPensionDocument();
                CaseDocument pdfDocument = genericDocumentService.convertDocumentIfNotPdfAlready(uploadedDocument,
                    authorisationToken, caseType);
                documents.add(pdfDocument);
                PensionTypeCollection ptc = PensionTypeCollection
                    .builder()
                    .typedCaseDocument(PensionType
                        .builder()
                        .typeOfDocument(typeOfDocument)
                        .pensionDocument(pdfDocument)
                        .build())
                    .build();
                pensionTypeDocuments.add(ptc);
            });
            consentOrderHolder.pensionDocuments(pensionTypeDocuments);
        }
        ConsentOrderCollection consentOrderCollection = ConsentOrderCollection
            .builder()
            .approvedOrder(consentOrderHolder.build())
            .build();
        convertedData.add(consentOrderCollection);
        caseData.put(approvedOrderCollectionFieldName, convertedData);
    }

    private List<PensionTypeCollection> covertPensionType(Object object) {
        if (object == null) {
            return Collections.emptyList();
        }
        return mapper.registerModule(new JavaTimeModule()).convertValue(object, new TypeReference<>() {
        });
    }

    @SuppressWarnings("java:S112")
    public void addGeneratedApprovedConsentOrderDocumentsToCase(String userAuthorisation,
                                                                FinremCaseDetails finremCaseDetails) {

        String caseId = finremCaseDetails.getId().toString();
        log.info("Generating and preparing documents for latest consent order, Case ID: {}", caseId);

        StampType stampType = documentHelper.getStampType(finremCaseDetails.getData());
        CaseDocument approvedConsentOrderLetter =
            generateApprovedConsentOrderLetter(finremCaseDetails, userAuthorisation);
        FinremCaseData finremCaseData = finremCaseDetails.getData();
        CaseDocument consentOrderAnnexStamped =
            genericDocumentService.annexStampDocument(finremCaseData.getLatestConsentOrder(),
                userAuthorisation, stampType, finremCaseDetails.getCaseType());
        LocalDate consentDateOfOrder = finremCaseData.getConsentOrderWrapper().getConsentDateOfOrder();
        LocalDate approvalDate = (consentDateOfOrder == null) ? finremCaseData.getOrderDirectionDate() : consentDateOfOrder;

        ApprovedOrder approvedOrder = ApprovedOrder.builder()
            .orderLetter(approvedConsentOrderLetter)
            .consentOrder(consentOrderAnnexStamped).build();

        List<PensionTypeCollection> pensionCollection = finremCaseData.getPensionCollection();

        if (!CollectionUtils.isEmpty(pensionCollection)) {
            log.info("Pension Documents not empty for case - "
                    + "stamping Pension Documents and adding to approvedOrder for Case ID: {}",
                caseId);
            List<PensionTypeCollection> stampedPensionDocs = stampPensionDocuments(pensionCollection,
                userAuthorisation, stampType, approvalDate, finremCaseDetails.getCaseType());
            log.info("Generated StampedPensionDocs = {} for Case ID: {}", stampedPensionDocs, caseId);
            approvedOrder.setPensionDocuments(stampedPensionDocs);
        }

        List<ConsentOrderCollection> approvedOrders
            = Optional.ofNullable(finremCaseData.getApprovedOrderCollection()).orElse(new ArrayList<>());
        log.info("Generated ApprovedOrders = {} for Case ID {}", approvedOrders, caseId);
        ConsentOrderCollection consentOrderCollection
            = ConsentOrderCollection.builder().approvedOrder(approvedOrder).build();
        approvedOrders.add(consentOrderCollection);
        finremCaseData.setApprovedOrderCollection(approvedOrders);

        log.info("Successfully generated documents for 'Consent Order Approved' for Case ID: {}", caseId);
    }

    public void addApprovedConsentCoverLetter(FinremCaseDetails caseDetails,
                                              List<CaseDocument> consentOrderDocumentPack,
                                              String authToken,
                                              DocumentHelper.PaperNotificationRecipient recipient) {
        final Long caseId = caseDetails.getId();
        CaseDetails bulkPrintCaseDetails = documentHelper.prepareLetterTemplateData(caseDetails, recipient);
        bulkPrintCaseDetails.getData().put(ORDER_TYPE, CONSENT);
        String approvedOrderNotificationFileName = documentConfiguration.getApprovedConsentOrderNotificationFileName();
        CaseDocument approvedCoverLetter = genericDocumentService
            .generateDocument(authToken, bulkPrintCaseDetails,
                documentConfiguration.getApprovedConsentOrderNotificationTemplate(),
                approvedOrderNotificationFileName);
        log.info("Generating approved consent order cover letter {} from {} for role {} on Case ID: {}", approvedOrderNotificationFileName,
            documentConfiguration.getApprovedConsentOrderNotificationTemplate(), recipient, caseId);
        consentOrderDocumentPack.add(approvedCoverLetter);
    }

    public boolean getApprovedOrderModifiedAfterNotApprovedOrder(ConsentOrderWrapper wrapper, String userAuthorisation) {
        CaseDocument latestRefusedConsentOrder;
        CaseDocument latestApprovedConsentOrder;
        List<ConsentOrderCollection> refusedOrders = wrapper.getConsentedNotApprovedOrders();
        List<ConsentOrderCollection> approvedOrders = wrapper.getContestedConsentedApprovedOrders();
        if (refusedOrders != null && !refusedOrders.isEmpty()) {
            latestRefusedConsentOrder = refusedOrders.getLast().getApprovedOrder().getConsentOrder();
        } else {
            return approvedOrders != null && !approvedOrders.isEmpty();
        }
        if (approvedOrders != null && !approvedOrders.isEmpty()) {
            latestApprovedConsentOrder = approvedOrders.getLast().getApprovedOrder().getConsentOrder();
        } else {
            return false;
        }
        return documentOrderingService.isDocumentModifiedLater(latestApprovedConsentOrder, latestRefusedConsentOrder, userAuthorisation);
    }

    public CaseDocument getPopulatedConsentCoverSheet(FinremCaseDetails caseDetails,
                                                      String authToken,
                                                      DocumentHelper.PaperNotificationRecipient recipient) {
        final Long caseId = caseDetails.getId();
        Map<String, Object> placeholdersMap = bulkPrintLetterDetailsMapper
                .getLetterDetailsAsMap(caseDetails, recipient, caseDetails.getData().getRegionWrapper().getDefaultCourtList());
        CaseDocument bulkPrintCoverSheet = genericDocumentService.generateDocumentFromPlaceholdersMap(authToken, placeholdersMap,
                documentConfiguration.getBulkPrintTemplate(), documentConfiguration.getBulkPrintFileName(),
            caseDetails.getCaseType());
        log.info("Generating consent order cover sheet {} from {} for role {} on Case ID: {}", documentConfiguration.getBulkPrintFileName(),
                documentConfiguration.getBulkPrintTemplate(), recipient, caseId);
        return bulkPrintCoverSheet;
    }
}
