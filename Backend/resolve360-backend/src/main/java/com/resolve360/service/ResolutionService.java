package com.resolve360.service;

import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;

import java.util.List;

public interface ResolutionService {

    SupportRequest resolveRequest(Long requestId, String remarks, User actor);

    SupportRequest reopenRequest(Long requestId, User actor);

    SupportRequest closeRequest(Long requestId, User actor);

    List<SupportRequest> getResolvedRequests(User viewer);
}
