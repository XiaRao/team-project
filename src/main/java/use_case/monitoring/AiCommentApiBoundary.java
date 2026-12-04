package use_case.monitoring;
import use_case.common.ApiFailure;
public interface AiCommentApiBoundary { String generateComment(String markdownPrompt) throws ApiFailure; }
