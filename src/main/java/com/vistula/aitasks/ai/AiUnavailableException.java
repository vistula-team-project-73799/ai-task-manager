package com.vistula.aitasks.ai;

// The AI could not give a usable answer: disabled, timeout, HTTP error or invalid output.
// The caller falls back to the rule-based suggester.
public class AiUnavailableException extends RuntimeException {
    public AiUnavailableException(String message) {
        super(message);
    }

    public AiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
