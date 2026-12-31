package uk.gov.hmcts.reform.finrem.caseorchestration.integrationtest.barristers;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.MockitoAnnotations;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uk.gov.hmcts.reform.authorisation.generators.AuthTokenGenerator;
import uk.gov.hmcts.reform.ccd.client.model.CallbackRequest;
import uk.gov.hmcts.reform.ccd.client.model.CaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.client.CaseAssignmentApi;
import uk.gov.hmcts.reform.finrem.caseorchestration.client.CaseDataApiV2;
import uk.gov.hmcts.reform.finrem.caseorchestration.client.DataStoreClient;
import uk.gov.hmcts.reform.finrem.caseorchestration.client.IdamAuthApi;
import uk.gov.hmcts.reform.finrem.caseorchestration.client.OrganisationApi;
import uk.gov.hmcts.reform.finrem.caseorchestration.config.AssignCaseAccessServiceConfiguration;
import uk.gov.hmcts.reform.finrem.caseorchestration.config.CourtDetailsConfiguration;
import uk.gov.hmcts.reform.finrem.caseorchestration.config.DocumentConfiguration;
import uk.gov.hmcts.reform.finrem.caseorchestration.config.NotificationServiceConfiguration;
import uk.gov.hmcts.reform.finrem.caseorchestration.config.PrdOrganisationConfiguration;
import uk.gov.hmcts.reform.finrem.caseorchestration.controllers.CcdCallbackController;
import uk.gov.hmcts.reform.finrem.caseorchestration.controllers.GenericAboutToStartOrSubmitCallbackResponse;
import uk.gov.hmcts.reform.finrem.caseorchestration.integrationtest.IntegrationTest;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.AssignCaseAccessRequestMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.FinremCaseDetailsMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.letterdetails.address.ApplicantLetterAddresseeGenerator;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.letterdetails.address.IntervenerFourLetterAddresseeGenerator;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.letterdetails.address.IntervenerOneLetterAddresseeGenerator;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.letterdetails.address.IntervenerThreeLetterAddresseeGenerator;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.letterdetails.address.IntervenerTwoLetterAddresseeGenerator;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.letterdetails.address.LetterAddresseeGeneratorMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.letterdetails.address.RespondentLetterAddresseeGenerator;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.notificationrequest.FinremNotificationRequestMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.notificationrequest.NotificationRequestBuilderFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.notificationrequest.NotificationRequestMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.EventType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.BarristerData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.BarristerParty;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignedUserRole;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignedUserRolesResource;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRole;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRoleWithOrganisation;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRolesRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRolesResource;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseDocument;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseRole;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.ChangedRepresentative;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseData;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.Organisation;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.RepresentationUpdate;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.RepresentationUpdateHistoryCollection;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.notification.NotificationRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.organisation.OrganisationUser;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.organisation.OrganisationsResponse;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.domain.EmailTemplateNames;
import uk.gov.hmcts.reform.finrem.caseorchestration.notifications.service.EmailService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.AssignCaseAccessService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CallbackDispatchService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CaseAssignedRoleService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.CaseRoleService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.FeatureToggleService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.GeneralEmailService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.GenericDocumentService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.IdamService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.InternationalPostalService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.NotificationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.PaperNotificationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.PrdOrganisationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.RestService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.SystemUserService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.adapters.BarristerLetterServiceAdapter;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.adapters.BulkPrintServiceAdapter;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.caselocation.CaseManagementLocationService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.citizenui.CitizenPinInPostService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.CitizenDocumentsUploadedCorresponder;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.correspondence.citizen.CitizenNotificationRequestFactory;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.evidencemanagement.EvidenceManagementDownloadService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.express.ExpressCaseService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.globalsearch.GlobalSearchService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.noc.solicitors.CheckApplicantSolicitorIsDigitalService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.noc.solicitors.CheckRespondentSolicitorIsDigitalService;
import uk.gov.hmcts.reform.finrem.caseorchestration.service.noc.solicitors.CheckSolicitorIsDigitalService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.finrem.caseorchestration.OrchestrationConstants.YES_VALUE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.CASE_ID;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.TEST_SERVICE_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.TEST_USER_ID;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestObjectMapperFactory.createObjectMapper;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestSetUpUtils.barrister;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestSetUpUtils.caseDetailsFromResource;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.APPLICANT_BARRISTER_COLLECTION;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.APPLICANT_REPRESENTED;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.APP_SOLICITOR_POLICY;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CASEWORKER_ROLE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.CASE_ROLE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.MANAGE_BARRISTER_PARTY;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.RESPONDENT_BARRISTER_COLLECTION;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.RESPONDENT_BARRISTER_ROLE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.RESP_SOLICITOR_POLICY;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType.CONTESTED;

