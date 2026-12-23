package com.vistula.aitasks.dto;

import com.vistula.aitasks.model.Status;
import jakarta.validation.constraints.NotNull;

public record StatusRequest(@NotNull(message = "status is required") Status status) {
}
