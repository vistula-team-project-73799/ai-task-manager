package com.vistula.aitasks.dto;

import com.vistula.aitasks.model.Subtask;

public record SubtaskResponse(Long id, String title, boolean done) {
    public static SubtaskResponse from(Subtask subtask) {
        return new SubtaskResponse(subtask.getId(), subtask.getTitle(), subtask.isDone());
    }
}
