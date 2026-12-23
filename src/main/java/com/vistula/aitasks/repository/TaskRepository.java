package com.vistula.aitasks.repository;

import com.vistula.aitasks.model.Priority;
import com.vistula.aitasks.model.Status;
import com.vistula.aitasks.model.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {

    // "AndOwnerId": a user can only ever load his own task
    Optional<Task> findByIdAndOwnerId(Long id, Long ownerId);

    // Every filter is optional: a null parameter means "do not filter".
    // left join: tasks without a category must still be returned.
    @Query("""
            select t from Task t left join t.category c
            where t.owner.id = :ownerId
              and (:status is null or t.status = :status)
              and (:categoryId is null or c.id = :categoryId)
              and (:priority is null or t.priority = :priority)
              and lower(t.title) like lower(concat('%', :q, '%'))
            order by t.id
            """)
    List<Task> search(@Param("ownerId") Long ownerId,
                      @Param("status") Status status,
                      @Param("categoryId") Long categoryId,
                      @Param("priority") Priority priority,
                      @Param("q") String q);
}
