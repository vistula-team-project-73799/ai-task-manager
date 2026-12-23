package com.vistula.aitasks.controller;

import com.vistula.aitasks.dto.*;
import com.vistula.aitasks.model.Priority;
import com.vistula.aitasks.model.Status;
import com.vistula.aitasks.security.CurrentUser;
import com.vistula.aitasks.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

// HTTP only: URLs, status codes, validation. The rules are in TaskService.
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    // GET /api/tasks?status=TODO&categoryId=1&priority=HIGH&q=exam  (all filters optional)
    @GetMapping
    public List<TaskResponse> list(@AuthenticationPrincipal Jwt jwt,
                                   @RequestParam(required = false) Status status,
                                   @RequestParam(required = false) Long categoryId,
                                   @RequestParam(required = false) Priority priority,
                                   @RequestParam(required = false) String q) {
        return taskService.list(CurrentUser.id(jwt), status, categoryId, priority, q);
    }

    @GetMapping("/{id}")
    public TaskResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return taskService.get(id, CurrentUser.id(jwt));
    }

    @PostMapping
    public ResponseEntity<TaskResponse> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TaskRequest request) {
        TaskResponse created = taskService.create(request, CurrentUser.id(jwt));
        return ResponseEntity.created(URI.create("/api/tasks/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public TaskResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                               @Valid @RequestBody TaskRequest request) {
        return taskService.update(id, request, CurrentUser.id(jwt));
    }

    @PatchMapping("/{id}/status")
    public TaskResponse changeStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                     @Valid @RequestBody StatusRequest request) {
        return taskService.changeStatus(id, request.status(), CurrentUser.id(jwt));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        taskService.delete(id, CurrentUser.id(jwt));
        return ResponseEntity.noContent().build();
    }

    // ---------- subtasks ----------

    @PostMapping("/{id}/subtasks")
    public ResponseEntity<TaskResponse> addSubtask(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                                   @Valid @RequestBody SubtaskRequest request) {
        TaskResponse task = taskService.addSubtask(id, request.title(), CurrentUser.id(jwt));
        return ResponseEntity.status(201).body(task);
    }

    @PatchMapping("/{id}/subtasks/{subtaskId}")
    public TaskResponse setSubtaskDone(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                       @PathVariable Long subtaskId, @Valid @RequestBody SubtaskUpdateRequest request) {
        return taskService.setSubtaskDone(id, subtaskId, request.done(), CurrentUser.id(jwt));
    }

    @DeleteMapping("/{id}/subtasks/{subtaskId}")
    public TaskResponse deleteSubtask(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                      @PathVariable Long subtaskId) {
        return taskService.deleteSubtask(id, subtaskId, CurrentUser.id(jwt));
    }
}
