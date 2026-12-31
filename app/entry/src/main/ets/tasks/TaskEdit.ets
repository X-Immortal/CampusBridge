import { draftSource } from '../agent/context'
import { Campus, issue, Page, Route } from '../business/Campus'
import { SaveTaskDraftRequest, TaskDetailView, TaskDraftView, TaskView } from '../business/api'
import { ServiceError } from '../business/session'
import { campuses, categories, category, clock, localTime, mode, reward, rewardTypes } from '../business/format'
import { Action, confirmAction, Header, InfoRow, Ink, NextFrame, Notice, Paragraph, SectionTitle, toast } from '../ui/Common'
import { DateField, Field, FieldLabel, publicContentHint, WritingArea } from '../ui/Fields'
import { ChoiceGroup } from '../ui/ChoiceGroup'
import { TaskPlaces } from './Agreement'
import { TaskDeadlines, TaskHeading } from './TaskHeading'
import { descriptionHint, draft, draftGaps, edit, editable, Fields, fromTask, publication, update, validation } from './form'

const categoryIcons: Resource[] = [$r('sys.symbol.archivebox'), $r('sys.symbol.doc_text_on_doc_text'), $r('sys.symbol.book')]
const hours: number[] = [3, 12, 24, 72]

@ComponentV2
export struct TaskEdit {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Param supplement: boolean = false
  @Event close: () => void = () => { this.app.back() }
  @Local gaps: string[] = []
  @Local form: Fields = {}
  @Local original: TaskDetailView | undefined = undefined
  @Local latestTask: TaskDetailView | undefined = undefined
  @Local saved: TaskDraftView | undefined = undefined
  @Local latest: TaskDraftView | undefined = undefined
  @Local available: number | undefined = undefined
  @Local conflict: boolean = false
  @Local loading: boolean = false
  @Local busy: boolean = false
  @Local failure: string = ''
  @Local error: string = ''
  @Local showHint: boolean = false
  @Local showExtra: boolean = false
  @Local checking: boolean = false
  private baseline: string = ''
  private consulting: boolean = false
  private scroller: Scroller = new Scroller()

  aboutToAppear(): void {
    this.app.leaveChecks.set(this.route, () => this.intercept())
    this.load()
  }

  aboutToDisappear(): void {
    this.app.leaveChecks.delete(this.route)
  }

  private async consult(): Promise<void> {
    if (this.busy || this.original || this.conflict) return
    if (!this.saved || this.baseline !== JSON.stringify(draft(this.form))) {
      if (!await confirmAction(this.getUIContext(), '保存草稿后让助手完善？',
        '保存后，这份草稿会显示在助手输入框上方。点“发送”时一并引用。', '保存并继续', '继续编辑')) return
      await this.save()
      if (this.conflict || this.error) return
    }
    if (!this.saved?.id || !this.saved.draftVersion) return
    this.consulting = true
    this.app.open(Page.Assistant, { source: draftSource(this.saved), focus: 'draft' })
  }

  @Monitor('app.taskVersion')
  changed(): void {
    if (this.saved?.id && !this.busy && !this.loading && !this.conflict) {
      this.consulting = true
      this.resume()
    }
  }

  @Monitor('app.destination')
  async resume(): Promise<void> {
    if (this.app.destination !== this.route || !this.consulting || !this.saved?.id) return
    this.consulting = false
    this.busy = true
    try {
      const value = (await this.app.api.tasks.getTaskDraft(this.saved.id)).data.data
      if (value && value.draftVersion !== this.saved.draftVersion) {
        if (this.baseline === JSON.stringify(draft(this.form)) && !this.checking) {
          this.useDraft(value)
          toast(this.getUIContext(), '已载入最新草稿')
        } else {
          this.checking = false
          this.latest = value
          this.conflict = true
          this.gaps = []
          this.scroller.scrollEdge(Edge.Top)
        }
      }
    } catch (error) {
      this.conflict = true
      this.error = issue(error as Error)
    } finally {
      this.busy = false
    }
  }

