import { FrameCallback } from '@kit.ArkUI'
import { Campus, Page } from '../business/Campus'
import { apiOrigin } from '../business/Platform'

export class NextFrame extends FrameCallback {
  private action: () => void

  constructor(action: () => void) {
    super()
    this.action = action
  }

  onFrame(frameTimeInNano: number): void {
    this.action()
  }
}

export class Ink {
  static readonly brand: string = '#7A2887'
  static readonly soft: string = '#F5EDF8'
  static readonly text: string = '#181C24'
  static readonly muted: string = '#626B7D'
  static readonly faint: string = '#F5F6F9'
  static readonly line: string = '#E2E6EF'
  static readonly brandLine: string = '#D4B4DE'
  static readonly secondary: string = '#465166'
  static readonly paper: string = '#FFFFFF'
  static readonly gold: string = '#A96314'
  static readonly red: string = '#B42B3F'
  static readonly green: string = '#197454'
}

@ComponentV2
export struct IconButton {
  @Require @Param icon: Resource
  @Require @Param label: string
  @Param tint: string = Ink.text
  @Param diameter: number = 22
  @Event action: () => void = () => {}

  build() {
    Button({ type: ButtonType.Circle }) {
      SymbolGlyph(this.icon).fontColor([this.tint]).fontSize(this.diameter)
    }
    .width(44).height(44).backgroundColor(Color.Transparent)
    .accessibilityText(this.label)
    .onClick(() => this.action())
  }
}

@ComponentV2
export struct HelpTip {
  @Require @Param message: string
  @Local visible: boolean = false

  build() {
    Button({ type: ButtonType.Circle }) {
      SymbolGlyph($r('sys.symbol.questionmark_circle')).fontSize(18).fontColor([Ink.muted])
    }.height(36).width(36).backgroundColor(Color.Transparent)
      .accessibilityText('查看说明').onClick(() => { this.visible = !this.visible })
      .bindPopup(this.visible, {
        message: this.message, placement: Placement.Bottom,
        onStateChange: (state: PopupStateChangeParam) => { this.visible = state.isVisible }
      })
  }
}

@ComponentV2
export struct Header {
  @Param help: string = ''
  @Require @Param title: string
  @Param app: Campus | undefined = undefined
  @Param label: string = ''
  @Param icon: Resource | undefined = undefined
  @Param busy: boolean = false
  @Event action: () => void = () => {}
  @Event back: () => void = () => { this.app?.back() }

  build() {
    Row() {
      if (this.app) {
        IconButton({ icon: $r('sys.symbol.chevron_left'), label: '返回',
          action: this.back })
      }
      Row() {
        Text(this.title).fontColor(Ink.text).fontSize(this.app ? 18 : 23).fontWeight(FontWeight.Bold)
          .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
        if (this.help) {
          HelpTip({ message: this.help })
        }
      }.layoutWeight(1)
      if (this.icon) {
        IconButton({ icon: this.icon, label: this.label, action: this.action }).enabled(!this.busy)
      } else if (this.label) {
        Button(this.label).fontSize(15).fontColor(Ink.brand).backgroundColor(Color.Transparent)
          .fontWeight(FontWeight.Medium).onClick(this.action).enabled(!this.busy)
      }
    }.padding({ left: this.app ? 4 : 18, right: 6 }).height(56).width('100%')
  }
}

@ComponentV2
export struct Action {
  @Require @Param label: string
  @Param secondary: boolean = false
  @Param danger: boolean = false
  @Param busy: boolean = false
  @Param disabled: boolean = false
  @Event action: () => void = () => {}

  build() {
    Button(this.busy ? '请稍候…' : this.label, { type: ButtonType.Normal })
      .border({ radius: 9, width: this.secondary ? 0.8 : 0, color: Ink.line })
      .width('100%').constraintSize({ minHeight: 44 }).padding({ left: 7, right: 7, top: 7, bottom: 7 })
      .labelStyle({ maxLines: 2, minFontSize: '13vp', maxFontSize: 15, font: { weight: FontWeight.Medium } })
      .backgroundColor(this.secondary ? Ink.paper : (this.danger ? Ink.red : Ink.brand))
      .fontColor(this.secondary ? Ink.text : Ink.paper)
      .enabled(!this.busy && !this.disabled).onClick(this.action)
  }
}

@ComponentV2
export struct Notice {
  @Param title: string = ''
  @Param body: string = ''
  @Param label: string = ''
  @Param icon: Resource = $r('sys.symbol.magnifyingglass')
  @Param busy: boolean = false
  @Event action: () => void = () => {}

