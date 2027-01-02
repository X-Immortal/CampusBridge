import { FrameCallback } from '@kit.ArkUI'
import { Campus, Page } from '../business/Campus'
import { apiOrigin } from '../business/Platform'
import { ContentSkeleton, SkeletonLayout } from './ContentSkeleton'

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
  static readonly goldSoft: string = '#FDF6E7'
  static readonly greenSoft: string = '#EBF8F2'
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
export struct PublishButton {
  @Require @Param label: string
  @Event action: () => void = () => {}

  build() {
    Button() {
      Row({ space: 3 }) {
        SymbolGlyph($r('sys.symbol.plus')).fontSize(14).fontWeight(FontWeight.Bold).fontColor([Ink.paper])
        Text(this.label).fontColor(Ink.paper).fontSize(14).maxFontScale(1.25).fontWeight(FontWeight.Medium)
      }
    }.height(34).padding({ left: 11, right: 12 }).backgroundColor(Ink.brand)
      .accessibilityText(this.label).onClick(this.action)
  }
}

@ComponentV2
export struct AppBrand {
  build() {
    Row({ space: 9 }) {
      Image($r('app.media.app_icon')).width(42).height(42).borderRadius(10)
      Image($r('app.media.wordmark')).width(176).height(32).objectFit(ImageFit.Contain)
    }.accessibilityGroup(true).accessibilityText('CampusBridge')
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
      .border({ radius: 23, width: this.secondary ? 1 : 0, color: this.danger ? Ink.red : Ink.brandLine })
      .width('100%').constraintSize({ minHeight: 44 }).padding({ left: 7, right: 7, top: 7, bottom: 7 })
      .labelStyle({ maxLines: 2, minFontSize: '13vp', maxFontSize: 15, font: { weight: FontWeight.Medium } })
      .backgroundColor(this.secondary ? Ink.paper : (this.danger ? Ink.red : Ink.brand))
      .fontColor(this.secondary ? (this.danger ? Ink.red : Ink.brand) : Ink.paper)
      .enabled(!this.busy && !this.disabled).onClick(this.action)
  }
}

@ComponentV2
export struct Notice {
  @Param skeleton: SkeletonLayout | undefined = undefined
  @Param title: string = ''
  @Param body: string = ''
  @Param label: string = ''
  @Param icon: Resource = $r('sys.symbol.magnifyingglass')
  @Param illustration: Resource | undefined = undefined
  @Param busy: boolean = false
  @Event action: () => void = () => {}

  build() {
    if (this.busy && this.skeleton) {
      ContentSkeleton({ layout: this.skeleton, tint: Ink.line })
    } else {
      this.status()
    }
  }

  @Builder
  status() {
    Column() {
      if (this.busy) {
        LoadingProgress().color(Ink.brand).width(36).height(36)
      } else {
        if (this.illustration) {
          Image(this.illustration).width(186).aspectRatio(212 / 118).objectFit(ImageFit.Contain).accessibilityLevel('no')
        } else {
          Stack() {
            SymbolGlyph(this.icon).fontColor([Ink.brand]).fontSize(34)
          }.width(74).height(74).backgroundColor(Ink.soft).borderRadius(37)
        }
        Text(this.title).fontSize(20).fontWeight(FontWeight.Bold).fontColor(Ink.text)
          .lineBreakStrategy(LineBreakStrategy.BALANCED).textAlign(TextAlign.Center).margin({ top: this.illustration ? 13 : 22 })
        if (this.body) {
          Text(this.body).fontSize(15).lineHeight(24).fontColor(Ink.muted)
            .lineBreakStrategy(LineBreakStrategy.BALANCED).textAlign(TextAlign.Center).margin({ top: 10 })
        }
        if (this.label) {
          Button(this.label).fontSize(16).backgroundColor(Ink.brand).fontColor(Ink.paper)
            .padding({ left: 28, right: 28 }).height(46).margin({ top: 28 }).onClick(this.action)
        }
      }
    }.padding({ left: 32, right: 32, top: this.illustration ? 20 : 48, bottom: this.illustration ? 16 : 60 })
      .width('100%').justifyContent(FlexAlign.Center)
  }
}

// 沿用 Web 私信的头像配色，缺少照片时按用户区分底色。
const avatarTints: string[] = ['#FDE1D3', '#D9E5FF', '#CCE6E2', '#F6E6B8']
const avatarInks: string[] = ['#924C26', '#3D5486', '#27655E', '#794D10']

@ComponentV2
export struct Avatar {
  @Param name: string = ''
  @Param url: string | null | undefined = undefined
  @Param userId: string = ''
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
        Text(String.fromCodePoint(this.name.codePointAt(0) ?? 0).toUpperCase())
          .fontColor(this.userId ? avatarInks[Number.parseInt(this.userId.slice(-1), 16) % 4] : Ink.brand).maxFontScale(1.35)
          .fontSize(this.diameter * 0.39).fontWeight(FontWeight.Medium)
      } else {
        SymbolGlyph($r('sys.symbol.person_fill')).fontColor([Ink.brand]).fontSize(this.diameter * 0.54)
      }
    }.width(this.diameter).height(this.diameter)
      .backgroundColor(this.url && !this.failed ? Ink.faint : this.userId ? avatarTints[Number.parseInt(this.userId.slice(-1), 16) % 4] : Ink.soft)
      .borderRadius(this.diameter / 2).clip(true)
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
  @Param prominent: boolean = false
  @Param counts: number[] = []
  @Param selected: number = 0
  @Event change: (index: number) => void = () => {}

  build() {
    Row() {
      ForEach(this.labels, (label: string, i: number) => {
        Column({ space: 7 }) {
          Text(label + (this.counts[i] > 99 ? ' 99+' : this.counts[i] ? ' ' + this.counts[i] : ''))
            .fontSize(this.prominent ? 17 : 15).fontColor(this.selected === i ? Ink.brand : Ink.secondary)
            .fontWeight(this.selected === i ? FontWeight.Bold : FontWeight.Medium)
            .maxLines(1).minFontSize('12vp').maxFontSize(this.prominent ? 17 : 15).maxFontScale(1.2)
            .width('100%').textAlign(TextAlign.Center)
          Row().height(3).width(this.selected === i ? 23 : 0).borderRadius(2).backgroundColor(Ink.brand)
            .animation({ duration: 160, curve: Curve.EaseOut })
        }.padding({ left: 2, right: 2 }).height(44).layoutWeight(Math.max(2.35, label.length) + (i < this.counts.length ? 1.45 : 0))
          .justifyContent(FlexAlign.Center).accessibilityGroup(true).accessibilityText(label + (this.counts[i] ? ' ' + this.counts[i] : ''))
          .accessibilitySelected(this.selected === i)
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
    }.padding({ left: 11, right: 11 }).height(35).borderRadius(10)
      .border({ color: this.active ? Ink.brandLine : Color.Transparent, width: 0.8 })
      .backgroundColor(this.active ? Ink.soft : Ink.faint).accessibilitySelected(this.active)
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
      GridRow({ columns: this.images.length === 2 || this.images.length === 4 ? 2 : 3, gutter: 6 }) {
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
  @Param body: string | null | undefined = undefined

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
