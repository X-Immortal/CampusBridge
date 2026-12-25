import { Campus, issue } from '../business/Campus'
import { confirmAction, Ink, toast } from '../ui/Common'

@ComponentV2
export struct Follow {
  @Require @Param app: Campus
  @Require @Param userId: number
  @Param followed: boolean = false
  @Param mutual: boolean = false
  @Param compact: boolean = false

  private active(): boolean {
    return this.app.following.get(this.userId) ?? this.followed
  }

  private async toggle(): Promise<void> {
    const active = this.active()
    if (active && !await confirmAction(this.getUIContext(), '取消关注？',
      '对方的内容将不再出现在“关注的人”里。', '取消关注', '继续关注')) return
    try {
      await this.app.follow(this.userId, !active)
      toast(this.getUIContext(), active ? '已取消关注' : '已关注')
    } catch (error) {
      toast(this.getUIContext(), issue(error as Error))
    }
  }

  build() {
    if (this.userId && this.userId !== this.app.userId && !this.app.blocked.get(this.userId) && (!this.compact || !this.active())) {
      Text(this.active() ? this.mutual ? '互相关注' : '已关注' : '＋ 关注').fontSize(this.compact ? 13 : 14)
        .fontColor(this.active() ? Ink.muted : Ink.brand).fontWeight(FontWeight.Medium)
        .height(this.compact ? 19 : 34).padding({ left: this.compact ? 0 : 10, right: this.compact ? 0 : 10 })
        .border({ color: this.active() ? Ink.line : Ink.brandLine, width: this.compact ? 0 : 0.8, radius: 8 })
        .responseRegion({ x: -2, y: this.compact ? -10 : -4, width: '105%', height: 42 })
        .enabled(!this.app.pendingFollows.has(this.userId)).onClick(() => this.app.signedIn(() => this.toggle()))
    }
  }
}
