import pytest

from campusbridge_agent.ui.catalog import Operations, surface_operations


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
    from campusbridge_agent.ui.catalog import compact_surface, patch_operation

    operations = surface_operations(
        "cards",
        [{"id": "root", "component": "TaskList", "items": {"path": "/items"}}],
        {"items": ["old"]},
    )
    updated = compact_surface("cards", [*operations, patch_operation("cards", "/items/0", "new")])
    assert len(updated) == 3 and updated[-1]["updateDataModel"]["value"] == {"items": ["new"]}
    assert operations[-1]["updateDataModel"]["value"] == {"items": ["old"]}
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
    from campusbridge_agent.ui.catalog import compact_surface, patch_operation

    components = [
        {"id": "root", "component": "TaskCard", "taskId": {"path": "/id"}, "title": "取件"}
    ]
    surface = surface_operations("cards", components, {"id": 69})
    with pytest.raises(ValueError):
        compact_surface("cards", [*surface, patch_operation("cards", "/id", "70")])
    assert surface[-1]["updateDataModel"]["value"] == {"id": 69}
