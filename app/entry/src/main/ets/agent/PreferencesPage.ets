import { Campus } from '../business/Campus'
import { assistantIssue } from '../ui/ChatModel'
import { confirmAction, Header, Ink, Notice, toast } from '../ui/Common'
import { AssistantSettings } from './assistantApi'

@ComponentV2
export struct PreferencesPage {
  @Require @Param app: Campus
  @Local settings?: AssistantSettings
  @Local busy: boolean = false
  @Local error: string = ''

  aboutToAppear(): void {
    this.load()
  }

  private async load(): Promise<void> {
    this.busy = true
    try {
      this.settings = await this.app.api.assistant.settings()
    } catch (error) {
      this.error = assistantIssue(error as Error)
    } finally {
      this.busy = false
    }
  }

  private async update(confirm: boolean, value: boolean): Promise<void> {
    const current = this.settings
    if (this.busy || !current || value === (confirm ? current.confirmImportantActions : current.memoryEnabled)) return
    this.busy = true
    try {
      this.settings = confirm ?
        await this.app.api.assistant.updateSettings({ confirmImportantActions: value }) :
        await this.app.api.assistant.updateSettings({ memoryEnabled: value })
    } catch (error) {
      toast(this.getUIContext(), assistantIssue(error as Error))
      this.settings = undefined
      await this.load()
    } finally {
      this.busy = false
    }
  }

  private async clear(): Promise<void> {
    if (this.busy) return
    this.busy = true
    const user = this.app.userId
    try {
      if (!await confirmAction(this.getUIContext(), '清空全部记忆？',
        '清空后无法恢复。聊天记录和助手设置会保留。', '清空', '取消', true) || user !== this.app.userId) return
      await this.app.api.assistant.clearMemories()
      toast(this.getUIContext(), '已清空全部记忆')
    } catch (error) {
      toast(this.getUIContext(), assistantIssue(error as Error))
    } finally {
      this.busy = false
    }
  }

  @Builder
  option(title: string, detail: string, confirm: boolean, checked: boolean) {
    Column({ space: 8 }) {
      Row({ space: 12 }) {
        Text(title).layoutWeight(1).fontSize(17).fontWeight(FontWeight.Medium).fontColor(Ink.text)
        Toggle({ type: ToggleType.Switch, isOn: checked }).selectedColor(Ink.brand).accessibilityText(title)
          .onChange((value: boolean) => this.update(confirm, value))
      }.width('100%')
      Text(detail).fontSize(14).lineHeight(22).fontColor(Ink.secondary).width('100%')
    }.width('100%')
  }

  build() {
    Column() {
      Header({ app: this.app, title: '助手设置' })
      if (!this.settings) {
        Notice({ busy: this.busy, title: '无法读取设置', body: this.error, label: '重新加载',
          action: () => this.load() }).layoutWeight(1)
      } else {
        Scroll() {
          Column({ space: 20 }) {
            this.option('重要操作执行前确认',
              '关闭后，助手可按你的委托直接发布任务、选人和验收，相关操作可能冻结或结算积分。已有待确认事项仍需你决定。',
              true, this.settings.confirmImportantActions)
            Divider().color(Ink.line)
            this.option('长期记忆', '在对话中可以查看、添加、更正或删除记忆。关闭后，助手暂停读取和记录，保留已有记忆。',
              false, this.settings.memoryEnabled)
            Button('清空全部记忆').fontColor(Ink.red).backgroundColor(Ink.faint).width('100%')
              .onClick(() => this.clear())
          }.width('100%').padding(20).enabled(!this.busy)
        }.layoutWeight(1).align(Alignment.Top)
      }
    }.width('100%').height('100%').backgroundColor(Ink.paper)
  }
}
