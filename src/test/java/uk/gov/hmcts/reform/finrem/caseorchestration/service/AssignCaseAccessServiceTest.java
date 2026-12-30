package uk.gov.hmcts.reform.finrem.caseorchestration.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.junit.WireMockClassRule;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uk.gov.hmcts.reform.ccd.client.model.CaseDetails;
import uk.gov.hmcts.reform.ccd.client.model.CaseUser;
import uk.gov.hmcts.reform.finrem.caseorchestration.BaseServiceTest;
import uk.gov.hmcts.reform.finrem.caseorchestration.config.AssignCaseAccessServiceConfiguration;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.AssignCaseAccessRequestMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.AssignCaseAccessRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRole;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRoleWithOrganisation;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRolesRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRolesResource;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRolesResponse;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseRole;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseType;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.searchuserrole.SearchCaseAssignedUserRolesRequest;

import java.util.List;
import java.util.Set;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.delete;
import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.AUTH_TOKEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.TEST_CASE_ID;
import static uk.gov.hmcts.reform.finrem.caseorchestration.TestConstants.TEST_URL;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.APPLICANT;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.APPLICANT_BARRISTER_ROLE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.APP_SOLICITOR_POLICY;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTERVENER1;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTERVENER2;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTERVENER3;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTERVENER4;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTVR_SOLICITOR_1_POLICY;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTVR_SOLICITOR_2_POLICY;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTVR_SOLICITOR_3_POLICY;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTVR_SOLICITOR_4_POLICY;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.RESPONDENT_BARRISTER_ROLE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.RESP_SOLICITOR_POLICY;

public class AssignCaseAccessServiceTest extends BaseServiceTest {

    public static final String TEST_USER_ID = "someUserId";
    public static final String SOME_OTHER_USER_ID = "someOtherUserId";
    public static final String CASE_ID = "1234567890";
    private static final String CREATOR_ROLE = "[CREATOR]";
    private static final String ORG_ID = "otherID";
    private static final String ACA_ENDPOINT = TEST_URL + "?use_user_token=true";
    private static final String TEST_S2S_TOKEN = "someS2SToken";

    @Autowired
    private AssignCaseAccessService assignCaseAccessService;

    @MockitoBean
    private AssignCaseAccessServiceConfiguration assignCaseAccessServiceConfiguration;
    @MockitoBean
    private AssignCaseAccessRequestMapper assignCaseAccessRequestMapper;
    @MockitoBean
    private IdamService idamService;
    @MockitoBean
    private RestService restService;
    @MockitoBean
    private SystemUserService systemUserService;

    @ClassRule
    public static WireMockClassRule caseDataApi = new WireMockClassRule(4452);

    AssignCaseAccessRequest assignCaseAccessRequest;

    @Before
    public void setUp() {
        assignCaseAccessRequest = AssignCaseAccessRequest
            .builder()
            .case_id(TEST_CASE_ID)
            .case_type_id(CaseType.CONTESTED.getCcdType())
            .assignee_id(TEST_USER_ID)
            .build();

        when(idamService.getIdamUserId(AUTH_TOKEN)).thenReturn(TEST_USER_ID);
        when(assignCaseAccessRequestMapper.mapToAssignCaseAccessRequest(any(CaseDetails.class), eq(TEST_USER_ID)))
            .thenReturn(assignCaseAccessRequest);
        when(assignCaseAccessRequestMapper.mapToAssignCaseAccessRequest(any(FinremCaseDetails.class), eq(TEST_USER_ID)))
            .thenReturn(assignCaseAccessRequest);
        when(assignCaseAccessServiceConfiguration.getCaseAssignmentsUrl()).thenReturn(TEST_URL);
    }

    @Test
    public void assignCaseAccess() {
        CaseDetails caseDetails = buildCaseDetails();

        assignCaseAccessService.assignCaseAccess(caseDetails, AUTH_TOKEN);

        verify(idamService, times(1)).getIdamUserId(AUTH_TOKEN);
        verify(assignCaseAccessRequestMapper, times(1))
            .mapToAssignCaseAccessRequest(caseDetails, TEST_USER_ID);
        verify(assignCaseAccessServiceConfiguration, times(1)).getCaseAssignmentsUrl();
        verify(restService, times(1))
            .restApiPostCall(AUTH_TOKEN, ACA_ENDPOINT, assignCaseAccessRequest);
    }