  private intercept(): boolean {
    if (this.busy) return true
    if (this.loading || this.failure || this.baseline === JSON.stringify(draft(this.form))) return false
    this.askLeave()
    return true
  }

  private async askLeave(): Promise<void> {
    const copy = !!this.original || this.conflict
    try {
      const result = await this.getUIContext().getPromptAction().showDialog({
        title: copy ? '离开前另存为草稿？' : '离开前保存草稿？',
        buttons: [{ text: '继续编辑', color: Ink.secondary }, { text: '放弃修改', color: Ink.red },
          { text: copy ? '另存并离开' : '保存并离开', color: Ink.brand }]
      })
      if (result.index === 1) this.close()
      else if (result.index === 2) await this.save(copy, true)
    } catch (error) {
      // 关闭对话框后保留当前编辑内容。
    }
  }

  private async load(): Promise<void> {
    this.loading = true
    this.failure = ''
    try {
      if (this.route.id && this.route.text === 'draft') {
        const response = (await this.app.api.tasks.getTaskDraft(this.route.id)).data.data
        if (response) this.useDraft(response)
      } else if (this.route.id) {
        const task = (await this.app.api.tasks.getTaskDetail(this.route.id)).data.data
        if (!task || task.requesterId !== this.app.userId) {
          this.failure = '无法编辑这项任务'
          return
        }
        if (this.route.text === 'edit') {
          if (!editable(task)) {
            this.failure = '仅招募中且没有有效申请时可以编辑任务'
            return
          }
          this.original = task
        } else if (!['CANCELLED', 'COMPLETED', 'REJECTED'].includes(task.status ?? '')) {
          this.failure = '任务结束后可以再发类似任务'
          return
        }
        this.form = fromTask(task, !this.original)
        this.showHint = !!this.form.routeHint
        this.showExtra = !!this.form.rewardDescription
      }
      this.baseline = JSON.stringify(draft(this.form))
      this.conflict = false
      this.error = ''
      this.latest = undefined
    } catch (error) {
      this.failure = issue(error as Error)
    } finally {
      this.loading = false
    }
    if (!this.original) {
      try {
        this.available = (await this.app.api.points.account()).data.data?.balance
      } catch (error) {
        this.available = undefined
      }
    }
  }

  private useDraft(value: TaskDraftView): void {
    this.original = undefined
    this.latestTask = undefined
    this.saved = value
    this.form = fromTask(value)
    this.gaps = this.supplement ? draftGaps(draft(this.form)) : []
    this.showHint = !!this.form.routeHint
    this.showExtra = !!this.form.rewardDescription
    this.baseline = JSON.stringify(draft(this.form))
    this.conflict = false
    this.latest = undefined
    this.error = ''
  }

  private change(patch: Fields): void {
    this.form = update(this.form, patch)
    this.error = ''
  }

  private async checkLatest(): Promise<void> {
    this.busy = true
    this.latest = undefined
    this.latestTask = undefined
    try {
      if (this.original?.id) {
        const task = (await this.app.api.tasks.getTaskDetail(this.original.id)).data.data
        if (task?.requesterId === this.app.userId) this.latestTask = task
        this.error = this.latestTask ? '' : '无法编辑这项任务'
      } else if (this.saved?.id) {
        this.latest = (await this.app.api.tasks.getTaskDraft(this.saved.id)).data.data
        this.error = this.latest ? '' : '无法获取最新草稿'
      }
    } catch (cause) {
      this.error = issue(cause as Error)
    } finally {
      this.busy = false
    }
  }

  private async useLatest(): Promise<void> {
    if (!await confirmAction(this.getUIContext(), '使用最新版本？', '本页未保存的修改将丢失。', '放弃修改并更新',
      '继续核对', true)) return
    if (this.latest) this.useDraft(this.latest)
    else if (this.latestTask && editable(this.latestTask)) {
      this.original = this.latestTask
      this.form = fromTask(this.latestTask)
      this.showHint = !!this.form.routeHint
      this.showExtra = !!this.form.rewardDescription
      this.baseline = JSON.stringify(draft(this.form))
      this.latestTask = undefined
      this.conflict = false
      this.error = ''
    }
  }

