"""Sample JSON returned by the core service to the generated business client."""

import httpx2
from pydantic import JsonValue
from support import business_id

from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode
from campusbridge_agent.schemas import JsonObject

CREATED_AT = "2026-12-12T09:00:00+08:00"


def error_response(status: int, code: ErrorResponseCode, message: str) -> httpx2.Response:
    return httpx2.Response(
        status,
        json={
            "code": code,
            "message": message,
            "errors": [],
            "meta": {"requestId": "test-request", "timestamp": CREATED_AT},
        },
    )


def envelope(data: object) -> dict[str, object]:
    return {
        "code": "SUCCESS",
        "message": "OK",
        "data": data,
        "meta": {"requestId": "test-request", "timestamp": CREATED_AT},
    }


def draft_view(draft_id: str, **fields: JsonValue) -> JsonObject:
    return {
        "id": draft_id,
        "requesterId": business_id(101),
        "draftVersion": 1,
        "title": None,
        "category": None,
        "campus": None,
        "location": None,
        "matchingMode": None,
        "description": None,
        "completionStandard": None,
        "requiresProof": False,
        "deliveryLocation": None,
        "rewardAmount": None,
        "rewardType": None,
        "rewardDescription": None,
        "routeHint": None,
        "deadline": None,
        "deliveryDeadline": None,
        "createdAt": CREATED_AT,
        "updatedAt": CREATED_AT,
        **fields,
    }


def reputation(user_id: str, **fields: JsonValue) -> JsonObject:
    return {
        "userId": user_id,
        "verified": True,
        "completedCount": 2,
        "reviewCount": 2,
        "positiveRate": 100,
        **fields,
    }


def applied_task(**fields: JsonValue) -> JsonObject:
    return {
        "id": business_id(69),
        "termsVersion": 3,
        "title": "代取快递",
        "status": "OPEN",
        "category": "ERRAND",
        "campus": "仙林",
        "matchingMode": "DIRECT_ACCEPT",
        "description": "把纸箱送到图书馆",
        "completionStandard": "送到后发消息",
        "requiresProof": False,
        "location": "菜鸟驿站",
        "deliveryLocation": None,
        "rewardType": "ONLINE",
        "rewardAmount": 10,
        "rewardDescription": None,
        "requesterId": business_id(101),
        "requesterName": "小陈",
        "requesterReputation": reputation(business_id(101)),
        "providerId": None,
        "providerName": None,
        "providerReputation": None,
        "deadline": "2026-12-12T10:00:00+08:00",
        "deliveryDeadline": "2026-12-12T11:00:00+08:00",
        "createdAt": CREATED_AT,
        "updatedAt": CREATED_AT,
        **fields,
    }


def task_item(**fields: JsonValue) -> JsonObject:
    return {
        **applied_task(),
        "candidateCount": 0,
        "routeHint": None,
        "acceptedAt": None,
        "completedAt": None,
        "cancelledAt": None,
        "cancellationReason": None,
        "rejectionReason": None,
        **fields,
    }


def candidate(application_id: str, applicant_id: str, nickname: str, message: str) -> JsonObject:
    return {
        "applicationId": application_id,
        "applicantId": applicant_id,
        "nickname": nickname,
        "message": message,
        "status": "PENDING",
        "createdAt": CREATED_AT,
        "avatarUrl": None,
        "bio": "周末有空",
        "campus": "仙林",
        "college": "软件学院",
        "completedCount": 2,
        "reviewCount": 2,
        "positiveRate": 100,
        "verified": True,
    }


def application(
    application_id: str, applicant_id: str, message: str, *, accepted: bool = False
) -> JsonObject:
    return {
        "id": application_id,
        "taskId": business_id(69),
        "applicantId": applicant_id,
        "message": message,
        "status": "ACCEPTED" if accepted else "PENDING",
        "termsVersion": 3,
        "createdAt": CREATED_AT,
        "handledAt": "2026-12-12T09:30:00+08:00" if accepted else None,
    }


def negotiation(negotiation_id: str, initiator_id: str) -> JsonObject:
    return {
        "id": negotiation_id,
        "initiatorId": initiator_id,
        "status": "PENDING",
        "reason": "时间冲突",
        "createdAt": CREATED_AT,
        "expiresAt": "2026-12-12T10:00:00+08:00",
        "expiryReason": None,
        "handledAt": None,
        "handlerId": None,
        "rejectionReason": None,
    }


def proof(proof_id: str, task_id: str, description: str, **fields: JsonValue) -> JsonObject:
    return {
        "id": proof_id,
        "taskId": task_id,
        "description": description,
        "submitterId": business_id(202),
        "submittedAt": CREATED_AT,
        "deliveryDeadline": "2026-12-12T11:00:00+08:00",
        "rejectReason": None,
        "rejectedAt": None,
        **fields,
    }