  build() {
    Column() {
      if (this.busy) {
        LoadingProgress().color(Ink.brand).width(36).height(36)
      } else {
        Stack() {
          SymbolGlyph(this.icon).fontColor([Ink.brand]).fontSize(34)
        }.width(74).height(74).backgroundColor(Ink.soft).borderRadius(37)
        Text(this.title).fontSize(20).fontWeight(FontWeight.Bold).fontColor(Ink.text)
          .textAlign(TextAlign.Center).margin({ top: 22 })
        if (this.body) {
          Text(this.body).fontSize(15).lineHeight(24).fontColor(Ink.muted)
            .textAlign(TextAlign.Center).margin({ top: 10 })
        }
        if (this.label) {
          Button(this.label).fontSize(16).backgroundColor(Ink.brand).fontColor(Ink.paper)
            .padding({ left: 28, right: 28 }).height(46).margin({ top: 28 }).onClick(this.action)
        }
      }
    }.padding({ left: 38, right: 38, top: 48, bottom: 60 }).width('100%').justifyContent(FlexAlign.Center)
  }
}

@ComponentV2
export struct Avatar {
  @Param name: string = ''
  @Param url: string | undefined = undefined
  @Param diameter: number = 36
  @Local failed: boolean = false

  @Monitor('url')
  reset(): void {
    this.failed = false
  }

  build() {
    Stack() {
      if (this.url?.startsWith('/api/v1/') && !this.failed) {
        Image(apiOrigin + this.url).width(this.diameter).height(this.diameter).objectFit(ImageFit.Cover)
          .onError(() => { this.failed = true })
      } else if (this.name) {
        Text(String.fromCodePoint(this.name.codePointAt(0) ?? 0).toUpperCase()).fontColor(Ink.secondary)
          .fontSize(this.diameter * 0.39).fontWeight(FontWeight.Medium)
      } else {
        SymbolGlyph($r('sys.symbol.person_fill')).fontColor([Ink.brand]).fontSize(this.diameter * 0.54)
      }
    }.width(this.diameter).height(this.diameter).backgroundColor(Ink.faint)
      .border({ color: Ink.line, width: this.url && !this.failed ? 0 : 0.8 }).borderRadius(this.diameter / 2).clip(true)
  }
}

@ComponentV2
export struct SectionTitle {
  @Require @Param title: string
  @Param more: string = ''
  @Event action: () => void = () => {}

  build() {
    Row() {
      Text(this.title).fontWeight(FontWeight.Bold).fontColor(Ink.text).fontSize(17).layoutWeight(1)
      if (this.more) {
        Text(this.more).fontColor(Ink.brand).fontSize(14).padding(8).onClick(this.action)
      }
    }.width('100%').constraintSize({ minHeight: 34 })
  }
}

@ComponentV2
export struct MenuRow {
  @Require @Param title: string
  @Param icon: Resource | undefined = undefined
  @Param detail: string = ''
  @Param link: boolean = true
  @Event action: () => void = () => {}

  build() {
    Row({ space: 10 }) {
      if (this.icon) {
        SymbolGlyph(this.icon).fontSize(20).fontColor([Ink.muted])
      }
      Text(this.title).fontSize(16).fontColor(Ink.text)
      Text(this.detail).fontSize(14).fontColor(Ink.muted).textAlign(TextAlign.End)
        .layoutWeight(1).maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
      if (this.link) {
        SymbolGlyph($r('sys.symbol.chevron_right')).fontSize(15).fontColor([Ink.muted])
      }
    }.width('100%').constraintSize({ minHeight: 54 }).onClick(this.action)
  }
}

@ComponentV2
export struct Sections {
  @Require @Param labels: string[]
  @Param selected: number = 0
  @Event change: (index: number) => void = () => {}

  build() {
    Row() {
      ForEach(this.labels, (label: string, i: number) => {
        Column({ space: 6 }) {
          Text(label).fontSize(15).fontColor(this.selected === i ? Ink.brand : Ink.muted)
            .fontWeight(this.selected === i ? FontWeight.Bold : FontWeight.Medium)
            .maxLines(1).minFontSize('12vp').maxFontSize(15).maxFontScale(1.2)
            .width('100%').textAlign(TextAlign.Center)
          Row().height(3).width(25).borderRadius(2)
            .backgroundColor(this.selected === i ? Ink.brand : Color.Transparent)
        }.padding({ left: 4, right: 4, top: 6 }).height(44).layoutWeight(Math.max(3, label.length))
          .justifyContent(FlexAlign.End)
          .onClick(() => {
            if (i !== this.selected) this.change(i)
          })
      }, (label: string) => label)
    }.width('100%')
  }
}

