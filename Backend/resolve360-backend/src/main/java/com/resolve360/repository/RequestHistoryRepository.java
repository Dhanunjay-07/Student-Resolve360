
package com.resolve360.repository;

import com.resolve360.model.RequestHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RequestHistoryRepository extends JpaRepository<RequestHistory, Long> {

    List<RequestHistory> findBySupportRequestId(Long requestId);

    List<RequestHistory> findBySupportRequestIdOrderByUpdatedAtAsc(Long requestId);

    List<RequestHistory> findByUpdatedBy(String updatedBy);

    List<RequestHistory> findByDepartmentName(String departmentName);
}
