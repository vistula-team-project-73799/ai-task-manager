package com.vistula.aitasks.service;

import com.vistula.aitasks.dto.TaskRequest;
import com.vistula.aitasks.dto.TaskResponse;
import com.vistula.aitasks.exception.ApiException;
import com.vistula.aitasks.model.*;
import com.vistula.aitasks.repository.CategoryRepository;
import com.vistula.aitasks.repository.SubtaskRepository;
import com.vistula.aitasks.repository.TaskRepository;
import com.vistula.aitasks.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// All task rules live here. Every method takes the owner id from the token,
// so a user can never read or change someone else's task.
@Service
@Transactional
public class TaskService {

    private final TaskRepository taskRepository;
    private final CategoryRepository categoryRepository;
    private final SubtaskRepository subtaskRepository;
    private final UserRepository userRepository;

    public TaskService(TaskRepository taskRepository, CategoryRepository categoryRepository,
                       SubtaskRepository subtaskRepository, UserRepository userRepository) {
        this.taskRepository = taskRepository;
        this.categoryRepository = categoryRepository;
        this.subtaskRepository = subtaskRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(Long ownerId, Status status, Long categoryId, Priority priority, String q) {
        String text = q == null ? "" : q.trim();
        return taskRepository.search(ownerId, status, categoryId, priority, text).stream()
                .map(TaskResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TaskResponse get(Long id, Long ownerId) {
        return TaskResponse.from(findOwned(id, ownerId));
    }

    public TaskResponse create(TaskRequest request, Long ownerId) {
        User owner = userRepository.getReferenceById(ownerId);
        Task task = new Task(owner, request.title().trim());
        apply(task, request);
        task = taskRepository.save(task);
        if (request.subtasks() != null) {
            for (String title : request.subtasks()) {
                addSubtaskEntity(task, title);
            }
        }
        return TaskResponse.from(task);
    }

    public TaskResponse update(Long id, TaskRequest request, Long ownerId) {
        Task task = findOwned(id, ownerId);
        task.setTitle(request.title().trim());
        apply(task, request);
        return TaskResponse.from(taskRepository.saveAndFlush(task));
    }

    public TaskResponse changeStatus(Long id, Status status, Long ownerId) {
        Task task = findOwned(id, ownerId);
        task.setStatus(status);
        return TaskResponse.from(taskRepository.saveAndFlush(task));
    }

    public void delete(Long id, Long ownerId) {
        taskRepository.delete(findOwned(id, ownerId));
    }

    public TaskResponse addSubtask(Long taskId, String title, Long ownerId) {
        Task task = findOwned(taskId, ownerId);
        addSubtaskEntity(task, title);
        return TaskResponse.from(task);
    }

    public TaskResponse setSubtaskDone(Long taskId, Long subtaskId, boolean done, Long ownerId) {
        Task task = findOwned(taskId, ownerId);
        Subtask subtask = subtaskRepository.findByIdAndTaskId(subtaskId, task.getId())
                .orElseThrow(() -> ApiException.notFound("Subtask " + subtaskId + " not found"));
        subtask.setDone(done);
        subtaskRepository.saveAndFlush(subtask);
        return TaskResponse.from(task);
    }

    public TaskResponse deleteSubtask(Long taskId, Long subtaskId, Long ownerId) {
        Task task = findOwned(taskId, ownerId);
        Subtask subtask = subtaskRepository.findByIdAndTaskId(subtaskId, task.getId())
                .orElseThrow(() -> ApiException.notFound("Subtask " + subtaskId + " not found"));
        task.getSubtasks().remove(subtask);   // orphanRemoval deletes the row
        taskRepository.saveAndFlush(task);
        return TaskResponse.from(task);
    }

    // ---------- helpers ----------

    // 404 both when the task does not exist and when it belongs to someone else:
    // the API does not reveal which ids exist.
    private Task findOwned(Long id, Long ownerId) {
        return taskRepository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> ApiException.notFound("Task " + id + " not found"));
    }

    private void apply(Task task, TaskRequest request) {
        task.setDescription(blankToNull(request.description()));
        task.setCategory(findCategory(request.categoryId()));
        task.setPriority(request.priority() == null ? Priority.MEDIUM : request.priority());
        task.setDueDate(request.dueDate());
    }

    private Category findCategory(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> ApiException.badRequest("Category " + categoryId + " does not exist"));
    }

    private void addSubtaskEntity(Task task, String title) {
        Subtask subtask = subtaskRepository.save(new Subtask(task, title.trim()));
        task.getSubtasks().add(subtask);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
