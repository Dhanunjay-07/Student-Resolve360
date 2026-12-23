package com.resolve360.repository;

import com.resolve360.model.RequestComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RequestCommentRepository extends JpaRepository<RequestComment, Long> {

    List<RequestComment> findBySupportRequestIdOrderByCreatedAtAsc(Long requestId);
}
