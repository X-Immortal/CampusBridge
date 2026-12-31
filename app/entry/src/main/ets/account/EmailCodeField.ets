import { Campus, issue } from '../business/Campus'
import { ServiceError } from '../business/session'
import { Ink, toast } from '../ui/Common'
import { Field } from '../ui/Fields'
import { CodePurpose } from './codeResend'
import { emailError } from './validation'

@ComponentV2
export struct EmailCodeField {
  @Require @Param app: Campus
  @Require @Param purpose: CodePurpose
  @Require @Param email: string
  @Require @Param code: string
  @Local seconds: number = 0
  @Event update: (v: string) => void = () => {}
  @Event sending: (busy: boolean) => void = () => {}
  @Event error: (message: string) => void = () => {}
  @Event submit: () => void = () => {}
  private timer: number = -1
  private pending: boolean = false

  aboutToAppear(): void {
    this.countdown()
  }

  aboutToDisappear(): void {
    clearTimeout(this.timer)
  }

  @Monitor('email', 'purpose')
  countdown(): void {
    clearTimeout(this.timer)
    this.seconds = this.app.codeResend.remaining(this.purpose, this.email)
    if (this.seconds) this.timer = setTimeout(() => this.countdown(), 1000)
  }

  private async send(): Promise<void> {
    const email = this.email.trim()
    const purpose = this.purpose
    const wait = this.app.codeResend
    if (this.pending || wait.remaining(purpose, email)) return
    const invalid = emailError(email)
    this.error(invalid)
    if (invalid) return
    this.pending = true
    this.sending(true)
    try {
      const api = this.app.api
      if (purpose === CodePurpose.Register) await api.auth.registrationCode({ email })
      else if (purpose === CodePurpose.Reset) await api.auth.resetCode({ email })
      else await api.account.sendEmailChangeCode({ email })
      wait.remember(purpose, email, 60)
      toast(this.getUIContext(), '验证码已发送，请查看邮箱')
    } catch (error) {
      if (error instanceof ServiceError && error.retryAfter) wait.remember(purpose, email, error.retryAfter)
      this.error(issue(error as Error))
    } finally {
      this.countdown()
      this.pending = false
      this.sending(false)
    }
  }

  build() {
    Row({ space: 9 }) {
      Field({ label: this.purpose === CodePurpose.Change ? '新邮箱验证码' : '邮箱验证码', limit: 6, value: this.code,
        kind: InputType.Number, update: this.update, submit: this.submit }).layoutWeight(1)
      Button(this.seconds ? this.seconds + ' 秒后重发' : '发送验证码', { type: ButtonType.Normal })
        .height(46).fontSize(14).borderRadius(8).backgroundColor(Ink.soft)
        .fontColor(Ink.brand).enabled(this.seconds === 0).onClick(() => this.send())
    }.width('100%').alignItems(VerticalAlign.Bottom)
  }
}
