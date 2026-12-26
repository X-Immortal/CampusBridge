import { DEBUG } from 'BuildProfile'
import { Campus, Page } from '../business/Campus'
import { relative } from '../business/format'
import { assistantIssue } from '../ui/ChatModel'
import { confirmAction, IconButton, Ink, MenuRow, Notice, toast } from '../ui/Common'
import { Rows, Tail } from '../ui/Rows'
import { AssistantSpace } from './AssistantSpace'
import { ThreadSummary } from './assistantApi'

@ComponentV2
export struct ChatHistory {
  @Require @Param app: Campus
  @Require @Param space: AssistantSpace
  @Event dismiss: (then: () => void) => void = (then: () => void) => then()
  @Local deleting: string = ''

  private get rows(): Rows<ThreadSummary> {
    return this.space.history
  }

  aboutToAppear(): void {
    this.refresh()
  }

  @Monitor('app.tab', 'app.foreground', 'space.historyVersion')
  refresh(): void {
    if (this.app.tab === 2 && this.app.foreground && this.space.current && !this.space.starting) {
      this.space.loadHistory(true)
    }
  }

  @Computed
  get selectedId(): string {
    return this.space.current?.threadId ?? ''
  }

  @Monitor('selectedId')
  created(): void {
    if (this.space.current?.busy) this.refresh()
  }

  private async remove(item: ThreadSummary): Promise<void> {
    if (this.deleting) return
    const id = item.threadId
    if (this.space.generating(id)) {
      toast(this.getUIContext(), '请先停止这次生成')
      return
    }
    if (!await confirmAction(this.getUIContext(), '删除这段对话？',
      '删除后将无法再从历史会话中查看这段对话。', '删除', '取消', true)) return
    this.deleting = id
    try {
      await this.app.api.assistant.archive(id)
      this.space.deleted(id)
      this.space.loadHistory(true)
    } catch (error) {
      toast(this.getUIContext(), assistantIssue(error as Error))
    } finally {
      this.deleting = ''
    }
  }

  build() {
    Column() {
      Text('历史会话').fontSize(20).fontWeight(FontWeight.Bold).fontColor(Ink.text)
        .width('100%').padding({ top: 14, bottom: 12, left: 10 })
      if (!this.rows.items.length) {
        Notice({ title: this.rows.error ? '无法读取历史会话' : '还没有对话', busy: this.rows.busy,
          icon: $r('sys.symbol.list_bullet'), label: this.rows.error ? '重新加载' : '新建对话',
          action: () => {
            if (this.rows.error) this.space.loadHistory(true)
            else {
              const space = this.space
              this.dismiss(() => space.select(''))
            }
          } }).layoutWeight(1)
      } else {
        List({ space: 4 }) {
          ForEach(this.rows.items, (item: ThreadSummary) => {
            ListItem() {
              Row({ space: 8 }) {
                if (this.space.unread.has(item.threadId)) {
                  Circle().width(7).height(7).fill(Ink.brand)
                }
                Column({ space: 6 }) {
                  Text(item.title || item.lastMessagePreview || '新对话').fontSize(16).fontWeight(FontWeight.Medium)
                    .fontColor(Ink.text).maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis })
                  Row({ space: 8 }) {
                    if (item.title && item.lastMessagePreview) {
                      Text(item.lastMessagePreview).fontSize(13).fontColor(Ink.muted).maxLines(1)
                        .textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
                    }
                    Text(relative(item.updatedAt)).fontSize(12).fontColor(Ink.muted)
                  }.width('100%')
                }.layoutWeight(1).alignItems(HorizontalAlign.Start).padding({ top: 12, bottom: 12 })
                  .onClick(() => {
                    const space = this.space
                    this.dismiss(() => space.select(item.threadId))
                  })
                IconButton({ icon: $r('sys.symbol.trash'), label: '删除会话', tint: Ink.muted, diameter: 18,
                  action: () => this.remove(item) }).enabled(!this.deleting)
              }.width('100%').padding({ left: 12 }).borderRadius(12)
                .backgroundColor(this.selectedId === item.threadId ? Ink.soft : Ink.paper)
            }
          }, (item: ThreadSummary) => item.threadId + ':' + item.updatedAt)
          if (this.rows.items.length < this.rows.total || this.rows.error) {
            ListItem() {
              Tail({ busy: this.rows.busy, error: this.rows.error, more: true, next: () => this.space.loadHistory(false) })
            }
          }
        }.width('100%').layoutWeight(1).onReachEnd(() => this.space.loadHistory(false))
      }
      MenuRow({ title: '偏好管理', icon: $r('sys.symbol.slider_horizontal_2'), action: () => {
        const app = this.app
        this.dismiss(() => app.open(Page.Preferences))
      } })
      if (DEBUG) {
        MenuRow({ title: '本地示例', icon: $r('sys.symbol.wand_and_stars'), action: () => {
          const app = this.app
          this.dismiss(() => app.open(Page.Sample))
        } })
      }
    }.padding({ left: 16, right: 16, bottom: 8 }).width('100%').height('100%')
  }
}
