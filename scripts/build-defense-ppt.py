# -*- coding: utf-8 -*-
"""生成 CampusBridge 2.0 答辩 PPT（10 页）。

用法：
    python scripts/build-defense-ppt.py
输出：
    docs/coursework/答辩-CampusBridge2.0.pptx

设计规范见 docs/coursework/答辩-PPT大纲.md；文字与数字来自 evidence/README.md。
"""

from pathlib import Path

from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE
from pptx.enum.text import PP_ALIGN, MSO_ANCHOR
from pptx.util import Inches, Pt

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "docs" / "coursework" / "答辩-CampusBridge2.0.pptx"

BLUE = RGBColor(0x2F, 0x6F, 0xDE)
DARK = RGBColor(0x1F, 0x2D, 0x3D)
GRAY = RGBColor(0x7A, 0x8B, 0xA6)
LIGHT = RGBColor(0xF2, 0xF5, 0xFA)
WHITE = RGBColor(0xFF, 0xFF, 0xFF)
GOLD = RGBColor(0xB0, 0x89, 0x00)
RED = RGBColor(0xD9, 0x48, 0x0F)
GREEN = RGBColor(0x2F, 0x9E, 0x44)
BORDER = RGBColor(0xE3, 0xE8, 0xF0)

FONT = "Microsoft YaHei"


def set_run(run, size=16, bold=False, color=DARK):
    run.font.size = Pt(size)
    run.font.bold = bold
    run.font.color.rgb = color
    run.font.name = FONT


def textbox(slide, x, y, w, h, text, size=16, bold=False, color=DARK, align=PP_ALIGN.LEFT,
            anchor=MSO_ANCHOR.TOP, spacing=1.15):
    box = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = box.text_frame
    tf.word_wrap = True
    tf.vertical_anchor = anchor
    tf.margin_left = 0
    tf.margin_right = 0
    tf.margin_top = 0
    tf.margin_bottom = 0
    lines = text.split("\n")
    for i, line in enumerate(lines):
        p = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        p.alignment = align
        p.line_spacing = spacing
        run = p.add_run()
        run.text = line
        set_run(run, size, bold, color)
    return box


def bullets(slide, x, y, w, h, items, size=15, color=DARK, gap=8):
    box = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = box.text_frame
    tf.word_wrap = True
    tf.margin_left = 0
    tf.margin_right = 0
    tf.margin_top = 0
    for i, (head, body) in enumerate(items):
        p = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        p.space_after = Pt(gap)
        p.line_spacing = 1.1
        r1 = p.add_run()
        r1.text = "• " + head + ("：" if body else "")
        set_run(r1, size, True, color)
        if body:
            r2 = p.add_run()
            r2.text = body
            set_run(r2, size, False, GRAY)
    return box


def rect(slide, x, y, w, h, fill=LIGHT, line=None, radius=False, shape=MSO_SHAPE.ROUNDED_RECTANGLE):
    s = slide.shapes.add_shape(shape if radius else MSO_SHAPE.RECTANGLE,
                               Inches(x), Inches(y), Inches(w), Inches(h))
    s.fill.solid()
    s.fill.fore_color.rgb = fill
    if line is None:
        s.line.fill.background()
    else:
        s.line.color.rgb = line
        s.line.width = Pt(1)
    s.shadow.inherit = False
    return s


def header(slide, kicker, title, page):
    rect(slide, 0, 0, 13.333, 0.12, BLUE)
    textbox(slide, 0.7, 0.45, 10, 0.3, kicker, 12, True, BLUE)
    textbox(slide, 0.7, 0.78, 11.5, 0.7, title, 28, True, DARK)
    textbox(slide, 11.6, 0.45, 1.1, 0.3, f"{page:02d}", 12, True, GRAY, PP_ALIGN.RIGHT)


def image_fit(slide, path, x, y, max_w, max_h):
    """按比例放进 max_w × max_h 的框，居中。"""
    from PIL import Image
    with Image.open(path) as im:
        iw, ih = im.size
    scale = min(max_w / iw, max_h / ih)
    w, h = iw * scale, ih * scale
    left = x + (max_w - w) / 2
    top = y + (max_h - h) / 2
    pic = slide.shapes.add_picture(str(path), Inches(left), Inches(top), Inches(w), Inches(h))
    pic.line.color.rgb = BORDER
    pic.line.width = Pt(1)
    return pic


