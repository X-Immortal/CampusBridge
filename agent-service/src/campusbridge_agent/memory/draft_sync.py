from datetime import UTC, datetime
from typing import Annotated, Any
from zoneinfo import ZoneInfo

from pydantic import AwareDatetime, Field, StringConstraints
from pydantic.alias_generators import to_camel

from campusbridge_agent.api.contracts import ApiInput, ApiModel
from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, required
from campusbridge_agent.clients.generated.api.tasks import (
    create_task_draft,
    get_task_draft,
    update_task_draft,
)
from campusbridge_agent.clients.generated.models.create_task_request_category import (
    CreateTaskRequestCategory as Category,
)
from campusbridge_agent.clients.generated.models.create_task_request_matching_mode import (
    CreateTaskRequestMatchingMode as MatchingMode,
)
from campusbridge_agent.clients.generated.models.create_task_request_reward_type import (
    CreateTaskRequestRewardType as RewardType,
)
from campusbridge_agent.clients.generated.models.save_task_draft_request import SaveTaskDraftRequest
from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
from campusbridge_agent.clients.generated.models.task_list_item_view import TaskListItemView
from campusbridge_agent.errors import AgentError, AgentErrorCode
from campusbridge_agent.memory.threads import Threads


class DraftFields(ApiInput):
    category: Category | None = None
    matching_mode: MatchingMode | None = None
    title: (
        Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=100)]
        | None
    ) = None
    description: (
        Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=2000)]
        | None
    ) = None
    campus: (
        Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=50)] | None
    ) = None
    location: (
        Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=120)]
        | None
    ) = None
    delivery_location: Annotated[str, StringConstraints(max_length=120)] | None = None
    deadline: AwareDatetime | None = None
    reward_type: RewardType | None = None
    reward_amount: Annotated[int, Field(gt=0, strict=True)] | None = None
    reward_description: Annotated[str, StringConstraints(max_length=200)] | None = None
    completion_standard: (
        Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=500)]
        | None
    ) = None
    requires_proof: bool | None = None
    route_hint: Annotated[str, StringConstraints(max_length=300)] | None = None

    @classmethod
    def from_business(cls, payload: TaskDraftView | TaskListItemView) -> "DraftFields":
        data = payload.to_dict()
        fields = {
            to_camel(key): data[to_camel(key)] for key in cls.model_fields if to_camel(key) in data
        }
        if fields.get("deadline"):
            fields["deadline"] = parse_timestamp(fields["deadline"])
        return cls.model_validate(fields)

    def wire(self, *, patch: bool = False) -> dict[str, Any]:
        return self.model_dump(mode="json", by_alias=True, exclude_unset=patch)

    def missing(self) -> list[str]:
        required = [
            "category",
            "title",
            "description",
            "campus",
            "location",
            "deadline",
            "rewardType",
            "completionStandard",
            "requiresProof",
        ]
        if self.reward_type == RewardType.ONLINE:
            required.append("rewardAmount")
        elif self.reward_type == RewardType.OFFLINE:
            required.append("rewardDescription")
        values = self.wire()
        return [key for key in required if values[key] is None or values[key] == ""]

    def for_publish(self) -> dict[str, Any]:
        result = self.model_dump(mode="json", by_alias=True, exclude_none=True)
        result.setdefault(
            "matchingMode",
            MatchingMode.DIRECT_ACCEPT
            if self.category == Category.ERRAND
            else MatchingMode.APPLICATION,
        )
        if self.reward_type != RewardType.ONLINE:
            result.pop("rewardAmount", None)
        return result


class TaskDraftState(ApiModel):
    draft_id: int | None = None
    draft_updated_at: AwareDatetime | None = None
    persisted: bool = False
    fields: DraftFields
    missing_required_fields: list[str]
    state_version: int

    def wire(self) -> dict[str, Any]:
        return self.model_dump(mode="json", by_alias=True)


class DraftSyncError(AgentError):
    def __init__(
        self,
        code: AgentErrorCode,
        message: str,
        *,
        errors: list[Any] | None = None,
        draft: TaskDraftState | None = None,
    ) -> None:
        super().__init__(code, message, errors)
        self.draft = draft


def parse_timestamp(value: str | datetime) -> datetime:
    parsed = datetime.fromisoformat(value) if isinstance(value, str) else value
    # Core timestamps without an explicit offset follow its Asia/Shanghai calendar.
    if parsed.tzinfo is None:
        parsed = parsed.replace(tzinfo=ZoneInfo("Asia/Shanghai"))
    return parsed.astimezone(UTC)


