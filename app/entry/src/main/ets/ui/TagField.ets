import { Chip, Ink, toast } from './Common'

@ComponentV2
export struct TagField {
  @Require @Param label: string
  @Require @Param values: string[]
  @Require @Param text: string
  @Param limit: number = 20
  @Param length: number = 30
  @Param placeholder: string = '输入后按回车添加'
  @Event typeText: (value: string) => void = () => {}
  @Event update: (values: string[]) => void = () => {}

  private add(): void {
    const tag = this.text.trim()
    if (!tag) return
    if (this.values.includes(tag)) {
      toast(this.getUIContext(), '已添加这个标签')
      return
    }
    if (this.values.length >= this.limit) return
    this.update(this.values.concat([tag]))
    this.typeText('')
  }

  build() {
    Column({ space: 9 }) {
      Text(this.label).fontSize(15).fontColor(Ink.text).fontWeight(FontWeight.Medium)
      if (this.values.length) {
        Flex({ wrap: FlexWrap.Wrap }) {
          ForEach(this.values, (tag: string) => {
            Chip({ label: tag, active: true, close: true,
              action: () => this.update(this.values.filter(item => item !== tag)) })
              .margin({ right: 8, bottom: 7 })
          }, (tag: string) => tag)
        }.width('100%')
      }
      if (this.values.length < this.limit) {
        Row({ space: 10 }) {
          TextInput({ text: this.text, placeholder: this.placeholder }).maxLength(this.length)
            .height(44).layoutWeight(1).backgroundColor(Ink.paper).border({ color: Ink.line, width: 1, radius: 8 })
            .fontSize(15).fontColor(Ink.text).onChange(this.typeText).onSubmit(() => this.add())
          Button('添加', { type: ButtonType.Normal }).height(44).borderRadius(8).backgroundColor(Ink.soft)
            .fontColor(Ink.brand).fontSize(14).enabled(!!this.text.trim()).onClick(() => this.add())
        }.width('100%')
      }
    }.width('100%').alignItems(HorizontalAlign.Start)
  }
}
