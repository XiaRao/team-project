package usecase.common;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Carries general or field-specific validation errors to a presenter. */
public final class ErrorOutputData {
  public final Map<String, String> fieldErrors;

  /** Creates an error containing one general message. */
  public ErrorOutputData(String message) {
    this(Collections.singletonMap("general", message));
  }

  /** Creates an error containing field-specific messages. */
  public ErrorOutputData(Map<String, String> fieldErrors) {
    this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
  }

  /** Returns all error messages as displayable text. */
  public String message() {
    return String.join("\n", fieldErrors.values());
  }
}