def local_deadline(fields: dict[str, Any]) -> dict[str, Any]:
    if fields.get("deadline"):
        deadline = parse_timestamp(fields["deadline"]).astimezone(ZoneInfo("Asia/Shanghai"))
        return {**fields, "deadline": deadline.replace(tzinfo=None).isoformat()}
    return fields


class DraftSyncService:
    def __init__(self, business: BusinessApi, threads: Threads) -> None:
        self.business = business
        self.threads = threads

    def _state(
        self, context: AgentRuntimeContext, draft: TaskDraftView, version: int
    ) -> TaskDraftState:
        if draft.requester_id != context.user_id:
            raise BusinessApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "草稿不存在")
        fields = DraftFields.from_business(draft)
        return TaskDraftState(
            draft_id=required(draft.id),
            draft_updated_at=parse_timestamp(required(draft.updated_at)),
            persisted=True,
            fields=fields,
            missing_required_fields=fields.missing(),
            state_version=version,
        )

    async def load(
        self, context: AgentRuntimeContext, draft_id: int, version: int
    ) -> TaskDraftState:
        if not context.verified:
            raise BusinessApiError(AgentErrorCode.ACCESS_DENIED, "通过校园实名认证后可读取草稿箱")
        draft = await self.business.call(
            get_task_draft.asyncio_detailed, context, draft_id=draft_id
        )
        return self._state(context, draft, version)

    async def sync(
        self,
        context: AgentRuntimeContext,
        current: TaskDraftState | None,
        patch: DraftFields,
        version: int,
        *,
        draft_id: int | None = None,
    ) -> TaskDraftState:
        draft_id = draft_id if draft_id is not None else current.draft_id if current else None
        base = current.fields.wire() if current and current.draft_id == draft_id else {}
        changes = patch.wire(patch=True)
        if not context.verified:
            fields = DraftFields.model_validate({**base, **changes})
            return TaskDraftState(
                fields=fields,
                missing_required_fields=fields.missing(),
                state_version=version + 1,
            )
        if draft_id is not None:
            try:
                remote = await self.load(context, draft_id, version)
            except BusinessApiError as exc:
                if exc.http_status != 404:
                    raise
                if current and current.draft_id != draft_id:
                    raise DraftSyncError(AgentErrorCode.DRAFT_NOT_FOUND, "指定草稿不存在") from exc
                preview = DraftFields.model_validate(base)
                raise DraftSyncError(
                    AgentErrorCode.DRAFT_NOT_FOUND,
                    "草稿已在草稿箱发布或删除",
                    draft=TaskDraftState(
                        fields=preview,
                        missing_required_fields=preview.missing(),
                        state_version=version + 1,
                    ),
                ) from exc
            latest = remote.fields.wire()
            if (
                current
                and current.draft_id == draft_id
                and remote.draft_updated_at != current.draft_updated_at
            ):
                conflicts = [
                    {"field": key, "previous": base[key], "remote": latest[key], "proposed": value}
                    for key, value in changes.items()
                    if latest[key] != base[key] and latest[key] != value
                ]
                if conflicts:
                    remote.state_version = version + 1
                    raise DraftSyncError(
                        AgentErrorCode.DRAFT_VERSION_CONFLICT,
                        "草稿箱中的相同字段已被修改",
                        errors=conflicts,
                        draft=remote,
                    )
            values = {**latest, **changes}
        else:
            values = {**base, **changes}
        fields = DraftFields.model_validate(values)
        body = SaveTaskDraftRequest.from_dict(
            local_deadline(fields.model_dump(mode="json", by_alias=True, exclude_none=True))
        )
        saved = (
            await self.business.call(
                update_task_draft.asyncio_detailed, context, draft_id=draft_id, body=body
            )
            if draft_id is not None
            else await self.business.call(create_task_draft.asyncio_detailed, context, body=body)
        )
        return self._state(context, saved, version + 1)

    async def update_catalog(
        self, context: AgentRuntimeContext, draft: TaskDraftState | None
    ) -> None:
        await self.threads.set_active_draft(context, draft.draft_id if draft else None)


def current_draft(state: dict[str, Any]) -> TaskDraftState | None:
    value = state.get("active_draft")
    return TaskDraftState.model_validate(value) if value else None


def draft_state_update(draft: TaskDraftState) -> dict[str, Any]:
    return {
        "active_draft": draft.wire(),
        "state_version": draft.state_version,
        "pending_approval": None,
    }