    @Test
    public void assignCaseAccessWithFinremCaseDetails() {
        FinremCaseDetails finremCaseDetails = FinremCaseDetails.builder()
            .caseType(CaseType.CONTESTED)
            .id(123L)
            .build();

        assignCaseAccessService.assignCaseAccess(finremCaseDetails, AUTH_TOKEN);

        verify(idamService, times(1)).getIdamUserId(AUTH_TOKEN);
        verify(assignCaseAccessRequestMapper, times(1))
            .mapToAssignCaseAccessRequest(finremCaseDetails, TEST_USER_ID);
        verify(assignCaseAccessServiceConfiguration, times(1)).getCaseAssignmentsUrl();
        verify(restService, times(1))
            .restApiPostCall(AUTH_TOKEN, ACA_ENDPOINT, assignCaseAccessRequest);
    }

    @Test
    public void shouldReturnTrueIfCaseHasCreatorRole() throws JsonProcessingException {
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);

        caseDataApi.stubFor(get(urlEqualTo("/case-users?case_ids=123"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWhenCreatorOnCase()))));

        CaseDetails caseDetails = buildCaseDetails();
        assertTrue(assignCaseAccessService.isCreatorRoleActiveOnCase(caseDetails));
    }

    @Test
    public void shouldRevokeCreatorRoleWhenCreatorWasAppSolicitor() throws JsonProcessingException {
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);

        caseDataApi.stubFor(get(urlEqualTo("/case-users?case_ids=123"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWhenCreatorWasSolicitor()))));

        caseDataApi.stubFor(delete(urlEqualTo("/case-users"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(CaseAssignmentUserRolesResponse.builder()
                    .statusMessage("Success")
                    .build()))));

        CaseDetails caseDetails = buildCaseDetails();
        CaseAssignmentUserRolesResponse response = assignCaseAccessService.findAndRevokeCreatorRole(String.valueOf(caseDetails.getId()));
        assertThat(response.getStatusMessage()).isEqualTo("Success");
        response = assignCaseAccessService.findAndRevokeCreatorRole("123");
        assertThat(response.getStatusMessage()).isEqualTo("Success");
    }

    @Test
    public void shouldNotRevokeCreatorRoleWhenCreatorWasNotAppSolicitor() throws JsonProcessingException {
        CaseDetails caseDetails = buildCaseDetails();
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);

        caseDataApi.stubFor(get(urlEqualTo("/case-users?case_ids=123"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWhenCreatorWasNotSolicitor()))));

        CaseAssignmentUserRolesResponse response = assignCaseAccessService.findAndRevokeCreatorRole(String.valueOf(caseDetails.getId()));
        assertThat(response).isNull();
        response = assignCaseAccessService.findAndRevokeCreatorRole("123");
        assertThat(response).isNull();
    }

    @Test
    public void shouldReturnNullWhenNoCreator() throws JsonProcessingException {
        CaseDetails caseDetails = buildCaseDetails();
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);

        caseDataApi.stubFor(get(urlEqualTo("/case-users?case_ids=123"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWithNoCreatorRole()))));

        CaseAssignmentUserRolesResponse response = assignCaseAccessService.findAndRevokeCreatorRole(String.valueOf(caseDetails.getId()));
        assertThat(response).isNull();
        response = assignCaseAccessService.findAndRevokeCreatorRole("123");
        assertThat(response).isNull();
    }

    @Test
    public void shouldRevokeSpecifiedRoleWhenPresent() throws JsonProcessingException {
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);

        caseDataApi.stubFor(get(urlEqualTo("/case-users?case_ids=123"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWhenApplicantRoleOnCase()))));

        caseDataApi.stubFor(delete(urlEqualTo("/case-users"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(CaseAssignmentUserRolesResponse.builder()
                    .statusMessage("Success")
                    .build()))));

        CaseAssignmentUserRolesResponse response = assignCaseAccessService.findAndRevokeRole(
            "123",
            CaseRole.CITIZEN_APPLICANT.getCcdCode()
        );

        assertThat(response.getStatusMessage()).isEqualTo("Success");
    }

    @Test
    public void shouldRevokeAllMatchingRolesWhenMultiplePresent() throws JsonProcessingException {
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);

        CaseAssignmentUserRolesResource multipleApplicantRoles = CaseAssignmentUserRolesResource.builder()
            .caseAssignmentUserRoles(List.of(
                CaseAssignmentUserRole.builder()
                    .userId("user-1")
                    .caseRole(CaseRole.CITIZEN_APPLICANT.getCcdCode())
                    .build(),
                CaseAssignmentUserRole.builder()
                    .userId("user-2")
                    .caseRole(CaseRole.CITIZEN_APPLICANT.getCcdCode())
                    .build()
            ))
            .build();

        caseDataApi.stubFor(get(urlEqualTo("/case-users?case_ids=123"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(multipleApplicantRoles))));

        caseDataApi.stubFor(delete(urlEqualTo("/case-users"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(CaseAssignmentUserRolesResponse.builder()
                    .statusMessage("Success")
                    .build()))));

        CaseAssignmentUserRolesResponse response = assignCaseAccessService.findAndRevokeRole(
            "123",
            CaseRole.CITIZEN_APPLICANT.getCcdCode()
        );

        assertThat(response.getStatusMessage()).isEqualTo("Success");
        caseDataApi.verify(deleteRequestedFor(urlEqualTo("/case-users"))
            .withRequestBody(WireMock.matchingJsonPath("$.case_users[0].user_id", WireMock.equalTo("user-1")))
            .withRequestBody(WireMock.matchingJsonPath("$.case_users[1].user_id", WireMock.equalTo("user-2"))));
    }

    @Test
    public void shouldReturnNullWhenSpecifiedRoleIsNotPresent() throws JsonProcessingException {
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);

        caseDataApi.stubFor(get(urlEqualTo("/case-users?case_ids=123"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWhenApplicantRoleOnCase()))));

        CaseAssignmentUserRolesResponse response = assignCaseAccessService.findAndRevokeRole(
            "123",
            CaseRole.CITIZEN_RESPONDENT.getCcdCode()
        );

        assertThat(response).isNull();
        caseDataApi.verify(0, deleteRequestedFor(urlEqualTo("/case-users")));
    }

    @Test
    public void givenValidRequest_whenAddCaseRolesForUser_thenAddRoles() throws JsonProcessingException {
        final CaseUser caseUser = CaseUser.builder().caseRoles(Set.of(APPLICANT_BARRISTER_ROLE)).userId(TEST_USER_ID).build();
        caseDataApi.stubFor(put(urlEqualTo("/cases/" + CASE_ID + "/users/" + TEST_USER_ID))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(caseUser))));

        assignCaseAccessService.addCaseRolesForUser(CASE_ID, TEST_USER_ID, Set.of(APPLICANT_BARRISTER_ROLE), AUTH_TOKEN);

        WireMock.verify(putRequestedFor(urlMatching("/cases/1234567890/users/someUserId")));
    }

    @Test
    public void givenValidRequest_whenGrantCaseAccessForBarrister_thenGrantAccess() throws JsonProcessingException {
        final CaseAssignmentUserRoleWithOrganisation requestInfo =
            CaseAssignmentUserRoleWithOrganisation.builder()
                .caseDataId(CASE_ID)
                .userId(TEST_USER_ID)
                .organisationId(ORG_ID)
                .caseRole(APPLICANT_BARRISTER_ROLE)
                .build();

        final CaseAssignmentUserRolesRequest requestBody = CaseAssignmentUserRolesRequest.builder()
            .caseAssignmentUserRolesWithOrganisation(List.of(requestInfo))
            .build();

        caseDataApi.stubFor(post(urlEqualTo("/case-users"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(requestBody))));

        assignCaseAccessService.grantCaseRoleToUser(Long.parseLong(CASE_ID), TEST_USER_ID, APPLICANT_BARRISTER_ROLE, ORG_ID);

        WireMock.verify(postRequestedFor(urlMatching("/case-users")));
    }

    @Test
    public void givenValidRequest_whenRemoveCaseAccessForBarrister_thenRemoveAccess() throws JsonProcessingException {
        final CaseAssignmentUserRoleWithOrganisation requestInfo =
            CaseAssignmentUserRoleWithOrganisation.builder()
                .caseDataId(CASE_ID)
                .userId(TEST_USER_ID)
                .organisationId(ORG_ID)
                .caseRole(APPLICANT_BARRISTER_ROLE)
                .build();

        final CaseAssignmentUserRolesRequest requestBody = CaseAssignmentUserRolesRequest.builder()
            .caseAssignmentUserRolesWithOrganisation(List.of(requestInfo))
            .build();

        caseDataApi.stubFor(delete(urlEqualTo("/case-users"))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(requestBody))));

        assignCaseAccessService
            .removeCaseRoleToUser(Long.parseLong(CASE_ID), TEST_USER_ID, APPLICANT_BARRISTER_ROLE, ORG_ID);

        WireMock.verify(deleteRequestedFor(urlMatching("/case-users")));
    }

    @Test
    public void givenBarristerNotRepresentingOpposing_whenIsBarristerRepresentingOpposing_thenReturnFalse() throws JsonProcessingException {
        Set<String> opposingRoles = Set.of(RESP_SOLICITOR_POLICY, RESPONDENT_BARRISTER_ROLE);
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);

        caseDataApi.stubFor(get(urlEqualTo("/case-users?case_ids=" + TEST_CASE_ID))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWithNoCreatorRole()))));

        assertFalse(assignCaseAccessService.isLegalCounselRepresentingOpposingLitigant(SOME_OTHER_USER_ID, TEST_CASE_ID, opposingRoles));
    }

    @Test
    public void givenBarristerIsRepresentingOpposing_whenIsBarristerRepresentingOpposing_thenReturnTrue() throws JsonProcessingException {
        Set<String> opposingRoles = Set.of(RESP_SOLICITOR_POLICY, RESPONDENT_BARRISTER_ROLE);
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);

        caseDataApi.stubFor(get(urlEqualTo("/case-users?case_ids=" + TEST_CASE_ID))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWithNoCreatorRole()))));

        assertTrue(assignCaseAccessService.isLegalCounselRepresentingOpposingLitigant(TEST_USER_ID, TEST_CASE_ID, opposingRoles));
    }

    @Test
    public void shouldSearchForUserRoles() throws JsonProcessingException {

        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);

        caseDataApi.stubFor(post(urlEqualTo("/case-users/search")).withRequestBody(equalToJson(mapper.writeValueAsString(
                SearchCaseAssignedUserRolesRequest.builder()
                    .caseIds(List.of(TEST_CASE_ID))
                    .build())))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWhenCreatorWasSolicitor()))));

        List<CaseAssignmentUserRole> caseAssignmentUserRoles = assignCaseAccessService.searchUserRoles(TEST_CASE_ID).getCaseAssignmentUserRoles();
        assertEquals(2, caseAssignmentUserRoles.size());
        assertTrue(caseAssignmentUserRoles.stream().anyMatch(role -> role.getCaseRole().equals(APP_SOLICITOR_POLICY)));
    }

    @Test
    public void shouldFindActiveUserCaseRoleForIntervener1() throws JsonProcessingException {
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);
        caseDataApi.stubFor(post(urlEqualTo("/case-users/search")).withRequestBody(equalToJson(mapper.writeValueAsString(
                SearchCaseAssignedUserRolesRequest.builder()
                    .caseIds(List.of(TEST_CASE_ID))
                    .build())))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWheIntvr1SolOnCase()))));
        assertEquals(INTERVENER1, assignCaseAccessService.getActiveUser(TEST_CASE_ID, AUTH_TOKEN));
    }

    @Test
    public void shouldFindActiveUserCaseRoleForIntervener2() throws JsonProcessingException {
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);
        caseDataApi.stubFor(post(urlEqualTo("/case-users/search")).withRequestBody(equalToJson(mapper.writeValueAsString(
                SearchCaseAssignedUserRolesRequest.builder()
                    .caseIds(List.of(TEST_CASE_ID))
                    .build())))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWhenIntvr2SolOnCase()))));
        assertEquals(INTERVENER2, assignCaseAccessService.getActiveUser(TEST_CASE_ID, AUTH_TOKEN));
    }

    @Test
    public void shouldFindActiveUserCaseRoleForIntervener3() throws JsonProcessingException {
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);
        caseDataApi.stubFor(post(urlEqualTo("/case-users/search")).withRequestBody(equalToJson(mapper.writeValueAsString(
                SearchCaseAssignedUserRolesRequest.builder()
                    .caseIds(List.of(TEST_CASE_ID))
                    .build())))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWhenIntvr3SolOnCase()))));
        assertEquals(INTERVENER3, assignCaseAccessService.getActiveUser(TEST_CASE_ID, AUTH_TOKEN));
    }

    @Test
    public void shouldFindActiveUserCaseRoleForIntervener4() throws JsonProcessingException {
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);
        caseDataApi.stubFor(post(urlEqualTo("/case-users/search")).withRequestBody(equalToJson(mapper.writeValueAsString(
                SearchCaseAssignedUserRolesRequest.builder()
                    .caseIds(List.of(TEST_CASE_ID))
                    .build())))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWhenIntvr4SolOnCase()))));
        assertEquals(INTERVENER4, assignCaseAccessService.getActiveUser(TEST_CASE_ID, AUTH_TOKEN));
    }

    @Test
    public void shouldFindActiveUserCaseRoleForApplicant() throws JsonProcessingException {
        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);
        caseDataApi.stubFor(post(urlEqualTo("/case-users/search")).withRequestBody(equalToJson(mapper.writeValueAsString(
                SearchCaseAssignedUserRolesRequest.builder()
                    .caseIds(List.of(TEST_CASE_ID))
                    .build())))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWhenAppSolOnCase()))));
        assertEquals(APPLICANT, assignCaseAccessService.getActiveUser(TEST_CASE_ID, AUTH_TOKEN));
    }

    private CaseAssignmentUserRolesResource generateResourceWhenCreatorWasSolicitor() {
        List<CaseAssignmentUserRole> roles = List.of(
            CaseAssignmentUserRole.builder()
                .caseRole(CREATOR_ROLE)
                .caseDataId(TEST_CASE_ID)
                .userId(TEST_USER_ID).build(),
            CaseAssignmentUserRole.builder()
                .caseRole(APP_SOLICITOR_POLICY)
                .caseDataId(TEST_CASE_ID)
                .userId(TEST_USER_ID).build()
        );

        return CaseAssignmentUserRolesResource.builder().caseAssignmentUserRoles(roles).build();
    }

    private CaseAssignmentUserRolesResource generateResourceWhenCreatorOnCase() {
        List<CaseAssignmentUserRole> roles = List.of(
            CaseAssignmentUserRole.builder()
                .caseRole(CREATOR_ROLE)
                .caseDataId(TEST_CASE_ID)
                .userId(TEST_USER_ID).build()
        );

        return CaseAssignmentUserRolesResource.builder().caseAssignmentUserRoles(roles).build();
    }

    private CaseAssignmentUserRolesResource generateResourceWhenAppSolOnCase() {
        List<CaseAssignmentUserRole> roles = List.of(
            CaseAssignmentUserRole.builder()
                .caseRole(APP_SOLICITOR_POLICY)
                .caseDataId(TEST_CASE_ID)
                .userId(TEST_USER_ID).build()
            );

        return CaseAssignmentUserRolesResource.builder().caseAssignmentUserRoles(roles).build();
    }

    private CaseAssignmentUserRolesResource generateResourceWhenApplicantRoleOnCase() {
        List<CaseAssignmentUserRole> roles = List.of(
            CaseAssignmentUserRole.builder()
                .caseRole(CaseRole.CITIZEN_APPLICANT.getCcdCode())
                .caseDataId(TEST_CASE_ID)
                .userId(TEST_USER_ID)
                .build()
        );

        return CaseAssignmentUserRolesResource.builder().caseAssignmentUserRoles(roles).build();
    }

    private CaseAssignmentUserRolesResource generateResourceWheIntvr1SolOnCase() {
        List<CaseAssignmentUserRole> roles = List.of(
            CaseAssignmentUserRole.builder()
                .caseRole(INTVR_SOLICITOR_1_POLICY)
                .caseDataId(TEST_CASE_ID)
                .userId(TEST_USER_ID).build()
        );

        return CaseAssignmentUserRolesResource.builder().caseAssignmentUserRoles(roles).build();
    }

    private CaseAssignmentUserRolesResource generateResourceWhenIntvr2SolOnCase() {
        List<CaseAssignmentUserRole> roles = List.of(
            CaseAssignmentUserRole.builder()
                .caseRole(INTVR_SOLICITOR_2_POLICY)
                .caseDataId(TEST_CASE_ID)
                .userId(TEST_USER_ID).build()
        );

        return CaseAssignmentUserRolesResource.builder().caseAssignmentUserRoles(roles).build();
    }

    private CaseAssignmentUserRolesResource generateResourceWhenIntvr3SolOnCase() {
        List<CaseAssignmentUserRole> roles = List.of(
            CaseAssignmentUserRole.builder()
                .caseRole(INTVR_SOLICITOR_3_POLICY)
                .caseDataId(TEST_CASE_ID)
                .userId(TEST_USER_ID).build()
        );

        return CaseAssignmentUserRolesResource.builder().caseAssignmentUserRoles(roles).build();
    }

    private CaseAssignmentUserRolesResource generateResourceWhenIntvr4SolOnCase() {
        List<CaseAssignmentUserRole> roles = List.of(
            CaseAssignmentUserRole.builder()
                .caseRole(INTVR_SOLICITOR_4_POLICY)
                .caseDataId(TEST_CASE_ID)
                .userId(TEST_USER_ID).build()
        );

        return CaseAssignmentUserRolesResource.builder().caseAssignmentUserRoles(roles).build();
    }

    private CaseAssignmentUserRolesResource generateResourceWhenCreatorWasNotSolicitor() {
        List<CaseAssignmentUserRole> roles = List.of(
            CaseAssignmentUserRole.builder()
                .caseRole(CREATOR_ROLE)
                .caseDataId(TEST_CASE_ID)
                .userId(TEST_USER_ID).build(),
            CaseAssignmentUserRole.builder()
                .caseRole(APP_SOLICITOR_POLICY)
                .caseDataId(TEST_CASE_ID)
                .userId(ORG_ID).build()
        );

        return CaseAssignmentUserRolesResource.builder().caseAssignmentUserRoles(roles).build();
    }

    private CaseAssignmentUserRolesResource generateResourceWithNoCreatorRole() {
        List<CaseAssignmentUserRole> roles = List.of(
            CaseAssignmentUserRole.builder()
                .caseRole(RESP_SOLICITOR_POLICY)
                .caseDataId(TEST_CASE_ID)
                .userId(TEST_USER_ID).build(),
            CaseAssignmentUserRole.builder()
                .caseRole(APP_SOLICITOR_POLICY)
                .caseDataId(TEST_CASE_ID)
                .userId(ORG_ID).build()
        );

        return CaseAssignmentUserRolesResource.builder().caseAssignmentUserRoles(roles).build();
    }

    @Test
    public void retrieveAllCaseRoles() throws JsonProcessingException {

        when(systemUserService.getSysUserToken()).thenReturn(TEST_S2S_TOKEN);

        caseDataApi.stubFor(post(urlEqualTo("/case-users/search")).withRequestBody(equalToJson(mapper.writeValueAsString(
                SearchCaseAssignedUserRolesRequest.builder()
                    .caseIds(List.of(TEST_CASE_ID))
                    .build())))
            .willReturn(aResponse()
                .withStatus(HttpStatus.OK.value())
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withBody(mapper.writeValueAsString(generateResourceWhenCreatorWasSolicitor()))));

        List<CaseAssignmentUserRole> caseAssignmentUserRoles = assignCaseAccessService.getAllCaseRole(TEST_CASE_ID);
        assertEquals(2, caseAssignmentUserRoles.size());
        assertTrue(caseAssignmentUserRoles.stream().anyMatch(role -> role.getCaseRole().equals(APP_SOLICITOR_POLICY)));
        assertTrue(caseAssignmentUserRoles.stream().anyMatch(role -> role.getCaseRole().equals(CREATOR_ROLE)));
    }
}
