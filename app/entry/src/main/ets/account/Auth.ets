import { Campus, issue, Route } from '../business/Campus'
import { ServiceError } from '../business/session'
import { Action, Header, Ink } from '../ui/Common'
import { emailError, nicknameError, passwordError, passwordHint } from './validation'

enum Mode { Login, Register, Reset }

@ComponentV2
export struct Auth {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local mode: Mode = Mode.Login
  @Local email: string = ''
  @Local code: string = ''
  @Local proof: string = ''
  @Local password: string = ''
  @Local again: string = ''
  @Local nickname: string = ''
  @Local error: string = ''
  @Local hint: string = ''
  @Local busy: boolean = false
  @Local now: number = Date.now()
  @Local sendAt: number = 0
  @Local loginAt: number = 0
  private timer: number = -1

  aboutToAppear(): void {
    if (this.route.text === 'register') this.mode = Mode.Register
    this.timer = setInterval(() => { this.now = Date.now() }, 1000)
  }

  aboutToDisappear(): void {
    clearInterval(this.timer)
  }

  private switchTo(mode: Mode): void {
    this.mode = mode
    this.nickname = ''
    this.code = ''
    this.password = ''
    this.again = ''
    this.proof = ''
    this.hint = ''
    this.error = ''
  }

  private async send(): Promise<void> {
    if (this.busy || this.sendAt > Date.now()) return
    const email = this.email.trim()
    this.error = emailError(email)
    if (this.error) return
    this.busy = true
    this.hint = ''
    try {
      if (this.mode === Mode.Register) await this.app.api.auth.registrationCode({ email })
      else await this.app.api.auth.resetCode({ email })
      this.hint = '验证码已发送，请查看邮箱'
      this.sendAt = Date.now() + 60000
    } catch (error) {
      if (error instanceof ServiceError && error.retryAfter) this.sendAt = Date.now() + error.retryAfter * 1000
      this.error = issue(error as Error)
    } finally {
      this.busy = false
    }
  }

  private async submit(): Promise<void> {
    if (this.busy || (this.mode === Mode.Login && Date.now() < this.loginAt)) return
    const email = this.email.trim()
    this.hint = ''
    this.error = emailError(email)
    if (this.error) return
    this.busy = true
    try {
      const auth = this.app.api.auth
      if (this.mode === Mode.Login) {
        if (!this.password) {
          this.error = '请输入密码'
          return
        }
        await this.app.login(email, this.password)
        const done = this.route.done
        this.app.paths.pop(false)
        done?.()
      } else if (!this.proof) {
        if (!/^[0-9]{6}$/.test(this.code)) {
          this.error = '请输入六位验证码'
          return
        }
        this.email = email
        const code = this.code
        this.proof = this.mode === Mode.Register
          ? (await auth.verifyRegistrationCode({ email, code })).data.data?.registrationToken ?? ''
          : (await auth.verifyResetCode({ email, code })).data.data?.resetToken ?? ''
        this.code = ''
        if (!this.proof) this.error = '请重新验证邮箱'
      } else {
        this.error = nicknameError(this.nickname) || passwordError(this.password, this.again)
        if (this.error) return
        const registered = this.mode === Mode.Register
        if (registered) {
          await auth.confirmRegistration({ email, registrationToken: this.proof, password: this.password,
            nickname: this.nickname || undefined })
        } else {
          await auth.confirmPasswordReset({ email, resetToken: this.proof, newPassword: this.password })
        }
        this.switchTo(Mode.Login)
        this.hint = registered ? '注册成功，请登录' : '密码已重置，请重新登录'
      }
    } catch (error) {
      if (error instanceof ServiceError) {
        if (error.code === 'INVALID_PASSWORD_RESET_TOKEN' || error.code === 'INVALID_REGISTRATION_TOKEN' ||
          error.code === 'EMAIL_ALREADY_EXISTS') this.switchTo(this.mode)
        if (error.code === 'ADMIN') this.password = ''
        if (error.retryAfter && this.mode === Mode.Login) this.loginAt = Date.now() + error.retryAfter * 1000
      }
      this.error = issue(error as Error)
    } finally {
      this.busy = false
    }
  }

  private submitLabel(): string {
    if (this.mode !== Mode.Login) return !this.proof ? '下一步' : this.mode === Mode.Register ? '注册' : '重置密码'
    return this.now < this.loginAt ? Math.ceil((this.loginAt - this.now) / 1000) + ' 秒后重试' : '登录'
  }

