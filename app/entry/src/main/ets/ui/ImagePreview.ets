import { image } from '@kit.ImageKit'
import { decodePhoto } from './Attachments'
import { Campus, issue, Route } from '../business/Campus'
import { apiOrigin } from '../business/Platform'
import { IconButton, Ink } from './Common'

@ComponentV2
struct ZoomImage {
  @Require @Param src: string | image.PixelMap
  @Local zoom: number = 1
  @Local x: number = 0
  @Local y: number = 0
  private scaleAtStart: number = 1
  private xAtStart: number = 0
  private yAtStart: number = 0
  @Event changed: (zoomed: boolean) => void = () => {}

  private scaleTo(value: number): void {
    this.zoom = Math.max(1, Math.min(4, value))
    if (this.zoom === 1) {
      this.x = 0
      this.y = 0
    }
    this.changed(this.zoom > 1)
  }

  build() {
    Image(this.src).objectFit(ImageFit.Contain).width('100%').height('100%')
      .scale({ x: this.zoom, y: this.zoom }).translate({ x: this.x, y: this.y })
      .gesture(GestureGroup(GestureMode.Exclusive,
        TapGesture({ count: 2 }).onAction(() => this.scaleTo(this.zoom > 1 ? 1 : 2.2)),
        PinchGesture({ fingers: 2 }).onActionStart(() => { this.scaleAtStart = this.zoom })
          .onActionUpdate((e: GestureEvent) => this.scaleTo(this.scaleAtStart * e.scale))
      ))
      .parallelGesture(PanGesture().onActionStart(() => {
        this.xAtStart = this.x
        this.yAtStart = this.y
      }).onActionUpdate((e: GestureEvent) => {
        if (this.zoom > 1) {
          const maxX = (this.zoom - 1) * Number(e.target.area.width)
          const maxY = (this.zoom - 1) * Number(e.target.area.height)
          this.x = Math.max(-maxX / 2, Math.min(maxX / 2, this.xAtStart + e.offsetX))
          this.y = Math.max(-maxY / 2, Math.min(maxY / 2, this.yAtStart + e.offsetY))
        }
      }))
      .onGestureJudgeBegin((info: GestureInfo) => {
        if (info.type === GestureControl.GestureType.PAN_GESTURE && this.zoom === 1) return GestureJudgeResult.REJECT
        return GestureJudgeResult.CONTINUE
      })
  }
}

@ComponentV2
export struct ImagePreview {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local current: number = 0
  @Local picture: image.PixelMap | undefined = undefined
  @Local failure: string = ''
  @Local zoomed: boolean = false

  aboutToAppear(): void {
    this.current = this.route.index ?? 0
    this.load()
  }

  private async load(): Promise<void> {
    if (!this.route.read) return
    this.failure = ''
    const owner = this.app.userId
    try {
      const bytes = await this.route.read()
      if (this.app.userId === owner) this.picture = await decodePhoto(bytes, 2800)
    } catch (error) {
      this.failure = issue(error as Error)
    }
  }

  build() {
    Stack({ alignContent: Alignment.TopStart }) {
      if (this.route.read) {
        if (this.picture) {
          ZoomImage({ src: this.picture })
        } else {
          Column() {
            if (this.failure) {
              Text(this.failure + '，点击重试').fontColor(Ink.paper).onClick(() => this.load())
            } else {
              LoadingProgress().width(36).height(36).color(Ink.paper)
            }
          }.width('100%').height('100%').justifyContent(FlexAlign.Center)
        }
      } else {
        Swiper() {
          ForEach(this.route.images ?? [], (path: string) => {
            ZoomImage({ src: path.startsWith('/api/v1/') ? apiOrigin + path : path,
              changed: (value: boolean) => { this.zoomed = value } })
          }, (_path: string, index: number) => String(index))
        }.indicator(false).loop(false).index(this.current).disableSwipe(this.zoomed)
          .onChange((idx: number) => { this.current = idx })
      }
      Row() {
        IconButton({ icon: $r('sys.symbol.xmark'), label: '关闭', tint: Ink.paper, action: () => this.app.back() })
        Text(this.route.read ? '图片预览' : (this.current + 1) + ' / ' + this.route.images?.length).fontColor(Ink.paper)
          .fontSize(16).textAlign(TextAlign.Center).layoutWeight(1).margin({ right: 44 })
      }.padding(8)
    }.width('100%').height('100%').backgroundColor(Color.Black)
  }
}
