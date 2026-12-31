import { Ink, toast } from './Common'
import { clock, codePointCount, localTime, pickerTime } from '../business/format'

export const publicContentHint = '公开内容中请勿填写联系方式。'

@ComponentV2
export struct FieldLabel {
  @Require @Param label: string
  @Param mandatory: boolean = false

  build() {
    Text() {
      Span(this.label)
      if (this.mandatory) {
        Span(' *').fontColor(Ink.red)
      }
    }.fontSize(15).fontColor(Ink.text).fontWeight(FontWeight.Medium)
      .accessibilityText(this.label + (this.mandatory ? '，必填' : ''))
  }
}

@ComponentV2
export struct WritingArea {
  @Require @Param editorId: string
  @Param nextField: string = ''
  @Param value: string | undefined = undefined
  @Require @Param placeholder: string
  @Require @Param limit: number
  @Param heading: boolean = false
  @Param lines: number = 8
  @Param minimum: number = 110
  @Local focused: boolean = false
  @Event update: (value: string) => void = () => {}

  build() {
    Column() {
      TextArea({ text: this.value ?? '', placeholder: this.placeholder }).id(this.editorId)
        .enterKeyType(this.nextField ? EnterKeyType.Next : EnterKeyType.NEW_LINE)
        .onSubmit(() => {
          if (this.nextField) this.getUIContext().getFocusController().requestFocus(this.nextField)
        })
        .placeholderFont({ size: this.heading ? 20 : 16 }).fontSize(this.heading ? 20 : 16)
        .fontWeight(this.heading ? FontWeight.Bold : FontWeight.Regular)
        .lineHeight(this.heading ? 29 : 26).fontColor(Ink.text).placeholderColor(Ink.muted)
        .maxLength(this.limit).maxLines(this.heading ? 4 : this.lines)
        .constraintSize({ minHeight: this.heading ? 45 : this.minimum })
        .padding({ left: 0, right: 0, top: 7, bottom: 8 }).backgroundColor(Ink.paper)
        .onFocus(() => { this.focused = true }).onBlur(() => { this.focused = false })
        .onChange((v: string) => this.update(this.heading ? v.replace(/[\r\n]/g, '') : v))
      if (this.focused || (this.value?.length ?? 0) >= this.limit * 0.9) {
        Text((this.value?.length ?? 0) + '/' + this.limit).fontSize(12).fontColor(Ink.muted).margin({ bottom: 4 })
      }
      if (this.heading) {
        Divider().color(this.focused ? Ink.brand : Ink.line)
      }
    }.width('100%').alignItems(HorizontalAlign.End)
  }
}

@ComponentV2
export struct Field {
  @Param mandatory: boolean = false
  @Param count: boolean = false
  @Param codePoints: boolean = false
  @Local focused: boolean = false
  @Param label: string = ''
  @Param value: string | undefined = ''
  @Param placeholder: string = ''
  @Param limit: number = 120
  @Param multiline: boolean = false
  @Param kind: InputType = InputType.Normal
  @Param lines: number = 4
  @Event submit: () => void = () => {}
  @Event update: (value: string) => void = () => {}

  private length(): number {
    const value = this.value ?? ''
    return this.codePoints ? codePointCount(value) : value.length
  }

  private showCount(): boolean {
    return (this.count || this.multiline || this.codePoints) && (this.focused || this.length() >= this.limit * 0.9)
  }

  @Builder
  counter() {
    Text(this.length() + '/' + this.limit).fontColor(this.length() > this.limit ? Ink.red : Ink.muted)
      .fontSize(12).textAlign(TextAlign.End)
  }

  build() {
    Column({ space: 8 }) {
      if (this.label) {
        Row() {
          FieldLabel({ label: this.label, mandatory: this.mandatory })
          Blank()
          if (this.showCount()) {
            this.counter()
          }
        }.width('100%')
      }
      if (this.multiline) {
        TextArea({ text: this.value ?? '', placeholder: this.placeholder }).maxLength(this.limit)
          .constraintSize({ minHeight: 78 }).maxLines(this.lines).lineHeight(22)
          .fontSize(15).fontColor(Ink.text).placeholderColor(Ink.muted)
          .backgroundColor(this.focused ? Ink.paper : Ink.faint)
          .border({ color: this.focused ? Ink.brandLine : Color.Transparent, width: 1, radius: 12 }).padding(13)
          .onFocus(() => { this.focused = true }).onBlur(() => { this.focused = false }).onChange(this.update)
        if (!this.label && this.showCount()) {
          this.counter()
        }
      } else {
        TextInput({ text: this.value ?? '', placeholder: this.placeholder })
          .height(46).type(this.kind).maxLength(this.codePoints ? this.limit * 2 : this.limit).fontColor(Ink.text).fontSize(15)
          .backgroundColor(this.focused ? Ink.paper : Ink.faint)
          .border({ color: this.focused ? Ink.brandLine : Color.Transparent, width: 1, radius: 12 }).placeholderColor(Ink.muted)
          .onFocus(() => { this.focused = true }).onBlur(() => { this.focused = false })
          .onWillChange((change: EditableTextChangeValue) => {
            if (!this.codePoints || change.previewText?.value || codePointCount(change.content) <= this.limit) return true
            toast(this.getUIContext(), '最多输入 ' + this.limit + ' 字')
            return false
          }).onChange(this.update).onSubmit(() => this.submit())
      }
    }.width('100%').alignItems(HorizontalAlign.Start)
  }
}

@ComponentV2
export struct DateField {
  @Param mandatory: boolean = false
  @Require @Param label: string
  @Param value: string | undefined = undefined
  @Param earliest: string | undefined = undefined
  @Event update: (value: string) => void = () => {}

  private choose(): void {
    const start = new Date(localTime(Date.now()))
    const earliest = this.earliest ? new Date(this.earliest) : start
    const initial = this.value ? new Date(this.value) : new Date(earliest.getTime() + 3600000)
    try {
      this.getUIContext().showDatePickerDialog({ start, selected: initial, showTime: true, useMilitaryTime: true,
        onDateAccept: (date: Date) => this.update(pickerTime(date)) })
    } catch (error) {
      console.warn('无法打开日期选择器')
    }
  }

  build() {
    Row({ space: 12 }) {
      FieldLabel({ label: this.label, mandatory: this.mandatory })
      Text(clock(this.value) || '选择日期和时间').fontColor(this.value ? Ink.brand : Ink.muted)
        .fontSize(14).layoutWeight(1).textAlign(TextAlign.End)
      SymbolGlyph($r('sys.symbol.calendar')).fontSize(18).fontColor([Ink.brand])
    }.width('100%').constraintSize({ minHeight: 46 }).padding({ left: 13, right: 13, top: 7, bottom: 7 })
      .backgroundColor(Ink.faint).borderRadius(12).onClick(() => this.choose())
  }
}