  @Builder
  field(label: string, value: string, type: InputType, update: (text: string) => void) {
    Column({ space: 8 }) {
      Text(label).fontColor(Ink.text).fontSize(15).fontWeight(FontWeight.Medium)
      TextInput({ text: value }).type(type).height(46)
        .backgroundColor(Ink.paper).border({ width: 1, color: Ink.line, radius: 8 }).fontColor(Ink.text).fontSize(16)
        .onChange(update).onSubmit(() => this.submit())
    }.alignItems(HorizontalAlign.Start).width('100%')
  }

  build() {
    Column() {
      Header({ app: this.app, title: this.mode === Mode.Login ? '' : this.mode === Mode.Register ? '注册' : '找回密码',
        back: () => { if (!this.busy) this.app.back() } })
      Scroll() {
        Column({ space: 17 }) {
          Row({ space: 9 }) {
            Image($r('app.media.app_icon')).width(42).height(42).borderRadius(10)
            Image($r('app.media.wordmark')).width(176).height(32).objectFit(ImageFit.Contain)
          }.margin({ top: 54, bottom: 19 }).accessibilityText('CampusBridge')
          if (this.proof) {
            Row() {
              Text(this.email).maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis })
                .layoutWeight(1).fontSize(15).fontColor(Ink.muted)
              Text('更换邮箱').fontColor(Ink.brand).fontSize(14).onClick(() => this.switchTo(this.mode))
            }
            if (this.mode === Mode.Register) {
              this.field('昵称（选填）', this.nickname, InputType.Normal, (v: string) => { this.nickname = v })
            }
          } else {
            this.field('邮箱', this.email, InputType.Email, (v: string) => { this.email = v })
          }
          if (this.mode === Mode.Login || this.proof) {
            this.field(this.mode === Mode.Login ? '密码' : '设置密码', this.password, InputType.Password,
              (v: string) => { this.password = v })
            if (this.proof) {
              Text(passwordHint).width('100%').fontSize(13).fontColor(Ink.muted)
              this.field('确认密码', this.again, InputType.Password, (v: string) => { this.again = v })
            }
          } else {
            Column({ space: 8 }) {
              Text('邮箱验证码').fontColor(Ink.text).fontSize(15).fontWeight(FontWeight.Medium)
              Row({ space: 9 }) {
                TextInput({ text: this.code }).type(InputType.Number).height(46)
                  .maxLength(6).layoutWeight(1).backgroundColor(Ink.paper).border({ color: Ink.line, width: 1, radius: 8 })
                  .onChange((v: string) => { this.code = v }).onSubmit(() => this.submit())
                Button(this.sendAt > this.now ? Math.ceil((this.sendAt - this.now) / 1000) + ' 秒后重发' : '发送验证码',
                  { type: ButtonType.Normal })
                  .backgroundColor(Ink.paper).border({ radius: 8, width: 1, color: Ink.line })
                  .fontColor(Ink.text).height(46).fontSize(14)
                  .enabled(this.now >= this.sendAt).onClick(() => this.send())
              }
            }.width('100%').alignItems(HorizontalAlign.Start)
          }
          if (this.mode === Mode.Login) {
            Text('忘记密码？').fontColor(Ink.secondary).fontSize(14).height(38).margin({ top: -14, bottom: -10 })
              .width('100%').textAlign(TextAlign.End).onClick(() => this.switchTo(Mode.Reset))
          }
          if (this.error || this.hint) {
            Text(this.error || this.hint).fontSize(14).fontColor(this.error ? Ink.red : Ink.green).width('100%')
          }
          Action({ label: this.submitLabel(), busy: this.busy,
            disabled: this.mode === Mode.Login && this.now < this.loginAt, action: () => this.submit() })
          Row({ space: 6 }) {
            Text(this.mode === Mode.Login ? '还没有账号？' : this.mode === Mode.Register ? '已有账号？' : '想起密码了？')
              .fontColor(Ink.secondary).fontSize(14)
            Text(this.mode === Mode.Login ? '注册' : this.mode === Mode.Register ? '登录' : '返回登录')
              .fontColor(Ink.brand).fontSize(15).fontWeight(FontWeight.Medium).height(42)
              .onClick(() => this.switchTo(this.mode === Mode.Login ? Mode.Register : Mode.Login))
          }.margin({ top: -9 })
        }.padding({ left: 26, right: 26, bottom: 32 }).width('100%').constraintSize({ maxWidth: 480 }).enabled(!this.busy)
      }.layoutWeight(1).align(Alignment.Top)
    }.height('100%')
  }
}
