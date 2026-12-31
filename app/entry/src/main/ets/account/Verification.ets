import { VerificationDetail } from '../business/api'
import { Campus, issue, Route } from '../business/Campus'
import { ServiceError } from '../business/session'
import { clock } from '../business/format'
import { Action, confirmAction, Header, InfoRow, Ink, Notice, SectionTitle, toast } from '../ui/Common'
import { Attachments, PrivatePhoto, readUploads } from '../ui/Attachments'
import { Field } from '../ui/Fields'

@ComponentV2
export struct Verification {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local detail: VerificationDetail | undefined = undefined
  @Local name: string = ''
  @Local student: string = ''
  @Local school: string = ''
  @Local department: string = ''
  @Local uris: string[] = []
  @Local reveal: boolean = false
  @Local busy: boolean = false
  @Local loading: boolean = true
  @Local error: string = ''
  @Local failure: string = ''
  private initial: string = ''

  aboutToAppear(): void {
    this.app.leaveChecks.set(this.route, () => this.intercept())
    this.load()
  }

  aboutToDisappear(): void {
    this.app.leaveChecks.delete(this.route)
  }

  private signature(): string {
    return JSON.stringify([this.name, this.student, this.school, this.department])
  }

  private intercept(): boolean {
    if (this.busy) return true
    if (!this.editable() || (this.initial === this.signature() && !this.uris.length)) return false
    confirmAction(this.getUIContext(), '放弃填写？', '离开后，本次填写的实名材料不会保存。', '放弃', '继续填写', true)
      .then((ok: boolean) => { if (ok) this.app.back() })
    return true
  }

  private editable(): boolean {
    return !this.loading && !this.failure && (!this.detail || this.detail.status === 'REJECTED')
  }

  private async load(): Promise<void> {
    this.failure = ''
    this.error = ''
    this.reveal = false
    try {
      try {
        this.detail = (await this.app.api.verification.getMyVerification()).data.data
      } catch (error) {
        if (error instanceof ServiceError && error.code === 'VERIFICATION_NOT_FOUND') this.detail = undefined
        else throw error as Error
      }
      if (this.detail?.status === 'VERIFIED') {
        if (!this.app.profile?.verified) await this.app.refreshProfile(true)
        if (this.app.profile?.verified && this.route.done) {
          const done = this.route.done
          this.app.paths.pop(false)
          done()
        }
      } else if (this.detail?.status === 'REJECTED') {
        this.name = this.detail.realName ?? ''
        this.student = this.detail.studentNumber ?? ''
        this.school = this.detail.school ?? ''
        this.department = this.detail.department ?? ''
      }
      this.initial = this.signature()
    } catch (error) {
      this.failure = issue(error as Error)
    } finally {
      this.loading = false
    }
  }

  private async submit(): Promise<void> {
    if (this.busy) return
    const realName = this.name.trim()
    const studentNumber = this.student.trim()
    const school = this.school.trim()
    this.error = ''
    if (realName.length < 2 || realName.length > 20) this.error = '请输入 2 至 20 字的真实姓名'
    else if (!/^[0-9]{6,20}$/.test(studentNumber)) this.error = '请输入 6 至 20 位数字学号'
    else if (!school) this.error = '请输入学校'
    else if (!this.uris.length) this.error = '请上传校园卡或学生证照片'
    if (this.error) return
    this.busy = true
    try {
      const images = await readUploads(this.uris)
      await this.app.api.verification.submitVerificationImage({ realName, studentNumber, school,
        department: this.department.trim() || undefined }, images[0])
      this.uris = []
      await this.load()
      toast(this.getUIContext(), '实名申请已提交')
    } catch (error) {
      this.error = issue(error as Error)
    } finally {
      this.busy = false
    }
  }

