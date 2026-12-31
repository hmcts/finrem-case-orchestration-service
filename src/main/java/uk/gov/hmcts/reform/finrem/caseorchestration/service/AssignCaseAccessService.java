package uk.gov.hmcts.reform.finrem.caseorchestration.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.authorisation.generators.AuthTokenGenerator;
import uk.gov.hmcts.reform.ccd.client.model.AboutToStartOrSubmitCallbackResponse;
import uk.gov.hmcts.reform.ccd.client.model.CaseDetails;
import uk.gov.hmcts.reform.ccd.client.model.CaseUser;
import uk.gov.hmcts.reform.finrem.caseorchestration.client.CaseAssignmentApi;
import uk.gov.hmcts.reform.finrem.caseorchestration.client.CaseDataApiV2;
import uk.gov.hmcts.reform.finrem.caseorchestration.config.AssignCaseAccessServiceConfiguration;
import uk.gov.hmcts.reform.finrem.caseorchestration.error.GrantCaseAccessException;
import uk.gov.hmcts.reform.finrem.caseorchestration.mapper.AssignCaseAccessRequestMapper;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.AssignCaseAccessRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.DecisionRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRole;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRoleWithOrganisation;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRolesRequest;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRolesResource;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseAssignmentUserRolesResponse;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CaseRole;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.FinremCaseDetails;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.searchuserrole.SearchCaseAssignedUserRolesRequest;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static uk.gov.hmcts.reform.finrem.caseorchestration.config.CacheConfiguration.APPLICATION_SCOPED_CACHE_MANAGER;
import static uk.gov.hmcts.reform.finrem.caseorchestration.config.CacheConfiguration.USER_ROLES_CACHE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.APPLICANT;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.APP_SOLICITOR_POLICY;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTERVENER1;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTERVENER2;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTERVENER3;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.INTERVENER4;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.CCDConfigConstant.RESPONDENT;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.IntervenerConstant.INTERVENER_FOUR;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.IntervenerConstant.INTERVENER_THREE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.intervener.IntervenerType.INTERVENER_ONE;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.intervener.IntervenerType.INTERVENER_TWO;

@Service
@Slf4j
@RequiredArgsConstructor
public class AssignCaseAccessService {

    private static final String CREATOR_ROLE = CaseRole.CREATOR.getCcdCode();
    private final AssignCaseAccessServiceConfiguration assignCaseAccessServiceConfiguration;
    private final AssignCaseAccessRequestMapper assignCaseAccessRequestMapper;
    private final IdamService idamService;
    private final RestService restService;
    private final CaseAssignmentApi caseAssignmentApi;
    private final AuthTokenGenerator serviceAuthTokenGenerator;
    private final CaseDataApiV2 caseDataApi;
    private final SystemUserService systemUserService;

    public void assignCaseAccess(CaseDetails caseDetails, String authorisationToken) {
        String userId = idamService.getIdamUserId(authorisationToken);
        AssignCaseAccessRequest assignCaseAccessRequest = assignCaseAccessRequestMapper.mapToAssignCaseAccessRequest(caseDetails, userId);
        String url = assignCaseAccessServiceConfiguration.getCaseAssignmentsUrl()
            + "?use_user_token=true";

        restService.restApiPostCall(
            authorisationToken,
            url,
            assignCaseAccessRequest
        );
    }

    public void assignCaseAccess(FinremCaseDetails finremCaseDetails, String authorisationToken) {
        String userId = idamService.getIdamUserId(authorisationToken);
        AssignCaseAccessRequest assignCaseAccessRequest = assignCaseAccessRequestMapper.mapToAssignCaseAccessRequest(finremCaseDetails, userId);
        String url = assignCaseAccessServiceConfiguration.getCaseAssignmentsUrl()
            + "?use_user_token=true";

        restService.restApiPostCall(
            authorisationToken,
            url,
            assignCaseAccessRequest
        );
    }

    public AboutToStartOrSubmitCallbackResponse applyDecision(String authToken, CaseDetails caseDetails) {
        return caseAssignmentApi.applyDecision(authToken, serviceAuthTokenGenerator.generate(),
            DecisionRequest.decisionRequest(caseDetails));
    }

