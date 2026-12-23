package com.vistula.aitasks.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubtaskRequest(@NotBlank(message = "title is required") @Size(max = 200) String title) {
}
