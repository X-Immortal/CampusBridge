import asyncio
from datetime import UTC, datetime

from langchain.tools import ToolRuntime, tool

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.auth.ephemeral import AuthorizedDeliveryHint, publish_delivery_hint
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError
from campusbridge_agent.clients.generated.api.task_applications import (
    accept_application,
    create_application,
    list_applications,
    list_my_applications,
    withdraw_application,
)
from campusbridge_agent.clients.generated.api.tasks import accept_direct
from campusbridge_agent.clients.generated.api.tasks import delete_task_draft as delete_draft_api
from campusbridge_agent.clients.generated.api.tasks import get_task_detail as task_detail_api
from campusbridge_agent.clients.generated.api.tasks import list_my_tasks as my_tasks
from campusbridge_agent.clients.generated.models.create_task_application_request import (
    CreateTaskApplicationRequest,
)
from campusbridge_agent.clients.generated.models.list_my_tasks_category import ListMyTasksCategory
from campusbridge_agent.clients.generated.models.list_my_tasks_role import ListMyTasksRole
from campusbridge_agent.clients.generated.models.list_my_tasks_status import ListMyTasksStatus
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.memory.draft_sync import DraftSyncService, current_draft, parse_timestamp
from campusbridge_agent.tools.common import (
    PreparedWrite,
    Text300,
    clipped,
    paged,
    project,
    tool_result,
)
from campusbridge_agent.tools.overview import candidate_profile
from campusbridge_agent.tools.tasks import CARD_FIELDS, Page, PositiveId, Size

TASK_FIELDS = (
    *CARD_FIELDS,
    "deliveryLocation",
    "description",
    "completionStandard",
    "requiresProof",
    "requesterId",
    "requesterName",
    "providerId",
    "providerName",
    "currentFulfillmentId",
)
APPLICATION_FIELDS = (
    "id",
    "applicationId",
    "applicantId",
    "taskId",
    "message",
    "status",
    "createdAt",
)


def task_projection(task, context):
    data = {**project(task, *TASK_FIELDS), "routeHintAvailable": bool(task.get("routeHint"))}
    # An entitled assignee can open the native detail to view the publisher's delivery secret.
    if task.get("requesterId") == context.user_id:
        data.update(project(task, "routeHint"))
    return data