    public void addCaseRolesForUser(String caseId, String userId, Set<String> caseRoles, String userAuthToken) {
        final CaseUser caseUser = CaseUser.builder().userId(userId).caseRoles(caseRoles).build();
        log.info("Grant case roles {} to user {} for Case ID: {}", caseRoles, userId, caseId);

        caseDataApi.updateCaseRolesForUser(
            userAuthToken,
            serviceAuthTokenGenerator.generate(),
            caseId,
            userId,
            caseUser);
    }

    public void removeCaseRoleToUser(Long caseId, String userId, String caseRole, String orgId) {
        removeCaseAccess(caseId, Set.of(userId), caseRole, orgId);
        log.info("User {} removed {} from Case ID: {}", userId, caseRole, caseId);
    }

    private void removeCaseAccess(Long caseId, Set<String> users, String caseRole, String orgId) {
        try {
            log.info("about to start removing case access for users {}", users);
            CaseAssignmentUserRolesRequest removeCaseAssignedUserRolesRequest =
                getCaseAssignmentUserRolesRequest(caseId, users, caseRole, orgId);

            caseDataApi.removeCaseUserRoles(systemUserService.getSysUserToken(), serviceAuthTokenGenerator.generate(),
                removeCaseAssignedUserRolesRequest);
        } catch (FeignException ex) {
            log.error("Could not assign the users to the case", ex);
            throw new GrantCaseAccessException(caseId, users, caseRole);
        }
    }

    private CaseAssignmentUserRolesRequest getCaseAssignmentUserRolesRequest(Long caseId, Set<String> users, String caseRole, String orgId) {
        final List<CaseAssignmentUserRoleWithOrganisation> caseAssignedRoles = users.stream()
            .map(user -> buildCaseAssignedUserRoles(caseId, caseRole, orgId, user))
            .toList();

        return CaseAssignmentUserRolesRequest.builder()
            .caseAssignmentUserRolesWithOrganisation(caseAssignedRoles)
            .build();
    }

    public void grantCaseRoleToUser(Long caseId, String userId, String caseRole, String orgId) {
        grantCaseAccess(caseId, Set.of(userId), caseRole, orgId);
        log.info("User {} granted {} to Case ID: {}", userId, caseRole, caseId);
    }

    private void grantCaseAccess(Long caseId, Set<String> users, String caseRole, String orgId) {
        try {
            log.info("about to start granting case access for users {}", users);
            CaseAssignmentUserRolesRequest addCaseAssignedUserRolesRequest =
                getCaseAssignmentUserRolesRequest(caseId, users, caseRole, orgId);

            caseDataApi.addCaseUserRoles(systemUserService.getSysUserToken(), serviceAuthTokenGenerator.generate(),
                addCaseAssignedUserRolesRequest);
        } catch (FeignException ex) {
            log.error("Could not assign the users to the case", ex);
            throw new GrantCaseAccessException(caseId, users, caseRole);
        }
    }

    private CaseAssignmentUserRoleWithOrganisation buildCaseAssignedUserRoles(Long caseId,
                                                                              String caseRole,
                                                                              String organisationId,
                                                                              String userId) {
        return CaseAssignmentUserRoleWithOrganisation.builder()
            .caseDataId(caseId.toString())
            .organisationId(organisationId)
            .userId(userId)
            .caseRole(caseRole)
            .build();
    }

    /**
     * Finds and revokes the creator role for the case with the given ID.
     *
     * @param caseIdInString the ID of the case, as a string
     * @return a response containing the result of the creator role revocation
     */
    public CaseAssignmentUserRolesResponse findAndRevokeCreatorRole(String caseIdInString) {
        return findAndRevokeRole(caseIdInString, CaseRole.CREATOR.getCcdCode());
    }

