
package com.resolve360.repository;

import com.resolve360.model.SupportRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRequestRepository extends JpaRepository<SupportRequest, Long> {

    interface StatusCountProjection {
        SupportRequest.Status getStatus();
        long getCount();
    }

    interface MonthlyCountProjection {
        int getYr();
        int getMo();
        long getCount();
    }

    interface DepartmentCountProjection {
        Long getDepartmentId();
        String getDepartmentName();
        long getRequestCount();
    }

    interface FirstResponseTimestampsProjection {
        LocalDateTime getCreatedAt();
        LocalDateTime getFirstRespondedAt();
    }

    interface SlaAggregateProjection {
        long getResolvedWithinSla();
        long getResolvedBeyondSla();
        long getOverdueOpen();
        long getWithinSlaOpen();
    }

    interface StaffWorkloadProjection {
        Long getStaffId();
        long getActiveCount();
    }

    long countByStaffIdAndStatusNotIn(Long staffId, Collection<SupportRequest.Status> statuses);

    @Query("""
            SELECT r.staff.id AS staffId, COUNT(r) AS activeCount
            FROM SupportRequest r
            WHERE r.staff IS NOT NULL
              AND r.status NOT IN :terminalStatuses
            GROUP BY r.staff.id
            """)
    List<StaffWorkloadProjection> countActiveWorkloadByStaff(
            @Param("terminalStatuses") Collection<SupportRequest.Status> terminalStatuses
    );

    List<SupportRequest> findByDepartmentIdAndStaffIsNullAndStatusNotInOrderByCreatedAtAsc(
            Long departmentId,
            Collection<SupportRequest.Status> terminalStatuses
    );

    Optional<SupportRequest> findByTicketCode(String ticketCode);

    List<SupportRequest> findByStudentId(Long studentId);

    List<SupportRequest> findByStudentUserIdOrderByCreatedAtDesc(Long userId);

    List<SupportRequest> findByDepartmentId(Long departmentId);

    List<SupportRequest> findByStaffId(Long staffId);

    List<SupportRequest> findByDepartmentIdOrStaffIdOrderByCreatedAtDesc(Long departmentId, Long staffId);

    List<SupportRequest> findAllByOrderByCreatedAtDesc();

    List<SupportRequest> findByStatus(SupportRequest.Status status);

    List<SupportRequest> findByStudentIdAndStatus(
            Long studentId,
            SupportRequest.Status status
    );

    List<SupportRequest> findByDepartmentIdAndStatus(
            Long departmentId,
            SupportRequest.Status status
    );

    @Query("SELECT r.status AS status, COUNT(r) AS count FROM SupportRequest r GROUP BY r.status")
    List<StatusCountProjection> countByStatusAll();

    @Query("SELECT r.status AS status, COUNT(r) AS count FROM SupportRequest r WHERE r.department.id = :deptId GROUP BY r.status")
    List<StatusCountProjection> countByStatusByDepartmentId(@Param("deptId") Long deptId);

    @Query("SELECT r.status AS status, COUNT(r) AS count FROM SupportRequest r WHERE r.department.id = :deptId OR r.staff.id = :staffId GROUP BY r.status")
    List<StatusCountProjection> countByStatusByDepartmentIdOrStaffId(@Param("deptId") Long deptId, @Param("staffId") Long staffId);

    @Query("SELECT r.status AS status, COUNT(r) AS count FROM SupportRequest r WHERE r.staff.id = :staffId GROUP BY r.status")
    List<StatusCountProjection> countByStatusByStaffId(@Param("staffId") Long staffId);

    @Query("""
            SELECT YEAR(r.createdAt) AS yr, MONTH(r.createdAt) AS mo, COUNT(r) AS count
            FROM SupportRequest r
            WHERE r.createdAt >= :startInclusive AND r.createdAt < :endExclusive
            GROUP BY YEAR(r.createdAt), MONTH(r.createdAt)
            """)
    List<MonthlyCountProjection> countCreatedByMonthAll(
            @Param("startInclusive") LocalDateTime startInclusive,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
            SELECT YEAR(r.createdAt) AS yr, MONTH(r.createdAt) AS mo, COUNT(r) AS count
            FROM SupportRequest r
            WHERE r.department.id = :deptId
              AND r.createdAt >= :startInclusive AND r.createdAt < :endExclusive
            GROUP BY YEAR(r.createdAt), MONTH(r.createdAt)
            """)
    List<MonthlyCountProjection> countCreatedByMonthByDepartmentId(
            @Param("deptId") Long deptId,
            @Param("startInclusive") LocalDateTime startInclusive,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
            SELECT YEAR(r.createdAt) AS yr, MONTH(r.createdAt) AS mo, COUNT(r) AS count
            FROM SupportRequest r
            WHERE (r.department.id = :deptId OR r.staff.id = :staffId)
              AND r.createdAt >= :startInclusive AND r.createdAt < :endExclusive
            GROUP BY YEAR(r.createdAt), MONTH(r.createdAt)
            """)
    List<MonthlyCountProjection> countCreatedByMonthByDepartmentIdOrStaffId(
            @Param("deptId") Long deptId,
            @Param("staffId") Long staffId,
            @Param("startInclusive") LocalDateTime startInclusive,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
            SELECT YEAR(r.createdAt) AS yr, MONTH(r.createdAt) AS mo, COUNT(r) AS count
            FROM SupportRequest r
            WHERE r.staff.id = :staffId
              AND r.createdAt >= :startInclusive AND r.createdAt < :endExclusive
            GROUP BY YEAR(r.createdAt), MONTH(r.createdAt)
            """)
    List<MonthlyCountProjection> countCreatedByMonthByStaffId(
            @Param("staffId") Long staffId,
            @Param("startInclusive") LocalDateTime startInclusive,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
            SELECT d.id AS departmentId, d.departmentName AS departmentName, COUNT(r) AS requestCount
            FROM SupportRequest r
            LEFT JOIN r.department d
            GROUP BY d.id, d.departmentName
            """)
    List<DepartmentCountProjection> countByDepartmentAll();

    @Query("""
            SELECT d.id AS departmentId, d.departmentName AS departmentName, COUNT(r) AS requestCount
            FROM SupportRequest r
            LEFT JOIN r.department d
            WHERE r.department.id = :deptId
            GROUP BY d.id, d.departmentName
            """)
    List<DepartmentCountProjection> countByDepartmentByDepartmentId(@Param("deptId") Long deptId);

    @Query("""
            SELECT d.id AS departmentId, d.departmentName AS departmentName, COUNT(r) AS requestCount
            FROM SupportRequest r
            LEFT JOIN r.department d
            WHERE r.department.id = :deptId OR r.staff.id = :staffId
            GROUP BY d.id, d.departmentName
            """)
    List<DepartmentCountProjection> countByDepartmentByDepartmentIdOrStaffId(
            @Param("deptId") Long deptId,
            @Param("staffId") Long staffId
    );

    @Query("""
            SELECT d.id AS departmentId, d.departmentName AS departmentName, COUNT(r) AS requestCount
            FROM SupportRequest r
            LEFT JOIN r.department d
            WHERE r.staff.id = :staffId
            GROUP BY d.id, d.departmentName
            """)
    List<DepartmentCountProjection> countByDepartmentByStaffId(@Param("staffId") Long staffId);

    @Query("SELECT r.status AS status, COUNT(r) AS count FROM SupportRequest r WHERE r.department IS NULL GROUP BY r.status")
    List<StatusCountProjection> countByStatusUnassigned();

    @Query("""
            SELECT YEAR(r.createdAt) AS yr, MONTH(r.createdAt) AS mo, COUNT(r) AS count
            FROM SupportRequest r
            WHERE r.department IS NULL
              AND r.createdAt >= :startInclusive AND r.createdAt < :endExclusive
            GROUP BY YEAR(r.createdAt), MONTH(r.createdAt)
            """)
    List<MonthlyCountProjection> countCreatedByMonthUnassigned(
            @Param("startInclusive") LocalDateTime startInclusive,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
            SELECT d.id AS departmentId, d.departmentName AS departmentName, COUNT(r) AS requestCount
            FROM SupportRequest r
            LEFT JOIN r.department d
            WHERE r.department IS NULL
            GROUP BY d.id, d.departmentName
            """)
    List<DepartmentCountProjection> countByDepartmentUnassigned();

    @Query("""
            SELECT r.createdAt AS createdAt, r.firstRespondedAt AS firstRespondedAt
            FROM SupportRequest r
            WHERE r.firstRespondedAt IS NOT NULL AND r.createdAt IS NOT NULL AND r.firstRespondedAt >= r.createdAt
            """)
    List<FirstResponseTimestampsProjection> findFirstResponseTimestampsAll();

    @Query("""
            SELECT r.createdAt AS createdAt, r.firstRespondedAt AS firstRespondedAt
            FROM SupportRequest r
            WHERE r.department IS NULL
              AND r.firstRespondedAt IS NOT NULL AND r.createdAt IS NOT NULL AND r.firstRespondedAt >= r.createdAt
            """)
    List<FirstResponseTimestampsProjection> findFirstResponseTimestampsUnassigned();

    @Query("""
            SELECT r.createdAt AS createdAt, r.firstRespondedAt AS firstRespondedAt
            FROM SupportRequest r
            WHERE r.department.id = :deptId
              AND r.firstRespondedAt IS NOT NULL AND r.createdAt IS NOT NULL AND r.firstRespondedAt >= r.createdAt
            """)
    List<FirstResponseTimestampsProjection> findFirstResponseTimestampsByDepartmentId(@Param("deptId") Long deptId);

    @Query("""
            SELECT r.createdAt AS createdAt, r.firstRespondedAt AS firstRespondedAt
            FROM SupportRequest r
            WHERE (r.department.id = :deptId OR r.staff.id = :staffId)
              AND r.firstRespondedAt IS NOT NULL AND r.createdAt IS NOT NULL AND r.firstRespondedAt >= r.createdAt
            """)
    List<FirstResponseTimestampsProjection> findFirstResponseTimestampsByDepartmentIdOrStaffId(
            @Param("deptId") Long deptId,
            @Param("staffId") Long staffId
    );

    @Query("""
            SELECT r.createdAt AS createdAt, r.firstRespondedAt AS firstRespondedAt
            FROM SupportRequest r
            WHERE r.staff.id = :staffId
              AND r.firstRespondedAt IS NOT NULL AND r.createdAt IS NOT NULL AND r.firstRespondedAt >= r.createdAt
            """)
    List<FirstResponseTimestampsProjection> findFirstResponseTimestampsByStaffId(@Param("staffId") Long staffId);

    @Query("""
            SELECT
              COALESCE(SUM(CASE WHEN r.status IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.resolvedAt IS NOT NULL AND r.slaDueAt IS NOT NULL AND r.resolvedAt <= r.slaDueAt THEN 1L ELSE 0L END), 0L) AS resolvedWithinSla,
              COALESCE(SUM(CASE WHEN r.status IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.resolvedAt IS NOT NULL AND r.slaDueAt IS NOT NULL AND r.resolvedAt > r.slaDueAt THEN 1L ELSE 0L END), 0L) AS resolvedBeyondSla,
              COALESCE(SUM(CASE WHEN r.status NOT IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.slaDueAt IS NOT NULL AND r.slaDueAt < :now THEN 1L ELSE 0L END), 0L) AS overdueOpen,
              COALESCE(SUM(CASE WHEN r.status NOT IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.slaDueAt IS NOT NULL AND r.slaDueAt >= :now THEN 1L ELSE 0L END), 0L) AS withinSlaOpen
            FROM SupportRequest r
            """)
    SlaAggregateProjection aggregateSlaAll(@Param("now") LocalDateTime now);

    @Query("""
            SELECT
              COALESCE(SUM(CASE WHEN r.status IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.resolvedAt IS NOT NULL AND r.slaDueAt IS NOT NULL AND r.resolvedAt <= r.slaDueAt THEN 1L ELSE 0L END), 0L) AS resolvedWithinSla,
              COALESCE(SUM(CASE WHEN r.status IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.resolvedAt IS NOT NULL AND r.slaDueAt IS NOT NULL AND r.resolvedAt > r.slaDueAt THEN 1L ELSE 0L END), 0L) AS resolvedBeyondSla,
              COALESCE(SUM(CASE WHEN r.status NOT IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.slaDueAt IS NOT NULL AND r.slaDueAt < :now THEN 1L ELSE 0L END), 0L) AS overdueOpen,
              COALESCE(SUM(CASE WHEN r.status NOT IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.slaDueAt IS NOT NULL AND r.slaDueAt >= :now THEN 1L ELSE 0L END), 0L) AS withinSlaOpen
            FROM SupportRequest r
            WHERE r.department IS NULL
            """)
    SlaAggregateProjection aggregateSlaUnassigned(@Param("now") LocalDateTime now);

    @Query("""
            SELECT
              COALESCE(SUM(CASE WHEN r.status IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.resolvedAt IS NOT NULL AND r.slaDueAt IS NOT NULL AND r.resolvedAt <= r.slaDueAt THEN 1L ELSE 0L END), 0L) AS resolvedWithinSla,
              COALESCE(SUM(CASE WHEN r.status IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.resolvedAt IS NOT NULL AND r.slaDueAt IS NOT NULL AND r.resolvedAt > r.slaDueAt THEN 1L ELSE 0L END), 0L) AS resolvedBeyondSla,
              COALESCE(SUM(CASE WHEN r.status NOT IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.slaDueAt IS NOT NULL AND r.slaDueAt < :now THEN 1L ELSE 0L END), 0L) AS overdueOpen,
              COALESCE(SUM(CASE WHEN r.status NOT IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.slaDueAt IS NOT NULL AND r.slaDueAt >= :now THEN 1L ELSE 0L END), 0L) AS withinSlaOpen
            FROM SupportRequest r
            WHERE r.department.id = :deptId
            """)
    SlaAggregateProjection aggregateSlaByDepartmentId(@Param("deptId") Long deptId, @Param("now") LocalDateTime now);

    @Query("""
            SELECT
              COALESCE(SUM(CASE WHEN r.status IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.resolvedAt IS NOT NULL AND r.slaDueAt IS NOT NULL AND r.resolvedAt <= r.slaDueAt THEN 1L ELSE 0L END), 0L) AS resolvedWithinSla,
              COALESCE(SUM(CASE WHEN r.status IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.resolvedAt IS NOT NULL AND r.slaDueAt IS NOT NULL AND r.resolvedAt > r.slaDueAt THEN 1L ELSE 0L END), 0L) AS resolvedBeyondSla,
              COALESCE(SUM(CASE WHEN r.status NOT IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.slaDueAt IS NOT NULL AND r.slaDueAt < :now THEN 1L ELSE 0L END), 0L) AS overdueOpen,
              COALESCE(SUM(CASE WHEN r.status NOT IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.slaDueAt IS NOT NULL AND r.slaDueAt >= :now THEN 1L ELSE 0L END), 0L) AS withinSlaOpen
            FROM SupportRequest r
            WHERE r.department.id = :deptId OR r.staff.id = :staffId
            """)
    SlaAggregateProjection aggregateSlaByDepartmentIdOrStaffId(
            @Param("deptId") Long deptId,
            @Param("staffId") Long staffId,
            @Param("now") LocalDateTime now
    );

    @Query("""
            SELECT
              COALESCE(SUM(CASE WHEN r.status IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.resolvedAt IS NOT NULL AND r.slaDueAt IS NOT NULL AND r.resolvedAt <= r.slaDueAt THEN 1L ELSE 0L END), 0L) AS resolvedWithinSla,
              COALESCE(SUM(CASE WHEN r.status IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.resolvedAt IS NOT NULL AND r.slaDueAt IS NOT NULL AND r.resolvedAt > r.slaDueAt THEN 1L ELSE 0L END), 0L) AS resolvedBeyondSla,
              COALESCE(SUM(CASE WHEN r.status NOT IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.slaDueAt IS NOT NULL AND r.slaDueAt < :now THEN 1L ELSE 0L END), 0L) AS overdueOpen,
              COALESCE(SUM(CASE WHEN r.status NOT IN (com.resolve360.model.SupportRequest.Status.RESOLVED, com.resolve360.model.SupportRequest.Status.CLOSED) AND r.slaDueAt IS NOT NULL AND r.slaDueAt >= :now THEN 1L ELSE 0L END), 0L) AS withinSlaOpen
            FROM SupportRequest r
            WHERE r.staff.id = :staffId
            """)
    SlaAggregateProjection aggregateSlaByStaffId(@Param("staffId") Long staffId, @Param("now") LocalDateTime now);
}
