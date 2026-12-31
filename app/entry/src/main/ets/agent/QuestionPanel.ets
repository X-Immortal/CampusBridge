import { ChatModel, Line } from '../ui/ChatModel'
import { Action, Ink } from '../ui/Common'
import { ChoiceGroup } from '../ui/ChoiceGroup'
import { Question, QuestionCard } from './messages'

@ComponentV2
export struct QuestionPanel {
  @Require @Param chat: ChatModel
  @Require @Param item: Line
  @Require @Param card: QuestionCard
  @Local selected: Map<string, string[]> = new Map()
  @Local custom: Map<string, string> = new Map()
  @Local error: string = ''
  @Local explain: boolean = false
  @Local explanation: string = ''

  @Computed
  get answerable(): boolean {
    return this.card.mode === 'sync'
      ? this.chat.waiting && !this.chat.stopping && !this.chat.loading && !this.chat.needsSync
      : this.chat.writable
  }

  private pick(q: Question, i: number): void {
    const choice = q.options?.[i] ?? ''
    const list = this.selected.get(q.id) ?? []
    if (!q.multiple) this.custom.delete(q.id)
    this.selected.set(q.id, list.includes(choice) ? list.filter(v => v !== choice) :
      q.multiple ? list.concat(choice) : [choice])
  }

  private submit(): void {
    if (!this.answerable) return
    this.error = ''
    if (this.explain) {
      if (this.explanation.trim()) this.chat.answer(this.card, this.explanation.trim())
      else this.error = '请填写回答'
      return
    }
    const answer: Record<string, string | string[]> = {}
    for (const q of this.card.questions) {
      const choices = (this.selected.get(q.id) ?? []).slice()
      const text = this.custom.get(q.id)?.trim()
      if (text && !choices.includes(text)) choices.push(text)
      if (choices.length) answer[q.id] = q.multiple ? choices : choices[0]
    }
    if (Object.keys(answer).length) this.chat.answer(this.card, answer)
    else this.error = '请选择或填写回答'
  }

  build() {
    Column({ space: 10 }) {
      Row() {
        Text(this.item.status === 'answered' ? '已回答' : this.item.status === 'cancelled' ? '已取消' :
          this.card.mode === 'sync' ? '等待回答' : '可稍后回答').fontSize(13).fontColor(Ink.brand).layoutWeight(1)
        if (this.item.status === 'pending' && (this.card.questions.length > 1 || this.card.questions[0]?.allowFreeText === false)) {
          Button(this.explain ? '逐项回答' : '直接说明').height(32).fontSize(14).fontColor(Ink.brand)
            .backgroundColor(Color.Transparent).enabled(this.answerable).onClick(() => {
              this.error = ''
              this.explain = !this.explain
            })
        }
      }.width('100%')
      ForEach(this.card.questions, (q: Question) => {
        Column({ space: 6 }) {
          Text(q.prompt).fontSize(16).lineHeight(23).fontColor(Ink.text).fontWeight(FontWeight.Medium)
          if (this.item.status === 'pending' && !this.explain) {
            if (q.options?.length) {
              ChoiceGroup({ title: '', options: q.options, checked: this.selected.get(q.id) ?? [],
                choose: (i: number) => this.pick(q, i) }).enabled(this.answerable)
            }
            if (q.allowFreeText !== false) {
              TextArea({ text: this.custom.get(q.id) ?? '', placeholder: '填写回答' }).maxLines(4)
                .enabled(this.answerable).backgroundColor(Ink.paper).onChange((text: string) => {
                  this.custom.set(q.id, text)
                  if (text && !q.multiple) this.selected.delete(q.id)
                })
            }
          }
        }.width('100%').alignItems(HorizontalAlign.Start)
      }, (q: Question) => q.id)
      if (this.item.status === 'pending') {
        if (this.explain) {
          TextArea({ text: this.explanation, placeholder: '用一句话说明你的选择或补充要求' }).maxLines(5)
            .enabled(this.answerable).backgroundColor(Ink.paper).onChange((text: string) => { this.explanation = text })
        }
        if (this.error) {
          Text(this.error).fontSize(14).fontColor(Ink.red)
        }
        Action({ label: '提交回答', disabled: !this.answerable, action: () => this.submit() })
      } else if (this.item.reply) {
        Text(this.item.reply).fontSize(15).fontColor(Ink.secondary)
      }
    }.width('100%').alignItems(HorizontalAlign.Start).padding(14).backgroundColor(Ink.faint).borderRadius(16)
  }
}
