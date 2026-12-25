import pytest

from campusbridge_agent.ui.catalog import (
    CATALOG,
    PROPERTY_TYPES,
    Operations,
    compact_surface,
    patch_operation,
    surface_operations,
)


def test_catalog_validates_v09_wire_operations():
    assert (
        len(
            Operations.validate_python(
                surface_operations(
                    "draft", [{"id": "root", "component": "TaskDraftEditor", "draftId": 1}], {}
                )
            )
        )
        == 3
    )


@pytest.mark.parametrize(
    "component",
    [
        {"id": "root", "component": "WebView", "url": "https://invalid.example"},
        {"id": "root", "component": "Column", "children": ["root"]},
        {"id": "root", "component": "Text", "text": {"path": "invalid"}},
        {"id": "root", "component": "Text", "text": "标题", "unknown": True},
    ],
)
def test_unregistered_components_and_invalid_bindings_are_rejected(component):
    with pytest.raises(ValueError):
        surface_operations("invalid", [component], {})


def test_surface_updates_remain_bounded_and_replaced_or_retired():
    from campusbridge_agent.harness.state import merge_surfaces

    operations = surface_operations(
        "cards",
        [{"id": "root", "component": "TaskList", "items": {"path": "/items"}}],
        {"items": [{"taskId": 69, "title": "old"}]},
    )
    updated = compact_surface(
        "cards", [*operations, patch_operation("cards", "/items/0/title", "new")]
    )
    assert len(updated) == 3 and updated[-1]["updateDataModel"]["value"] == {
        "items": [{"taskId": 69, "title": "new"}]
    }
    assert operations[-1]["updateDataModel"]["value"] == {"items": [{"taskId": 69, "title": "old"}]}
    surfaces = merge_surfaces({}, {str(i): operations for i in range(14)})
    assert len(surfaces) == 12 and "0" not in surfaces
    assert merge_surfaces(surfaces, {"13": []}).keys() == surfaces.keys() - {"13"}


def test_catalog_accepts_native_fulfillment_navigation_and_rejects_obsolete_fields():
    from campusbridge_agent.ui.catalog import check_action

    check_action(
        {"functionCall": {"call": "navigateNative", "args": {"page": "fulfillmentDetail"}}}
    )
    with pytest.raises(ValueError):
        check_action({"functionCall": {"call": []}})
    for component in [
        {"component": "TaskDraftEditor", "draftId": 1, "missingFields": []},
        {
            "component": "FulfillmentTracker",
            "taskId": 2,
            "status": "OPEN",
            "routeHint": "secret",
        },
    ]:
        with pytest.raises(ValueError):
            surface_operations("form", [{"id": "root", **component}], {})


@pytest.mark.parametrize(
    ("component", "data"),
    [
        ({"component": "Column", "children": None}, {}),
        ({"component": "TaskCard", "taskId": None, "title": "取件"}, {}),
        ({"component": "TaskCard", "taskId": {"path": "/id"}, "title": "取件"}, {"id": "69"}),
        ({"component": "TaskCard", "taskId": {"path": "/id"}, "title": "取件"}, {"id": False}),
        ({"component": "TaskCard", "taskId": {"path": "/id"}, "title": "取件"}, {}),
    ],
)
def test_invalid_properties_fail_before_rendering(component, data):
    with pytest.raises(ValueError):
        surface_operations("invalid", [{"id": "root", **component}], data)


def test_surface_update_validates_bound_property_against_final_data():

    components = [
        {"id": "root", "component": "TaskCard", "taskId": {"path": "/id"}, "title": "取件"}
    ]
    surface = surface_operations("cards", components, {"id": 69})
    with pytest.raises(ValueError):
        compact_surface("cards", [*surface, patch_operation("cards", "/id", "70")])
    assert surface[-1]["updateDataModel"]["value"] == {"id": 69}


def test_catalog_declares_types_for_every_property():
    for name, schema in CATALOG["components"].items():
        assert set(schema["properties"]) == schema["types"].keys(), name
        assert set(schema.get("required", [])) <= schema["types"].keys(), name
        assert set(schema["types"].values()) <= PROPERTY_TYPES.keys(), name