  private async withdraw(): Promise<void> {
    const id = this.detail?.id
    if (!id || this.busy || !await confirmAction(this.getUIContext(), '撤回实名申请？',
      '撤回后可以修改材料并重新提交。', '撤回申请', '保留申请', true)) return
    this.busy = true
    try {
      await this.app.api.verification.cancelCurrentVerification(id)
      this.detail = undefined
      this.initial = this.signature()
      toast(this.getUIContext(), '申请已撤回')
    } catch (error) {
      if (error instanceof ServiceError && error.status === 409) await this.load()
      else this.error = issue(error as Error)
    } finally {
      this.busy = false
    }
  }

  @Builder
  form() {
    if (this.detail?.status === 'REJECTED') {
      SectionTitle({ title: '请补充实名材料' })
      Text(this.detail.rejectReason).fontSize(15).fontColor(Ink.red).width('100%')
    } else {
      SectionTitle({ title: '填写校园身份' })
    }
    Field({ label: '真实姓名', value: this.name, limit: 20, update: (v: string) => { this.name = v } })
    Field({ label: '学号', value: this.student, limit: 20, kind: InputType.Number, placeholder: '6～20 位数字',
      update: (v: string) => { this.student = v } })
    Field({ label: '学校', value: this.school, limit: 100, update: (v: string) => { this.school = v } })
    Field({ label: '院系（选填）', value: this.department, limit: 100, update: (v: string) => { this.department = v } })
    Attachments({ app: this.app, uris: this.uris, limit: 1, label: '校园卡或学生证',
      update: (uris: string[]) => { this.uris = uris } })
    Action({ label: '提交实名申请', busy: this.busy, action: () => this.submit() })
  }

  @Builder
  status() {
    SectionTitle({ title: this.detail?.status === 'PENDING' ? '实名审核中' : '已通过校园实名' })
    InfoRow({ label: '真实姓名', value: this.detail?.realName })
    InfoRow({ label: '学校', value: this.detail?.school })
    InfoRow({ label: '院系', value: this.detail?.department ?? '' })
    Row() {
      InfoRow({ label: '学号', value: this.reveal ? this.detail?.studentNumber :
        this.app.profile?.maskedStudentNumber || '******' + this.detail?.studentNumber?.slice(-4) }).layoutWeight(1)
      Text(this.reveal ? '隐藏' : '显示').fontSize(14).fontColor(Ink.brand).height(38)
        .onClick(() => { this.reveal = !this.reveal })
    }
    InfoRow({ label: '提交时间', value: clock(this.detail?.createdAt) })
    if (this.detail?.reviewedAt) {
      InfoRow({ label: '审核时间', value: clock(this.detail?.reviewedAt) })
    }
    if (this.detail?.evidenceUrl) {
      PrivatePhoto({ app: this.app, read: async (): Promise<ArrayBuffer> =>
        (await this.app.api.verification.readImage(this.detail!.id!)).data })
    }
    if (this.detail?.status === 'PENDING') {
      Action({ label: '刷新审核进度', busy: this.busy, action: () => this.refresh() })
      Action({ label: '撤回申请', secondary: true, disabled: this.busy, action: () => this.withdraw() })
    }
  }

  private async refresh(): Promise<void> {
    this.busy = true
    await this.load()
    this.busy = false
  }

  build() {
    Column() {
      Header({ title: '校园实名', app: this.app, back: () => { if (!this.intercept()) this.app.back() } })
      if (this.loading || this.failure) {
        Notice({ title: this.failure, busy: this.loading, label: '重试', action: () => this.load() })
      } else {
        Scroll() {
          Column({ space: 14 }) {
            if (this.editable()) {
              this.form()
            } else {
              this.status()
            }
            if (this.error) {
              Text(this.error).fontSize(14).fontColor(Ink.red)
            }
          }.width('100%').alignItems(HorizontalAlign.Start).padding(18)
        }.layoutWeight(1).align(Alignment.Top)
      }
    }.height('100%').width('100%')
  }
}
