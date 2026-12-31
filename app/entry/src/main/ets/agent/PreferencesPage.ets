import { Campus, Route } from '../business/Campus'
import { campuses, categories, category, relative } from '../business/format'
import { assistantIssue } from '../ui/ChatModel'
import { ChoiceGroup } from '../ui/ChoiceGroup'
import { confirmAction, Header, IconButton, Ink, Notice, toast } from '../ui/Common'
import { Field } from '../ui/Fields'
import { Result, Rows, Tail } from '../ui/Rows'
import { TagField } from '../ui/TagField'
import { Memory, Preferences } from './assistantApi'
import { changedPreferences, PreferenceForm, preferenceForm, toggleChoice } from './preferences'

@ComponentV2
export struct PreferencesPage {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local rows: Rows<Memory> = new Rows<Memory>(20, (item: Memory) => item.memoryId)
  @Local ready: boolean = false
  @Local saving: boolean = false
  @Local deleting: string = ''
  @Local sites: string[] = []
  @Local kinds: string[] = []
  @Local windows: string[] = []
  @Local timeText: string = ''
  @Local reward: string = ''
  @Local style: string = ''
  @Local privacy: number = 0
  @Local base: PreferenceForm = preferenceForm()

  aboutToAppear(): void {
    this.app.leaveChecks.set(this.route, () => this.intercept())
    this.load(true)
  }

  aboutToDisappear(): void {
    this.app.leaveChecks.delete(this.route)
  }

  private load(reset: boolean): void {
    this.rows.load(async (page: number): Promise<Result<Memory>> => {
      const result = await this.app.api.assistant.memories(page)
      if (!this.ready) {
        this.fill(preferenceForm(result.profile))
        this.ready = true
      }
      return { items: result.items,
        total: (page - 1) * result.size + result.items.length + (result.hasMore ? 1 : 0) }
    }, reset, this.ready)
  }

  private fill(form: PreferenceForm): void {
    this.base = form
    this.sites = form.campuses
    this.kinds = form.categories
    this.windows = form.windows
    this.timeText = ''
    this.reward = form.reward
    this.style = form.style
    this.privacy = form.privacy
  }

  private changes(): Preferences {
    const time = this.timeText.trim()
    return changedPreferences(this.base, {
      campuses: this.sites, categories: this.kinds,
      windows: time && !this.windows.includes(time) ? this.windows.concat(time) : this.windows,
      reward: this.reward, style: this.style, privacy: this.privacy
    })
  }

  private intercept(): boolean {
    if (this.saving) return true
    if (!Object.keys(this.changes()).length) return false
    confirmAction(this.getUIContext(), '放弃未保存的偏好？', '离开后，本次修改将丢失。', '放弃修改', '继续编辑', true)
      .then((ok: boolean) => { if (ok) this.app.back() })
    return true
  }

  private async save(): Promise<void> {
    if (this.saving) return
    const patch = this.changes()
    if (!Object.keys(patch).length) return
    this.saving = true
    try {
      this.fill(preferenceForm(await this.app.api.assistant.updateProfile(patch)))
      toast(this.getUIContext(), '偏好已保存')
    } catch (error) {
      toast(this.getUIContext(), assistantIssue(error as Error))
    } finally {
      this.saving = false
    }
  }

  private async remove(item: Memory): Promise<void> {
    if (this.deleting || !await confirmAction(this.getUIContext(), '删除这条记忆？', item.content, '删除', '取消', true)) return
    this.deleting = item.memoryId
    try {
      await this.app.api.assistant.forget(item.memoryId)
      this.rows.items = this.rows.items.filter(row => row.memoryId !== item.memoryId)
      this.rows.total--
      this.load(true)
    } catch (error) {
      toast(this.getUIContext(), assistantIssue(error as Error))
    } finally {
      this.deleting = ''
    }
  }

  @Builder
  form() {
    Column({ space: 15 }) {
      ChoiceGroup({ title: '常用校区', options: campuses.slice(), checked: this.sites,
        choose: (i: number) => { this.sites = toggleChoice(this.sites, campuses[i]) } })
      ChoiceGroup({ title: '偏好的任务类型', options: categories.map(value => category(value)),
        checked: this.kinds.map(value => category(value)),
        choose: (i: number) => { this.kinds = toggleChoice(this.kinds, categories[i]) } })
      TagField({ label: '通常有空的时段', values: this.windows, text: this.timeText, limit: 10, length: 160,
        placeholder: '例如工作日晚上', typeText: (v: string) => { this.timeText = v },
        update: (v: string[]) => { this.windows = v } })
      Field({ label: '报酬偏好', value: this.reward, limit: 160, placeholder: '例如优先考虑积分支付',
        update: (v: string) => { this.reward = v } })
      Field({ label: '沟通习惯', value: this.style, limit: 160, placeholder: '例如先给结论，再说明理由',
        update: (v: string) => { this.style = v } })
      ChoiceGroup({ title: '公开内容中的宿舍信息', options: ['未设置', '避免写明门牌', '无特别要求'],
        selected: this.privacy, choose: (i: number) => { this.privacy = i } })
    }.enabled(!this.saving).width('100%').padding({ top: 12 })
  }

  @Builder
  memory(item: Memory) {
    Row({ space: 8 }) {
      Column({ space: 6 }) {
        Text(item.content).fontSize(15).fontColor(Ink.text).lineHeight(22)
        Text((item.category === 'PREFERENCE' ? '偏好' : item.category === 'CONSTRAINT' ? '限制' : '经历') +
          (item.source === 'USER_DECLARED' ? ' · 你曾提到' : ' · 助手推断') + ' · ' + relative(item.updatedAt))
          .fontSize(13).fontColor(Ink.muted)
      }.layoutWeight(1).alignItems(HorizontalAlign.Start)
      IconButton({ label: '删除记忆', diameter: 18, icon: $r('sys.symbol.trash'), tint: Ink.muted,
        action: () => this.remove(item) }).enabled(!this.deleting && !this.rows.busy)
    }.width('100%').padding({ top: 10, bottom: 10 })
  }

  build() {
    Column() {
      Header({ app: this.app, title: '偏好管理', label: '保存', busy: this.saving || !Object.keys(this.changes()).length,
        back: () => { if (!this.intercept()) this.app.back() }, action: () => this.save() })
      if (!this.ready) {
        Notice({ busy: this.rows.busy, title: '无法读取偏好', label: '重新加载', action: () => this.load(true) })
          .layoutWeight(1)
      } else {
        List() {
          ListItem() { this.form() }
          ListItem() {
            Column({ space: 14 }) {
              Divider().color(Ink.line)
              Text('对话记忆').fontSize(17).fontWeight(FontWeight.Bold).fontColor(Ink.text)
              if (!this.rows.items.length && !this.rows.error && !this.rows.busy) {
                Text('暂无对话记忆').fontSize(14).fontColor(Ink.muted)
              }
            }.alignItems(HorizontalAlign.Start).width('100%').margin({ top: 6 })
          }
          ForEach(this.rows.items, (item: Memory) => {
            ListItem() { this.memory(item) }
          }, (item: Memory) => item.memoryId + item.updatedAt)
          if (this.rows.items.length < this.rows.total || this.rows.error || this.rows.busy) {
            ListItem() {
              Tail({ busy: this.rows.busy, error: this.rows.error, more: true, next: () => this.load(false) })
            }
          }
        }.layoutWeight(1).width('100%').padding({ left: 18, right: 18 }).contentEndOffset(28)
          .onReachEnd(() => this.load(false))
      }
    }.backgroundColor(Ink.paper).width('100%').height('100%')
  }
}
