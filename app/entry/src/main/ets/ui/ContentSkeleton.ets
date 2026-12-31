export type SkeletonLayout = 'feed' | 'article' | 'list' | 'people'

@ComponentV2
export struct ContentSkeleton {
  @Require @Param layout: SkeletonLayout
  @Require @Param tint: string
  @Local dim: boolean = false

  @Builder
  line(width: string, height: number) {
    Rect().width(width).height(height).radius(5).fill(this.tint)
  }

  @Builder
  row() {
    Row({ space: 12 }) {
      if (this.layout !== 'list') {
        Circle().width(40).height(40).fill(this.tint)
      }
      Column({ space: 10 }) {
        this.line(this.layout === 'list' ? '76%' : '40%', this.layout === 'list' ? 15 : 12)
        this.line(this.layout === 'list' ? '52%' : '80%', 10)
      }.alignItems(HorizontalAlign.Start).layoutWeight(1)
    }.width(this.layout === 'feed' ? '58%' : '100%')
  }

  @Builder
  story() {
    Column({ space: 14 }) {
      if (this.layout === 'feed') {
        this.row()
      }
      this.line('77%', this.layout === 'article' ? 22 : 17)
      this.line('100%', 11)
      if (this.layout === 'article') {
        this.line('97%', 11)
        this.line('84%', 11)
      }
      this.line('55%', 11)
    }.alignItems(HorizontalAlign.Start).width('100%')
  }

  build() {
    Column({ space: 34 }) {
      if (this.layout === 'article') {
        this.story()
      } else if (this.layout === 'feed') {
        ForEach([1, 2, 3], () => { this.story() })
      } else {
        ForEach([1, 2, 3, 4, 5], () => { this.row() })
      }
    }.alignItems(HorizontalAlign.Start).width('100%').height('100%').clip(true)
      .padding({ left: 18, right: 18, top: 24 })
      .accessibilityGroup(true).accessibilityText('正在加载')
      .opacity(this.dim ? 0.48 : 0.88)
      .animation({ duration: 800, iterations: -1, playMode: PlayMode.Alternate, curve: Curve.EaseInOut })
      .onAppear(() => { this.dim = true })
  }
}