@pytest.mark.parametrize(
    ("component", "key", "invalid"),
    [
        ({"component": "Markdown"}, "text", False),
        ({"component": "CheckBox"}, "value", "no"),
        ({"component": "Slider"}, "value", True),
        ({"component": "DateTimeInput"}, "enableTime", 1),
        ({"component": "TaskCard", "title": "取件"}, "taskId", 0),
        ({"component": "TaskCard", "title": "取件", "taskId": 69}, "status", []),
        ({"component": "TaskDraftEditor", "draftId": 9}, "draftVersion", -1),
        ({"component": "TaskDraftEditor", "draftId": 9}, "missingRequiredFields", [1]),
        ({"component": "TaskList"}, "items", [{"taskId": "not an id"}]),
        ({"component": "TaskList"}, "items", [{"id": 69, "title": False}]),
        ({"component": "TaskList", "items": []}, "actions", 123),
        ({"component": "TaskList", "items": []}, "actions", [False, 42]),
        (
            {"component": "TaskList", "items": []},
            "actions",
            [{"functionCall": {"call": "unknown"}}],
        ),
        ({"component": "TaskList"}, "items", [{}]),
        ({"component": "TaskList"}, "items", ["text"]),
        ({"component": "TaskList"}, "items", [{"id": 1, "taskId": 2, "title": "取件"}]),
        ({"component": "TaskList"}, "items", [{"id": 1, "title": "取件", "status": "UNKNOWN"}]),
        ({"component": "TaskCard", "taskId": 1, "title": "取件"}, "status", "NOT_A_STATUS"),
        ({"component": "TaskCard", "taskId": 1, "title": "取件"}, "rewardType", "CASH_ONLY"),
        ({"component": "FulfillmentTracker", "taskId": 1}, "status", "UNKNOWN"),
        ({"component": "TaskDraftEditor", "draftId": 7}, "fields", {"requiresProof": "no"}),
        ({"component": "TaskDraftEditor", "draftId": 7}, "fields", {"rewardAmount": "ten"}),
        ({"component": "TaskDraftEditor", "draftId": 7}, "fields", {"category": "unknown"}),
        (
            {"component": "ApplicantComparison", "taskId": 1},
            "applicants",
            [{"applicationId": 7, "verified": "no"}],
        ),
        (
            {"component": "ApplicantComparison", "taskId": 1},
            "applicants",
            [{"applicationId": 7, "nickname": False}],
        ),
        (
            {"component": "ApplicantComparison", "taskId": 1},
            "applicants",
            [{"applicationId": 7, "status": "UNKNOWN"}],
        ),
        ({"component": "ApplicantComparison", "taskId": 69}, "applicants", [{"applicationId": 0}]),
        ({"component": "UserCreditBadge", "nickname": "小桥", "userId": 1}, "mutualFollow", 0),
        ({"component": "FulfillmentTracker", "taskId": 69, "status": "OPEN"}, "proofId", 2**63),
    ],
)
def test_component_types_apply_to_literals_and_bindings(component, key, invalid):
    for value, data in [(invalid, {}), ({"path": "/field"}, {"field": invalid})]:
        with pytest.raises(ValueError):
            surface_operations("invalid", [{"id": "root", **component, key: value}], data)


def test_task_list_updates_reuse_card_constraints_and_preserve_previous_data():
    rows = [{"taskId": 69, "title": "取件", "rewardAmount": 0}, {"id": 70, "title": "借书"}]
    operations = surface_operations(
        "cards",
        [{"id": "root", "component": "TaskList", "items": {"path": "/items"}, "actions": []}],
        {"items": rows},
    )
    for key, invalid in [("status", False), ("taskId", -1)]:
        with pytest.raises(ValueError):
            compact_surface(
                "cards", [*operations, patch_operation("cards", f"/items/0/{key}", invalid)]
            )
    assert operations[-1]["updateDataModel"]["value"]["items"] == rows


def test_typed_business_data_accepts_task_and_candidate_projections():
    action = {"event": {"name": "select", "context": {"taskId": 69}}}
    for component in [
        {
            "component": "TaskDraftEditor",
            "draftId": 7,
            "fields": {
                "rewardAmount": 10,
                "requiresProof": False,
                "category": "ERRAND",
                "deadline": "2026-09-30T10:30:00",
            },
        },
        {
            "component": "TaskList",
            "items": [
                {
                    "id": 69,
                    "title": "取件",
                    "status": "OPEN",
                    "rewardType": "ONLINE",
                    "campus": "仙林",
                    "matchingMode": "DIRECT_ACCEPT",
                    "description": "取件后送达北门",
                }
            ],
            "actions": [action],
        },
        {
            "component": "ApplicantComparison",
            "taskId": 69,
            "applicants": [
                {"applicationId": 7, "nickname": "小桥", "verified": False, "status": "PENDING"}
            ],
            "actions": [action],
        },
    ]:
        surface_operations("tasks", [{"id": "root", **component}], {})