@ComponentV2
export struct Chip {
  @Require @Param label: string
  @Param active: boolean = false
  @Param close: boolean = false
  @Event action: () => void = () => {}

  build() {
    Row({ space: 5 }) {
      Text(this.label).fontColor(this.active ? Ink.brand : Ink.muted).fontSize(13).maxLines(1)
      if (this.close) {
        SymbolGlyph($r('sys.symbol.xmark')).fontSize(11).fontColor([Ink.brand])
      }
    }.padding({ left: 11, right: 11 }).height(33).borderRadius(17)
      .border({ color: this.active ? Ink.brandLine : Ink.line, width: 0.8 })
      .backgroundColor(this.active ? Ink.soft : Ink.paper)
      .onClick(this.action)
  }
}

@ComponentV2
export struct Photos {
  @Require @Param app: Campus
  @Require @Param images: string[]
  @Param limit: number = 9
  @Event ready: () => void = () => {}

  build() {
    if (this.images.length === 1) {
      Image(apiOrigin + this.images[0]).fitOriginalSize(true).objectFit(ImageFit.Contain)
        .constraintSize({ maxWidth: '100%', minHeight: 80, maxHeight: 338 }).backgroundColor(Ink.faint)
        .border({ radius: 10, width: 0.6, color: Ink.line }).clip(true)
        .onComplete(() => this.ready()).onError(() => this.ready())
        .accessibilityText('查看图片').onClick(() => this.app.open(Page.Images, { images: this.images, index: 0 }))
    } else {
      GridRow({ columns: this.images.length === 2 ? 2 : 3, gutter: 7 }) {
        ForEach(this.images.slice(0, this.limit), (path: string, i: number) => {
          GridCol() {
            Stack() {
              Image(apiOrigin + path).width('100%').aspectRatio(4 / 3).objectFit(ImageFit.Cover).backgroundColor(Ink.faint)
              if (i === this.limit - 1 && this.images.length > this.limit) {
                Text('+' + (this.images.length - this.limit)).fontSize(20).fontColor(Ink.paper)
                  .backgroundColor('#66000000').width('100%').height('100%').textAlign(TextAlign.Center)
              }
            }.borderRadius(10).clip(true).accessibilityText('查看第 ' + (i + 1) + ' 张图片')
              .onClick(() => this.app.open(Page.Images, { images: this.images, index: i }))
          }
        }, (path: string, i: number) => path + ':' + i)
      }.width('100%')
    }
  }
}

export async function confirmAction(ui: UIContext, title: string, message: string, label: string,
  cancel: string = '取消', danger: boolean = false): Promise<boolean> {
  try {
    const result = await ui.getPromptAction().showDialog({ title, message,
      buttons: [{ text: cancel, color: Ink.muted }, { text: label, color: danger ? Ink.red : Ink.brand }] })
    return result.index === 1
  } catch (error) {
    return false
  }
}

@ComponentV2
export struct InfoRow {
  @Require @Param label: string
  @Param value: string = ''
  @Param tint: string = Ink.text

  build() {
    if (this.value) {
      Row({ space: 12 }) {
        Text(this.label).fontSize(14).lineHeight(22).fontColor(Ink.muted).width(78)
        Text(this.value).fontSize(15).lineHeight(22).fontColor(this.tint).layoutWeight(1)
      }.width('100%').alignItems(VerticalAlign.Top).padding({ top: 6, bottom: 6 })
    }
  }
}

@ComponentV2
export struct Paragraph {
  @Require @Param title: string
  @Param body: string | undefined = undefined

  build() {
    if (this.body) {
      Column({ space: 5 }) {
        SectionTitle({ title: this.title })
        Text(this.body).fontSize(16).fontColor(Ink.text).lineHeight(25).copyOption(CopyOptions.LocalDevice)
      }.alignItems(HorizontalAlign.Start).width('100%').padding({ top: 9, bottom: 7 })
    }
  }
}

export function toast(ui: UIContext, message: string): void {
  try {
    ui.getPromptAction().showToast({ message })
  } catch (error) {
    console.warn('当前窗口无法显示操作提示')
  }
}
