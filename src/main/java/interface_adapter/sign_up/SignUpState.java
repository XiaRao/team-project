package interface_adapter.sign_up;
import entity.Country;
import use_case.common.ErrorOutputData;
public final class SignUpState {
    public final String username, password;
    public final Country country;
    public final ErrorOutputData error;
    public SignUpState() { this("", "", Country.CA, null); }
    public SignUpState(String username, String password, Country country, ErrorOutputData error) {
        this.username = username; this.password = password; this.country = country; this.error = error;
    }
    public SignUpState withDraft(String username, String password, Country country) { return new SignUpState(username, password, country, error); }
    public SignUpState withError(ErrorOutputData error) { return new SignUpState(username, password, country, error); }
}
