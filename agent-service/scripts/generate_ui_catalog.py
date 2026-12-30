"""Export the client catalog and the matching read-only A2UI skill."""

import json
from pathlib import Path

from a2ui.inference_formats.direct_json.format import DirectJsonFormat
from a2ui.skill.generator import SkillGenerator

from campusbridge_agent.ui import catalog

PROJECT = Path(__file__).resolve().parents[1]

TOOL_GUIDE = """用 show_ui 在一条消息中展示内容，用 open_canvas 与用户共同编辑，后续用 update_canvas 局部更新。
组件在 components 中平铺，根组件编号为 root，父组件用编号引用子组件。用 {"path":"/字段名"} 绑定 data_model 中的值。
按钮可以通过 event 发送结构化选择，context 中的路径在用户操作时读取。

例如，以下 show_ui 参数让用户填写地点并提交。

```json
{
  "surface_id": "pickup",
  "components": [
    {"id": "root", "component": "Column", "children": ["location", "send"]},
    {"id": "location", "component": "TextField", "label": "取件地点", "value": {"path": "/location"}},
    {"id": "send", "component": "Button", "child": "caption", "action": {"event": {"name": "submit", "context": {"location": {"path": "/location"}}}}},
    {"id": "caption", "component": "Text", "text": "提交地点"}
  ],
  "data_model": {}
}
```

"""


def main() -> None:
    path = Path(catalog.__file__).with_name("campus_catalog.json")
    path.write_text(
        json.dumps(catalog.CAMPUS.to_json(), ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    skill = SkillGenerator(DirectJsonFormat([catalog.CAMPUS])).generate_catalog_skill(
        name="a2ui",
        description="用 show_ui、open_canvas 和 update_canvas 组合界面，查阅组件属性、数据绑定和表单提交示例。",
        include_examples=False,
    )
    skill.content = TOOL_GUIDE + skill.content
    path = PROJECT / "skills" / skill.filename
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(skill.to_markdown(), encoding="utf-8")


if __name__ == "__main__":
    main()
