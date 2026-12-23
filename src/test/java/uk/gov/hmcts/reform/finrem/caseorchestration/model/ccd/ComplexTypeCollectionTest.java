package uk.gov.hmcts.reform.finrem.caseorchestration.model.ccd;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.ExpectedException;

import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.junit.rules.ExpectedException.none;

public class ComplexTypeCollectionTest {

    @Rule
    public ExpectedException expectedException = none();

    private ComplexTypeCollection<ChildrenInfo> complexTypeCollection;

    @Before
    public void setUp() {
        complexTypeCollection = new ComplexTypeCollection<>();
    }

    @Test
    public void shouldBeAnEmptyList() {
        assertThat(complexTypeCollection.size(), is(0));
    }

    @Test
    public void addChildShouldGetAValidObject() {
        complexTypeCollection.addItem(ChildrenInfo.builder().name("John").build());

        assertThat(complexTypeCollection.size(), is(1));
        assertThat(complexTypeCollection.getItem(0).getName(), is("John"));
    }

    @Test
    public void shouldInstantiateCollectionWithExistingList() {
        List<ChildrenInfo> childInfoList = new ArrayList<>();
        childInfoList.add(ChildrenInfo.builder().name("Vera").build());
        childInfoList.add(ChildrenInfo.builder().name("Chuck").build());
        childInfoList.add(ChildrenInfo.builder().name("Dave").build());

        ComplexTypeCollection<ChildrenInfo> collection = new ComplexTypeCollection<>(childInfoList);

        assertThat(collection.size(), is(childInfoList.size()));
        assertThat(collection.getItem(0), equalTo(childInfoList.get(0)));
        assertThat(collection.getItem(1), equalTo(childInfoList.get(1)));
        assertThat(collection.getItem(2), equalTo(childInfoList.get(2)));
    }

    @Test
    public void addChildCanAddTheSameObjectManyTimes() {
        ChildrenInfo child = ChildrenInfo.builder().name("Adam").build();

        complexTypeCollection.addItem(child);
        complexTypeCollection.addItem(child);
        complexTypeCollection.addItem(child);

        assertThat(complexTypeCollection.size(), is(3));
        assertThat(complexTypeCollection.getItem(0), is(complexTypeCollection.getItem(1)));
        assertThat(complexTypeCollection.getItem(1), is(complexTypeCollection.getItem(2)));
    }

    @Test
    public void addChildAddsObjectsInOrder() {
        complexTypeCollection.addItem(ChildrenInfo.builder().name("Steven").build());
        complexTypeCollection.addItem(ChildrenInfo.builder().name("George").build());
        complexTypeCollection.addItem(ChildrenInfo.builder().name("Michael").build());

        assertThat(complexTypeCollection.size(), is(3));
        assertThat(complexTypeCollection.getItem(0).getName(), is("Steven"));
        assertThat(complexTypeCollection.getItem(1).getName(), is("George"));
        assertThat(complexTypeCollection.getItem(2).getName(), is("Michael"));
    }

    @Test
    public void getChildShouldThrowIllegalArgumentExceptionWhenIndexIsLessThan0() {
        expectedException.expect(IllegalArgumentException.class);
        expectedException.expectMessage("Index must not be less than 0");

        complexTypeCollection.getItem(-10);
    }

    @Test
    public void getItemShouldThrowIllegalArgumentExceptionWhenIndexIsGreaterThanSize() {
        expectedException.expect(IllegalArgumentException.class);
        expectedException.expectMessage("Index must not be greater than size of array");

        complexTypeCollection.getItem(1);
    }

    @Test
    public void getItemShouldThrowIllegalArgumentExceptionWhenIndexIsEqSize() {
        expectedException.expect(IllegalArgumentException.class);
        expectedException.expectMessage("Index must not be greater than size of array");

        complexTypeCollection.getItem(0);
    }

}
