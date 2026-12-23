package com.vistula.aitasks.ai;

import jakarta.validation.constraints.NotNull;

public record FeedbackRequest(@NotNull(message = "accepted is required") Boolean accepted) {
}
