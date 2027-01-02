from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.cancellation_reason import CancellationReason
from ..models.escrow_status import EscrowStatus
from ..models.task_detail_view_campus import TaskDetailViewCampus
from ..models.task_detail_view_category import TaskDetailViewCategory
from ..models.task_detail_view_matching_mode import TaskDetailViewMatchingMode
from ..models.task_detail_view_reward_type import TaskDetailViewRewardType
from ..models.task_detail_view_status import TaskDetailViewStatus
from ..models.task_role import TaskRole
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.completion_submission_view import CompletionSubmissionView
    from ..models.negotiation_view import NegotiationView
    from ..models.task_dispute_view import TaskDisputeView
    from ..models.task_history_view import TaskHistoryView
    from ..models.task_reputation import TaskReputation


T = TypeVar("T", bound="TaskDetailView")


@_attrs_define
class TaskDetailView:
    """
    Attributes:
        accepted_at (datetime.datetime | None):
        campus (TaskDetailViewCampus):
        cancellation_reason (CancellationReason | None):
        cancelled_at (datetime.datetime | None):
        candidate_count (int | None):
        category (TaskDetailViewCategory): 任务品类
        completed_at (datetime.datetime | None):
        completion_standard (str):
        created_at (datetime.datetime):
        deadline (datetime.datetime):
        delivery_deadline (datetime.datetime):
        delivery_location (None | str):
        description (str):
        id (UUID):
        location (str):
        matching_mode (TaskDetailViewMatchingMode): 接单模式
        my_role (None | TaskRole):
        provider_id (None | UUID):
        provider_name (None | str):
        provider_reputation (None | TaskReputation):
        rejection_reason (None | str):
        requester_id (UUID):
        requester_name (None | str):
        requester_reputation (TaskReputation):
        requires_proof (bool):
        reward_amount (int | None): 线上支付报酬金额（元）
        reward_description (None | str):
        reward_type (TaskDetailViewRewardType): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        route_hint (None | str):
        status (TaskDetailViewStatus): 任务状态
        terms_version (int):
        title (str):
        updated_at (datetime.datetime):
        auto_confirm_at (datetime.datetime | None | Unset):
        cancellation_at (datetime.datetime | None | Unset):
        dispute (None | TaskDisputeView | Unset):
        escrow_status (EscrowStatus | None | Unset):
        history (list[TaskHistoryView] | Unset):
        negotiations (list[NegotiationView] | Unset):
        submissions (list[CompletionSubmissionView] | Unset):
    """

    accepted_at: datetime.datetime | None
    campus: TaskDetailViewCampus
    cancellation_reason: CancellationReason | None
    cancelled_at: datetime.datetime | None
    candidate_count: int | None
    category: TaskDetailViewCategory
    completed_at: datetime.datetime | None
    completion_standard: str
    created_at: datetime.datetime
    deadline: datetime.datetime
    delivery_deadline: datetime.datetime
    delivery_location: None | str
    description: str
    id: UUID
    location: str
    matching_mode: TaskDetailViewMatchingMode
    my_role: None | TaskRole
    provider_id: None | UUID
    provider_name: None | str
    provider_reputation: None | TaskReputation
    rejection_reason: None | str
    requester_id: UUID
    requester_name: None | str
    requester_reputation: TaskReputation
    requires_proof: bool
    reward_amount: int | None
    reward_description: None | str
    reward_type: TaskDetailViewRewardType
    route_hint: None | str
    status: TaskDetailViewStatus
    terms_version: int
    title: str
    updated_at: datetime.datetime
    auto_confirm_at: datetime.datetime | None | Unset = UNSET
    cancellation_at: datetime.datetime | None | Unset = UNSET
    dispute: None | TaskDisputeView | Unset = UNSET
    escrow_status: EscrowStatus | None | Unset = UNSET
    history: list[TaskHistoryView] | Unset = UNSET
    negotiations: list[NegotiationView] | Unset = UNSET
    submissions: list[CompletionSubmissionView] | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        from ..models.task_dispute_view import TaskDisputeView
        from ..models.task_reputation import TaskReputation

        accepted_at: None | str
        if isinstance(self.accepted_at, datetime.datetime):
            accepted_at = self.accepted_at.isoformat()
        else:
            accepted_at = self.accepted_at

        campus = self.campus.value

        cancellation_reason: None | str
        if isinstance(self.cancellation_reason, CancellationReason):
            cancellation_reason = self.cancellation_reason.value
        else:
            cancellation_reason = self.cancellation_reason

        cancelled_at: None | str
        if isinstance(self.cancelled_at, datetime.datetime):
            cancelled_at = self.cancelled_at.isoformat()
        else:
            cancelled_at = self.cancelled_at

        candidate_count: int | None
        candidate_count = self.candidate_count

        category = self.category.value

        completed_at: None | str
        if isinstance(self.completed_at, datetime.datetime):
            completed_at = self.completed_at.isoformat()
        else:
            completed_at = self.completed_at

        completion_standard = self.completion_standard

        created_at = self.created_at.isoformat()

        deadline = self.deadline.isoformat()

        delivery_deadline = self.delivery_deadline.isoformat()

        delivery_location: None | str
        delivery_location = self.delivery_location

        description = self.description

        id = str(self.id)

        location = self.location

        matching_mode = self.matching_mode.value

        my_role: None | str
        if isinstance(self.my_role, TaskRole):
            my_role = self.my_role.value
        else:
            my_role = self.my_role

        provider_id: None | str
        if isinstance(self.provider_id, UUID):
            provider_id = str(self.provider_id)
        else:
            provider_id = self.provider_id

        provider_name: None | str
        provider_name = self.provider_name

        provider_reputation: dict[str, Any] | None
        if isinstance(self.provider_reputation, TaskReputation):
            provider_reputation = self.provider_reputation.to_dict()
        else:
            provider_reputation = self.provider_reputation

        rejection_reason: None | str
        rejection_reason = self.rejection_reason

        requester_id = str(self.requester_id)

        requester_name: None | str
        requester_name = self.requester_name

        requester_reputation = self.requester_reputation.to_dict()

        requires_proof = self.requires_proof

        reward_amount: int | None
        reward_amount = self.reward_amount

        reward_description: None | str
        reward_description = self.reward_description

        reward_type = self.reward_type.value

        route_hint: None | str
        route_hint = self.route_hint

        status = self.status.value

        terms_version = self.terms_version

        title = self.title

        updated_at = self.updated_at.isoformat()

        auto_confirm_at: None | str | Unset
        if isinstance(self.auto_confirm_at, Unset):
            auto_confirm_at = UNSET
        elif isinstance(self.auto_confirm_at, datetime.datetime):
            auto_confirm_at = self.auto_confirm_at.isoformat()
        else:
            auto_confirm_at = self.auto_confirm_at

        cancellation_at: None | str | Unset
        if isinstance(self.cancellation_at, Unset):
            cancellation_at = UNSET
        elif isinstance(self.cancellation_at, datetime.datetime):
            cancellation_at = self.cancellation_at.isoformat()
        else:
            cancellation_at = self.cancellation_at

        dispute: dict[str, Any] | None | Unset
        if isinstance(self.dispute, Unset):
            dispute = UNSET
        elif isinstance(self.dispute, TaskDisputeView):
            dispute = self.dispute.to_dict()
        else:
            dispute = self.dispute

        escrow_status: None | str | Unset
        if isinstance(self.escrow_status, Unset):
            escrow_status = UNSET
        elif isinstance(self.escrow_status, EscrowStatus):
            escrow_status = self.escrow_status.value
        else:
            escrow_status = self.escrow_status

        history: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.history, Unset):
            history = []
            for history_item_data in self.history:
                history_item = history_item_data.to_dict()
                history.append(history_item)

        negotiations: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.negotiations, Unset):
            negotiations = []
            for negotiations_item_data in self.negotiations:
                negotiations_item = negotiations_item_data.to_dict()
                negotiations.append(negotiations_item)

        submissions: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.submissions, Unset):
            submissions = []
            for submissions_item_data in self.submissions:
                submissions_item = submissions_item_data.to_dict()
                submissions.append(submissions_item)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "acceptedAt": accepted_at,
                "campus": campus,
                "cancellationReason": cancellation_reason,
                "cancelledAt": cancelled_at,
                "candidateCount": candidate_count,
                "category": category,
                "completedAt": completed_at,
                "completionStandard": completion_standard,
                "createdAt": created_at,
                "deadline": deadline,
                "deliveryDeadline": delivery_deadline,
                "deliveryLocation": delivery_location,
                "description": description,
                "id": id,
                "location": location,
                "matchingMode": matching_mode,
                "myRole": my_role,
                "providerId": provider_id,
                "providerName": provider_name,
                "providerReputation": provider_reputation,
                "rejectionReason": rejection_reason,
                "requesterId": requester_id,
                "requesterName": requester_name,
                "requesterReputation": requester_reputation,
                "requiresProof": requires_proof,
                "rewardAmount": reward_amount,
                "rewardDescription": reward_description,
                "rewardType": reward_type,
                "routeHint": route_hint,
                "status": status,
                "termsVersion": terms_version,
                "title": title,
                "updatedAt": updated_at,
            }
        )
        if auto_confirm_at is not UNSET:
            field_dict["autoConfirmAt"] = auto_confirm_at
        if cancellation_at is not UNSET:
            field_dict["cancellationAt"] = cancellation_at
        if dispute is not UNSET:
            field_dict["dispute"] = dispute
        if escrow_status is not UNSET:
            field_dict["escrowStatus"] = escrow_status
        if history is not UNSET:
            field_dict["history"] = history
        if negotiations is not UNSET:
            field_dict["negotiations"] = negotiations
        if submissions is not UNSET:
            field_dict["submissions"] = submissions

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.completion_submission_view import CompletionSubmissionView
        from ..models.negotiation_view import NegotiationView
        from ..models.task_dispute_view import TaskDisputeView
        from ..models.task_history_view import TaskHistoryView
        from ..models.task_reputation import TaskReputation

        d = dict(src_dict)

        def _parse_accepted_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                accepted_at_type_0 = datetime.datetime.fromisoformat(data)

                return accepted_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        accepted_at = _parse_accepted_at(d.pop("acceptedAt"))

        campus = TaskDetailViewCampus(d.pop("campus"))

        def _parse_cancellation_reason(data: object) -> CancellationReason | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                cancellation_reason_type_0 = CancellationReason(data)

                return cancellation_reason_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(CancellationReason | None, data)

        cancellation_reason = _parse_cancellation_reason(d.pop("cancellationReason"))

        def _parse_cancelled_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                cancelled_at_type_0 = datetime.datetime.fromisoformat(data)

                return cancelled_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        cancelled_at = _parse_cancelled_at(d.pop("cancelledAt"))

        def _parse_candidate_count(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        candidate_count = _parse_candidate_count(d.pop("candidateCount"))

        category = TaskDetailViewCategory(d.pop("category"))

        def _parse_completed_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                completed_at_type_0 = datetime.datetime.fromisoformat(data)

                return completed_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        completed_at = _parse_completed_at(d.pop("completedAt"))

        completion_standard = d.pop("completionStandard")

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        deadline = datetime.datetime.fromisoformat(d.pop("deadline"))

        delivery_deadline = datetime.datetime.fromisoformat(d.pop("deliveryDeadline"))

        def _parse_delivery_location(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        delivery_location = _parse_delivery_location(d.pop("deliveryLocation"))

        description = d.pop("description")

        id = UUID(d.pop("id"))

        location = d.pop("location")

        matching_mode = TaskDetailViewMatchingMode(d.pop("matchingMode"))

        def _parse_my_role(data: object) -> None | TaskRole:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                my_role_type_0 = TaskRole(data)

                return my_role_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | TaskRole, data)

        my_role = _parse_my_role(d.pop("myRole"))

        def _parse_provider_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                provider_id_type_0 = UUID(data)

                return provider_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        provider_id = _parse_provider_id(d.pop("providerId"))

        def _parse_provider_name(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        provider_name = _parse_provider_name(d.pop("providerName"))

        def _parse_provider_reputation(data: object) -> None | TaskReputation:
            if data is None:
                return data
            try:
                if not isinstance(data, dict):
                    raise TypeError()
                provider_reputation_type_0 = TaskReputation.from_dict(data)

                return provider_reputation_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | TaskReputation, data)

        provider_reputation = _parse_provider_reputation(d.pop("providerReputation"))

        def _parse_rejection_reason(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        rejection_reason = _parse_rejection_reason(d.pop("rejectionReason"))

        requester_id = UUID(d.pop("requesterId"))

        def _parse_requester_name(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        requester_name = _parse_requester_name(d.pop("requesterName"))

        requester_reputation = TaskReputation.from_dict(d.pop("requesterReputation"))

        requires_proof = d.pop("requiresProof")

        def _parse_reward_amount(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        reward_amount = _parse_reward_amount(d.pop("rewardAmount"))

        def _parse_reward_description(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        reward_description = _parse_reward_description(d.pop("rewardDescription"))

        reward_type = TaskDetailViewRewardType(d.pop("rewardType"))

        def _parse_route_hint(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        route_hint = _parse_route_hint(d.pop("routeHint"))

        status = TaskDetailViewStatus(d.pop("status"))

        terms_version = d.pop("termsVersion")

        title = d.pop("title")

        updated_at = datetime.datetime.fromisoformat(d.pop("updatedAt"))

        def _parse_auto_confirm_at(data: object) -> datetime.datetime | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                auto_confirm_at_type_0 = datetime.datetime.fromisoformat(data)

                return auto_confirm_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None | Unset, data)

        auto_confirm_at = _parse_auto_confirm_at(d.pop("autoConfirmAt", UNSET))

        def _parse_cancellation_at(data: object) -> datetime.datetime | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                cancellation_at_type_0 = datetime.datetime.fromisoformat(data)

                return cancellation_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None | Unset, data)

        cancellation_at = _parse_cancellation_at(d.pop("cancellationAt", UNSET))

        def _parse_dispute(data: object) -> None | TaskDisputeView | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, dict):
                    raise TypeError()
                dispute_type_0 = TaskDisputeView.from_dict(data)

                return dispute_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | TaskDisputeView | Unset, data)

        dispute = _parse_dispute(d.pop("dispute", UNSET))

        def _parse_escrow_status(data: object) -> EscrowStatus | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                escrow_status_type_0 = EscrowStatus(data)

                return escrow_status_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(EscrowStatus | None | Unset, data)

        escrow_status = _parse_escrow_status(d.pop("escrowStatus", UNSET))

        _history = d.pop("history", UNSET)
        history: list[TaskHistoryView] | Unset = UNSET
        if _history is not UNSET:
            history = []
            for history_item_data in _history:
                history_item = TaskHistoryView.from_dict(history_item_data)

                history.append(history_item)

        _negotiations = d.pop("negotiations", UNSET)
        negotiations: list[NegotiationView] | Unset = UNSET
        if _negotiations is not UNSET:
            negotiations = []
            for negotiations_item_data in _negotiations:
                negotiations_item = NegotiationView.from_dict(negotiations_item_data)

                negotiations.append(negotiations_item)

        _submissions = d.pop("submissions", UNSET)
        submissions: list[CompletionSubmissionView] | Unset = UNSET
        if _submissions is not UNSET:
            submissions = []
            for submissions_item_data in _submissions:
                submissions_item = CompletionSubmissionView.from_dict(
                    submissions_item_data
                )

                submissions.append(submissions_item)

        task_detail_view = cls(
            accepted_at=accepted_at,
            campus=campus,
            cancellation_reason=cancellation_reason,
            cancelled_at=cancelled_at,
            candidate_count=candidate_count,
            category=category,
            completed_at=completed_at,
            completion_standard=completion_standard,
            created_at=created_at,
            deadline=deadline,
            delivery_deadline=delivery_deadline,
            delivery_location=delivery_location,
            description=description,
            id=id,
            location=location,
            matching_mode=matching_mode,
            my_role=my_role,
            provider_id=provider_id,
            provider_name=provider_name,
            provider_reputation=provider_reputation,
            rejection_reason=rejection_reason,
            requester_id=requester_id,
            requester_name=requester_name,
            requester_reputation=requester_reputation,
            requires_proof=requires_proof,
            reward_amount=reward_amount,
            reward_description=reward_description,
            reward_type=reward_type,
            route_hint=route_hint,
            status=status,
            terms_version=terms_version,
            title=title,
            updated_at=updated_at,
            auto_confirm_at=auto_confirm_at,
            cancellation_at=cancellation_at,
            dispute=dispute,
            escrow_status=escrow_status,
            history=history,
            negotiations=negotiations,
            submissions=submissions,
        )

        task_detail_view.additional_properties = d
        return task_detail_view

    @property
    def additional_keys(self) -> list[str]:
        return list(self.additional_properties.keys())

    def __getitem__(self, key: str) -> Any:
        return self.additional_properties[key]

    def __setitem__(self, key: str, value: Any) -> None:
        self.additional_properties[key] = value

    def __delitem__(self, key: str) -> None:
        del self.additional_properties[key]

    def __contains__(self, key: str) -> bool:
        return key in self.additional_properties
