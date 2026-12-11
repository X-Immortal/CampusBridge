from campusbridge_agent.errors import AgentErrorCode, ApiError


def acquire_thread(active_threads: set[str], thread_id: str) -> None:
    if thread_id in active_threads:
        raise ApiError(AgentErrorCode.RUN_ALREADY_ACTIVE, "此会话正在处理另一项操作")
    active_threads.add(thread_id)
