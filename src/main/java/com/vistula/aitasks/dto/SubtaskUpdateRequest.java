package com.vistula.aitasks.dto;

import jakarta.validation.constraints.NotNull;

public record SubtaskUpdateRequest(@NotNull(message = "done is required") Boolean done) {
}
