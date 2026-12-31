import { common } from '@kit.AbilityKit'
import { AGenUIContainer, Surface, SurfaceManager } from '@agenui/agenui'
import { ChatModel } from '../ui/ChatModel'
import { attachCards, detachCards } from '../ui/BusinessCards'
import { Action, Chip, confirmAction, Ink, NextFrame, toast } from '../ui/Common'
import { fieldUpdate, FieldValue } from './cards'
import { Editor } from './canvas'
import { CanvasModel, EditorStatus } from './CanvasModel'
import { surfaceChunks } from './projection'

@ComponentV2
struct CanvasSurface {
  @Require @Param chat: ChatModel
  @Require @Param editor: Editor
  @Require @Param status: EditorStatus
  @Require @Param editable: boolean
  @Local instance: number = -1
  @Local contentHeight: number = 0
  @Local error: string = ''
  private manager?: SurfaceManager
  private attached: boolean = false
  private revision: number = 0
  private components: string = ''
  private dirty: boolean = false

  aboutToAppear(): void {
    const manager = new SurfaceManager(this.getUIContext().getHostContext() as common.UIAbilityContext)
    this.manager = manager
    attachCards(manager.getInstanceId(), this.chat.app, (id: string, path: string, value: FieldValue) => {
      if (!this.editable || !this.manager || id !== this.editor.id) return
      try {
        this.editor.edit(path, value)
        this.render([fieldUpdate(id, path, value)])
      } catch (error) {
        this.error = '字段已变化，请重新查询'
      }
    })
    manager.addListener({
      onCreateSurface: (surface: Surface) => {
        surface.animationEnabled = false
        this.instance = manager.getInstanceId()
      },
      onContentSizeChanged: (_id: string, _width: number, height: number) => { this.contentHeight = height },
      onReceiveActionEvent: (event: string) => {
        if (this.editable) this.chat.action(event)
      },
      onError: () => { this.error = '无法显示编辑内容，请重新查询' }
    })
    try {
      this.render([surfaceChunks(this.editor.id, this.editor.operations())[0]])
    } catch (error) {
      this.error = '无法读取编辑内容，请重新查询'
    }
  }

  aboutToDisappear(): void {
    if (this.manager) detachCards(this.manager.getInstanceId())
    this.manager?.destroy()
    this.manager = undefined
  }

  private render(operations: string[]): void {
    const manager = this.manager
    if (!manager) return
    manager.beginTextStream()
    try {
      operations.forEach((op: string) => manager.receiveTextChunk(op))
    } finally {
      manager.endTextStream()
    }
  }

  @Monitor('status')
  sync(): void {
    if (!this.attached || !this.manager) return
    if (this.revision !== this.editor.revision || (this.dirty && !this.editor.dirty)) {
      try {
        // 只改字段时保留原生控件、焦点和已测出的高度。
        const chunks = surfaceChunks(this.editor.id, this.editor.operations())
        this.render(chunks.slice(this.components === chunks[1] ? 2 : 1))
        this.components = chunks[1]
        this.revision = this.editor.revision
      } catch (error) {
        this.error = '无法同步编辑内容'
      }
    }
    this.dirty = this.editor.dirty
  }

  build() {
    Column() {
      if (this.error) {
        Text(this.error).fontColor(Ink.red).fontSize(14)
      } else if (this.instance >= 0) {
        AGenUIContainer({ surfaceId: this.editor.id, instanceId: this.instance })
          .height(this.contentHeight || undefined).constraintSize({ minHeight: 1 }).width('100%')
          .enabled(this.editable).onSizeChange((_old, next) => {
            if (next.width && !this.attached) this.getUIContext().postFrameCallback(new NextFrame(() => {
              this.attached = true
              this.sync()
            }))
          })
      }
    }.width('100%')
  }
}

@ComponentV2
export struct CanvasPanel {
  @Require @Param chat: ChatModel
  @Require @Param model: CanvasModel
  @Local changing: boolean = false

  @Computed
  get editable(): boolean {
    return this.chat.writable && !this.chat.running && !this.changing
  }

  private async save(editor: Editor, open?: boolean): Promise<void> {
    if (!this.editable) return
    this.changing = true
    try {
      if (open === false && editor.dirty) {
        editor.pause()
        const drop = await confirmAction(this.getUIContext(), '编辑内容尚未保存', '可以收起面板保留编辑，或放弃本次修改并关闭。',
          '放弃并关闭', '保留编辑', true)
        if (!drop) {
          this.model.expanded = false
          return
        }
        editor.resolve(false)
      }
      await editor.flush(open)
      if (open === false) this.model.expanded = false
    } catch (error) {
      toast(this.getUIContext(), '保存失败，已保留编辑内容')
      this.chat.refresh()
    } finally {
      this.changing = false
    }
  }

