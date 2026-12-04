package use_case.login;
import use_case.persistence.UserLoader;
public interface LoginDataAccessInterface extends UserLoader {
    AccountCredentials findByUsername(String username);
}
