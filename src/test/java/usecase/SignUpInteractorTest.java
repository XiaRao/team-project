package usecase;
import entity.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import usecase.support.*;
import static usecase.support.InteractorTestData.*;
import usecase.common.*;
import usecase.signup.*;
import usecase.session.NotAuthenticated;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class SignUpInteractorTest {
    FakeUsers users; FakeSession session; OutputRecorder output; StudentTaskUser owner;
    @BeforeEach void setup() {
        users = new FakeUsers(); session = new FakeSession(); output = new OutputRecorder();
        owner = new StudentUserFactory().createStudentUser("student", "password", Country.CA);
        users.accounts.put(owner.getUniqueUserId(), owner); session.setCurrentUserUniqueId(owner.getUniqueUserId());
    }
    void assertBusinessFailure() {
        assertEquals(1, output.failures);
        assertEquals(0, output.storageFailures);
        assertEquals(0, output.successes);
    }
    void assertStorageFailure(StorageFailure.Operation operation) {
        assertEquals(operation, output.storage.operation);
        assertEquals(1, output.storageFailures);
        assertEquals(0, output.failures);
        assertEquals(0, output.successes);
    }
    void assertSuccess() {
        assertEquals(1, output.successes);
        assertEquals(0, output.failures);
        assertEquals(0, output.storageFailures);
    }
    @Test void signupAcceptsBlankCredentialsWithoutLoggingIn() {
        session.clearUser(); StudentUserFactory factory = new StudentUserFactory(2);
        users.beforeWrite = () -> assertEquals(2, factory.getNextUniqueId());
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("", "", Country.US));
        assertEquals(2, output.signup.userId); assertEquals(3, factory.getNextUniqueId()); assertEquals(3, users.savedCounter);
        assertEquals(1, users.writtenUser.studentTaskFactory.getNextTaskUniqueId()); assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
        assertEquals("", users.writtenUser.getUsername());
        assertEquals("", users.writtenUser.getPassword());
        assertEquals(Country.US, users.writtenUser.getCountryCode());
        assertTrue(users.writtenUser.getTasks().isEmpty());
        assertEquals("Account created successfully.", output.signup.confirmation);
        assertSuccess();
    }
    @Test void signupRejectsDuplicateBeforeAllocating() {
        StudentUserFactory factory = new StudentUserFactory(2);
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("student", "other", Country.CA));
        assertEquals("Username already exists.", output.error.message()); assertEquals(2, factory.getNextUniqueId()); assertEquals(0, users.writes);
        assertBusinessFailure();
    }
    @Test void signupMissingCountryDoesNotReadOrAllocate() {
        StudentUserFactory factory = new StudentUserFactory(2);
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("new", "", null));
        assertTrue(output.error.fieldErrors.containsKey("country")); assertEquals(0, users.reads); assertEquals(2, factory.getNextUniqueId());
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }
    @Test void signupWriteFailureClosesMementoBeforeWarning() {
        StudentUserFactory factory = new StudentUserFactory(2); users.failWrite = true;
        output.onFailure = () -> { assertEquals(2, factory.getNextUniqueId()); try (UserFactory.CounterMemento ignored = factory.beginCounterChange()) { } };
        SignUpInteractor interactor = new SignUpInteractor(users, factory, output);
        interactor.execute(new SignUpInputData("new", "", Country.CA));
        assertEquals(StorageFailure.Operation.WRITE, output.storage.operation); assertFalse(users.accounts.containsKey(2));
        assertStorageFailure(StorageFailure.Operation.WRITE);
        assertNull(users.writtenUser);
        assertEquals(0, users.savedCounter);
    }
    @Test void signupReadFailureDoesNotWriteOrAllocate() {
        users.failRead = true; StudentUserFactory factory = new StudentUserFactory(2);
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("new", "", Country.CA));
        assertEquals(2, factory.getNextUniqueId()); assertEquals(StorageFailure.Operation.READ, output.storage.operation);
        assertEquals(0, users.writes);
        assertStorageFailure(StorageFailure.Operation.READ);
    }
    @Test void signupExhaustionClosesCounterBeforeReportingFailure() {
        StudentUserFactory factory = new StudentUserFactory(Integer.MAX_VALUE);
        output.onFailure = () -> {
            try (UserFactory.CounterMemento ignored = factory.beginCounterChange()) { }
        };
        new SignUpInteractor(users, factory, output).execute(new SignUpInputData("new", "", Country.CA));
        assertNotNull(output.error); assertEquals(0, users.writes);
        assertEquals(Integer.MAX_VALUE, factory.getNextUniqueId());
        assertBusinessFailure();
    }
    @Test void signupPreservesSuppliedCredentialsAndPublishesAfterCounterCommit() {
        StudentUserFactory factory = new StudentUserFactory(2);
        users.beforeWrite = () -> {
            assertFalse(users.accounts.containsKey(2));
            assertEquals(2, factory.getNextUniqueId());
        };
        output.onSuccess = () -> {
            assertEquals(3, factory.getNextUniqueId());
            assertSame(users.writtenUser, users.accounts.get(2));
        };

        new SignUpInteractor(users, factory, output)
                .execute(new SignUpInputData(" new student ", " secret ", Country.US));

        assertEquals(" new student ", users.writtenUser.getUsername());
        assertEquals(" secret ", users.writtenUser.getPassword());
        assertEquals(Country.US, users.writtenUser.getCountryCode());
        assertEquals(" new student ", output.signup.username);
        assertEquals(3, users.savedCounter);
        assertEquals(1, session.getCurrentUserUniqueId());
        assertSuccess();
    }

    @Test void signupAllocatesDistinctIdsForConsecutiveRegistrations() {
        StudentUserFactory factory = new StudentUserFactory(2);
        SignUpInteractor interactor = new SignUpInteractor(users, factory, output);
        interactor.execute(new SignUpInputData("first", "password", Country.CA));
        interactor.execute(new SignUpInputData("second", "password", Country.US));

        StudentTaskUser first = users.accounts.get(2);
        StudentTaskUser second = users.accounts.get(3);
        assertEquals("first", first.getUsername());
        assertEquals("second", second.getUsername());
        assertEquals(Country.CA, first.getCountryCode());
        assertEquals(Country.US, second.getCountryCode());
        assertEquals(1, first.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(1, second.studentTaskFactory.getNextTaskUniqueId());
        assertTrue(first.getTasks().isEmpty());
        assertTrue(second.getTasks().isEmpty());
        assertEquals(4, factory.getNextUniqueId());
        assertEquals(4, users.savedCounter);
        assertSame(second, users.writtenUser);
        assertEquals(3, output.signup.userId);
        assertEquals("second", output.signup.username);
        assertEquals(2, users.writes);
        assertEquals(2, output.successes);
        assertEquals(0, output.failures + output.storageFailures);
    }

    @Test void signupCanRetryWithTheSameUnconsumedId() {
        StudentUserFactory factory = new StudentUserFactory(2);
        SignUpInteractor interactor = new SignUpInteractor(users, factory, output);
        users.failWrite = true;
        interactor.execute(new SignUpInputData("new", "", Country.CA));
        assertStorageFailure(StorageFailure.Operation.WRITE);
        assertEquals(2, factory.getNextUniqueId());
        assertFalse(users.accounts.containsKey(2));

        users.failWrite = false;
        interactor.execute(new SignUpInputData("new", "", Country.CA));

        assertEquals(2, output.signup.userId);
        assertSame(users.writtenUser, users.accounts.get(2));
        assertEquals(3, factory.getNextUniqueId());
        assertEquals(3, users.savedCounter);
        assertEquals(1, output.successes);
        assertEquals(1, output.storageFailures);
        assertEquals(0, output.failures);
    }
}