  private async handle(error: Error): Promise<void> {
    this.error = issue(error)
    this.checking = false
    if (!(error instanceof ServiceError)) return
    if ((this.original && [403, 404, 409].includes(error.status)) ||
      (this.saved && [404, 409].includes(error.status))) {
      this.conflict = true
      this.gaps = []
      await this.checkLatest()
      if (this.latest && this.latest.draftVersion === this.saved?.draftVersion) {
        this.conflict = false
        this.error = error.message
        return
      }
      this.scroller.scrollEdge(Edge.Top)
      this.app.taskVersion++
    }
  }

  private fieldId(name: string): string {
    return 'task-editor-' + this.getUniqueId() + '-' + name
  }

  private validate(data: SaveTaskDraftRequest, partial: boolean): boolean {
    const problem = validation(data, partial, this.available, this.original?.createdAt)
    this.error = problem?.message ?? ''
    if (!problem) return true
    const ui = this.getUIContext()
    const target = this.fieldId(problem.field)
    ui.postFrameCallback(new NextFrame((): void => {
      try {
        const util = ui.getComponentUtils()
        const viewport = util.getRectangleById(this.fieldId('scroll'))
        const input = util.getRectangleById(target)
        if (input.size.height && viewport.size.height) {
          this.scroller.scrollBy(0, ui.px2vp(input.windowOffset.y - viewport.windowOffset.y) - 18)
        }
      } catch (error) {
        // 编辑页或补充面板已关闭。
      }
    }))
    return false
  }

  private async save(copy: boolean = false, leave: boolean = false): Promise<void> {
    if (this.busy || (this.original && !copy)) return
    const data = draft(this.form)
    if (!this.validate(data, true)) return
    this.busy = true
    try {
      const api = this.app.api.tasks
      const saved = !copy && this.saved?.id && this.saved.draftVersion
        ? (await api.updateTaskDraft(this.saved.id, this.saved.draftVersion, data)).data.data
        : (await api.createTaskDraft(data)).data.data
      if (saved) {
        this.useDraft(saved)
        this.app.taskVersion++
        toast(this.getUIContext(), copy ? '已另存为新草稿' : '草稿已保存')
        if (this.supplement || leave) this.close()
      }
    } catch (error) {
      await this.handle(error as Error)
    } finally {
      this.busy = false
    }
  }

  private check(): void {
    if (this.validate(draft(this.form), false)) {
      this.getUIContext().getFocusController().clearFocus()
      this.checking = true
    }
  }

  private async publish(): Promise<void> {
    if (this.busy || this.conflict) return
    const api = this.app.api.tasks
    const values = draft(this.form)
    const data = publication(values)
    if (!this.validate(values, false) || !data) {
      this.checking = false
      return
    }
    this.busy = true
    try {
      let task: TaskView | undefined
      if (this.original?.id && this.original.termsVersion) {
        task = (await api.editTask(this.original.id, edit(data, this.original.termsVersion))).data.data
      } else if (this.saved?.id && this.saved.draftVersion) {
        task = (await api.publishTaskDraft(this.saved.id, this.saved.draftVersion, data)).data.data
      } else {
        task = (await api.createTask(data)).data.data
      }
      this.checking = false
      this.baseline = JSON.stringify(data)
      this.app.taskChanged()
      this.app.leaveChecks.delete(this.route)
      if (this.original) this.app.back()
      else if (task?.id) {
        const target: Route = { id: task.id }
        this.app.paths.replacePath({ name: Page.Task, param: target })
      }
      toast(this.getUIContext(), task?.status === 'PENDING_REVIEW' ? '任务已提交审核' : this.original ? '修改已保存' : '任务已发布')
    } catch (error) {
      await this.handle(error as Error)
    } finally {
      this.busy = false
    }
  }

  private balanceHint(): string {
    const amount = Number(this.form.rewardAmount)
    if (this.available === undefined) return '将冻结 ' + amount + ' 积分'
    if (amount > this.available) return '可用积分不足，当前可用 ' + this.available + ' 积分'
    if (amount > 0) return '将冻结 ' + amount + ' 积分，剩余可用 ' + (this.available - amount) + ' 积分'
    return '当前可用 ' + this.available + ' 积分'
  }

