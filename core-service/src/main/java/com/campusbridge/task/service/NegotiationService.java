package com.campusbridge.task.service;

import com.campusbridge.task.dto.request.HandleNegotiationRequest;
import com.campusbridge.task.dto.request.ProposeNegotiationRequest;
import com.campusbridge.task.dto.view.NegotiationView;

public interface NegotiationService {
    NegotiationView propose(long user, long taskId, long fulfillmentId, ProposeNegotiationRequest form);

    NegotiationView handle(long user, long taskId, long fulfillmentId, long negotiationId,
                           HandleNegotiationRequest form);
}
