import pytest

from campusbridge_agent.ui.catalog import Operations, surface_operations
from campusbridge_agent.ui.surfaces import draft_operations


def test_catalog_validates_v09_wire_operations():
    assert len(Operations.validate_python(draft_operations({"draftId": 1}, new=True))) == 3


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
