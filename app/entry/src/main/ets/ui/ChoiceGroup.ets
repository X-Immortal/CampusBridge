import { Chip, Ink } from './Common'
import { FieldLabel } from './Fields'

@ComponentV2
export struct ChoiceGroup {
  @Param mandatory: boolean = false
  @Param block: boolean = false
  @Param icons: Resource[] = []
  @Require @Param title: string
  @Require @Param options: string[]
  @Param selected: number = -1
  @Param checked: string[] | undefined = undefined
  @Event choose: (index: number) => void = () => {}

  build() {
    Column({ space: 9 }) {
      if (this.title) {
        FieldLabel({ label: this.title, mandatory: this.mandatory })
      }
      if (this.block) {
        Row({ space: 8 }) {
          ForEach(this.options, (name: string, i: number) => {
            Row({ space: 5 }) {
              if (this.icons[i]) {
                SymbolGlyph(this.icons[i]).fontSize(17).fontColor([i === this.selected ? Ink.brand : Ink.secondary])
              }
              Text(name).fontColor(i === this.selected ? Ink.brand : Ink.secondary).fontSize(14)
                .fontWeight(i === this.selected ? FontWeight.Bold : FontWeight.Medium)
                .maxLines(1).minFontSize('12vp').maxFontSize(14).maxFontScale(1.3).flexShrink(1)
            }.justifyContent(FlexAlign.Center).layoutWeight(1).height(this.icons.length ? 44 : 39)
              .backgroundColor(i === this.selected ? Ink.soft : Ink.faint)
              .border({ width: 1, radius: 12, color: i === this.selected ? Ink.brandLine : Color.Transparent })
              .accessibilityGroup(true).accessibilitySelected(i === this.selected).onClick(() => this.choose(i))
          }, (name: string) => name)
        }.width('100%')
      } else {
        Flex({ wrap: FlexWrap.Wrap }) {
          ForEach(this.options, (name: string, i: number) => {
            Chip({ label: name, active: this.checked ? this.checked.includes(name) : i === this.selected,
              action: () => this.choose(i) })
              .margin({ right: 8, bottom: 8 })
          }, (name: string) => name)
        }.width('100%')
      }
    }.alignItems(HorizontalAlign.Start).width('100%')
  }
}