def matching_tools(business: BusinessApi, sync: DraftSyncService):
    call = business.call

    async def lookup(context, task_id):
        return await call(task_detail_api.asyncio_detailed, context, task_id=task_id)

    async def recruiting(context, task_id, mode, *, owner=False):
        if not context.verified:
            raise BusinessApiError(403, "ACCESS_DENIED", "请先完成校园实名认证")
        task = await lookup(context, task_id)
        if (task.get("requesterId") == context.user_id) != owner:
            msg = "只有发布者可以选定申请者" if owner else "发布者不能承接自己的任务"
            raise BusinessApiError(403, "ACCESS_DENIED", msg)
        if task.get("status") != "OPEN" or task.get("matchingMode") != mode:
            raise BusinessApiError(409, "TASK_STATE_CONFLICT", "任务当前不支持该招募操作")
        if parse_timestamp(task["deadline"]) <= datetime.now(UTC):
            raise BusinessApiError(409, "TASK_DEADLINE_EXPIRED", "任务已过招募截止时间")
        return task

    async def prepare_delete(context, state, args):
        draft = await sync.load(context, args["draft_id"], state.get("state_version", 0))
        return PreparedWrite(
            "删除草稿",
            {**args, "updatedAt": draft.wire()["draftUpdatedAt"]},
            {"draftId": draft.draft_id, "title": draft.fields.title},
            "草稿会从个人草稿箱移除。",
        )

    async def prepare_accept(context, state, args):
        task = await recruiting(context, args["task_id"], "DIRECT_ACCEPT")
        return PreparedWrite(
            "直接接单",
            args,
            project(task, "id", "title", "deadline"),
            "接单后进入履约。5 分钟冷静期结束后退出将扣 6 信用分。",
        )

    async def prepare_apply(context, state, args):
        task = await recruiting(context, args["task_id"], "APPLICATION")
        return PreparedWrite(
            "提交接单申请",
            args,
            {"taskId": task["id"], "title": task["title"], "message": args["message"]},
            "发布者会收到申请留言，待发布者选择后进入履约。",
        )

    async def prepare_withdraw(context, state, args):
        own = await call(list_my_applications.asyncio_detailed, context)
        match = next(
            (
                item["application"]
                for item in own
                if item.get("application", {}).get("id") == args["application_id"]
            ),
            None,
        )
        if match is None:
            raise BusinessApiError(404, "RESOURCE_NOT_FOUND", "本人申请不存在")
        if match.get("status") != "PENDING":
            raise BusinessApiError(409, "TASK_STATE_CONFLICT", "只能撤回待处理申请")
        return PreparedWrite(
            "撤回接单申请",
            args,
            project(match, *APPLICATION_FIELDS),
            "撤回后发布者无法选定该申请。",
        )

    async def prepare_select(context, state, args):
        task = await recruiting(context, args["task_id"], "APPLICATION", owner=True)
        candidates = await call(list_applications.asyncio_detailed, context, task_id=task["id"])
        selected = next(
            (item for item in candidates if item.get("applicationId") == args["application_id"]),
            None,
        )
        if selected is None or selected.get("status") != "PENDING":
            raise BusinessApiError(409, "TASK_STATE_CONFLICT", "该任务的待处理申请不存在")
        profile = await candidate_profile(business, context, selected["applicantId"])
        return PreparedWrite(
            "选定任务申请者",
            args,
            {
                "taskId": task["id"],
                "title": task["title"],
                **project(selected, *APPLICATION_FIELDS),
                **profile,
            },
            "选定后进入履约，其余待处理申请会自动被拒绝。",
        )

    @tool
    async def get_task_detail(task_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]):
        """查看任务需求、发布者和接单者、招募与履约状态。"""
        task = await lookup(runtime.context, task_id)
        data = task_projection(task, runtime.context)
        if (
            task.get("routeHint")
            and task.get("currentFulfillmentId")
            and runtime.context.user_id in {task.get("requesterId"), task.get("providerId")}
        ):
            publish_delivery_hint(
                AuthorizedDeliveryHint(
                    task["id"],
                    task["currentFulfillmentId"],
                    task["status"],
                    task["routeHint"],
                )
            )
        for key, role in (("requesterId", "requesterProfile"), ("providerId", "providerProfile")):
            if task.get(key):
                data[role] = await candidate_profile(business, runtime.context, task[key])
        return data

    @tool
    async def list_my_tasks(
        runtime: ToolRuntime[AgentRuntimeContext],
        role: ListMyTasksRole | None = None,
        status: ListMyTasksStatus | None = None,
        category: ListMyTasksCategory | None = None,
        keyword: str | None = None,
        page: Page = 1,
        size: Size = 10,
    ):
        """按发布者或接单者角色、状态、品类和关键词查询本人任务。"""
        result = await call(
            my_tasks.asyncio_detailed,
            runtime.context,
            role=role or UNSET,
            status=status or UNSET,
            category=category or UNSET,
            keyword=keyword or UNSET,
            page=page,
            size=size,
        )
        return paged(result, lambda row: project(row, *TASK_FIELDS), size=size)

    @tool
    async def delete_task_draft(draft_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]):
        """在用户审批后删除本人草稿箱中的指定草稿。"""
        draft = await sync.load(runtime.context, draft_id, runtime.state.get("state_version", 0))
        if (
            draft.wire()["draftUpdatedAt"]
            != runtime.state["pending_approval"]["locked_params"]["updatedAt"]
        ):
            raise BusinessApiError(409, "DRAFT_VERSION_CONFLICT", "草稿已更新")
        await call(delete_draft_api.asyncio_detailed, runtime.context, draft_id=draft_id)
        updates = {}
        if (active := current_draft(runtime.state)) and active.draft_id == draft_id:
            await sync.update_catalog(runtime.context, None)
            updates.update(
                active_draft=None, state_version=runtime.state.get("state_version", 0) + 1
            )
        return tool_result(runtime, {"id": draft_id, "deleted": True}, **updates)

    @tool
    async def accept_task_directly(task_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]):
        """在审批后承接未过期、先到先得的任务。"""
        result = await call(accept_direct.asyncio_detailed, runtime.context, task_id=task_id)
        return tool_result(
            runtime, project(result, "id", "taskId", "status", "acceptedAt", "title")
        )

    @tool
    async def submit_task_application(
        task_id: PositiveId, message: Text300, runtime: ToolRuntime[AgentRuntimeContext]
    ):
        """在审批后向申请挑人的任务提交一条接单申请。"""
        result = await call(
            create_application.asyncio_detailed,
            runtime.context,
            task_id=task_id,
            body=CreateTaskApplicationRequest(message=message.strip()),
        )
        return tool_result(runtime, project(result, *APPLICATION_FIELDS))

    @tool
    async def withdraw_task_application(
        application_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ):
        """在审批后撤回本人尚未处理的接单申请。"""
        result = await call(
            withdraw_application.asyncio_detailed, runtime.context, application_id=application_id
        )
        return tool_result(runtime, project(result, *APPLICATION_FIELDS))

    @tool
    async def list_task_applications(
        task_id: PositiveId,
        runtime: ToolRuntime[AgentRuntimeContext],
        page: Page = 1,
        size: Size = 10,
    ):
        """由任务发布者查询申请及候选人的公开信用、评价、完成数与留言。"""
        context = runtime.context
        candidates = await call(list_applications.asyncio_detailed, context, task_id=task_id)
        start = (page - 1) * size
        selected = candidates[start : start + size]
        profiles = await asyncio.gather(
            *(candidate_profile(business, context, item["applicantId"]) for item in selected)
        )
        return clipped(
            {
                "taskId": task_id,
                "items": [
                    {**project(item, *APPLICATION_FIELDS), **profile}
                    for item, profile in zip(selected, profiles, strict=True)
                ],
                "total": len(candidates),
                "hasMore": start + size < len(candidates),
                "page": page,
                "size": size,
            }
        )

    @tool
    async def select_task_applicant(
        task_id: PositiveId, application_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ):
        """在审批后选定目标待处理申请并开始履约。"""
        result = await call(
            accept_application.asyncio_detailed,
            runtime.context,
            task_id=task_id,
            application_id=application_id,
        )
        return tool_result(runtime, project(result, *APPLICATION_FIELDS))

    return [
        get_task_detail,
        list_my_tasks,
        delete_task_draft,
        accept_task_directly,
        submit_task_application,
        withdraw_task_application,
        list_task_applications,
        select_task_applicant,
    ], {
        "delete_task_draft": prepare_delete,
        "accept_task_directly": prepare_accept,
        "submit_task_application": prepare_apply,
        "withdraw_task_application": prepare_withdraw,
        "select_task_applicant": prepare_select,
    }
