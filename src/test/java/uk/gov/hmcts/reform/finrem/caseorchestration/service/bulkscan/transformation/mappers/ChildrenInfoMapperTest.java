package uk.gov.hmcts.reform.finrem.caseorchestration.service.bulkscan.transformation.mappers;

import org.junit.jupiter.api.Test;
import uk.gov.hmcts.reform.bsp.common.model.shared.in.OcrDataField;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.ChildrenInfo;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.ComplexTypeCollection;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.Gender;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class ChildrenInfoMapperTest {

    @Test
    void shouldMapChildrenInfo() {
        Map<String, Object> modifiedMap = new HashMap<>();

        ChildrenInfoMapper.applyMappings(List.of(
            field("NameOfChild1", "Johny Bravo"),
            field("GenderChild1", "Male"),
            field("DateOfBirthChild1", "12/03/2000"),
            field("RelationshipToApplicantChild1", "son"),
            field("RelationshipToRespondentChild1", "SON"),
            field("CountryOfResidenceChild1", "New Zeeland"),
            field("NameOfChild2", "Anne Shirley"),
            field("GenderChild2", "Female"),
            field("DateOfBirthChild2", "12/03/1895"),
            field("RelationshipToApplicantChild2", "daughter"),
            field("RelationshipToRespondentChild2", "Daughter"),
            field("CountryOfResidenceChild2", "Canada")
        ), modifiedMap);

        ComplexTypeCollection<ChildrenInfo> children = childrenInfo(modifiedMap);

        assertEquals(2, children.size());
        assertChild(children.getItem(0), "Johny Bravo", LocalDate.of(2000, 3, 12),
            Gender.MALE, "son", "SON", "New Zeeland");
        assertChild(children.getItem(1), "Anne Shirley", LocalDate.of(1895, 3, 12),
            Gender.FEMALE, "daughter", "Daughter", "Canada");
    }

    @Test
    void shouldDefaultGenderToNotGivenWhenGenderIsBlank() {
        Map<String, Object> modifiedMap = new HashMap<>();

        ChildrenInfoMapper.applyMappings(List.of(
            field("NameOfChild1", "Bilbo Baggins"),
            field("GenderChild1", ""),
            field("DateOfBirthChild1", "12/03/2000"),
            field("RelationshipToApplicantChild1", "son"),
            field("RelationshipToRespondentChild1", "SON"),
            field("CountryOfResidenceChild1", "New Zeeland")
        ), modifiedMap);

        ChildrenInfo child = childrenInfo(modifiedMap).getItem(0);

        assertEquals(Gender.NOT_GIVEN, child.getGender());
    }

    @Test
    void shouldNotMapChildWhenAllChildFieldsAreBlank() {
        Map<String, Object> modifiedMap = new HashMap<>();

        ChildrenInfoMapper.applyMappings(List.of(
            field("NameOfChild1", ""),
            field("GenderChild1", ""),
            field("DateOfBirthChild1", ""),
            field("RelationshipToApplicantChild1", ""),
            field("RelationshipToRespondentChild1", ""),
            field("CountryOfResidenceChild1", "")
        ), modifiedMap);

        assertFalse(modifiedMap.containsKey("childrenInfo"));
    }

    @Test
    void shouldMapChildWhenNameFieldIsMissingButOtherChildFieldIsPopulated() {
        Map<String, Object> modifiedMap = new HashMap<>();

        ChildrenInfoMapper.applyMappings(List.of(
            field("GenderChild1", "Male"),
            field("DateOfBirthChild1", "12/03/2000"),
            field("RelationshipToApplicantChild1", "son"),
            field("RelationshipToRespondentChild1", "SON"),
            field("CountryOfResidenceChild1", "New Zeeland")
        ), modifiedMap);

        ComplexTypeCollection<ChildrenInfo> children = childrenInfo(modifiedMap);

        assertEquals(1, children.size());
        assertChild(children.getItem(0), "", LocalDate.of(2000, 3, 12), Gender.MALE,
            "son", "SON", "New Zeeland");
    }

    @Test
    void shouldMapSecondChildWhenFirstChildIsEmpty() {
        Map<String, Object> modifiedMap = new HashMap<>();

        ChildrenInfoMapper.applyMappings(List.of(
            field("NameOfChild1", ""),
            field("DateOfBirthChild1", ""),
            field("GenderChild1", ""),
            field("RelationshipToApplicantChild1", ""),
            field("RelationshipToRespondentChild1", ""),
            field("CountryOfResidenceChild1", ""),
            field("NameOfChild2", "Child Two"),
            field("DateOfBirthChild2", "02/02/2002")
        ), modifiedMap);

        ComplexTypeCollection<ChildrenInfo> children = childrenInfo(modifiedMap);

        assertEquals(1, children.size());
        assertChild(children.getItem(0), "Child Two", LocalDate.of(2002, 2, 2),
            Gender.NOT_GIVEN, "", "", "");
    }

    @Test
    void shouldIgnoreChildFieldsWithNoNumericIndex() {
        Map<String, Object> modifiedMap = new HashMap<>();

        ChildrenInfoMapper.applyMappings(List.of(
            field("NameOfChild", "No index"),
            field("DateOfBirthChildA", "12/03/2000")
        ), modifiedMap);

        assertFalse(modifiedMap.containsKey("childrenInfo"));
    }

    @Test
    void shouldMapChildWhenNameFieldIsBlankButOtherChildFieldIsPopulated() {
        Map<String, Object> modifiedMap = new HashMap<>();

        ChildrenInfoMapper.applyMappings(List.of(
            field("NameOfChild1", ""),
            field("DateOfBirthChild1", "12/03/2000")
        ), modifiedMap);

        ChildrenInfo child = childrenInfo(modifiedMap).getItem(0);

        assertEquals("", child.getName());
        assertEquals(LocalDate.of(2000, 3, 12), child.getDateOfBirth());
        assertEquals(Gender.NOT_GIVEN, child.getGender());
    }

    @Test
    void shouldLeaveDateOfBirthNullWhenDateOfBirthIsBlank() {
        Map<String, Object> modifiedMap = new HashMap<>();

        ChildrenInfoMapper.applyMappings(List.of(
            field("NameOfChild1", "Frodo Baggins"),
            field("GenderChild1", "notGiven"),
            field("DateOfBirthChild1", ""),
            field("RelationshipToApplicantChild1", "son"),
            field("RelationshipToRespondentChild1", "SON"),
            field("CountryOfResidenceChild1", "The Shire")
        ), modifiedMap);

        ChildrenInfo child = childrenInfo(modifiedMap).getItem(0);

        assertNull(child.getDateOfBirth());
        assertEquals(Gender.NOT_GIVEN, child.getGender());
    }

    private static OcrDataField field(String name, String value) {
        return new OcrDataField(name, value);
    }

    @SuppressWarnings("unchecked")
    private static ComplexTypeCollection<ChildrenInfo> childrenInfo(Map<String, Object> modifiedMap) {
        return (ComplexTypeCollection<ChildrenInfo>) modifiedMap.get("childrenInfo");
    }

    private static void assertChild(ChildrenInfo child, String name, LocalDate dateOfBirth, Gender gender,
                                    String relationshipToApplicant, String relationshipToRespondent,
                                    String countryOfResidence) {
        assertEquals(name, child.getName());
        assertEquals(dateOfBirth, child.getDateOfBirth());
        assertEquals(gender, child.getGender());
        assertEquals(relationshipToApplicant, child.getRelationshipToApplicant());
        assertEquals(relationshipToRespondent, child.getRelationshipToRespondent());
        assertEquals(countryOfResidence, child.getCountryOfResidence());
    }
}
