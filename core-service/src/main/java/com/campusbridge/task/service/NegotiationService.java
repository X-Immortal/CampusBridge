package com.campusbridge.task.service;

import com.campusbridge.task.dto.request.HandleNegotiationRequest;
import com.campusbridge.task.dto.request.ProposeNegotiationRequest;
import com.campusbridge.task.dto.view.NegotiationView;
import java.util.UUID;

public interface NegotiationService {
    NegotiationView propose(UUID user, UUID taskId, ProposeNegotiationRequest form);

    NegotiationView handle(UUID user, UUID taskId, UUID negotiationId,
                           HandleNegotiationRequest form);
}
