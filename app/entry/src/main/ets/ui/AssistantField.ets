import { Control, FieldValue } from '../agent/cards'
import { clock, localTime, pickerTime } from '../business/format'
import { Ink, toast } from './Common'

@ComponentV2
export struct AssistantField {
  @Require @Param field: Control
  @Event update: (value: FieldValue) => void = () => {}

  private choose(): void {
    const input = this.field
    const current = localTime(Date.now())
    const raw = !input.value ? current : input.date ? input.value.replace(' ', 'T') :
      current.slice(0, 11) + input.value
    const value = new Date(raw.length === 10 ? raw + 'T00:00:00' : raw)
    const selected = Number.isFinite(value.getTime()) ? value : new Date(current)
    try {
      if (!input.date && input.time) {
        this.getUIContext().showTimePickerDialog({ selected, useMilitaryTime: true,
          onAccept: (result: TimePickerResult) => {
            selected.setHours(result.hour, result.minute)
            this.update(pickerTime(selected).slice(11, 16))
          } })
      } else {
        this.getUIContext().showDatePickerDialog({ selected, showTime: input.time, useMilitaryTime: true,
          onDateAccept: (date: Date) => this.update(input.time ? pickerTime(date) : pickerTime(date).slice(0, 10)) })
      }
    } catch (error) {
      toast(this.getUIContext(), '无法打开时间选择器')
    }
  }

  build() {
    Column() {
      if (this.field.type === 'CheckBox') {
        Row({ space: 10 }) {
          Checkbox().select(this.field.checked).selectedColor(Ink.brand).width(21).height(21)
            .onChange((value: boolean) => {
              if (value !== this.field.checked) this.update(value)
            })
          Text(this.field.label).fontSize(15).fontColor(Ink.text).layoutWeight(1)
            .onClick(() => this.update(!this.field.checked))
        }.width('100%').constraintSize({ minHeight: 48 })
      } else if (this.field.type === 'Slider') {
        Row({ space: 12 }) {
          Text(this.field.label).fontSize(15).fontColor(Ink.text).layoutWeight(1)
          Text(String(this.field.amount)).fontSize(16).fontColor(Ink.brand).fontWeight(FontWeight.Medium)
        }.width('100%').margin({ top: 6 })
        Slider({ value: this.field.amount, min: this.field.min, max: this.field.max, step: this.field.step })
          .width('100%').selectedColor(Ink.brand).blockColor(Ink.brand).showTips(true, String(this.field.amount))
          .onChange((value: number) => {
            if (value !== this.field.amount) this.update(value)
          })
      } else if (this.field.type === 'DateTimeInput') {
        Row({ space: 10 }) {
          Text(this.field.label).fontColor(Ink.text).fontSize(15).layoutWeight(1)
          Text(clock(this.field.value) || '请选择').fontSize(14).fontColor(Ink.brand)
          SymbolGlyph($r('sys.symbol.calendar')).fontSize(18).fontColor([Ink.brand])
        }.width('100%').constraintSize({ minHeight: 48 }).onClick(() => this.choose())
      }
    }.width('100%')
  }
}