  @Builder
  body(editor: Editor) {
    Column({ space: 12 }) {
      Row() {
        Text(this.model.status.get(editor.id)?.label).fontSize(14).fontColor(this.model.status.get(editor.id)?.dirty ? Ink.gold : Ink.secondary).layoutWeight(1)
        if (this.model.status.get(editor.id)?.open && !this.model.status.get(editor.id)?.conflict) {
          Button('关闭编辑区').fontSize(14).fontColor(Ink.secondary).backgroundColor(Color.Transparent)
            .enabled(this.editable && !this.model.status.get(editor.id)?.saving).onClick(() => this.save(editor, false))
        }
      }.width('100%')
      if (this.model.status.get(editor.id)?.conflict) {
        Text(this.model.status.get(editor.id)?.canMerge ?
          '其他窗口已修改内容。可在最新版本上保留本机改过的字段，或放弃本机修改。' :
          '新版表单的字段已变化，无法合并。请先复制下方的本机修改，再使用最新版本。')
          .fontSize(14).fontColor(Ink.gold).lineHeight(21)
        ForEach(editor.differences, (difference: string) => {
          Text(difference).fontSize(14).fontColor(Ink.secondary).lineHeight(21).copyOption(CopyOptions.InApp)
        })
        Row({ space: 8 }) {
          Action({ label: '使用最新版本', secondary: true, action: () => editor.resolve(false) }).layoutWeight(1)
          if (this.model.status.get(editor.id)?.canMerge) {
            Action({ label: '保留我的修改', action: () => {
              editor.resolve(true)
              this.save(editor, true)
            } }).layoutWeight(1)
          }
        }.enabled(this.editable)
      } else if (!this.model.status.get(editor.id)?.open) {
        Action({ label: '重新打开', action: () => this.save(editor, true) }).enabled(this.editable)
      } else if (this.model.status.get(editor.id)?.error || (this.model.status.get(editor.id)?.dirty && !this.model.status.get(editor.id)?.saving)) {
        Action({ label: '立即保存', action: () => this.save(editor) }).enabled(this.editable)
      }
      if (!this.editable && !this.changing) {
        Text('助手处理期间仅可查看').fontSize(14).fontColor(Ink.muted)
      }
      CanvasSurface({ editor, status: this.model.status.get(editor.id)!, chat: this.chat, editable: this.editable && !this.model.status.get(editor.id)?.conflict && !!this.model.status.get(editor.id)?.open })
      if (this.model.draftReceipt) {
        Text('本会话最近一次保存草稿 · ' + this.model.draftReceipt.text)
          .fontColor(this.model.draftReceipt.failed ? Ink.gold : Ink.secondary).fontSize(14).lineHeight(21)
      }
      Text('自动保存仅更新此对话的编辑内容。需要存入个人草稿箱时，请告诉助手。')
        .fontColor(Ink.muted).fontSize(13).lineHeight(20)
    }.width('100%').alignItems(HorizontalAlign.Start)
  }

  build() {
    Column({ space: 8 }) {
      Row() {
        Text('编辑区').fontSize(19).fontColor(Ink.text).fontWeight(FontWeight.Bold).layoutWeight(1)
        Button('收起').backgroundColor(Ink.soft).fontSize(14).fontColor(Ink.brand)
          .onClick(() => { this.model.expanded = false })
      }.width('100%')
      if (this.model.editors.length > 1) {
        Scroll() {
          Row({ space: 6 }) {
            ForEach(this.model.editors, (editor: Editor, i: number) => {
              Chip({ label: '编辑区 ' + (i + 1), active: editor === this.model.selected,
                action: () => { this.model.selected = editor } })
            }, (editor: Editor) => editor.id)
          }
        }.scrollable(ScrollDirection.Horizontal).width('100%').align(Alignment.Start)
      }
      Scroll() {
        Column() {
          ForEach(this.model.editors.filter(editor => editor === this.model.selected), (editor: Editor) => {
            this.body(editor)
          }, (editor: Editor) => editor.id)
        }.width('100%')
      }.layoutWeight(1).align(Alignment.Top)
    }.width('100%').height('100%').padding(18).backgroundColor(Ink.paper)
  }
}
