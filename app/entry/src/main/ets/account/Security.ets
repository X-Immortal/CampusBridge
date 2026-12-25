import { Campus, issue, Route } from '../business/Campus'
import { ServiceError } from '../business/session'
import { Action, confirmAction, Header, Ink, SectionTitle, toast } from '../ui/Common'
import { Field } from '../ui/Fields'
import { emailError, passwordError, passwordHint } from './validation'

enum Setting { None, Email, Password }

@ComponentV2
export struct Security {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local panel: Setting = Setting.None
  @Local email: string = ''
  @Local code: string = ''
  @Local current: string = ''
  @Local password: string = ''
  @Local again: string = ''
  @Local busy: boolean = false
  @Local error: string = ''
  @Local now: number = Date.now()
  @Local sendAt: number = 0
  private timer: number = -1

  aboutToAppear(): void {
    this.app.leaveChecks.set(this.route, () => this.intercept())
    this.timer = setInterval(() => { this.now = Date.now() }, 1000)
    this.reloadEmail()
  }

  aboutToDisappear(): void {
    this.app.leaveChecks.delete(this.route)
    clearInterval(this.timer)
  }

  private async reloadEmail(): Promise<void> {
    const owner = this.app.userId
    try {
      const result = (await this.app.api.profile.getCurrentUser()).data.data
      if (result?.id === owner && this.app.userId === owner) this.app.email = result.email ?? ''
    } catch (error) {
      toast(this.getUIContext(), issue(error as Error))
    }
  }

  private dirty(): boolean {
    return !!(this.email || this.code || this.current || this.password || this.again)
  }

  private discard(): Promise<boolean> {
    return confirmAction(this.getUIContext(), '放弃未保存的修改？', '已填写的内容将被清空。', '放弃修改', '继续填写', true)
  }

  private intercept(): boolean {
    if (this.busy) return true
    if (!this.dirty()) return false
    this.discard().then((ok: boolean) => { if (ok) this.app.back() })
    return true
  }

  private async switchTo(panel: Setting): Promise<void> {
    if (!this.busy && (!this.dirty() || await this.discard())) {
      this.clear()
      this.panel = panel
    }
  }

  private clear(): void {
    this.panel = Setting.None
    this.email = ''
    this.code = ''
    this.current = ''
    this.password = ''
    this.again = ''
    this.error = ''
  }

  private async send(): Promise<void> {
    if (this.busy || this.sendAt > Date.now()) return
    const email = this.email.trim()
    this.error = emailError(email)
    if (this.error) return
    this.busy = true
    try {
      await this.app.api.account.sendEmailChangeCode({ email })
      this.sendAt = Date.now() + 60000
      toast(this.getUIContext(), '验证码已发送至新邮箱')
    } catch (error) {
      if (error instanceof ServiceError && error.retryAfter) this.sendAt = Date.now() + error.retryAfter * 1000
      this.error = issue(error as Error)
    } finally {
      this.busy = false
    }
  }

  private async save(): Promise<void> {
    if (this.busy || this.panel === Setting.None) return
    const owner = this.app.userId
    const email = this.email.trim()
    if (this.panel === Setting.Email) {
      this.error = emailError(email) || (/^\d{6}$/.test(this.code) ? '' : '请输入六位验证码')
    } else {
      this.error = this.current ? passwordError(this.password, this.again) : '请输入当前密码'
    }
    if (this.error) return
    this.busy = true
    try {
      if (this.panel === Setting.Email) {
        await this.app.api.account.confirmEmailChange({ email, code: this.code })
        if (this.app.userId !== owner) return
        this.app.email = email
        this.reloadEmail()
        toast(this.getUIContext(), '登录邮箱已更换')
      } else {
        await this.app.api.account.changePassword({ oldPassword: this.current, newPassword: this.password })
        toast(this.getUIContext(), '密码已修改')
      }
      this.clear()
    } catch (error) {
      this.error = issue(error as Error)
    } finally {
      this.busy = false
    }
  }

  @Builder
  emailForm() {
    Field({ label: '新邮箱', value: this.email, kind: InputType.Email,
      update: (v: string) => { this.email = v; this.code = ''; this.error = '' } })
    Row({ space: 9 }) {
      Field({ label: '新邮箱验证码', limit: 6, value: this.code, kind: InputType.Number,
        update: (v: string) => { this.code = v } }).layoutWeight(1)
      Button(this.sendAt > this.now ? Math.ceil((this.sendAt - this.now) / 1000) + ' 秒后重发' : '发送验证码',
        { type: ButtonType.Normal }).height(46).fontSize(14).borderRadius(8).backgroundColor(Ink.soft)
        .fontColor(Ink.brand).enabled(this.now >= this.sendAt).onClick(() => this.send())
    }.width('100%').alignItems(VerticalAlign.Bottom)
    if (this.error) {
      Text(this.error).fontColor(Ink.red).fontSize(14)
    }
    Action({ label: '确认更换', busy: this.busy, action: () => this.save() })
  }

  @Builder
  passwordForm() {
    Field({ label: '当前密码', kind: InputType.Password, value: this.current, limit: 256,
      update: (v: string) => { this.current = v; this.error = '' } })
    Field({ label: '新密码', kind: InputType.Password, value: this.password, limit: 32,
      update: (v: string) => { this.password = v } })
    Text(passwordHint).fontColor(Ink.muted).fontSize(13)
    Field({ label: '确认密码', kind: InputType.Password, value: this.again, limit: 32,
      update: (v: string) => { this.again = v } })
    Text('修改后，其他设备需要重新登录。').fontColor(Ink.gold).fontSize(14)
    if (this.error) {
      Text(this.error).fontColor(Ink.red).fontSize(14)
    }
    Action({ label: '确认修改', busy: this.busy, action: () => this.save() })
  }

  build() {
    Column() {
      Header({ app: this.app, title: '账号安全', back: () => { if (!this.intercept()) this.app.back() } })
      Scroll() {
        Column({ space: 15 }) {
          SectionTitle({ title: '登录邮箱', more: this.panel === Setting.Email ? '取消' : '更换邮箱',
            action: () => this.switchTo(this.panel === Setting.Email ? Setting.None : Setting.Email) })
          Text(this.app.email).fontSize(15).fontColor(Ink.secondary).copyOption(CopyOptions.LocalDevice)
          if (this.panel === Setting.Email) {
            this.emailForm()
          }
          Divider().color(Ink.line).margin({ top: 8 })
          SectionTitle({ title: '登录密码', more: this.panel === Setting.Password ? '取消' : '修改密码',
            action: () => this.switchTo(this.panel === Setting.Password ? Setting.None : Setting.Password) })
          if (this.panel === Setting.Password) {
            this.passwordForm()
          }
        }.alignItems(HorizontalAlign.Start).width('100%').padding(18).enabled(!this.busy)
      }.layoutWeight(1).align(Alignment.Top)
    }.height('100%').width('100%')
  }
}
