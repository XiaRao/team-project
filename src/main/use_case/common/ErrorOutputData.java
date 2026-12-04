package use_case.common;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
public final class ErrorOutputData {
    public final Map<String, String> fieldErrors;
    public ErrorOutputData(String message) { this(Collections.singletonMap("general", message)); }
    public ErrorOutputData(Map<String, String> fieldErrors) {
        this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }
    public String message() { return String.join("\n", fieldErrors.values()); }
}
