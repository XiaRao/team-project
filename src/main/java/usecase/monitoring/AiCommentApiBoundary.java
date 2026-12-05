package usecase.monitoring;

import usecase.common.ApiFailure;

/** Defines the external AI service used to generate monitoring advice. */
public interface AiCommentApiBoundary {
  /** Generates advice from a rendered Markdown prompt. */
  String generateComment(String markdownPrompt) throws ApiFailure;
}
