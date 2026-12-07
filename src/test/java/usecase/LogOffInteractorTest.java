package usecase;
import entity.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import usecase.support.*;
import static usecase.support.InteractorTestData.*;
import usecase.common.*;
import usecase.logoff.*;
import usecase.session.NotAuthenticated;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class LogOffInteractorTest {
    FakeUsers users; FakeSession session; OutputRecorder output; StudentTaskUser owner;
    @BeforeEach void setup() {
        users = new FakeUsers(); session = new FakeSession(); output = new OutputRecorder();
        owner = new StudentUserFactory().createStudentUser("student", "password", Country.CA);
        users.accounts.put(owner.getUniqueUserId(), owner); session.setCurrentUserUniqueId(owner.getUniqueUserId());
    }
    void assertSuccess() {
        assertEquals(1, output.successes);
        assertEquals(0, output.failures);
        assertEquals(0, output.storageFailures);
    }
    @Test void logoutClearsSharedSessionWithoutStorageWrites() {
        StudentTask original = task(owner, 0);
        output.onSuccess = () -> assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
        new LogOffInteractor(session, output).execute(new LogOffInputData());
        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId); assertNotNull(output.logout); assertEquals(0, users.writes);
        assertEquals("You are now logged off.", output.logout.confirmation);
        assertSame(original, owner.getTask(1));
        assertEquals(2, owner.studentTaskFactory.getNextTaskUniqueId());
        assertEquals(0, users.reads);
        assertSuccess();
    }

    @Test void logoutWithoutActiveSessionStillReportsSuccess() {
        session.clearUser();

        new LogOffInteractor(session, output).execute(new LogOffInputData());

        assertThrows(NotAuthenticated.class, session::getCurrentUserUniqueId);
        assertEquals("You are now logged off.", output.logout.confirmation);
        assertEquals(0, users.reads);
        assertEquals(0, users.writes);
        assertSuccess();
    }
}
