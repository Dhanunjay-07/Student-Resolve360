
package com.resolve360.repository;

import com.resolve360.model.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    interface TaskStatusCountProjection {
        Task.TaskStatus getStatus();
        long getCount();
    }

    List<Task> findBySupportRequestId(Long requestId);

    List<Task> findByDepartmentId(Long departmentId);

    List<Task> findByStaffId(Long staffId);

    List<Task> findByStatus(Task.TaskStatus status);

    List<Task> findByStaffIdAndStatus(
            Long staffId,
            Task.TaskStatus status
    );

    List<Task> findByDependsOnTaskId(Long taskId);

    @Query("SELECT t.status AS status, COUNT(t) AS count FROM Task t GROUP BY t.status")
    List<TaskStatusCountProjection> countByStatusAll();

    @Query("SELECT t.status AS status, COUNT(t) AS count FROM Task t WHERE t.department.id = :deptId OR t.staff.id = :staffId GROUP BY t.status")
    List<TaskStatusCountProjection> countByStatusByDepartmentIdOrStaffId(@Param("deptId") Long deptId, @Param("staffId") Long staffId);

    @Query("SELECT t.status AS status, COUNT(t) AS count FROM Task t WHERE t.staff.id = :staffId GROUP BY t.status")
    List<TaskStatusCountProjection> countByStatusByStaffId(@Param("staffId") Long staffId);
}
