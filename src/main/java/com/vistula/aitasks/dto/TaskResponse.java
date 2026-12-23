package com.vistula.aitasks.dto;

import com.vistula.aitasks.model.Priority;
import com.vistula.aitasks.model.Status;
import com.vistula.aitasks.model.Task;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// What the API returns. The entity itself (with its owner) is never sent to the client.
public record TaskResponse(
        Long id,
        String title,
        String description,
        Long categoryId,
        String categoryName,
        Priority priority,
        Status status,
        LocalDate dueDate,
        boolean overdue,
        List<SubtaskResponse> subtasks,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public static TaskResponse from(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getCategory() == null ? null : task.getCategory().getId(),
                task.getCategory() == null ? null : task.getCategory().getName(),
                task.getPriority(),
                task.getStatus(),
                task.getDueDate(),
                task.isOverdue(),
                task.getSubtasks().stream().map(SubtaskResponse::from).toList(),
                task.getCreatedAt(),
                task.getUpdatedAt());
    }
}
