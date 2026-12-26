import { Chip } from './Common'
import { FieldLabel } from './Fields'

@ComponentV2
export struct ChoiceGroup {
  @Param mandatory: boolean = false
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
      Flex({ wrap: FlexWrap.Wrap }) {
        ForEach(this.options, (name: string, i: number) => {
          Chip({ label: name, active: this.checked ? this.checked.includes(name) : i === this.selected,
            action: () => this.choose(i) })
            .margin({ right: 8, bottom: 8 })
        }, (name: string) => name)
      }.width('100%')
    }.alignItems(HorizontalAlign.Start).width('100%')
  }
}