  @Builder
  details(task: SaveTaskDraftRequest) {
    Column({ space: 12 }) {
      TaskHeading({ task: task })
      Text(category(task.category) + ' · ' + mode(task.matchingMode)).fontSize(14).fontColor(Ink.secondary)
      TaskDeadlines({ recruitment: clock(task.deadline), delivery: clock(task.deliveryDeadline) })
      TaskPlaces({ task: task })
    }.width('100%').alignItems(HorizontalAlign.Start)
    Paragraph({ title: '任务说明', body: task.description })
    Paragraph({ title: task.requiresProof ? '验收要求 · 建议附图' : '验收要求', body: task.completionStandard })
    Paragraph({ title: '给接单人的备注', body: task.routeHint })
    Paragraph({ title: '报酬说明', body: task.rewardDescription ?? '' })
  }

  @Builder
  preview() {
    Column() {
      SectionTitle({ title: this.original ? '核对任务修改' : '核对并发布' })
        .padding({ left: 20, right: 56, top: 18, bottom: 12 })
      Scroll() {
        Column() {
          this.details(draft(this.form))
        }.padding({ left: 20, right: 20, top: 4, bottom: 12 })
      }.align(Alignment.Top).layoutWeight(1)
      Divider().color(Ink.line)
      Column({ space: 6 }) {
        if (this.form.rewardType === 'ONLINE' && !this.original) {
          Text(this.balanceHint()).fontWeight(FontWeight.Medium).fontColor(Ink.gold).width('100%').fontSize(15)
        }
        Text(this.original ? (this.original.matchingMode === 'APPLICATION' ? '剩余待选申请会一并取消，' : '') +
          '保存后可能需要重新审核。' : '发布后不能更改报酬方式和金额。')
          .fontColor(this.original ? Ink.gold : Ink.secondary).fontSize(14).lineHeight(21).width('100%')
        Row({ space: 10 }) {
          Action({ label: '继续编辑', secondary: true, disabled: this.busy,
            action: () => { this.checking = false } }).layoutWeight(1)
          Action({ label: this.original ? '确认修改' : '发布任务', busy: this.busy,
            action: () => this.publish() }).layoutWeight(1.2)
        }.margin({ top: 6 })
      }.padding({ left: 18, right: 18, top: 12, bottom: 24 })
    }.width('100%').height('100%')
  }

  @Builder
  handleConflict() {
    Column({ space: 8 }) {
      SectionTitle({ title: this.original ? '任务已更新' : this.latest ? '草稿已更新' : '请重新核对草稿' })
      Text('本页输入已保留，请核对最新内容。').fontSize(14).fontColor(Ink.secondary)
      if (this.original) {
        if (this.latestTask) {
          Text(this.latestTask.title).fontSize(16).fontColor(Ink.text)
          Text(editable(this.latestTask) ? '仍可编辑' : '当前无法编辑').fontSize(14).fontColor(Ink.muted)
        }
        Row({ space: 10 }) {
          Action({ label: '查看最新任务', secondary: true, action: () => {
            this.app.open(Page.Task, { id: this.original?.id })
          } }).layoutWeight(1)
          if (this.latestTask && editable(this.latestTask)) {
            Action({ label: '使用最新版本', action: () => this.useLatest() }).layoutWeight(1)
          } else {
            Action({ label: '重新核对', action: () => this.checkLatest() }).layoutWeight(1)
          }
        }
      } else if (this.latest) {
        Text('最新保存于 ' + clock(this.latest.updatedAt)).fontSize(13).fontColor(Ink.muted)
        Text(this.latest.title || '未命名草稿').fontSize(16).fontColor(Ink.text)
        Text(this.latest.description || '').fontSize(14).fontColor(Ink.muted).maxLines(5)
        InfoRow({ label: '任务地点', value: [this.latest.campus, this.latest.location, this.latest.deliveryLocation]
          .filter(Boolean).join(' · ') })
        InfoRow({ label: '验收要求', value: this.latest.completionStandard ?? '' })
        InfoRow({ label: '给接单人的备注', value: this.latest.routeHint ?? '' })
        InfoRow({ label: '招募截止', value: clock(this.latest.deadline) })
        InfoRow({ label: '交付截止', value: clock(this.latest.deliveryDeadline) })
        InfoRow({ label: '报酬', value: reward(this.latest.rewardType, this.latest.rewardAmount) })
        Row({ space: 10 }) {
          Action({ label: '加载最新稿', secondary: true, action: () => this.useLatest() }).layoutWeight(1)
          Action({ label: '用当前内容保存', action: () => this.saveCurrent() }).layoutWeight(1.4)
        }
      } else {
        Action({ label: '重新核对', secondary: true, action: () => this.checkLatest() })
      }
    }.alignItems(HorizontalAlign.Start).width('100%').padding(12).backgroundColor(Ink.faint).borderRadius(12)
  }

