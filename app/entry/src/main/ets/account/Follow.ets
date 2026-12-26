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
      Row({ space: 3 }) {
        if (!this.active()) {
          SymbolGlyph($r('sys.symbol.plus')).fontColor([Ink.brand]).fontSize(12).fontWeight(FontWeight.Medium)
        }
        Text(this.active() ? this.mutual ? '互相关注' : '已关注' : '关注')
          .fontSize(this.compact ? 13 : 14).maxFontScale(1.25)
          .fontColor(this.active() ? Ink.muted : Ink.brand).fontWeight(FontWeight.Medium)
      }.height(this.compact ? 29 : 34).padding({ left: 12, right: 12 })
        .borderRadius(18).backgroundColor(this.active() ? Ink.faint : Ink.soft).accessibilityGroup(true)
        .responseRegion({ x: 0, y: this.compact ? -7 : -5, width: '100%', height: 44 })
        .enabled(!this.app.pendingFollows.has(this.userId)).onClick(() => this.app.signedIn(() => this.toggle()))
    }
  }
}
