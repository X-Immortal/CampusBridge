import { Ink } from './Common'
import { clock, localTime, pickerTime } from '../business/format'

@ComponentV2
export struct Field {
  @Param label: string = ''
  @Param value: string | undefined = ''
  @Param placeholder: string = ''
  @Param limit: number = 120
  @Param multiline: boolean = false
  @Param kind: InputType = InputType.Normal
  @Param lines: number = 4
  @Event submit: () => void = () => {}
  @Event update: (value: string) => void = () => {}

  build() {
    Column({ space: 8 }) {
      if (this.label) {
        Text(this.label).fontSize(15).fontColor(Ink.text).fontWeight(FontWeight.Medium)
      }
      if (this.multiline) {
        TextArea({ text: this.value ?? '', placeholder: this.placeholder }).maxLength(this.limit)
          .constraintSize({ minHeight: 88 }).maxLines(this.lines)
          .fontSize(15).fontColor(Ink.text).placeholderColor(Ink.muted)
          .backgroundColor(Ink.paper).border({ color: Ink.line, width: 1 }).borderRadius(8).padding(13).onChange(this.update)
      } else {
        TextInput({ text: this.value ?? '', placeholder: this.placeholder })
          .height(46).type(this.kind).maxLength(this.limit).fontColor(Ink.text).fontSize(15)
          .backgroundColor(Ink.paper).border({ color: Ink.line, width: 1 }).borderRadius(8).placeholderColor(Ink.muted)
          .onChange(this.update).onSubmit(() => this.submit())
      }
    }.width('100%').alignItems(HorizontalAlign.Start)
  }
}

@ComponentV2
export struct DateField {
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
      Text(this.label).fontSize(15).fontColor(Ink.text).fontWeight(FontWeight.Medium)
      Text(clock(this.value) || '选择日期和时间').fontColor(this.value ? Ink.brand : Ink.muted)
        .fontSize(14).layoutWeight(1).textAlign(TextAlign.End)
      SymbolGlyph($r('sys.symbol.calendar')).fontSize(18).fontColor([Ink.brand])
    }.width('100%').height(46).onClick(() => this.choose())
  }
}