@WebMvcTest(CcdCallbackController.class)
@ContextConfiguration(classes = {
    ManageBarristerTestConfiguration.class, PrdOrganisationService.class, PrdOrganisationConfiguration.class,
    AssignCaseAccessService.class, CaseAssignedRoleService.class, CcdCallbackController.class, GlobalSearchService.class,
    CallbackDispatchService.class, NotificationService.class, NotificationServiceConfiguration.class,
    NotificationRequestMapper.class, DocumentConfiguration.class, FinremCaseDetailsMapper.class,
    EvidenceManagementDownloadService.class, LetterAddresseeGeneratorMapper.class, ApplicantLetterAddresseeGenerator.class,
    RespondentLetterAddresseeGenerator.class, IntervenerOneLetterAddresseeGenerator.class, IntervenerTwoLetterAddresseeGenerator.class,
    IntervenerThreeLetterAddresseeGenerator.class, IntervenerFourLetterAddresseeGenerator.class,
    InternationalPostalService.class, CourtDetailsConfiguration.class, BarristerLetterServiceAdapter.class,
    FinremNotificationRequestMapper.class, CitizenDocumentsUploadedCorresponder.class,
    CitizenNotificationRequestFactory.class, CaseRoleService.class,
    NotificationRequestBuilderFactory.class})
class ManageBarristersITest implements IntegrationTest {

    private static final String APP_BARRISTER_EMAIL_ONE = "appbarr@gmail.com";
    private static final String APP_BARRISTER_NAME = "Barrister App";
    private static final String RESP_BARRISTER_EMAIL_ONE = "respbarr@gmail.com";
    private static final String RESP_BARRISTER_NAME = "Barrister Res";
    private static final String SOLICITOR_NAME = "solName";
    private static final String APP_BARR_ORG_ID = "orgId";
    private static final String RESP_BARR_ORG_ID = "respOrgId";
    private static final String BARRISTER_ID = "barristerId";
    private static final String RESP_BARRISTER_ID = "respBarristerId";
    private static final String SYS_USER_TOKEN = "sysUserToken";
    private static final String RESP_SOL_ID = "someOtherId";
    private static final String CASEWORKER_NAME = "the Caseworker";
    private static final String APP_BARR_ORG_NAME = "app_barr_org_name";
    private static final String ADDED_BIN_URL = "added_bin_url";
    private static final String REMOVED_BIN_URL = "REMOVED_BIN_URL";

    @Autowired
    private CcdCallbackController ccdCallbackController;
    @MockitoBean
    private DataStoreClient dataStoreClient;
    @MockitoBean
    private AuthTokenGenerator authTokenGenerator;
    @MockitoBean
    private IdamService idamService;
    @MockitoBean
    private OrganisationApi organisationApi;
    @MockitoBean
    private CaseDataApiV2 caseDataApiV2;
    @MockitoBean
    private SystemUserService systemUserService;
    @MockitoBean
    private BulkPrintServiceAdapter bulkPrintServiceAdapter;
    @MockitoBean
    private GenericDocumentService genericDocumentService;
    @MockitoBean
    private EmailService emailService;
    @MockitoBean
    private GeneralEmailService generalEmailService;
    @MockitoBean
    private EvidenceManagementDownloadService evidenceManagementDownloadService;
    @Captor
    private ArgumentCaptor<NotificationRequest> notificationRequestArgumentCaptor;
    @MockitoBean
    private InternationalPostalService postalService;
    @MockitoBean
    private IdamAuthApi idamAuthApi;
    @MockitoBean
    private AssignCaseAccessServiceConfiguration assignCaseAccessServiceConfiguration;
    @MockitoBean
    private AssignCaseAccessRequestMapper assignCaseAccessRequestMapper;
    @MockitoBean
    private RestService restService;
    @MockitoBean
    private CaseAssignmentApi caseAssignmentApi;
    @MockitoBean
    private FeatureToggleService featureToggleService;
    @MockitoBean
    private CheckApplicantSolicitorIsDigitalService checkApplicantSolicitorIsDigitalService;
    @MockitoBean
    private CheckRespondentSolicitorIsDigitalService checkRespondentSolicitorIsDigitalService;
    @MockitoBean
    private CheckSolicitorIsDigitalService checkSolicitorIsDigitalService;
    @MockitoBean
    private PaperNotificationService paperNotificationService;
    @MockitoBean
    private ExpressCaseService expressCaseService;
    @MockitoBean
    private CaseManagementLocationService caseManagementLocationService;
    @MockitoBean
    private CitizenPinInPostService citizenPinInPostService;
    @Autowired
    private ObjectMapper objectMapper;  // satisfies PrdOrganisationService injection

