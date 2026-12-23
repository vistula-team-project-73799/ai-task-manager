package com.vistula.aitasks.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SuggestRequest(
        @NotBlank(message = "title is required") @Size(max = 200) String title,
        @Size(max = 2000) String description) {
}
