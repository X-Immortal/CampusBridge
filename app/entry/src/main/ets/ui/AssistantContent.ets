import { ContentState } from '../agent/cards'
import { Campus, Page } from '../business/Campus'
import { apiOrigin } from '../business/Platform'
import { Ink } from './Common'

@ComponentV2
export struct AssistantContent {
  @Require @Param content: ContentState
  @Param app: Campus | undefined = undefined
  @Local failed: boolean = false

  @Monitor('content')
  reset(): void {
    this.failed = false
  }

  private preview(): void {
    const path = this.content.image
    if (path) this.app?.open(Page.Images, { images: [path], index: 0 })
  }

  build() {
    Column() {
      if (this.content.image && !this.failed) {
        Image(apiOrigin + this.content.image).fitOriginalSize(true)
          .objectFit(this.content.cover ? ImageFit.Cover : ImageFit.Contain)
          .constraintSize({ maxWidth: '100%', minHeight: 80, maxHeight: 290 })
          .backgroundColor(Ink.faint).borderRadius(10).clip(true)
          .accessibilityText(this.content.body || '查看图片')
          .onError(() => { this.failed = true }).onClick(() => this.preview())
      } else {
        Row({ space: 6 }) {
          SymbolGlyph($r('sys.symbol.picture')).fontColor([Ink.muted]).fontSize(16)
          Text(this.content.body || '图片暂不可用').fontColor(Ink.muted).fontSize(14).layoutWeight(1)
        }.width('100%').padding(10).backgroundColor(Ink.faint).borderRadius(10)
      }
    }.width('100%').alignItems(HorizontalAlign.Start).padding({ top: 5, bottom: 5 })
  }
}