    private final ObjectMapper testObjectMapper = createObjectMapper();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        lenient().when(systemUserService.getSysUserToken()).thenReturn(SYS_USER_TOKEN);
    }

    @Test
    void givenValidRequest_whenManageBarristerAboutToStart_thenProcess() {
        when(dataStoreClient.getUserRoles(AUTH_TOKEN, TEST_SERVICE_TOKEN, CASE_ID, TEST_USER_ID))
            .thenReturn(CaseAssignedUserRolesResource.builder()
                .caseAssignedUserRoles(List.of(CaseAssignedUserRole.builder().caseRole(APP_SOLICITOR_POLICY).build()))
                .build());
        when(authTokenGenerator.generate()).thenReturn(TEST_SERVICE_TOKEN);
        when(idamService.getIdamUserId(AUTH_TOKEN)).thenReturn(TEST_USER_ID);

        CallbackRequest request = buildCallbackRequest();

        ResponseEntity<GenericAboutToStartOrSubmitCallbackResponse> response =
            ccdCallbackController.ccdAboutToStart(AUTH_TOKEN, request);

        verify(dataStoreClient).getUserRoles(AUTH_TOKEN, TEST_SERVICE_TOKEN, CASE_ID, TEST_USER_ID);
        assertNotNull(response.getBody());
        FinremCaseData caseData = (FinremCaseData) response.getBody().getData();
        assertThat(caseData.getCurrentUserCaseRole()).isEqualTo(CaseRole.APP_SOLICITOR);
    }

    @Test
    void givenValidRequest_whenManageBarristerMidEvent_thenProcess() {
        when(dataStoreClient.getUserRoles(AUTH_TOKEN, TEST_SERVICE_TOKEN, CASE_ID, TEST_USER_ID))
            .thenReturn(CaseAssignedUserRolesResource.builder()
                .caseAssignedUserRoles(List.of(CaseAssignedUserRole.builder().caseRole(APP_SOLICITOR_POLICY).build()))
                .build());
        when(authTokenGenerator.generate()).thenReturn(TEST_SERVICE_TOKEN);
        when(idamService.getIdamUserId(AUTH_TOKEN)).thenReturn(TEST_USER_ID);
        when(organisationApi.findUserByEmail(SYS_USER_TOKEN, TEST_SERVICE_TOKEN, APP_BARRISTER_EMAIL_ONE))
            .thenReturn(OrganisationUser.builder().userIdentifier(BARRISTER_ID).build());
        when(systemUserService.getSysUserToken()).thenReturn(SYS_USER_TOKEN);
        CaseAssignmentUserRolesResource caseAssignmentUserRolesResource = getCaseAssignmentUserRolesResource();
        when(caseDataApiV2.getUserRoles(SYS_USER_TOKEN, TEST_SERVICE_TOKEN, List.of(CASE_ID)))
            .thenReturn(caseAssignmentUserRolesResource);

        CallbackRequest request = buildCallbackRequest();
        request.getCaseDetails().getData().put(APPLICANT_BARRISTER_COLLECTION, applicantBarristerCollection());

        ResponseEntity<GenericAboutToStartOrSubmitCallbackResponse> response =
            ccdCallbackController.ccdMidEvent(AUTH_TOKEN, request);

        assertNotNull(response.getBody());
        List errors = response.getBody().getErrors();
        assertThat(errors).isEmpty();
    }

    @Test
    void givenBarristerIsUnregistered_whenManageBarristerMidEvent_thenReturnCorrectError() {
        when(dataStoreClient.getUserRoles(AUTH_TOKEN, TEST_SERVICE_TOKEN, CASE_ID, TEST_USER_ID))
            .thenReturn(CaseAssignedUserRolesResource.builder()
                .caseAssignedUserRoles(List.of(CaseAssignedUserRole.builder().caseRole(APP_SOLICITOR_POLICY).build()))
                .build());
        when(authTokenGenerator.generate()).thenReturn(TEST_SERVICE_TOKEN);
        when(idamService.getIdamUserId(AUTH_TOKEN)).thenReturn(TEST_USER_ID);
        when(organisationApi.findUserByEmail(SYS_USER_TOKEN, TEST_SERVICE_TOKEN, APP_BARRISTER_EMAIL_ONE))
            .thenThrow(FeignException.NotFound.class);

        CallbackRequest request = buildCallbackRequest();
        request.getCaseDetails().getData().put(APPLICANT_BARRISTER_COLLECTION, applicantBarristerCollection());

        ResponseEntity<GenericAboutToStartOrSubmitCallbackResponse> response =
            ccdCallbackController.ccdMidEvent(AUTH_TOKEN, request);

        assertNotNull(response.getBody());
        List errors = response.getBody().getErrors();
        assertThat(errors).containsExactly(""" 
            Email address for Barrister is not registered with myHMCTS.
            They can register at https://manage-org.platform.hmcts.net/register-org/register""");
    }

    @Test
    void givenBarristerAlreadyRepresentsOpposingLitigant_whenManageBarristerMidEvent_thenReturnCorrectError() {
        when(dataStoreClient.getUserRoles(AUTH_TOKEN, TEST_SERVICE_TOKEN, CASE_ID, TEST_USER_ID))
            .thenReturn(CaseAssignedUserRolesResource.builder()
                .caseAssignedUserRoles(List.of(CaseAssignedUserRole.builder().caseRole(APP_SOLICITOR_POLICY).build()))
                .build());
        when(authTokenGenerator.generate()).thenReturn(TEST_SERVICE_TOKEN);
        when(idamService.getIdamUserId(AUTH_TOKEN)).thenReturn(TEST_USER_ID);
        when(organisationApi.findUserByEmail(SYS_USER_TOKEN, TEST_SERVICE_TOKEN, APP_BARRISTER_EMAIL_ONE))
            .thenReturn(OrganisationUser.builder().userIdentifier(RESP_SOL_ID).build());
        when(systemUserService.getSysUserToken()).thenReturn(SYS_USER_TOKEN);
        CaseAssignmentUserRolesResource caseAssignmentUserRolesResource = getCaseAssignmentUserRolesResource();
        when(caseDataApiV2.getUserRoles(SYS_USER_TOKEN, TEST_SERVICE_TOKEN, List.of(CASE_ID)))
            .thenReturn(caseAssignmentUserRolesResource);

        CallbackRequest request = buildCallbackRequest();
        request.getCaseDetails().getData().put(APPLICANT_BARRISTER_COLLECTION, applicantBarristerCollection());

        ResponseEntity<GenericAboutToStartOrSubmitCallbackResponse> response =
            ccdCallbackController.ccdMidEvent(AUTH_TOKEN, request);

        assertNotNull(response.getBody());
        assertThat(response.getBody().getErrors()).containsExactly("Barrister is already representing another party on this case");
        postalService.isRecipientResideOutsideOfUK(request.getCaseDetails().getData(), "APPLICANT");
    }

    @Test
    void givenValidRequest_whenManageBarristerAboutToSubmitAsSolicitor_thenProcess() {
        when(dataStoreClient.getUserRoles(AUTH_TOKEN, TEST_SERVICE_TOKEN, CASE_ID, TEST_USER_ID))
            .thenReturn(CaseAssignedUserRolesResource.builder()
                .caseAssignedUserRoles(List.of(CaseAssignedUserRole.builder().caseRole(RESP_SOLICITOR_POLICY).build()))
                .build());
        when(authTokenGenerator.generate()).thenReturn(TEST_SERVICE_TOKEN);
        when(idamService.getIdamUserId(AUTH_TOKEN)).thenReturn(TEST_USER_ID);
        when(idamService.getIdamFullName(AUTH_TOKEN)).thenReturn(SOLICITOR_NAME);
        when(organisationApi.findUserByEmail(SYS_USER_TOKEN, TEST_SERVICE_TOKEN, RESP_BARRISTER_EMAIL_ONE))
            .thenReturn(OrganisationUser.builder().userIdentifier(RESP_BARRISTER_ID).build());
        when(systemUserService.getSysUserToken()).thenReturn(SYS_USER_TOKEN);

        CallbackRequest request = buildCallbackRequest();
        request.getCaseDetails().getData().put(RESPONDENT_BARRISTER_COLLECTION, respondentBarristerCollection());

        ResponseEntity<GenericAboutToStartOrSubmitCallbackResponse> response =
            ccdCallbackController.ccdAboutToSubmit(AUTH_TOKEN, request);

        verify(caseDataApiV2).addCaseUserRoles(SYS_USER_TOKEN, TEST_SERVICE_TOKEN, caseAssignmentUserRolesRequest());

        List<RepresentationUpdateHistoryCollection> representationUpdateHistory =
            ((FinremCaseData) response.getBody().getData()).getRepresentationUpdateHistory();

        assertThat(representationUpdateHistory).hasSize(1);
        RepresentationUpdate update = representationUpdateHistory.getFirst().getValue();
        assertThat(update.getAdded()).isEqualTo(ChangedRepresentative.builder()
            .name(RESP_BARRISTER_NAME)
            .email(RESP_BARRISTER_EMAIL_ONE)
            .organisation(Organisation.builder().organisationID(RESP_BARR_ORG_ID).build())
            .build());
        assertThat(update.getBy()).isEqualTo(SOLICITOR_NAME);
        assertThat(update.getClientName()).isEqualTo("Jane Smith");
    }

    @Test
    void givenValidRequestAsCaseworker_whenManageBarristerAboutToSubmit_thenProcess() {
        when(dataStoreClient.getUserRoles(AUTH_TOKEN, TEST_SERVICE_TOKEN, CASE_ID, TEST_USER_ID))
            .thenReturn(CaseAssignedUserRolesResource.builder()
                .caseAssignedUserRoles(List.of(CaseAssignedUserRole.builder().caseRole(RESP_SOLICITOR_POLICY).build()))
                .build());
        when(authTokenGenerator.generate()).thenReturn(TEST_SERVICE_TOKEN);
        when(idamService.getIdamUserId(AUTH_TOKEN)).thenReturn(TEST_USER_ID);
        when(idamService.getIdamFullName(AUTH_TOKEN)).thenReturn(CASEWORKER_NAME);
        when(organisationApi.findUserByEmail(SYS_USER_TOKEN, TEST_SERVICE_TOKEN, RESP_BARRISTER_EMAIL_ONE))
            .thenReturn(OrganisationUser.builder().userIdentifier(RESP_BARRISTER_ID).build());
        when(systemUserService.getSysUserToken()).thenReturn(SYS_USER_TOKEN);

        CallbackRequest request = buildCallbackRequest();
        request.getCaseDetails().getData().put(RESPONDENT_BARRISTER_COLLECTION, respondentBarristerCollection());
        request.getCaseDetails().getData().put(CASE_ROLE, CASEWORKER_ROLE);
        request.getCaseDetails().getData().put(MANAGE_BARRISTER_PARTY, BarristerParty.RESPONDENT);

        ResponseEntity<GenericAboutToStartOrSubmitCallbackResponse> response =
            ccdCallbackController.ccdAboutToSubmit(AUTH_TOKEN, request);

        verify(caseDataApiV2).addCaseUserRoles(SYS_USER_TOKEN, TEST_SERVICE_TOKEN, caseAssignmentUserRolesRequest());

        assertNotNull(response.getBody());
        List<RepresentationUpdateHistoryCollection> representationUpdateHistory =
            ((FinremCaseData) response.getBody().getData()).getRepresentationUpdateHistory();

        assertThat(representationUpdateHistory).hasSize(1);
        RepresentationUpdate update = representationUpdateHistory.getFirst().getValue();
        assertThat(update.getAdded()).isEqualTo(ChangedRepresentative.builder()
            .name(RESP_BARRISTER_NAME)
            .email(RESP_BARRISTER_EMAIL_ONE)
            .organisation(Organisation.builder().organisationID(RESP_BARR_ORG_ID).build())
            .build());
        assertThat(update.getBy()).isEqualTo(CASEWORKER_NAME);
        assertThat(update.getClientName()).isEqualTo("Jane Smith");
    }

    @Test
    void givenValidRequest_WhenManageBarristerAddedSubmitted_thenProcess() {
        CaseDocument addedDocument = CaseDocument.builder().documentBinaryUrl(ADDED_BIN_URL).build();
        when(dataStoreClient.getUserRoles(AUTH_TOKEN, TEST_SERVICE_TOKEN, CASE_ID, TEST_USER_ID))
            .thenReturn(CaseAssignedUserRolesResource.builder()
                .caseAssignedUserRoles(List.of(CaseAssignedUserRole.builder().caseRole(APP_SOLICITOR_POLICY).build()))
                .build());
        when(authTokenGenerator.generate()).thenReturn(TEST_SERVICE_TOKEN);
        when(idamService.getIdamUserId(AUTH_TOKEN)).thenReturn(TEST_USER_ID);
        when(genericDocumentService.generateDocumentFromPlaceholdersMap(eq(AUTH_TOKEN), any(), any(), any(), eq(CONTESTED)))
            .thenReturn(addedDocument);
        when(organisationApi.findOrganisationByOrgId(any(), any(), any())).thenReturn(organisationsResponse());

        CallbackRequest request = buildCallbackRequest();
        request.getCaseDetails().getData().put(MANAGE_BARRISTER_PARTY, BarristerParty.APPLICANT);
        request.getCaseDetails().getData().put(APPLICANT_BARRISTER_COLLECTION, applicantBarristerCollection());

        ccdCallbackController.ccdSubmittedEvent(AUTH_TOKEN, request);

        verify(bulkPrintServiceAdapter).sendDocumentForPrint(eq(addedDocument), any(CaseDetails.class), any(), any());
        verify(emailService).sendConfirmationEmail(notificationRequestArgumentCaptor.capture(), eq(EmailTemplateNames.FR_BARRISTER_ACCESS_ADDED));

        NotificationRequest notificationRequest = notificationRequestArgumentCaptor.getValue();
        assertEquals(APP_BARR_ORG_ID, notificationRequest.getBarristerReferenceNumber());
    }

    @Test
    void givenValidRequest_WhenManageBarristerRemovedSubmitted_thenProcess() {
        CaseDocument removedDocument = CaseDocument.builder().documentBinaryUrl(REMOVED_BIN_URL).build();
        when(dataStoreClient.getUserRoles(AUTH_TOKEN, TEST_SERVICE_TOKEN, CASE_ID, TEST_USER_ID))
            .thenReturn(CaseAssignedUserRolesResource.builder()
                .caseAssignedUserRoles(List.of(CaseAssignedUserRole.builder().caseRole(APP_SOLICITOR_POLICY).build()))
                .build());
        when(authTokenGenerator.generate()).thenReturn(TEST_SERVICE_TOKEN);
        when(idamService.getIdamUserId(AUTH_TOKEN)).thenReturn(TEST_USER_ID);
        when(genericDocumentService.generateDocumentFromPlaceholdersMap(eq(AUTH_TOKEN), any(), any(), any(), eq(CONTESTED)))
            .thenReturn(removedDocument);
        when(organisationApi.findOrganisationByOrgId(any(), any(), any())).thenReturn(organisationsResponse());

        CallbackRequest request = buildCallbackRequest();
        request.getCaseDetails().getData().put(MANAGE_BARRISTER_PARTY, BarristerParty.APPLICANT);
        request.getCaseDetailsBefore().getData().put(APPLICANT_BARRISTER_COLLECTION, applicantBarristerCollection());

        ccdCallbackController.ccdSubmittedEvent(AUTH_TOKEN, request);

        verify(bulkPrintServiceAdapter).sendDocumentForPrint(eq(removedDocument), any(CaseDetails.class), any(), any());
        verify(emailService).sendConfirmationEmail(notificationRequestArgumentCaptor.capture(), eq(EmailTemplateNames.FR_BARRISTER_ACCESS_REMOVED));

        NotificationRequest notificationRequest = notificationRequestArgumentCaptor.getValue();
        assertEquals(APP_BARR_ORG_ID, notificationRequest.getBarristerReferenceNumber());
    }

    @Test
    void givenRepresentedApplicant_WhenManageBarristerAddedSubmitted_thenProcessWithoutLetter() {
        when(dataStoreClient.getUserRoles(AUTH_TOKEN, TEST_SERVICE_TOKEN, CASE_ID, TEST_USER_ID))
            .thenReturn(CaseAssignedUserRolesResource.builder()
                .caseAssignedUserRoles(List.of(CaseAssignedUserRole.builder().caseRole(APP_SOLICITOR_POLICY).build()))
                .build());
        when(authTokenGenerator.generate()).thenReturn(TEST_SERVICE_TOKEN);
        when(idamService.getIdamUserId(AUTH_TOKEN)).thenReturn(TEST_USER_ID);

        CallbackRequest request = buildCallbackRequest();
        request.getCaseDetails().getData().put(MANAGE_BARRISTER_PARTY, BarristerParty.APPLICANT);
        request.getCaseDetails().getData().put(APPLICANT_BARRISTER_COLLECTION, applicantBarristerCollection());
        request.getCaseDetails().getData().put(APPLICANT_REPRESENTED, YES_VALUE);

        ccdCallbackController.ccdSubmittedEvent(AUTH_TOKEN, request);

        verify(bulkPrintServiceAdapter, never()).sendDocumentForPrint(any(), any(CaseDetails.class), any(), any());
        verify(emailService).sendConfirmationEmail(notificationRequestArgumentCaptor.capture(), eq(EmailTemplateNames.FR_BARRISTER_ACCESS_ADDED));

        NotificationRequest notificationRequest = notificationRequestArgumentCaptor.getValue();
        assertEquals(APP_BARR_ORG_ID, notificationRequest.getBarristerReferenceNumber());
    }

    private CallbackRequest buildCallbackRequest() {
        CaseDetails caseDetails = caseDetailsFromResource("/fixtures/barristers/"
            + "manage-barrister-about-to-start.json", testObjectMapper);

        CaseDetails caseDetailsBefore = caseDetailsFromResource("/fixtures/barristers/"
            + "manage-barrister-about-to-start.json", testObjectMapper);

        return CallbackRequest.builder()
            .eventId(EventType.MANAGE_BARRISTER.getCcdType())
            .caseDetails(caseDetails)
            .caseDetailsBefore(caseDetailsBefore)
            .build();
    }

    private List<BarristerData> applicantBarristerCollection() {
        return List.of(BarristerData.builder()
            .barrister(barrister(APP_BARR_ORG_ID, "appBarrUserId", APP_BARRISTER_NAME, APP_BARRISTER_EMAIL_ONE))
            .build());
    }

    private List<BarristerData> respondentBarristerCollection() {
        return List.of(BarristerData.builder()
            .barrister(barrister(RESP_BARR_ORG_ID, "resBarrUserId", RESP_BARRISTER_NAME, RESP_BARRISTER_EMAIL_ONE))
            .build());
    }

    private CaseAssignmentUserRolesResource getCaseAssignmentUserRolesResource() {
        return CaseAssignmentUserRolesResource.builder()
            .caseAssignmentUserRoles(List.of(CaseAssignmentUserRole.builder()
                    .caseDataId(CASE_ID)
                    .caseRole(RESP_SOLICITOR_POLICY)
                    .userId(RESP_SOL_ID)
                    .build(),
                CaseAssignmentUserRole.builder()
                    .caseDataId(CASE_ID)
                    .caseRole(APP_SOLICITOR_POLICY)
                    .userId(TEST_USER_ID)
                    .build())).build();
    }

    private CaseAssignmentUserRolesRequest caseAssignmentUserRolesRequest() {
        return CaseAssignmentUserRolesRequest.builder()
            .caseAssignmentUserRolesWithOrganisation(List.of(
                CaseAssignmentUserRoleWithOrganisation.builder()
                    .caseDataId(CASE_ID)
                    .userId(RESP_BARRISTER_ID)
                    .caseRole(RESPONDENT_BARRISTER_ROLE)
                    .organisationId(RESP_BARR_ORG_ID)
                    .build()))
            .build();
    }

    private OrganisationsResponse organisationsResponse() {
        return OrganisationsResponse.builder()
            .name(APP_BARR_ORG_NAME)
            .build();
    }
}