  private async saveCurrent(): Promise<void> {
    if (this.latest && await confirmAction(this.getUIContext(), '覆盖最新稿？',
      '使用当前表单替换其他端保存的版本。', '确认保存', '继续核对')) {
      this.saved = this.latest
      await this.save()
    }
  }

  private need(name: string): boolean {
    return !this.gaps.length || this.gaps.includes(name)
  }

  @Builder
  terms() {
    if (this.need('任务类型')) {
      ChoiceGroup({ title: '', block: true, icons: categoryIcons, options: categories.map((key: string) => category(key)),
        selected: categories.findIndex(v => v === this.form.category),
        choose: (i: number) => this.change({ category: categories[i] }) })
        .id(this.fieldId('category')).accessibilityDescription('任务类型，必填')
    }
    if (this.need('标题')) {
      WritingArea({ editorId: this.fieldId('title-input'), nextField: this.need('任务说明') ? this.fieldId('body-input') : '',
        value: this.form.title, placeholder: '任务标题', heading: true, limit: 100,
        update: (v: string) => this.change({ title: v }) })
        .id(this.fieldId('title'))
    }
    if (this.need('任务说明')) {
      WritingArea({ editorId: this.fieldId('body-input'), value: this.form.description,
        placeholder: descriptionHint(this.form.category), minimum: 88,
        limit: 2000, update: (v: string) => this.change({ description: v }) })
        .id(this.fieldId('description'))
    }
    if (this.need('验收要求')) {
      Column({ space: 8 }) {
        Flex({ alignItems: ItemAlign.Center, justifyContent: FlexAlign.SpaceBetween, wrap: FlexWrap.Wrap }) {
          FieldLabel({ label: '验收要求', mandatory: true })
          if (!this.gaps.length) {
            Row({ space: 6 }) {
              Text('建议交付时附图').fontSize(13).fontColor(Ink.secondary)
              Toggle({ type: ToggleType.Switch, isOn: this.form.requiresProof ?? false }).selectedColor(Ink.brand)
                .accessibilityText('建议交付时附图')
                .onChange((value: boolean) => this.change({ requiresProof: value }))
            }
          }
        }.width('100%')
        Field({ value: this.form.completionStandard, placeholder: '怎样算完成？', multiline: true, limit: 500,
          update: (v: string) => this.change({ completionStandard: v }) })
      }.width('100%').id(this.fieldId('completionStandard'))
    }
    if (!this.gaps.length) {
      Divider().color(Ink.faint).strokeWidth(5)
    }
    if (this.need('校区')) {
      ChoiceGroup({ title: '公开地点', mandatory: true, block: true, options: campuses.slice(), selected: campuses.findIndex(v => v === this.form.campus),
        choose: (i: number) => this.change({ campus: campuses[i] }) })
        .id(this.fieldId('campus'))
    }
    if (this.need('任务地点')) {
      Field({ mandatory: true, label: this.form.category === 'ERRAND' ? '取件地点' : '任务地点', value: this.form.location,
        update: (v: string) => this.change({ location: v }) })
        .id(this.fieldId('location'))
    }
    if (!this.gaps.length) {
      Field({ label: '交付地点（选填）', value: this.form.deliveryLocation,
        update: (v: string) => this.change({ deliveryLocation: v }) })
      Row({ space: 6 }) {
        SymbolGlyph($r('sys.symbol.lock')).fontColor([Ink.brand]).fontSize(15)
        Text(this.showHint || this.form.routeHint ? '给接单人的备注' : '添加备注').fontSize(14).fontColor(Ink.brand)
        SymbolGlyph(this.showHint ? $r('sys.symbol.chevron_up') : $r('sys.symbol.chevron_down'))
          .fontSize(12).fontColor([Ink.brand])
        Text('接单后可见，可留联系方式').fontSize(13).fontColor(Ink.muted).layoutWeight(1).textAlign(TextAlign.End)
      }.width('100%').constraintSize({ minHeight: 36 }).onClick(() => { this.showHint = !this.showHint })
      if (this.showHint) {
        Field({ value: this.form.routeHint, multiline: true, limit: 300, update: (v: string) => this.change({ routeHint: v }) })
      }
      if (!this.app.wide || this.supplement) {
        Divider().color(Ink.faint).strokeWidth(5)
      }
    }
  }

