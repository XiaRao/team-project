package usecase.support;

import usecase.common.ApiFailure;
import usecase.monitoring.AiCommentApiBoundary;

/** Records the prompt and supplies an AI response or failure without network calls. */
public final class FakeAiCommentApi implements AiCommentApiBoundary {
    public String response = "Comment";
    public boolean fail;
    public int calls;
    public String prompt;

    @Override public String generateComment(String markdownPrompt) throws ApiFailure {
        calls++;
        prompt = markdownPrompt;
        if (fail) throw new ApiFailure("AI unavailable");
        return response;
    }
}
