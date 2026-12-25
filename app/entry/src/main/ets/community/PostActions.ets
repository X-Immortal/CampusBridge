import { Campus, issue, Page } from '../business/Campus'
import { Ink, toast } from '../ui/Common'

@ComponentV2
export struct PostActions {
  @Require @Param app: Campus
  @Require @Param postId: number
  @Param likes: number = 0
  @Param marks: number = 0
  @Param replies: number = 0
  @Param liked: boolean = false
  @Param marked: boolean = false
  @Event discuss: () => void = () => {}
  @Local saving: boolean = false
  @Local likeChange: number = 0
  @Local markChange: number = 0

  @Monitor('liked', 'marked', 'postId', 'app.userId')
  reset(): void {
    this.likeChange = 0
    this.markChange = 0
  }

  private async toggle(like: boolean, active: boolean): Promise<void> {
    if (this.saving) return
    if (!this.app.userId) {
      this.app.open(Page.Auth)
      return
    }
    this.saving = true
    try {
      const api = this.app.api.posts
      if (active) await api.cancelInteraction(this.postId, like ? 'LIKE' : 'MARK')
      else await api.createInteraction(this.postId, { type: like ? 'LIKE' : 'MARK' })
      if (like) this.likeChange += active ? -1 : 1
      else this.markChange += active ? -1 : 1
    } catch (error) {
      toast(this.getUIContext(), issue(error as Error))
    } finally {
      this.saving = false
    }
  }

  build() {
    Row({ space: 2 }) {
      Metric({ icon: this.liked !== (this.likeChange !== 0) ? $r('sys.symbol.hand_thumbsup_fill') : $r('sys.symbol.hand_thumbsup'),
        label: '点赞', count: this.likes + this.likeChange, selected: this.liked !== (this.likeChange !== 0),
        action: () => this.toggle(true, this.liked !== (this.likeChange !== 0)) })
      Metric({ icon: this.marked !== (this.markChange !== 0) ? $r('sys.symbol.star_fill') : $r('sys.symbol.star'),
        label: '收藏', count: this.marks + this.markChange, selected: this.marked !== (this.markChange !== 0),
        action: () => this.toggle(false, this.marked !== (this.markChange !== 0)) })
      Metric({ icon: $r('sys.symbol.message'), label: '评论', count: this.replies, action: this.discuss })
    }
  }
}

@ComponentV2
struct Metric {
  @Require @Param icon: Resource
  @Require @Param label: string
  @Require @Param count: number
  @Param selected: boolean = false
  @Event action: () => void = () => {}

  build() {
    Row({ space: 6 }) {
      SymbolGlyph(this.icon).fontSize(15).fontColor([this.selected ? Ink.brand : Ink.muted])
      Text(String(Math.max(0, this.count))).fontSize(13).fontColor(this.selected ? Ink.brand : Ink.muted)
    }.height(34).constraintSize({ minWidth: 45 }).accessibilityText(this.label + ' ' + this.count).onClick(this.action)
  }
}