    /**
     * Finds and revokes a role for the case with the given ID.
     *
     * @param caseIdInString the ID of the case, as a string
     * @param roleToRevoke   the CCD case role to revoke
     * @return a response containing the result of the role revocation, or {@code null} if no matching
     *     assignments were found
     */
    public CaseAssignmentUserRolesResponse findAndRevokeRole(String caseIdInString, String roleToRevoke) {
        log.info("Going to find and revoke {} role for Case ID: {}", roleToRevoke, caseIdInString);
        List<CaseAssignmentUserRole> allRoles = getUserRoles(caseIdInString)
            .getCaseAssignmentUserRoles();

        if (allRoles.isEmpty()) {
            log.info("No user roles found for Case ID: {}", caseIdInString);
            return null;
        }

        List<CaseAssignmentUserRole> caseAssignments = getCaseRoles(allRoles, roleToRevoke);

        if (caseAssignments.isEmpty()) {
            log.info("No {} role found for Case ID: {}", roleToRevoke, caseIdInString);
            return null;
        }

        List<CaseAssignmentUserRole> usersToRemove = getUsersToRemove(caseAssignments, allRoles, roleToRevoke);

        if (usersToRemove.isEmpty()) {
            log.info("No {} role found for Case ID: {}", roleToRevoke, caseIdInString);
            return null;
        }

        log.info("Attempting to revoke {} role for case {}", roleToRevoke, caseIdInString);
        return revokeRoles(caseIdInString, usersToRemove, roleToRevoke);
    }

    public boolean isCreatorRoleActiveOnCase(CaseDetails caseDetails) {
        log.info("About to start searching for creator role for Case ID: {}", caseDetails.getId());
        List<CaseAssignmentUserRole> allRoles = getUserRoles(caseDetails.getId().toString())
            .getCaseAssignmentUserRoles();
        List<CaseAssignmentUserRole> creatorRoles = getCaseRoles(allRoles, CaseRole.CREATOR.getCcdCode());

        if (creatorRoles.isEmpty()) {
            log.info("No creator role found for Case ID: {}", caseDetails.getId());
            return false;
        } else {
            return true;
        }
    }

    public boolean isLegalCounselRepresentingOpposingLitigant(String userId,
                                                              String caseId,
                                                              Set<String> opposingCaseRoles) {
        final List<CaseAssignmentUserRole> allRoleAssignments = getUserRoles(caseId).getCaseAssignmentUserRoles();

        final Predicate<CaseAssignmentUserRole> isBarristerRepresentingOpposingLitigant = roleAssignment ->
            opposingCaseRoles.stream().anyMatch(opposingRole -> opposingRole.equals(roleAssignment.getCaseRole()))
                && roleAssignment.getUserId().equals(userId);

        return allRoleAssignments.stream().anyMatch(isBarristerRepresentingOpposingLitigant);
    }

    @Cacheable(cacheManager = APPLICATION_SCOPED_CACHE_MANAGER, cacheNames = USER_ROLES_CACHE)
    public CaseAssignmentUserRolesResource getUserRoles(String caseId) {
        return caseDataApi.getUserRoles(
            systemUserService.getSysUserToken(),
            serviceAuthTokenGenerator.generate(),
            List.of(caseId));
    }

    public CaseAssignmentUserRolesResource searchUserRoles(String caseId) {
        return caseDataApi.searchCaseUserRoles(
            systemUserService.getSysUserToken(),
            serviceAuthTokenGenerator.generate(),
            SearchCaseAssignedUserRolesRequest.builder().caseIds(List.of(caseId)).build());
    }

    private List<CaseAssignmentUserRole> getCaseRoles(List<CaseAssignmentUserRole> allRoles, String roleToRevoke) {
        return allRoles.stream()
            .filter(role -> role.getCaseRole().equalsIgnoreCase(roleToRevoke))
            .toList();
    }

    private List<CaseAssignmentUserRole> getUsersToRemove(List<CaseAssignmentUserRole> caseAssignments,
                                                          List<CaseAssignmentUserRole> allRoles,
                                                          String roleToRevoke) {
        if (!CREATOR_ROLE.equalsIgnoreCase(roleToRevoke)) {
            return caseAssignments;
        }

        final Predicate<CaseAssignmentUserRole> creatorWasApplicantSolicitor = solicitorRole ->
            solicitorRole.getUserId().equals(caseAssignments.getFirst().getUserId())
                && solicitorRole.getCaseRole().equals(APP_SOLICITOR_POLICY);

        return allRoles.stream()
            .filter(creatorWasApplicantSolicitor)
            .toList();
    }

