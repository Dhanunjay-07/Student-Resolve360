package com.resolve360.repository;

import com.resolve360.model.RequestLifecycleEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RequestLifecycleEventRepository extends JpaRepository<RequestLifecycleEvent, Long> {

    interface MonthlyEventCountProjection {
        Integer getYr();
        Integer getMo();
        Long getCount();
    }

    long countBySupportRequestIdAndEventType(Long requestId, RequestLifecycleEvent.EventType eventType);

    List<RequestLifecycleEvent> findBySupportRequestIdOrderByOccurredAtAsc(Long requestId);

    @Query("SELECT YEAR(e.occurredAt) AS yr, MONTH(e.occurredAt) AS mo, COUNT(e) AS count " +
           "FROM RequestLifecycleEvent e " +
           "WHERE e.eventType = com.resolve360.model.RequestLifecycleEvent.EventType.RESOLVED " +
           "AND e.occurredAt >= :start AND e.occurredAt < :end " +
           "GROUP BY YEAR(e.occurredAt), MONTH(e.occurredAt)")
    List<MonthlyEventCountProjection> countResolvedEventsByMonthAll(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("SELECT YEAR(e.occurredAt) AS yr, MONTH(e.occurredAt) AS mo, COUNT(e) AS count " +
           "FROM RequestLifecycleEvent e JOIN e.supportRequest r " +
           "WHERE e.eventType = com.resolve360.model.RequestLifecycleEvent.EventType.RESOLVED " +
           "AND r.department IS NULL " +
           "AND e.occurredAt >= :start AND e.occurredAt < :end " +
           "GROUP BY YEAR(e.occurredAt), MONTH(e.occurredAt)")
    List<MonthlyEventCountProjection> countResolvedEventsByMonthUnassigned(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("SELECT YEAR(e.occurredAt) AS yr, MONTH(e.occurredAt) AS mo, COUNT(e) AS count " +
           "FROM RequestLifecycleEvent e JOIN e.supportRequest r " +
           "WHERE e.eventType = com.resolve360.model.RequestLifecycleEvent.EventType.RESOLVED " +
           "AND r.department.id = :deptId " +
           "AND e.occurredAt >= :start AND e.occurredAt < :end " +
           "GROUP BY YEAR(e.occurredAt), MONTH(e.occurredAt)")
    List<MonthlyEventCountProjection> countResolvedEventsByMonthByDepartmentId(
            @Param("deptId") Long deptId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("SELECT YEAR(e.occurredAt) AS yr, MONTH(e.occurredAt) AS mo, COUNT(e) AS count " +
           "FROM RequestLifecycleEvent e JOIN e.supportRequest r " +
           "WHERE e.eventType = com.resolve360.model.RequestLifecycleEvent.EventType.RESOLVED " +
           "AND (r.department.id = :deptId OR r.staff.id = :staffId) " +
           "AND e.occurredAt >= :start AND e.occurredAt < :end " +
           "GROUP BY YEAR(e.occurredAt), MONTH(e.occurredAt)")
    List<MonthlyEventCountProjection> countResolvedEventsByMonthByDepartmentIdOrStaffId(
            @Param("deptId") Long deptId,
            @Param("staffId") Long staffId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("SELECT YEAR(e.occurredAt) AS yr, MONTH(e.occurredAt) AS mo, COUNT(e) AS count " +
           "FROM RequestLifecycleEvent e JOIN e.supportRequest r " +
           "WHERE e.eventType = com.resolve360.model.RequestLifecycleEvent.EventType.RESOLVED " +
           "AND r.staff.id = :staffId " +
           "AND e.occurredAt >= :start AND e.occurredAt < :end " +
           "GROUP BY YEAR(e.occurredAt), MONTH(e.occurredAt)")
    List<MonthlyEventCountProjection> countResolvedEventsByMonthByStaffId(
            @Param("staffId") Long staffId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );
}
