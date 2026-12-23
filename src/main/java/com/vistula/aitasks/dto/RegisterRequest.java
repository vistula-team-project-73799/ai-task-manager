package com.vistula.aitasks.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "email is required") @Email(message = "email is not valid") @Size(max = 255) String email,
        @NotBlank(message = "password is required") @Size(min = 8, max = 100, message = "password must have 8-100 characters") String password,
        @NotBlank(message = "displayName is required") @Size(max = 100) String displayName) {
}