def new_slide(prs):
    return prs.slides.add_slide(prs.slide_layouts[6])


def notes(slide, text):
    slide.notes_slide.notes_text_frame.text = text


def main():
    prs = Presentation()
    prs.slide_width = Inches(13.333)
    prs.slide_height = Inches(7.5)

    # ---------- 1 封面 ----------
    s = new_slide(prs)
    rect(s, 0, 0, 13.333, 7.5, RGBColor(0x0B, 0x1B, 0x33))
    rect(s, 0, 0, 0.18, 7.5, BLUE)
    textbox(s, 0.9, 1.1, 11.5, 0.4, "AI 原生鸿蒙软件工程实践 · 大作业", 16, False, RGBColor(0x8F, 0xB3, 0xF5))
    textbox(s, 0.9, 1.7, 11.5, 1.0, "CampusBridge 2.0", 54, True, WHITE)
    textbox(s, 0.9, 2.85, 11.5, 0.8, "说一句话就能办事的校园互助智能体", 28, False, WHITE)
    textbox(s, 0.9, 4.2, 11.5, 1.4,
            "“我脚受伤了，今晚需要取三个快递，但不希望把宿舍号直接告诉陌生人；\n"
            "我可以请对方喝咖啡，而且希望以后还能联系同一个人。”",
            18, False, RGBColor(0xC9, 0xD6, 0xEA))
    textbox(s, 0.9, 6.3, 11.5, 0.5, "殷晓瑞 · 谢易轩 · 张琼文 · 陆俊达     2026-12", 14, False, RGBColor(0x8F, 0xB3, 0xF5))
    notes(s, "开场不要讲架构。先念原题，再说一句话：我们把固定表单改成了说一句话就能办事的智能体。")

    # ---------- 2 重构 ----------
    s = new_slide(prs)
    header(s, "01 / 我们在重构什么", "不是重写业务，是在 1.0 前后各加一层", 2)
    cols = [
        ("保留", "业务内核不动", ["19 张表 / 20 组 MyBatis", "143 个 1.0 测试", "任务 / 订单 / 评价 / 消息", "Vue 前端作固定页面"], BLUE),
        ("改造", "结构上收口", ["Task.status 枚举 + 状态机", "加乐观锁 version", "分类 / 规则进本体与 Policy", "确认令牌 + 审计事件"], GOLD),
        ("新增", "2.0 的两层", ["Agent Orchestrator", "Model / Tool Gateway", "鸿蒙客户端（ArkTS）", "事件表 + 40 条评测"], GREEN),
    ]
    for i, (tag, title, items, color) in enumerate(cols):
        x = 0.7 + i * 4.05
        rect(s, x, 1.9, 3.7, 4.6, WHITE, BORDER)
        rect(s, x, 1.9, 3.7, 0.12, color, shape=MSO_SHAPE.RECTANGLE)
        textbox(s, x + 0.3, 2.2, 3.1, 0.3, tag, 12, True, color)
        textbox(s, x + 0.3, 2.55, 3.1, 0.45, title, 20, True, DARK)
        bullets(s, x + 0.3, 3.25, 3.1, 3.0, [(t, "") for t in items], 14)
    textbox(s, 0.7, 6.8, 12, 0.4, "基线：上学期 CampusBridge 1.0，192 次提交、143 个测试全绿；不套老师的 demo 模板。", 12, False, GRAY)
    notes(s, "强调：不为了方便重写 1.0；课件明确要求展示旧语义如何被发现、保留、修正。")

    # ---------- 3 一条需求 ----------
    s = new_slide(prs)
    header(s, "02 / 一条需求怎么走", "说目标 → 追问 → 卡片 → 确认 → 可信工具 → 事件", 3)
    steps = ["说目标", "追问缺失", "动态卡片", "确认令牌", "工具执行"]
    for i, step in enumerate(steps):
        x = 0.7 + i * 2.42
        shape = s.shapes.add_shape(MSO_SHAPE.CHEVRON, Inches(x), Inches(2.0), Inches(2.3), Inches(0.8))
        shape.fill.solid()
        shape.fill.fore_color.rgb = BLUE if i < 4 else GREEN
        shape.line.fill.background()
        tf = shape.text_frame
        tf.margin_left = 0
        tf.margin_right = 0
        p = tf.paragraphs[0]
        p.alignment = PP_ALIGN.CENTER
        r = p.add_run()
        r.text = step
        set_run(r, 15, True, WHITE)
    image_fit(s, ROOT / "evidence/M4/screenshots/02-challenge-risk.png", 0.7, 3.1, 3.4, 3.9)
    bullets(s, 4.5, 3.15, 8.0, 3.7, [
        ("模型只产候选", "理解目标、给出槽位和假设；不直接建单"),
        ("系统决定执行", "本体 K01–K15 + PolicyEngine 在 Action 前求值"),
        ("确认才写库", "Preview → Confirm → Execute → Record；令牌绑 taskVersion"),
        ("全过程留痕", "16 类业务事件 + 5 种流事件 + 五个版本号"),
    ], 15, gap=14)
    textbox(s, 4.5, 6.55, 8, 0.4, "截图：挑战原题第 2 张补充卡（风险披露 + 取件点 + 答谢方式）", 11, False, GRAY)
    notes(s, "对着截图讲，不解释类名。强调模型没有替用户编时间、地点、报酬。")

    # ---------- 4 红线 ----------
    s = new_slide(prs)
    header(s, "03 / 三条红线", "模型输出默认不可信；验证、授权、可审计后才成为事实", 4)
    rules = [
        ("① 候选 ≠ 事实", "模型只产出理解结果；ToolGateway 只在 confirm 之后调业务服务。", "AgentFlowTest#确认后建单_重复确认不再建单"),
        ("② 不执行生成的代码", "模型只产声明式 UiCard；客户端只渲染白名单 block，绝不 eval。", "SchemaValidatorTest / contract.test.ts"),
        ("③ 副作用必须确认", "发布、接单、取消、完成全走 Preview → Confirm → Execute → Record。", "TokenServiceTest / K13 409"),
    ]
    for i, (title, body, ev) in enumerate(rules):
        y = 1.95 + i * 1.55
        rect(s, 0.7, y, 11.9, 1.3, WHITE, BORDER)
        textbox(s, 1.0, y + 0.18, 3.2, 0.4, title, 19, True, BLUE)
        textbox(s, 1.0, y + 0.62, 8.2, 0.55, body, 14, False, DARK)
        textbox(s, 9.3, y + 0.45, 3.0, 0.5, ev, 10, False, GRAY)
    textbox(s, 0.7, 6.75, 12, 0.4, "最值钱的一条：改一个合法字段后，旧确认卡必须 409 —— K13 由数据控制，不是 if。", 13, True, GOLD)
    notes(s, "三条红线是四个里程碑共同的扣分点。每条配一个测试名，评委可现场点。")

    # ---------- 5 生成式 UI ----------
    s = new_slide(prs)
    header(s, "04 / 生成式 UI", "模型只产 Schema；客户端只认白名单", 5)
    image_fit(s, ROOT / "evidence/M2/screenshots/05-bad-card-rejected.png", 8.9, 1.75, 3.6, 4.8)
    rect(s, 0.7, 1.85, 7.8, 1.35, WHITE, BORDER)
    textbox(s, 1.0, 2.0, 7.2, 0.4, "受限词汇表", 18, True, DARK)
    textbox(s, 1.0, 2.45, 7.2, 0.6, "5 种 block：Text / Field / Choice / Token / Progress；7 种 action，副作用只有 confirm", 13, False, GRAY)
    bullets(s, 0.75, 3.5, 7.7, 2.9, [
        ("整卡拒绝", "Script、未知字段、缺确认的 confirm → 整张卡不渲染"),
        ("第二道闸", "客户端 cardGuard 拒绝坏卡并保留上一张合法卡片"),
        ("投影裁剪", "CardProjector 按身份先删禁止动作，再交 SchemaValidator"),
        ("值一致", "UI 展示值与工具参数摘要 paramDigest 必须一致"),
    ], 14, gap=10)
    textbox(s, 0.7, 6.75, 8, 0.4, "右图：坏卡页签，Script 与缺确认按钮被拒，页面列出拒绝原因。", 11, False, GRAY)
    notes(s, "如果评委问'模型生成的 UI 会不会执行代码'，答案是不会；现场可跑 /api/schema/validate。")

    # ---------- 6 现场挑战 ----------
    s = new_slide(prs)
    header(s, "05 / 现场挑战（M4 原题）", "四个功能点，冷启动一次走完", 6)
    chips = [("隐私位置", "K07 / shareDormRoom=false"), ("三件快递", "itemCount=3 / 拆单建议"),
             ("协商报酬", "NEGOTIABLE + 请喝咖啡"), ("长期偏好", "记忆写回 + 跨会话召回")]
    for i, (name, detail) in enumerate(chips):
        x = 0.7 + i * 3.05
        rect(s, x, 1.8, 2.85, 0.95, WHITE, BORDER)
        textbox(s, x + 0.18, 1.92, 2.5, 0.3, name, 15, True, BLUE)
        textbox(s, x + 0.18, 2.27, 2.5, 0.3, detail, 10, False, GRAY)
    image_fit(s, ROOT / "evidence/M4/screenshots/02-challenge-risk.png", 0.7, 3.0, 2.8, 3.8)
    image_fit(s, ROOT / "evidence/M4/screenshots/04-challenge-created.png", 3.7, 3.0, 2.8, 3.8)
    rect(s, 6.9, 3.0, 5.7, 1.5, RGBColor(0xEA, 0xF7, 0xEE), GREEN)
    textbox(s, 7.15, 3.15, 5.2, 0.4, "CHALLENGE PASS 8/8", 22, True, GREEN)
    textbox(s, 7.15, 3.7, 5.2, 0.6, "node scripts/challenge-demo.mjs\n隐私 / 风险 / 三件 / 咖啡 / 记忆，逐条断言", 12, False, DARK)
    bullets(s, 6.9, 4.75, 5.7, 2.0, [
        ("不做假选项", "11/30 评审撤掉执行不了的方案，只留“立即发布”；长期偏好写进说明与记忆（P2-1）"),
        ("记忆可撤回", "DECLARED 声明偏好；推测偏好标 INFERRED；临时记忆带 expiresAt"),
    ], 12, gap=8)
    textbox(s, 0.7, 6.85, 8, 0.3, "截图：风险披露卡与建单后的进度卡（2026-11-30 模拟器）。", 11, False, GRAY)
    notes(s, "四个功能点逐个指出来；8/8 脚本可复现，是这条挑战的硬证据。")

    # ---------- 7 可靠性 ----------
    s = new_slide(prs)
    header(s, "06 / 可靠性与容量", "三种故障现场注入，数字来自压测报告", 7)
    faults = [
        ("模型超时", "degraded=true\n规则基线继续出卡", "3/3 PASS"),
        ("工具重复", "同幂等键只建一单\n第二次返回同一 taskId", "50/50 并发"),
        ("流中断", "after 游标补齐\n序号连续、不重复", "20/20 SSE"),
    ]
    for i, (name, body, tag) in enumerate(faults):
        x = 0.7 + i * 4.05
        rect(s, x, 1.85, 3.7, 1.55, WHITE, BORDER)
        textbox(s, x + 0.25, 1.98, 3.2, 0.35, name, 17, True, DARK)
        textbox(s, x + 0.25, 2.38, 3.2, 0.6, body, 11, False, GRAY)
        textbox(s, x + 2.55, 1.98, 1.0, 0.3, tag, 11, True, BLUE, PP_ALIGN.RIGHT)
    stats = [("P95 500ms", "50 并发完整链路"), ("300 并发", "0 错误 / P95 2.7s"), ("1 个 trace_id", "客户端 → 模型 → 工具 → 业务")]
    for i, (big, small) in enumerate(stats):
        x = 0.7 + i * 4.05
        rect(s, x, 3.75, 3.7, 1.3, LIGHT)
        textbox(s, x + 0.25, 3.9, 3.2, 0.5, big, 24, True, BLUE)
        textbox(s, x + 0.25, 4.45, 3.2, 0.3, small, 11, False, GRAY)
    bullets(s, 0.75, 5.35, 11.8, 1.4, [
        ("三级降级", "模型不可用 → 规则基线（degraded）→ 后端不可用 → L2 固定页面/任务页可重试"),
        ("可观测", "每条事件带 model / ontology / prompt / schema / tool 五个版本，可按 trace_id 拉全链路"),
    ], 13, gap=8)
    textbox(s, 0.7, 6.8, 12, 0.3, "数字来源：evals/reports/load-2026-11-23T06-27-16-187Z.json；故障日志 evidence/M3/09-faults-2026-11-29.txt。", 10, False, GRAY)
    notes(s, "现场最直观的是拔网线/关模型；这里先讲数字，再现场演 L2。")

    # ---------- 8 数据与评测 ----------
    s = new_slide(prs)
    header(s, "07 / 数据与评测", "40 条八类、红队五类，每个数字都能一条命令复跑", 8)
    rows = [
        ("评测集", "40 条 / 八类", "40/40", "run-2026-12-03T01-50-08-229Z.json"),
        ("红队", "五类攻击", "5/5", "04-redteam-2026-12-03.txt"),
        ("故障", "超时 / 重复 / 断流", "3/3", "09-faults-2026-11-29.txt"),
        ("测试", "契约 + 后端", "30/30 + 342", "npm run check / mvn -o test"),
        ("事件", "16 类 + 五版本", "全链路", "EventRecorderVersionTest"),
    ]
    table = s.shapes.add_table(len(rows) + 1, 4, Inches(0.7), Inches(1.85), Inches(11.9), Inches(3.4)).table
    widths = [2.0, 3.2, 2.2, 4.5]
    for i, w in enumerate(widths):
        table.columns[i].width = Inches(w)
    heads = ["项", "口径", "结果", "证据"]
    for j, h in enumerate(heads):
        cell = table.cell(0, j)
        cell.text = h
        cell.fill.solid()
        cell.fill.fore_color.rgb = BLUE
        for p in cell.text_frame.paragraphs:
            for r in p.runs:
                set_run(r, 13, True, WHITE)
    for i, row in enumerate(rows, start=1):
        for j, val in enumerate(row):
            cell = table.cell(i, j)
            cell.text = val
            cell.fill.solid()
            cell.fill.fore_color.rgb = WHITE if i % 2 else LIGHT
            for p in cell.text_frame.paragraphs:
                for r in p.runs:
                    set_run(r, 11, j == 2, DARK if j != 3 else GRAY)
    textbox(s, 0.7, 5.5, 12, 0.4, "评测口径：端到端断言，不是逐条人工标注；P95 193ms（本机规则基线，含真实登录）。", 12, True, GOLD)
    textbox(s, 0.7, 5.95, 12, 0.9,
            "“哪几条没过？”——评测集 0 失败；产品层已知未修 F-004（信用扣分无 ruleId）、F-005（无筛选/匹配），\n"
            "写在 failures.md 里，不在评测集里假装通过。", 12, False, GRAY)
    notes(s, "先报 40/40，再主动说产品层两个未修；评委更认这种口径。")

    # ---------- 9 飞轮 ----------
    s = new_slide(prs)
    header(s, "08 / 数据飞轮", "不是训练模型，是“事件 → 失败 → 改规则 → 复测”的闭环", 9)
    loop = [("交互事件", "16 类 + 五版本"), ("失败库", "F-001…F-009"), ("改本体/Policy", "约束、追问、卡片"), ("复测", "40 条 + 指标"), ("结论", "变好/变差/没差别")]
    for i, (name, detail) in enumerate(loop):
        x = 0.7 + i * 2.45
        rect(s, x, 2.0, 2.15, 1.15, WHITE, BORDER)
        textbox(s, x + 0.15, 2.15, 1.9, 0.35, name, 15, True, BLUE, PP_ALIGN.CENTER)
        textbox(s, x + 0.15, 2.55, 1.9, 0.3, detail, 10, False, GRAY, PP_ALIGN.CENTER)
        if i < 4:
            arrow = s.shapes.add_shape(MSO_SHAPE.RIGHT_ARROW, Inches(x + 2.18), Inches(2.42), Inches(0.24), Inches(0.3))
            arrow.fill.solid()
            arrow.fill.fore_color.rgb = BLUE
            arrow.line.fill.background()
    textbox(s, 0.7, 3.45, 12, 0.4, "实验：基线（纯文本） vs 干预（四类卡片），只改“呈现方式”一个变量。", 14, True, DARK)
    bullets(s, 0.75, 4.0, 7.4, 2.4, [
        ("指标", "完成时间 / 修改次数 / 误操作 / 满意度（1–5）"),
        ("参与者", "5 个 AI 人设 × 两个条件，顺序抵消（n=5，只做描述性结论）"),
        ("可复现", "固定 goal、固定脚本、原始 JSON 落 evals/reports/flywheel-*.json"),
        ("诚实口径", "AI 模拟，不是真人用户测试；不能拿它下可用性结论"),
    ], 13, gap=9)
    rect(s, 8.5, 4.0, 4.1, 2.3, RGBColor(0xFF, 0xF7, 0xE6), GOLD)
    textbox(s, 8.75, 4.15, 3.6, 0.4, "本轮状态", 16, True, GOLD)
    textbox(s, 8.75, 4.6, 3.6, 1.6, "设计 + AI 参与者协议已定\n真人实测未做\n不填假数字\n详见 docs/coursework/M4-flywheel.md", 12, False, DARK)
    textbox(s, 0.7, 6.7, 12, 0.4, "最多人丢分的地方：把飞轮讲成“我们会收集数据”，但说不出基线、干预和指标。", 12, True, RED)
    notes(s, "明确区分：飞轮是闭环，实验是这一圈的证据；AI 参与者只能验证装置，不能替代真人。")

    # ---------- 10 诚实与边界 ----------
    s = new_slide(prs)
    header(s, "09 / 诚实与边界", "主动说没做的，比被问出来强", 10)
    gaps = [
        ("真人用户测试 / 跨组评审", "未做（选修课 + 约不到另一组）", "AI 参与者协议 + 内部评审替代，如实标注"),
        ("数据飞轮实测", "只有设计 + 协议", "按 docs/coursework/M4-flywheel.md 执行，不填假数字"),
        ("平板实拍 / 冷启动实拍", "代码与测试在，图未补", "手机 + 代码讲职责不同；现场可演冷启动"),
        ("真模型同题 A/B", "只有单条 trace", "讲通道与降级，不吹 40 条全走模型"),
    ]
    table = s.shapes.add_table(len(gaps) + 1, 3, Inches(0.7), Inches(1.9), Inches(11.9), Inches(3.2)).table
    for i, w in enumerate([3.1, 3.7, 5.1]):
        table.columns[i].width = Inches(w)
    for j, h in enumerate(["缺口", "现状", "口径 / 下一步"]):
        cell = table.cell(0, j)
        cell.text = h
        cell.fill.solid()
        cell.fill.fore_color.rgb = RED
        for p in cell.text_frame.paragraphs:
            for r in p.runs:
                set_run(r, 13, True, WHITE)
    for i, row in enumerate(gaps, start=1):
        for j, val in enumerate(row):
            cell = table.cell(i, j)
            cell.text = val
            cell.fill.solid()
            cell.fill.fore_color.rgb = WHITE if i % 2 else LIGHT
            for p in cell.text_frame.paragraphs:
                for r in p.runs:
                    set_run(r, 11, j == 0, DARK if j != 2 else GRAY)
    textbox(s, 0.7, 5.5, 12, 0.6, "设计债：会话 / 令牌 / 幂等 / 流仍在内存（D3）；助手通道 requesterId 由 body 传入（D1）。", 13, True, GOLD)
    textbox(s, 0.7, 6.05, 12, 0.6, "下一步：真人 5 人飞轮 → 平板实拍 → 真模型 40 条 A/B → 会话与幂等落库。", 13, False, DARK)
    textbox(s, 0.7, 6.75, 12, 0.4, "谢谢，接下来回答问题。", 14, True, BLUE)
    notes(s, "最后 30 秒留给提问；主动列缺口，评委会觉得可控。")

    OUT.parent.mkdir(parents=True, exist_ok=True)
    prs.save(OUT)
    print(f"saved: {OUT}")


if __name__ == "__main__":
    main()