    private CaseAssignmentUserRolesResponse revokeRoles(String caseId,
                                                        List<CaseAssignmentUserRole> usersToRemove,
                                                        String roleToRevoke) {

        CaseAssignmentUserRolesRequest revokeAccessRequest = CaseAssignmentUserRolesRequest.builder()
            .caseAssignmentUserRolesWithOrganisation(buildRevokeAccessRequest(caseId, usersToRemove, roleToRevoke))
            .build();

        CaseAssignmentUserRolesResponse response = caseDataApi.removeCaseUserRoles(
            systemUserService.getSysUserToken(),
            serviceAuthTokenGenerator.generate(),
            revokeAccessRequest);

        log.info("{} - CCD response after revoke role access request: {}", caseId, response);
        return response;
    }

    private List<CaseAssignmentUserRoleWithOrganisation> buildRevokeAccessRequest(String caseId,
                                                                                  List<CaseAssignmentUserRole> usersToRemove,
                                                                                  String roleToRevoke) {
        return usersToRemove.stream()
            .map(user -> CaseAssignmentUserRoleWithOrganisation.builder()
                .caseDataId(caseId)
                .caseRole(roleToRevoke)
                .userId(user.getUserId())
                .build())
            .toList();
    }

    public String getActiveUserCaseRole(final String caseId, final String userAuthorisation) {
        log.info("retrieve active user case role for Case ID: {}", caseId);
        String idamUserId = idamService.getIdamUserId(userAuthorisation);

        CaseAssignmentUserRolesResource rolesResource = searchUserRoles(caseId);
        if (rolesResource != null) {
            List<CaseAssignmentUserRole> allRoles = rolesResource.getCaseAssignmentUserRoles();
            log.info("All roles {} for Case ID: {}", allRoles, caseId);
            List<CaseAssignmentUserRole> activeRole = allRoles.stream().filter(role -> role.getUserId().equals(idamUserId)).toList();
            if (!activeRole.isEmpty()) {
                log.info("Active Role {} for Case ID: {}", activeRole, caseId);
                String caseRole = activeRole.get(0).getCaseRole();
                log.info("case role found {} for Case ID: {}", caseRole, caseId);
                return caseRole;
            }
        }
        return "case";
    }

    public String getActiveUser(String caseId, String userAuthorisation) {
        String logMessage = "Logged in user role {} on Case ID: {}";
        String activeUserCaseRole = getActiveUserCaseRole(caseId, userAuthorisation);
        if (activeUserCaseRole.contains(CaseRole.APP_SOLICITOR.getCcdCode())) {
            log.info(logMessage, APPLICANT, caseId);
            return APPLICANT;
        } else if (activeUserCaseRole.contains(CaseRole.RESP_SOLICITOR.getCcdCode())) {
            log.info(logMessage, RESPONDENT, caseId);
            return RESPONDENT;
        } else if (activeUserCaseRole.contains(CaseRole.INTVR_SOLICITOR_1.getCcdCode())
            || activeUserCaseRole.contains(CaseRole.INTVR_BARRISTER_1.getCcdCode())) {
            log.info(logMessage, INTERVENER_ONE, caseId);
            return INTERVENER1;
        } else if (activeUserCaseRole.contains(CaseRole.INTVR_SOLICITOR_2.getCcdCode())
            || activeUserCaseRole.contains(CaseRole.INTVR_BARRISTER_2.getCcdCode())) {
            log.info(logMessage, INTERVENER_TWO, caseId);
            return INTERVENER2;
        } else if (activeUserCaseRole.contains(CaseRole.INTVR_SOLICITOR_3.getCcdCode())
            || activeUserCaseRole.contains(CaseRole.INTVR_BARRISTER_3.getCcdCode())) {
            log.info(logMessage, INTERVENER_THREE, caseId);
            return INTERVENER3;
        } else if (activeUserCaseRole.contains(CaseRole.INTVR_SOLICITOR_4.getCcdCode())
            || activeUserCaseRole.contains(CaseRole.INTVR_BARRISTER_4.getCcdCode())) {
            log.info(logMessage, INTERVENER_FOUR, caseId);
            return INTERVENER4;
        }
        return activeUserCaseRole;
    }

    public List<CaseAssignmentUserRole> getAllCaseRole(final String caseId) {
        log.info("retrieve all case role for Case ID: {}", caseId);
        CaseAssignmentUserRolesResource rolesResource = searchUserRoles(caseId);
        if (rolesResource != null) {
            return rolesResource.getCaseAssignmentUserRoles();
        }
        return Collections.emptyList();
    }
}
