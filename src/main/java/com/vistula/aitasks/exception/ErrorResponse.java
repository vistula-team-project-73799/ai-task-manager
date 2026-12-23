package com.vistula.aitasks.exception;

import java.time.Instant;
import java.util.Map;

// The same JSON shape for every error
public record ErrorResponse(Instant timestamp, int status, String error, String message, String path,
                            Map<String, String> fieldErrors) {
}
