package use_case.sign_up;
import entity.StudentTaskUser;
public interface SignUpUserDataAccessInterface {
    boolean existsByUsername(String username);
    void saveUser(StudentTaskUser candidate, int proposedNextUserId);
}
