package uk.gov.hmcts.reform.finrem.caseorchestration.service.bulkscan.transformation.mappers;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import uk.gov.hmcts.reform.bsp.common.model.shared.in.OcrDataField;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.ChildrenInfo;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.ComplexTypeCollection;
import uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.Gender;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static uk.gov.hmcts.reform.bsp.common.mapper.GenericMapper.getValueFromOcrDataFields;
import static uk.gov.hmcts.reform.bsp.common.utils.BulkScanCommonHelper.transformFormDateIntoCcdDate;
import static uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd.Gender.NOT_GIVEN;
import static uk.gov.hmcts.reform.finrem.caseorchestration.service.bulkscan.transformation.mappers.ChildrenInfoMapper.Fields.COUNTRY;
import static uk.gov.hmcts.reform.finrem.caseorchestration.service.bulkscan.transformation.mappers.ChildrenInfoMapper.Fields.DOB;
import static uk.gov.hmcts.reform.finrem.caseorchestration.service.bulkscan.transformation.mappers.ChildrenInfoMapper.Fields.GENDER;
import static uk.gov.hmcts.reform.finrem.caseorchestration.service.bulkscan.transformation.mappers.ChildrenInfoMapper.Fields.NAME_OF_CHILD;
import static uk.gov.hmcts.reform.finrem.caseorchestration.service.bulkscan.transformation.mappers.ChildrenInfoMapper.Fields.RELATION_TO_APPLICANT;
import static uk.gov.hmcts.reform.finrem.caseorchestration.service.bulkscan.transformation.mappers.ChildrenInfoMapper.Fields.RELATION_TO_RESPONDENT;

@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ChildrenInfoMapper {

    // XBP currently always include child info for 2 children, with/without empty values
    private static final int MAX_CHILDREN = 2;

    public static void applyMappings(List<OcrDataField> ocrDataFields, Map<String, Object> modifiedMap) {
        ComplexTypeCollection<ChildrenInfo> children = new ComplexTypeCollection<>();
        for (int i = 1; i <= MAX_CHILDREN; i++) {
            mapChild(i, ocrDataFields).ifPresent(children::addItem);
        }

        if (!children.isEmpty()) {
            modifiedMap.put("childrenInfo", children);
        }
    }

    private static Optional<ChildrenInfo> mapChild(int index, List<OcrDataField> ocrDataFields) {
        String name = getValueOrEmptyString(index, ocrDataFields, NAME_OF_CHILD);
        String childsDob = getValueOrEmptyString(index, ocrDataFields, DOB);
        String gender = getValueOrEmptyString(index, ocrDataFields, GENDER);
        String relationshipToApplicant = getValueOrEmptyString(index, ocrDataFields, RELATION_TO_APPLICANT);
        String relationshipToRespondent = getValueOrEmptyString(index, ocrDataFields, RELATION_TO_RESPONDENT);
        String country = getValueOrEmptyString(index, ocrDataFields, COUNTRY);

        if (Stream.of(name, childsDob, gender, relationshipToApplicant, relationshipToRespondent, country)
            .allMatch(StringUtils::isBlank)) {
            return Optional.empty();
        }

        return Optional.of(ChildrenInfo.builder()
            .name(name)
            .dateOfBirth(StringUtils.isNotBlank(childsDob)
                ? LocalDate.parse(transformFormDateIntoCcdDate("childInfo" + index + ".dateOfBirth", childsDob))
                : null)
            .gender(StringUtils.isNotBlank(gender) ? Gender.forValue(gender) : NOT_GIVEN)
            .relationshipToApplicant(relationshipToApplicant)
            .relationshipToRespondent(relationshipToRespondent)
            .countryOfResidence(country)
            .build());
    }

    private static String getValueOrEmptyString(int index, List<OcrDataField> ocrDataFields, String fieldPrefix) {
        return getValueFromOcrDataFields(fieldPrefix + index, ocrDataFields).orElse(StringUtils.EMPTY);
    }

    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    public static class Fields {
        public static final String NAME_OF_CHILD = "NameOfChild";
        public static final String GENDER = "GenderChild";
        public static final String DOB = "DateOfBirthChild";
        public static final String RELATION_TO_APPLICANT = "RelationshipToApplicantChild";
        public static final String RELATION_TO_RESPONDENT = "RelationshipToRespondentChild";
        public static final String COUNTRY = "CountryOfResidenceChild";
    }
}
