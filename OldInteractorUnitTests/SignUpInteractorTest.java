package use_case.sign_up;

import data_access.InMemoryUserDataAccess;
import entity.Country;
import entity.DifficultyLevel;
import entity.StudentTask;
import entity.StudentTaskUser;
import entity.StudentUserFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class SignUpInteractorTest {
    private static final String USERNAME = "student";
    private static final String PASSWORD = "test-password";

    private final InMemoryUserDataAccess dao = new InMemoryUserDataAccess();
    private final StudentUserFactory userFactory = new StudentUserFactory(dao.getNextUniqueId());
    private final RecordingPresenter presenter = new RecordingPresenter();
    private final SignUpInteractor interactor = new SignUpInteractor(dao, presenter, userFactory);

    @Test
    void successfullyRegistersAndSavesUser() {
        interactor.execute(new SignUpInputData(USERNAME, PASSWORD, Country.US));

        StudentTaskUser savedUser = dao.findByUsername(USERNAME).orElseThrow();
        assertTrue(dao.existsByUsername(USERNAME));
        assertEquals(USERNAME, savedUser.getUsername());
        assertEquals(PASSWORD, savedUser.getPassword());
        assertEquals(Country.US, savedUser.getCountryCode());
        assertEquals(1, savedUser.getUniqueUserId());
        assertTrue(savedUser.getTasks().isEmpty());
        assertEquals(2, dao.getNextUniqueId());
        assertEquals(2, userFactory.getNextUniqueId());

        assertEquals(1, presenter.successCalls);
        assertEquals(0, presenter.failureCalls);
        assertNull(presenter.error);
        assertNotNull(presenter.result);
        assertEquals(savedUser.getUniqueUserId(), presenter.result.getUniqueUserId());
        assertEquals(savedUser.getUsername(), presenter.result.getUsername());

        StudentTask firstTask = savedUser.studentTaskFactory.createStudentTask(
                "Assignment", "", LocalDate.of(2026, 12, 10),
                2.0, (byte) 0, DifficultyLevel.AVERAGE);
        assertEquals(1, firstTask.getUniqueTaskId());
        assertEquals(savedUser.getUniqueUserId(), firstTask.getUniqueUserId());
    }

    @Test
    void rejectsDuplicateUsername() {
        StudentTaskUser existingUser = userFactory.createStudentUser(USERNAME, PASSWORD, Country.CA);
        assertTrue(dao.saveUser(existingUser, userFactory.getNextUniqueId()));

        interactor.execute(new SignUpInputData(USERNAME, "another-test-password", Country.US));

        assertFailure(presenter, "Username already exists.");
        assertSame(existingUser, dao.findByUsername(USERNAME).orElseThrow());
        assertEquals(Country.CA, existingUser.getCountryCode());
        assertEquals(PASSWORD, existingUser.getPassword());
        assertEquals(2, dao.getNextUniqueId());
        assertEquals(2, userFactory.getNextUniqueId());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rejectsMissingOrBlankUsername(String username) {
        interactor.execute(new SignUpInputData(username, PASSWORD, Country.CA));

        assertFailure(presenter, "Username is required.");
        assertFalse(dao.existsByUsername(username));
        assertEquals(1, dao.getNextUniqueId());
        assertEquals(1, userFactory.getNextUniqueId());
    }

    @ParameterizedTest
    @NullAndEmptySource
    void rejectsMissingPassword(String password) {
        interactor.execute(new SignUpInputData(USERNAME, password, Country.CA));

        assertFailure(presenter, "Password is required.");
        assertFalse(dao.existsByUsername(USERNAME));
        assertEquals(1, dao.getNextUniqueId());
        assertEquals(1, userFactory.getNextUniqueId());
    }

    @Test
    void rejectsMissingCountry() {
        interactor.execute(new SignUpInputData(USERNAME, PASSWORD, null));

        assertFailure(presenter, "Please select a country.");
        assertFalse(dao.existsByUsername(USERNAME));
        assertEquals(1, dao.getNextUniqueId());
        assertEquals(1, userFactory.getNextUniqueId());
    }

    @Test
    void allocatesDistinctIdsForConsecutiveRegistrations() {
        interactor.execute(new SignUpInputData(USERNAME, PASSWORD, Country.CA));
        interactor.execute(new SignUpInputData("anotherStudent", PASSWORD, Country.US));

        StudentTaskUser first = dao.findByUsername(USERNAME).orElseThrow();
        StudentTaskUser second = dao.findByUsername("anotherStudent").orElseThrow();
        assertEquals(1, first.getUniqueUserId());
        assertEquals(2, second.getUniqueUserId());
        assertEquals(Country.CA, first.getCountryCode());
        assertEquals(Country.US, second.getCountryCode());
        assertEquals(3, dao.getNextUniqueId());
        assertEquals(3, userFactory.getNextUniqueId());
        assertEquals(2, presenter.successCalls);
        assertEquals(0, presenter.failureCalls);
        assertEquals(second.getUniqueUserId(), presenter.result.getUniqueUserId());
    }

    @Test
    void reportsStorageFailureAndAllowsRetry() {
        InMemoryUserDataAccess failOnceDao = new InMemoryUserDataAccess() {
            private boolean firstAttempt = true;

            @Override
            public synchronized boolean saveUser(StudentTaskUser user, int nextUniqueId) {
                if (firstAttempt) {
                    firstAttempt = false;
                    return false;
                }
                return super.saveUser(user, nextUniqueId);
            }
        };
        SignUpInteractor firstAttempt = new SignUpInteractor(failOnceDao, presenter, userFactory);
        firstAttempt.execute(new SignUpInputData(USERNAME, PASSWORD, Country.CA));

        assertFailure(presenter, "Account could not be created.");
        assertFalse(failOnceDao.existsByUsername(USERNAME));
        assertEquals(1, failOnceDao.getNextUniqueId());

        RecordingPresenter retryPresenter = new RecordingPresenter();
        SignUpInteractor retry = new SignUpInteractor(failOnceDao, retryPresenter, userFactory);
        retry.execute(new SignUpInputData(USERNAME, PASSWORD, Country.CA));

        assertEquals(1, retryPresenter.successCalls);
        assertEquals(0, retryPresenter.failureCalls);
        assertEquals(2, failOnceDao.findByUsername(USERNAME).orElseThrow().getUniqueUserId());
        assertEquals(3, failOnceDao.getNextUniqueId());
    }

    @Test
    void reportsExhaustedUserIds() {
        StudentUserFactory exhaustedFactory = new StudentUserFactory(Integer.MAX_VALUE);
        SignUpInteractor exhausted = new SignUpInteractor(dao, presenter, exhaustedFactory);

        exhausted.execute(new SignUpInputData(USERNAME, PASSWORD, Country.CA));

        assertFailure(presenter, "No more user IDs can be generated.");
        assertFalse(dao.existsByUsername(USERNAME));
        assertEquals(1, dao.getNextUniqueId());
    }

    @Test
    void rejectsDuplicateUserIdEvenIfUsernameIsAvailable() {
        StudentTaskUser existingUser = userFactory.createStudentUser(USERNAME, PASSWORD, Country.CA);
        assertTrue(dao.saveUser(existingUser, userFactory.getNextUniqueId()));

        // A separate stale factory would allocate the same user ID.
        StudentUserFactory staleFactory = new StudentUserFactory();
        SignUpInteractor stale = new SignUpInteractor(dao, presenter, staleFactory);
        stale.execute(new SignUpInputData("anotherStudent", PASSWORD, Country.US));

        assertFailure(presenter, "Account could not be created.");
        assertFalse(dao.existsByUsername("anotherStudent"));
        assertSame(existingUser, dao.findByUsername(USERNAME).orElseThrow());
        assertEquals(2, dao.getNextUniqueId());
    }

    @Test
    void daoRejectsDuplicateUsernameAtSaveTime() {
        StudentTaskUser existingUser = userFactory.createStudentUser(USERNAME, PASSWORD, Country.CA);
        assertTrue(dao.saveUser(existingUser, userFactory.getNextUniqueId()));
        StudentTaskUser duplicate = userFactory.createStudentUser(USERNAME, PASSWORD, Country.US);

        assertFalse(dao.saveUser(duplicate, userFactory.getNextUniqueId()));

        assertSame(existingUser, dao.findByUsername(USERNAME).orElseThrow());
        assertEquals(2, dao.getNextUniqueId());
    }

    @Test
    void daoRejectsInvalidOrRegressingIdCounter() {
        StudentUserFactory restoredFactory = new StudentUserFactory(5);
        StudentTaskUser existingUser = restoredFactory.createStudentUser(USERNAME, PASSWORD, Country.CA);

        assertFalse(dao.saveUser(existingUser, existingUser.getUniqueUserId()));
        assertFalse(dao.existsByUsername(USERNAME));
        assertEquals(1, dao.getNextUniqueId());

        assertTrue(dao.saveUser(existingUser, restoredFactory.getNextUniqueId()));
        StudentUserFactory staleFactory = new StudentUserFactory(2);
        StudentTaskUser otherUser = staleFactory.createStudentUser("anotherStudent", PASSWORD, Country.US);

        assertFalse(dao.saveUser(otherUser, staleFactory.getNextUniqueId()));
        assertFalse(dao.existsByUsername("anotherStudent"));
        assertSame(existingUser, dao.findByUsername(USERNAME).orElseThrow());
        assertEquals(6, dao.getNextUniqueId());
    }

    private static void assertFailure(RecordingPresenter presenter, String expectedMessage) {
        assertEquals(0, presenter.successCalls);
        assertEquals(1, presenter.failureCalls);
        assertNull(presenter.result);
        assertEquals(expectedMessage, presenter.error);
    }

    private static class RecordingPresenter implements SignUpOutputBoundary {
        private SignUpOutputData result;
        private String error;
        private int successCalls;
        private int failureCalls;

        @Override
        public void prepareSuccessView(SignUpOutputData outputData) {
            result = outputData;
            successCalls++;
        }

        @Override
        public void prepareFailView(String message) {
            error = message;
            failureCalls++;
        }
    }
}
