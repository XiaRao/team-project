package use_case.sign_up;
public final class SignUpInputData {
    public final String username;
    public final String password;
    public final entity.Country country;
    public SignUpInputData(String username, String password, entity.Country country) {
        this.username = username;
        this.password = password;
        this.country = country;
    }
}
