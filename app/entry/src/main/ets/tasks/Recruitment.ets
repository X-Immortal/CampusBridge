import { applicants } from '../agent/references'
import { Campus, Page } from '../business/Campus'
import { TaskCandidateView, TaskDetailView } from '../business/api'
import { clock, relative, timestamp } from '../business/format'
import { Action, Avatar, confirmAction, IconButton, Ink, SectionTitle } from '../ui/Common'
import { editable } from './form'
import { TaskModel } from './TaskModel'

@ComponentV2
export struct CooperationStats {
  @Param completed: number = 0
  @Param count: number = 0
  @Param rate: number = 0
  @Param publisher: boolean = false

  build() {
    Flex({ wrap: FlexWrap.Wrap }) {
      Text(this.publisher ? '发布的任务中有 ' + this.completed + ' 项已完成' : '已完成 ' + this.completed + ' 项任务')
        .fontSize(13).fontColor(Ink.muted).lineHeight(19).margin({ right: 9 })
      Text(this.count ? Math.round(this.rate * 100) + '% 好评（' + this.count + ' 条评价）' : '暂无评价')
        .fontSize(13).fontColor(Ink.muted).lineHeight(19)
    }.width('100%')
  }
}

@ComponentV2
export struct CandidateIdentity {
  @Require @Param person: TaskCandidateView

  build() {
    Row({ space: 10 }) {
      Avatar({ name: this.person.nickname ?? '', userId: this.person.applicantId ?? 0, url: this.person.avatarUrl })
      Column({ space: 4 }) {
        Row({ space: 5 }) {
          Text(this.person.nickname).fontSize(16).fontColor(Ink.text).fontWeight(FontWeight.Medium)
            .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
          if (this.person.verified) {
            SymbolGlyph($r('sys.symbol.checkmark_circle')).fontSize(15).fontColor([Ink.green]).accessibilityText('已实名')
          }
        }
        CooperationStats({ completed: this.person.completedCount ?? 0, count: this.person.reviewCount ?? 0,
          rate: this.person.positiveRate ?? 0 })
      }.layoutWeight(1).alignItems(HorizontalAlign.Start)
    }.width('100%')
  }
}

@ComponentV2
export struct Candidates {
  @Require @Param app: Campus
  @Require @Param model: TaskModel
  @Require @Param task: TaskDetailView
  @Param selected: number | undefined = undefined

  @Local compared: number[] = []

  private compare(): void {
    const people = this.compared.length ? this.compared.map(id =>
      this.model.candidates.find(person => person.applicationId === id)).filter(person => !!person) as TaskCandidateView[] :
      this.model.candidates
    if (people.length) this.app.open(Page.Assistant, { source: applicants(this.task.id, people), focus: 'applicants' })
  }

  private async choose(person: TaskCandidateView): Promise<void> {
    const version = this.task.termsVersion
    const id = this.task.id
    const applicant = person.applicationId
    if (!id || !version || !applicant || this.model.saving) return
    if (!await confirmAction(this.getUIContext(), '选定' + person.nickname + '接单？',
      '确认后任务立即开始，其他申请将结束。之后取消任务需要双方同意。交付截止时间为 ' +
      clock(this.task.deliveryDeadline) + '。', '选定并开始任务')) return
    if (version !== this.task.termsVersion) return
    await this.model.perform(this.app, this.getUIContext(), async () => {
      await this.app.api.applications.acceptApplication(id, applicant, { termsVersion: version })
    }, '已选定接单人')
  }