  @Builder
  schedule() {
    if (this.need('任务类型')) {
      ChoiceGroup({ title: '接单方式', mandatory: true, block: true, options: ['直接接单', '由我选人'],
        selected: this.form.matchingMode === 'DIRECT_ACCEPT' ? 0 : this.form.matchingMode === 'APPLICATION' ? 1 : -1,
        choose: (i: number) => this.change({ matchingMode: i === 0 ? 'DIRECT_ACCEPT' : 'APPLICATION' }) })
      if (this.form.matchingMode) {
        Text(this.form.matchingMode === 'APPLICATION' ? '选定一位申请人后任务才开始。' : '谁先接单就由谁完成。')
          .width('100%').fontSize(13).fontColor(Ink.muted)
      }
    }
    if (this.need('招募截止') || this.need('交付截止')) {
      Row() {
        Text('招募与交付').fontSize(16).fontColor(Ink.text).fontWeight(FontWeight.Bold)
        Blank()
        Text('北京时间').fontSize(13).fontColor(Ink.muted)
      }.width('100%')
      Column({ space: 6 }) {
        DateField({ mandatory: true, label: '招募截止', value: this.form.deadline, update: (v: string) => this.change({ deadline: v }) })
          .id(this.fieldId('deadline'))
        ChoiceGroup({ title: '', block: true, options: ['3 小时后', '12 小时后', '明天此时', '3 天后'],
          choose: (i: number) => this.change({ deadline: localTime(Date.now() + hours[i] * 3600000) }) })
        DateField({ mandatory: true, label: '交付截止', value: this.form.deliveryDeadline, earliest: this.form.deadline,
          update: (v: string) => this.change({ deliveryDeadline: v }) })
          .id(this.fieldId('deliveryDeadline'))
        Text('交付截止须晚于招募截止，最迟为发布后 30 天。').width('100%').fontSize(13).fontColor(Ink.muted)
          .lineHeight(20).margin({ top: 3 })
      }
    }
  }

