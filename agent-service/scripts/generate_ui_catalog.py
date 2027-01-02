"""Export the client catalog and the matching read-only A2UI skill."""

import json
from pathlib import Path

from a2ui.inference_formats.direct_json.format import DirectJsonFormat  # pyright: ignore[reportMissingTypeStubs]
from a2ui.skill.generator import SkillGenerator  # pyright: ignore[reportMissingTypeStubs]

from campusbridge_agent.ui import catalog

PROJECT = Path(__file__).resolve().parents[1]

TOOL_GUIDE = """新建界面和画布的 surface_id 由系统分配。用 show_ui 生成内嵌界面。把返回的 Markdown 链接放在本轮最终回复中需要显示界面的位置，前后留空行。每个界面引用一次，可用描述性文字替换链接文字。
用 open_canvas 新建可跨轮次编辑的 Canvas，填写标题 title 和概括用途与主要内容的 summary。用 list_canvases 查找本会话的画布，打开已有画布时只传 surface_id。会话一次只打开一份画布，切换会保留原画布。仅需查阅时用 get_canvas。
根据用户关心的内容组织 data_model，选择布局、文字和输入控件。用 {"path":"/字段名"} 绑定数据。
组件在 components 中平铺，根组件编号为 root，父组件用编号引用子组件。List 的 children 可用 {"componentId":"row","path":"/items"} 逐项套用行布局。
行内用 {"path":"name"} 读取本行的 name，用 {"path":"/title"} 读取整个界面的 title。
用 get_canvas 查询指定 surface_id 的最新内容。update_canvas 传 surface_id 和所见 revision，用 components 修改组件，用 data_path 定位字段，提供 value 写入，省略 value 删除。画布用途变化时可同时更新 title 和 summary。
按钮可以通过 event 发送结构化选择，context 中的路径在用户操作时读取。

按用户要做的选择组织界面。标题说明要决定什么，用 Text 的 h2 层级。背景信息放在正文，界面只保留做决定时要对照的要点。时间、地点、费用等独立事实分行写，补充说明用 caption。
用 Column 按阅读顺序排列相关字段，独立的一组内容才用 Card 包裹。Row 适合需要并排比较的短项。留白、对齐和窄屏换行由客户端处理。
字段标签简短，选项写明单位，避免重复。短选项用 ChoicePicker 的 chips，长选项用 checkbox。按钮放在相关内容末尾，写清动作，只给主操作设置 primary。提交时沿用输入控件的绑定路径，便于回显用户填写的值。

例如，以下 show_ui 参数让用户填写地点并提交。

```json
{
  "components": [
    {"id": "root", "component": "Column", "children": ["location", "send"]},
    {"id": "location", "component": "TextField", "label": "取件地点", "value": {"path": "/location"}},
    {"id": "send", "component": "Button", "variant": "primary", "child": "caption", "action": {"event": {"name": "submit", "context": {"location": {"path": "/location"}}}}},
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
        description="用 show_ui 组合内嵌界面，用 list_canvases 查找画布，用 open_canvas、get_canvas 和 update_canvas 协同编辑，查阅组件属性、数据绑定和表单提交示例。",
        include_examples=False,
    )
    skill.content = TOOL_GUIDE + skill.content
    path = PROJECT / "skills" / skill.filename
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(skill.to_markdown(), encoding="utf-8")


if __name__ == "__main__":
    main()