  build() {
    Column({ space: 13 }) {
      SectionTitle({ title: '接单申请（' + this.model.candidates.length + '）',
        more: this.compared.length ? '咨询助手（' + this.compared.length + '）' :
          this.model.candidates.length > 1 ? '比较全部' : this.model.candidates.length ? '咨询助手' : '',
        action: () => this.compare() })
      if (!this.model.candidates.length) {
        Text(this.model.relatedError || '暂时还没有同学申请').fontColor(Ink.muted).fontSize(15)
      }
      ForEach(this.model.candidates.slice().sort((a: TaskCandidateView, b: TaskCandidateView) =>
        Number(b.applicationId === this.selected) - Number(a.applicationId === this.selected)), (person: TaskCandidateView) => {
        Column({ space: 9 }) {
          Row({ space: 4 }) {
            Checkbox().select(this.compared.includes(person.applicationId)).selectedColor(Ink.brand)
              .accessibilityText('选择申请人' + person.nickname).onChange((checked: boolean) => {
                this.compared = this.compared.filter(id => id !== person.applicationId)
                if (checked) this.compared.push(person.applicationId)
              })
            CandidateIdentity({ person: person }).layoutWeight(1)
              .onClick(() => this.app.open(Page.Profile, { id: person.applicantId }))
            IconButton({ label: '私信申请人', icon: $r('sys.symbol.paperplane'), tint: Ink.brand, diameter: 19,
              action: () => this.app.open(Page.Conversation, {
                id: person.applicantId, text: person.nickname ?? '', taskId: this.task.id
              }) })
            IconButton({ label: '举报申请人', icon: $r('sys.symbol.flag'), tint: Ink.muted, diameter: 17,
              action: () => this.app.report('USER', person.applicantId, person.nickname) })
          }.width('100%')
          if (person.message) {
            Text(person.message).fontSize(15).fontColor(Ink.text).lineHeight(23).lineBreakStrategy(LineBreakStrategy.HIGH_QUALITY)
          }
          Row() {
            Text(relative(person.createdAt) + ' 申请').fontSize(12).fontColor(Ink.muted).layoutWeight(1)
            Button('选定此人').fontColor(Ink.paper).fontSize(14).backgroundColor(Ink.brand)
              .enabled(!this.model.saving && !!this.task.termsVersion && timestamp(this.task.deadline) > Date.now())
              .onClick(() => this.choose(person))
          }.width('100%')
        }.alignItems(HorizontalAlign.Start).width('100%').padding(14)
          .backgroundColor(this.selected && this.selected === person.applicationId ? Ink.soft : Ink.faint)
          .borderRadius(14).id('application-' + person.applicationId)
      }, (person: TaskCandidateView) => JSON.stringify(person))
    }.width('100%').alignItems(HorizontalAlign.Start)
  }
}

@ComponentV2
export struct Recruitment {
  @Require @Param app: Campus
  @Require @Param model: TaskModel
  @Require @Param task: TaskDetailView
  @Require @Param now: number
  @Local applying: boolean = false
  @Local message: string = ''
  @Local warning: string = ''

  @Monitor('applying')
  onEdit(): void {
    this.model.editing = this.applying
  }

  private async accept(): Promise<void> {
    const id = this.task.id
    const termsVersion = this.task.termsVersion
    if (!id || !termsVersion) return
    if (!await confirmAction(this.getUIContext(), '确认直接接单？',
      '请在 ' + clock(this.task.deliveryDeadline) + ' 前交付。接单后任务立即开始，取消任务需要双方同意。', '立即接单')) return
    if (this.task.termsVersion !== termsVersion || this.task.status !== 'OPEN') return
    await this.model.perform(this.app, this.getUIContext(), async () => {
      await this.app.api.tasks.acceptDirect(id, { termsVersion })
    }, '已接单')
  }

  private async apply(): Promise<void> {
    const id = this.task.id
    const termsVersion = this.task.termsVersion
    if (!id || !termsVersion) return
    const message = this.message.trim()
    if (!message || message.length > 300) {
      this.warning = '请输入 1～300 字申请留言'
      return
    }
    const ok = await this.model.perform(this.app, this.getUIContext(), async () => {
      await this.app.api.applications.createApplication(id, { message, termsVersion })
    }, '申请已提交')
    if (ok) {
      this.applying = false
      this.message = ''
    } else {
      this.warning = this.model.actionError
      if (this.model.task?.termsVersion !== termsVersion) this.applying = false
    }
  }

  private async withdraw(): Promise<void> {
    const id = this.model.application?.id
    if (!id || !await confirmAction(this.getUIContext(), '撤回接单申请？', '撤回后发布人将无法再选中这份申请。', '撤回申请')) return
    await this.model.perform(this.app, this.getUIContext(), async () => {
      await this.app.api.applications.withdrawApplication(id)
    }, '已撤回申请')
  }

  private async cancel(rewrite: boolean): Promise<void> {
    const id = this.task.id
    const reviewing = this.task.status === 'PENDING_REVIEW'
    const label = reviewing ? '撤回待审任务' : '取消招募'
    if (!id || !await confirmAction(this.getUIContext(), label + '？',
      '原任务将取消。' + (this.task.escrowStatus === 'FROZEN' ? this.task.rewardAmount + ' 积分将退回你的账户。' : '') +
        (this.task.candidateCount ? '已有申请会一并取消。' : '') +
        (rewrite ? '内容会复制到新任务中，退出编辑也无法恢复原任务。' : ''),
      rewrite ? '撤回并重新编辑' : label, '保留任务', true)) return
    const ok = await this.model.perform(this.app, this.getUIContext(), async () => {
      await this.app.api.tasks.cancelTask(id)
    }, '任务已取消')
    if (ok && rewrite) this.app.open(Page.TaskEdit, { id, text: 'repost' })
  }

