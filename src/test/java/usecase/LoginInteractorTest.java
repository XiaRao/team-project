package usecase;
import entity.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import usecase.support.*;
import static usecase.support.InteractorTestData.*;
import usecase.common.*;
import usecase.login.*;
import usecase.session.NotAuthenticated;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class LoginInteractorTest {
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
    @Test void loginPublishesOnlyAfterRestorationAndUpdatesTheSharedSession() {
        output.onSuccess = () -> assertEquals(1, session.getCurrentUserUniqueId());
        session.clearUser(); new LoginInteractor(users, session, output).execute(new LoginInputData("student", "password"));
        assertEquals(1, session.getCurrentUserUniqueId()); assertEquals(1, output.login.userId); assertEquals(0, users.writes);
        assertEquals("student", output.login.username);
        assertEquals("You are now logged in.", output.login.confirmation);
        assertEquals(List.of(1), users.loadedUserIds);
        assertSuccess();
    }
    @ParameterizedTest @CsvSource({"student, wrong", "missing, password"})
    void badCredentialsPreserveSession(String username, String password) {
        session.setCurrentUserUniqueId(99); new LoginInteractor(users, session, output).execute(new LoginInputData(username, password));
        assertEquals(99, session.getCurrentUserUniqueId()); assertEquals("Invalid username or password.", output.error.message()); assertEquals(0, output.successes);
        assertTrue(users.loadedUserIds.isEmpty());
        assertEquals(0, users.writes);
        assertBusinessFailure();
    }
    @Test void restorationFailureDoesNotPartiallyLogIn() {
        session.clearUser(); users.failLoad = true;
        new LoginInteractor(users, session, output).execute(new LoginInputData("student", "password"));
        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId); assertEquals(StorageFailure.Operation.READ, output.storage.operation);
        assertEquals(0, users.writes);
        assertStorageFailure(StorageFailure.Operation.READ);
    }
    @Test void loginReadFailurePreservesPreviousSession() {
        session.setCurrentUserUniqueId(99); users.failRead = true;
        new LoginInteractor(users, session, output).execute(new LoginInputData("student", "password"));
        assertEquals(99, session.getCurrentUserUniqueId()); assertNotNull(output.storage);
        assertTrue(users.loadedUserIds.isEmpty());
        assertEquals(0, users.writes);
        assertStorageFailure(StorageFailure.Operation.READ);
    }
    @Test void loginCanReuseTheSameInteractorForDifferentAccountsWithoutAllocatingIds() {
        StudentUserFactory factory = new StudentUserFactory(8);
        StudentTaskUser restored = factory.restoreStudentUser(7, "returning", "secret", Country.US, List.of(), 12);
        StudentTask saved = restored.studentTaskFactory.restoreStudentTask(9, "Saved", "details",
                LocalDate.of(2026, 12, 1), 3.5, (byte) 40, DifficultyLevel.EASY);
        restored.addTask(saved);
        users.accounts.put(7, restored);
        LoginInteractor login = new LoginInteractor(users, session, output);

        login.execute(new LoginInputData("student", "password"));
        login.execute(new LoginInputData("returning", "secret"));

        assertEquals(7, session.getCurrentUserUniqueId());
        assertEquals(7, output.login.userId);
        assertEquals("returning", output.login.username);
        assertEquals(List.of(1, 7), users.loadedUserIds);
        assertEquals(Country.US, restored.getCountryCode());
        assertSame(saved, restored.getTask(9));
        assertEquals(12, restored.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(8, factory.getNextUniqueId());
        assertEquals(0, users.writes);
        assertEquals(2, output.successes);
        assertEquals(0, output.failures + output.storageFailures);
    }

    @Test void loginAcceptsBlankCredentials() {
        StudentTaskUser blank = new StudentUserFactory(2).createStudentUser("", "", Country.US);
        users.accounts.put(2, blank);
        session.clearUser();

        new LoginInteractor(users, session, output).execute(new LoginInputData("", ""));

        assertEquals(2, session.getCurrentUserUniqueId());
        assertEquals(2, output.login.userId);
        assertEquals("", output.login.username);
        assertEquals(List.of(2), users.loadedUserIds);
        assertEquals(0, users.writes);
        assertSuccess();
    }
}
