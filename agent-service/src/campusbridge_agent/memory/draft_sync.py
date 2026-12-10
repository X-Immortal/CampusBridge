from datetime import UTC, datetime
from typing import Annotated, Literal
from zoneinfo import ZoneInfo

from pydantic import AwareDatetime, BaseModel, ConfigDict, Field, StringConstraints
from pydantic.alias_generators import to_camel

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError
from campusbridge_agent.clients.generated.api.tasks import (
    create_task_draft,
    get_task_draft,
    update_task_draft,
)
from campusbridge_agent.clients.generated.models.save_task_draft_request import SaveTaskDraftRequest
from campusbridge_agent.memory.threads import Threads

Category = Literal["ERRAND", "AGENCY", "TUTORING"]
MatchingMode = Literal["DIRECT_ACCEPT", "APPLICATION"]
RewardType = Literal["FREE", "ONLINE", "OFFLINE"]


class DraftFields(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, extra="forbid")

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
    def from_business(cls, payload: dict) -> "DraftFields":
        fields = {
            to_camel(key): payload[to_camel(key)]
            for key in cls.model_fields
            if to_camel(key) in payload
        }
        if fields.get("deadline"):
            fields["deadline"] = parse_timestamp(fields["deadline"])
        return cls.model_validate(fields)

    def wire(self, *, patch: bool = False) -> dict:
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
        if self.reward_type == "ONLINE":
            required.append("rewardAmount")
        elif self.reward_type == "OFFLINE":
            required.append("rewardDescription")
        values = self.wire()
        return [key for key in required if values[key] is None or values[key] == ""]

    def for_publish(self) -> dict:
        result = self.model_dump(mode="json", by_alias=True, exclude_none=True)
        result.setdefault(
            "matchingMode", "DIRECT_ACCEPT" if self.category == "ERRAND" else "APPLICATION"
        )
        if self.reward_type != "ONLINE":
            result.pop("rewardAmount", None)
        return result


class TaskDraftState(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)

    draft_id: int | None = None
    draft_updated_at: AwareDatetime | None = None
    persisted: bool = False
    fields: DraftFields
    missing_required_fields: list[str]
    state_version: int

    def wire(self) -> dict:
        return self.model_dump(mode="json", by_alias=True)


class DraftSyncError(Exception):
    def __init__(
        self,
        code: str,
        message: str,
        *,
        errors: list | None = None,
        draft: TaskDraftState | None = None,
    ):
        super().__init__(code)
        self.code = code
        self.message = message
        self.errors = errors or []
        self.draft = draft


def parse_timestamp(value: str) -> datetime:
    parsed = datetime.fromisoformat(value)
    # Core timestamps without an explicit offset follow its Asia/Shanghai calendar.
    if parsed.tzinfo is None:
        parsed = parsed.replace(tzinfo=ZoneInfo("Asia/Shanghai"))
    return parsed.astimezone(UTC)


def local_deadline(fields: dict) -> dict:
    if fields.get("deadline"):
        deadline = parse_timestamp(fields["deadline"]).astimezone(ZoneInfo("Asia/Shanghai"))
        return {**fields, "deadline": deadline.replace(tzinfo=None).isoformat()}
    return fields


class DraftSyncService:
    def __init__(self, business: BusinessApi, threads: Threads):
        self.business = business
        self.threads = threads

    def _owned_id(self, context: AgentRuntimeContext, draft: dict) -> int:
        if draft.get("requesterId") != context.user_id:
            raise BusinessApiError(404, "RESOURCE_NOT_FOUND", "草稿不存在")
        return draft["id"]

    def _state(self, context: AgentRuntimeContext, draft: dict, version: int) -> TaskDraftState:
        draft_id = self._owned_id(context, draft)
        fields = DraftFields.from_business(draft)
        return TaskDraftState(
            draft_id=draft_id,
            draft_updated_at=parse_timestamp(draft["updatedAt"]),
            persisted=True,
            fields=fields,
            missing_required_fields=fields.missing(),
            state_version=version,
        )

    async def load(
        self, context: AgentRuntimeContext, draft_id: int, version: int
    ) -> TaskDraftState:
        if not context.verified:
            raise BusinessApiError(403, "ACCESS_DENIED", "通过校园实名认证后可读取草稿箱")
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
                    raise DraftSyncError("DRAFT_NOT_FOUND", "指定草稿不存在") from exc
                preview = DraftFields.model_validate(base)
                raise DraftSyncError(
                    "DRAFT_NOT_FOUND",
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
                        "DRAFT_VERSION_CONFLICT",
                        "草稿箱中的相同字段已被修改",
                        errors=conflicts,
                        draft=remote,
                    )
            operation = update_task_draft.asyncio_detailed
            params = {"draft_id": draft_id}
            values = {**latest, **changes}
        else:
            operation = create_task_draft.asyncio_detailed
            params = {}
            values = {**base, **changes}
        fields = DraftFields.model_validate(values)
        body = SaveTaskDraftRequest.from_dict(
            local_deadline(fields.model_dump(mode="json", by_alias=True, exclude_none=True))
        )
        saved = await self.business.call(operation, context, body=body, **params)
        return self._state(context, saved, version + 1)

    async def update_catalog(
        self, context: AgentRuntimeContext, draft: TaskDraftState | None
    ) -> None:
        await self.threads.set_active_draft(context, draft.draft_id if draft else None)


def current_draft(state: dict) -> TaskDraftState | None:
    value = state.get("active_draft")
    return TaskDraftState.model_validate(value) if value else None


def draft_state_update(draft: TaskDraftState) -> dict:
    return {
        "active_draft": draft.wire(),
        "state_version": draft.state_version,
        "pending_approval": None,
    }