  @Builder
  application() {
    Column({ space: 14 }) {
      SectionTitle({ title: '申请接单' })
      Text('请在 ' + clock(this.task.deliveryDeadline) + ' 前交付。发布人选中你后任务立即开始，取消任务需要双方同意。')
        .fontSize(14).fontColor(Ink.muted).lineHeight(22).width('100%')
      TextArea({ text: this.message, placeholder: '写下你的时间安排和相关经验' })
        .height(128).maxLength(300).backgroundColor(Ink.faint).borderRadius(12)
        .onChange((v: string) => { this.message = v; this.warning = '' })
      if (this.warning) {
        Text(this.warning).width('100%').fontSize(14).fontColor(Ink.red)
      }
      Action({ label: '提交申请', busy: this.model.saving, action: () => this.apply() })
    }.padding({ left: 20, right: 20, top: 6, bottom: 22 })
  }

  @Builder
  owner() {
    if (this.task.status === 'OPEN' || this.task.status === 'PENDING_REVIEW') {
      Action({ label: this.task.status === 'OPEN' ? '取消招募' : '撤回任务', secondary: true,
        action: () => this.cancel(false) }).layoutWeight(1)
      if (this.task.status === 'PENDING_REVIEW') {
        Action({ label: '撤回并重新编辑', action: () => this.cancel(true) }).layoutWeight(1.6)
      } else if (!this.model.candidates.length && !this.model.relatedError && editable(this.task, this.now)) {
        Action({ label: '编辑任务', action: () => this.app.open(Page.TaskEdit, { id: this.task.id, text: 'edit' }) })
          .layoutWeight(1)
      }
    } else {
      Action({ label: this.task.status === 'REJECTED' ? '修改后重新发布' : '再发类似任务', action: () => this.app.verified(() => {
        this.app.open(Page.TaskEdit, { id: this.task.id, text: 'repost' })
      }) }).layoutWeight(1)
    }
  }

  @Builder
  matching() {
    Column({ space: 3 }) {
      SymbolGlyph($r('sys.symbol.paperplane')).fontColor([Ink.text]).fontSize(20)
      Text('私信').fontSize(12).fontColor(Ink.secondary)
    }.width(54).height(46).justifyContent(FlexAlign.Center).accessibilityGroup(true)
      .onClick(() => this.app.signedIn(() => {
        this.app.open(Page.Conversation, { id: this.task.requesterId, text: this.task.requesterName ?? '', taskId: this.task.id })
      }))
    if (this.model.relatedError) {
      Action({ label: '刷新申请状态', action: () => this.model.load(this.app, this.task.id ?? 0) }).layoutWeight(2)
    } else if (this.model.application?.status === 'PENDING') {
      Action({ label: '撤回申请', action: () => this.withdraw() }).layoutWeight(2)
    } else {
      Action({ label: (!this.app.userId ? '登录后' : !this.app.profile?.verified ? '实名后' : '') +
        (this.task.matchingMode === 'DIRECT_ACCEPT' ? '直接接单' : '申请接单'),
        action: () => {
          if (!this.app.userId || !this.app.profile?.verified) {
            this.app.verified(() => this.model.load(this.app, this.task.id ?? 0))
          } else if (this.task.matchingMode === 'DIRECT_ACCEPT') {
            this.accept()
          } else {
            this.warning = ''
            this.applying = true
          }
        } }).layoutWeight(2)
    }
  }

  build() {
    Row({ space: 12 }) {
      if (this.task.requesterId === this.app.userId) {
        this.owner()
      } else if (timestamp(this.task.deadline) <= this.now) {
        Text('招募已截止').fontSize(16).fontColor(Ink.muted).height(46)
      } else {
        this.matching()
      }
    }.width('100%').padding({ left: 17, right: 17, top: 10, bottom: 12 })
      .enabled(!this.model.saving && !this.model.busy && !this.model.error).justifyContent(FlexAlign.Center)
      .bindSheet($$this.applying, this.application(), { height: SheetSize.FIT_CONTENT, showClose: false,
        backgroundColor: Ink.paper })
  }
}
