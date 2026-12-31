import { Campus, issue, Page } from '../business/Campus'
import { Ink, toast } from '../ui/Common'

@ComponentV2
export struct PostActions {
  @Require @Param app: Campus
  @Require @Param postId: number
  @Param likes: number = 0
  @Param marks: number = 0
  @Param replies: number = 0
  @Param liked: boolean | undefined = undefined
  @Param marked: boolean | undefined = undefined
  @Event discuss: () => void = () => {}
  @Local saving: boolean = false
  @Local isLiked: boolean | undefined = undefined
  @Local isMarked: boolean | undefined = undefined
  @Local likeCount: number = 0
  @Local markCount: number = 0
  @Local replyCount: number = 0

  @Monitor('app.commentChange')
  commentsChanged(): void {
    const change = this.app.commentChange
    if (change?.postId === this.postId) this.replyCount = change.total
  }

  @Monitor('replies')
  totalChanged(): void {
    this.replyCount = this.replies
  }

  aboutToAppear(): void {
    this.reset()
  }

  @Monitor('liked', 'marked', 'likes', 'marks', 'postId', 'app.userId')
  reset(): void {
    this.replyCount = this.replies
    this.isLiked = this.liked
    this.isMarked = this.marked
    this.likeCount = this.likes
    this.markCount = this.marks
  }

  @Monitor('app.reaction')
  sync(): void {
    const change = this.app.reaction
    if (!change || change.postId !== this.postId) return
    if (change.like) {
      this.isLiked = change.active
      this.likeCount = change.count
    } else {
      this.isMarked = change.active
      this.markCount = change.count
    }
  }

  private async toggle(like: boolean): Promise<void> {
    if (this.saving || !this.postId) return
    const owner = this.app.userId
    const postId = this.postId
    if (!owner) {
      this.app.open(Page.Auth)
      return
    }
    this.saving = true
    try {
      const api = this.app.api.posts
      if ((like ? this.isLiked : this.isMarked) === undefined) {
        const detail = (await api.getPostDetail(postId)).data.data
        if (!detail || postId !== this.postId || owner !== this.app.userId) return
        this.isLiked = !!detail.likedByCurrentUser
        this.isMarked = !!detail.markedByCurrentUser
        this.likeCount = detail.post?.likeCount ?? 0
        this.markCount = detail.post?.markCount ?? 0
      }
      const active = !(like ? this.isLiked : this.isMarked)
      const count = Math.max(0, (like ? this.likeCount : this.markCount) + (active ? 1 : -1))
      if (active) await api.createInteraction(postId, { type: like ? 'LIKE' : 'MARK' })
      else await api.cancelInteraction(postId, like ? 'LIKE' : 'MARK')
      if (owner === this.app.userId) this.app.reaction = { postId, like, active, count }
    } catch (error) {
      toast(this.getUIContext(), issue(error as Error))
    } finally {
      this.saving = false
    }
  }

  build() {
    Row({ space: 7 }) {
      Metric({ icon: this.isLiked ? $r('sys.symbol.hand_thumbsup_fill') : $r('sys.symbol.hand_thumbsup'),
        label: '点赞', count: this.likeCount, selected: !!this.isLiked, action: () => this.toggle(true) })
      Metric({ icon: this.isMarked ? $r('sys.symbol.star_fill') : $r('sys.symbol.star'),
        label: '收藏', count: this.markCount, selected: !!this.isMarked, action: () => this.toggle(false) })
      Metric({ icon: $r('sys.symbol.message'), label: '评论', count: this.replyCount, action: this.discuss })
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
    Row({ space: 5 }) {
      SymbolGlyph(this.icon).fontSize(17).fontColor([this.selected ? Ink.brand : Ink.muted])
        .scale({ x: this.selected ? 1.12 : 1, y: this.selected ? 1.12 : 1 })
        .animation({ duration: 200, curve: Curve.FastOutSlowIn })
      Text(String(Math.max(0, this.count))).fontSize(13).fontColor(this.selected ? Ink.brand : Ink.muted)
    }.justifyContent(FlexAlign.Center).height(40).constraintSize({ minWidth: 44 }).accessibilityText(this.label + ' ' + this.count).onClick(this.action)
  }
}