  @Builder
  payment() {
    Divider().color(Ink.faint).strokeWidth(5)
    if (this.original) {
      InfoRow({ label: '报酬已锁定', value: reward(this.form.rewardType, Number(this.form.rewardAmount)) })
    } else {
      ChoiceGroup({ title: '任务报酬', mandatory: true, block: true, options: rewardTypes.map((key: string) => reward(key)),
        selected: rewardTypes.findIndex(v => v === this.form.rewardType),
        choose: (i: number) => this.change({ rewardType: rewardTypes[i] }) })
        .id(this.fieldId('rewardType'))
      if (this.form.rewardType === 'ONLINE') {
        Field({ label: '金额（元）', mandatory: true, value: this.form.rewardAmount, kind: InputType.Number, limit: 10,
          placeholder: '正整数', update: (v: string) => this.change({ rewardAmount: v }) })
          .id(this.fieldId('rewardAmount'))
        if (this.available !== undefined) {
          Text(this.balanceHint())
            .fontSize(14).fontColor(Number(this.form.rewardAmount) > this.available ? Ink.red : Ink.muted).width('100%')
        }
      }
    }
    if (this.form.rewardType && this.form.rewardType !== 'OFFLINE') {
      Row({ space: 5 }) {
        SymbolGlyph(this.showExtra ? $r('sys.symbol.chevron_up') : $r('sys.symbol.plus')).fontColor([Ink.brand]).fontSize(14)
        Text('补充说明').fontColor(Ink.brand).fontSize(14)
      }.height(38).width('100%').onClick(() => { this.showExtra = !this.showExtra })
    }
    if (this.form.rewardType === 'OFFLINE' || this.showExtra) {
      Field({ label: this.form.rewardType === 'OFFLINE' ? '线下报酬和支付方式' : '',
        mandatory: this.form.rewardType === 'OFFLINE', value: this.form.rewardDescription, multiline: true, limit: 200,
        update: (v: string) => this.change({ rewardDescription: v }) })
        .id(this.fieldId('rewardDescription'))
    }
  }

  build() {
    Column() {
      Header({ app: this.app, help: publicContentHint, title: this.gaps.length ? '补充草稿' : this.original ? '编辑任务' : this.saved ? '编辑草稿' :
        this.route.text === 'repost' ? '再发类似任务' : '发任务',
        label: this.gaps.length ? '完整表单' :
          this.supplement || this.loading || this.failure || this.original || this.conflict ? '' : '让助手完善',
        busy: this.busy, action: () => {
          if (this.gaps.length) this.gaps = []
          else this.consult()
        }, back: () => { if (!this.intercept()) this.close() } })
      if (this.loading || this.failure) {
        Notice({ busy: this.loading, title: this.failure, label: '重新加载', action: () => this.load() })
      } else {
        Scroll(this.scroller) {
          Column({ space: 15 }) {
            if (this.conflict) {
              this.handleConflict()
            }
            if (this.gaps.length && !this.gaps.includes('标题')) {
              Text(this.saved?.title).fontWeight(FontWeight.Bold).fontSize(16).fontColor(Ink.text).width('100%')
            }
            GridRow({ columns: this.app.wide && !this.supplement ? 2 : 1, gutter: { x: 28, y: 15 } }) {
              GridCol() {
                Column({ space: 15 }) {
                  this.terms()
                }.width('100%')
              }
              GridCol() {
                Column({ space: 15 }) {
                  this.schedule()
                  if (this.need('任务报酬')) {
                    this.payment()
                  }
                }.width('100%')
              }
            }.width('100%')
          }.width('100%').constraintSize({ maxWidth: 1080 })
            .padding({ left: 17, right: 17, top: 12, bottom: 22 }).enabled(!this.busy)
        }.layoutWeight(1).align(Alignment.Top).scrollBar(BarState.Off).id(this.fieldId('scroll'))
        Divider().color(Ink.line)
        if (this.error) {
          Text(this.error).fontSize(14).fontColor(Ink.red).margin({ top: 9 })
        }
        Row({ space: 10 }) {
          if (!this.original || this.conflict) {
            Action({ label: this.conflict ? '另存为新草稿' : '保存草稿', secondary: !this.supplement, busy: this.busy,
              action: () => this.save(this.conflict) }).layoutWeight(1)
          }
          if (!this.supplement && !this.conflict) {
            Action({ label: this.original ? '核对修改' : '核对并发布', disabled: this.busy,
              action: () => this.check() }).layoutWeight(1.2)
          }
        }.padding({ left: 16, right: 16, top: 10, bottom: this.supplement ? 30 : 12 }).width('100%')
          .constraintSize({ maxWidth: 540 })
      }
    }.width('100%').height('100%')
      .bindSheet($$this.checking, this.preview(), { height: SheetSize.LARGE, backgroundColor: Ink.paper })
  }
}
