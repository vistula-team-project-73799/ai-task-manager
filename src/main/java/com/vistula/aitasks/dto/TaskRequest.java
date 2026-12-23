package com.vistula.aitasks.dto;

import com.vistula.aitasks.model.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

// What a client may send to create or replace a task.
// categoryId, priority, dueDate and subtasks are optional.
public record TaskRequest(
        @NotBlank(message = "title is required") @Size(max = 200, message = "title must have at most 200 characters") String title,
        @Size(max = 2000, message = "description must have at most 2000 characters") String description,
        Long categoryId,
        Priority priority,
        LocalDate dueDate,
        @Size(max = 20, message = "at most 20 subtasks") List<@NotBlank @Size(max = 200) String> subtasks) {
}
