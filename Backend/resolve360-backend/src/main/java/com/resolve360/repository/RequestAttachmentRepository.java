package com.resolve360.repository;

import com.resolve360.model.RequestAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RequestAttachmentRepository extends JpaRepository<RequestAttachment, Long> {

    List<RequestAttachment> findBySupportRequestIdOrderByCreatedAtAsc(Long requestId);

    Optional<RequestAttachment> findByIdAndSupportRequestId(Long id, Long requestId);
}
