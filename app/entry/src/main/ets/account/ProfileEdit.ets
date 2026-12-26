import { UserProfileView } from '../business/api'
import { Campus, issue, Route } from '../business/Campus'
import { campuses } from '../business/format'
import { Action, Avatar, confirmAction, Header, Ink, Notice, toast } from '../ui/Common'
import { ChoiceGroup } from '../ui/ChoiceGroup'
import { Attachments, readUploads } from '../ui/Attachments'
import { Field } from '../ui/Fields'
import { TagField } from '../ui/TagField'
import { mergeProfile, ProfileDraft, profileError, profileFields, updateProfile } from './profileForm'

@ComponentV2
export struct ProfileEdit {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local nickname: string = ''
  @Local bio: string = ''
  @Local college: string = ''
  @Local campus: string = ''
  @Local interests: string[] = []
  @Local skills: string[] = []
  @Local interest: string = ''
  @Local skill: string = ''
  @Local uris: string[] = []
  @Local choosing: boolean = false
  @Local busy: boolean = false
  @Local loading: boolean = true
  @Local failure: string = ''
  @Local error: string = ''
  private base: ProfileDraft = profileFields()

  aboutToAppear(): void {
    this.app.leaveChecks.set(this.route, () => this.intercept())
    this.load()
  }

  aboutToDisappear(): void {
    this.app.leaveChecks.delete(this.route)
  }

  private values(): ProfileDraft {
    return { nickname: this.nickname, college: this.college, campus: this.campus, bio: this.bio,
      interestTags: this.interests, skillTags: this.skills }
  }

  private intercept(): boolean {
    if (this.busy) return true
    if (this.loading || this.failure || (!this.uris.length && !this.interest.trim() && !this.skill.trim() &&
      JSON.stringify(this.base) === JSON.stringify(this.values()))) return false
    confirmAction(this.getUIContext(), '放弃未保存的修改？', '离开后，本次修改将丢失。', '放弃修改', '继续编辑', true)
      .then((ok: boolean) => { if (ok) this.app.back() })
    return true
  }

  private async load(): Promise<void> {
    this.loading = true
    this.failure = ''
    try {
      await this.app.refreshProfile()
      if (this.app.profile) this.reset(this.app.profile)
      else this.failure = '未能读取个人资料'
    } catch (error) {
      this.failure = issue(error as Error)
    } finally {
      this.loading = false
    }
  }

  private reset(data: UserProfileView): void {
    this.base = profileFields(data)
    this.nickname = this.base.nickname
    this.college = this.base.college
    this.campus = this.base.campus
    this.bio = this.base.bio
    this.interests = this.base.interestTags
    this.skills = this.base.skillTags
    this.skill = ''
    this.interest = ''
  }

  private async avatar(): Promise<void> {
    if (this.busy || !this.uris.length) return
    this.error = ''
    const owner = this.app.userId
    this.busy = true
    try {
      const files = await readUploads(this.uris)
      if (owner !== this.app.userId) return
      await this.app.api.profile.uploadAvatar(files[0])
      this.uris = []
      this.choosing = false
      this.app.avatarVersion = Date.now()
      await this.app.refreshProfile()
      this.app.feedVersion++
      toast(this.getUIContext(), '头像已更新')
    } catch (error) {
      this.error = issue(error as Error)
    } finally {
      this.busy = false
    }
  }

  private async save(): Promise<void> {
    if (this.busy || this.uris.length) return
    const owner = this.app.userId
    let input = this.values()
    if (this.interest.trim() && !input.interestTags.includes(this.interest.trim())) {
      input.interestTags = input.interestTags.concat(this.interest.trim())
    }
    if (this.skill.trim() && !input.skillTags.includes(this.skill.trim())) {
      input.skillTags = input.skillTags.concat(this.skill.trim())
    }
    this.error = profileError(input)
    if (this.error) return
    let base = this.base
    this.busy = true
    try {
      while (this.app.userId === owner) {
        const current = (await this.app.api.profile.getMyProfile()).data.data
        if (!current || owner !== this.app.userId) return
        const remote = profileFields(current)
        const merged = mergeProfile(base, input, remote)
        if (merged.conflicts.length) {
          if (!await confirmAction(this.getUIContext(), '个人资料有更新',
            merged.conflicts.join('、') + '已在别处修改。要用本页填写的内容覆盖吗？', '使用本页内容', '继续编辑')) return
          base = remote
          input = merged.values
          continue
        }
        const updated = (await this.app.api.profile.updateMyProfile(updateProfile(merged.values))).data.data
        if (!updated || owner !== this.app.userId) return
        this.app.profile = updated
        this.app.feedVersion++
        this.reset(updated)
        toast(this.getUIContext(), '个人资料已保存')
        this.app.back()
        return
      }
    } catch (error) {
      this.error = issue(error as Error)
    } finally {
      this.busy = false
    }
  }

  @Builder
  portrait() {
    Row({ space: 14 }) {
      Avatar({ name: this.app.profile?.nickname ?? '', diameter: 60,
        url: this.app.profile?.avatarUrl ? this.app.profile.avatarUrl + '?v=' + this.app.avatarVersion : undefined })
      Column({ space: 6 }) {
        Text('个人资料').fontSize(18).fontWeight(FontWeight.Bold).fontColor(Ink.text)
        Text('主页公开').fontSize(13).fontColor(Ink.muted)
      }.layoutWeight(1).alignItems(HorizontalAlign.Start)
      Text(this.choosing ? '取消' : '更换头像').fontSize(15).fontColor(Ink.brand).height(44)
        .onClick(() => { this.choosing = !this.choosing; this.uris = [] })
    }.width('100%')
    if (this.choosing) {
      Attachments({ app: this.app, label: '新头像', uris: this.uris, limit: 1,
        update: (uris: string[]) => { this.uris = uris } })
      if (this.uris.length) {
        Action({ label: '确认更换头像', busy: this.busy, action: () => this.avatar() })
      }
    }
  }

  build() {
    Column() {
      Header({ app: this.app, title: '编辑资料', help: '这些资料会显示在你的个人主页上。请通过私信交换联系方式。',
        back: () => { if (!this.intercept()) this.app.back() } })
      if (this.loading || this.failure) {
        Notice({ title: this.failure, busy: this.loading, label: '重新加载', action: () => this.load() })
      } else {
        Scroll() {
          Column({ space: 18 }) {
            this.portrait()
            Field({ label: '昵称', mandatory: true, value: this.nickname, limit: 20, codePoints: true,
              update: (v: string) => { this.nickname = v } })
            Field({ label: '所属院系', value: this.college, limit: 100, update: (v: string) => { this.college = v } })
            ChoiceGroup({ title: '常驻校区', options: campuses.slice(), selected: campuses.findIndex(c => c === this.campus),
              choose: (i: number) => { this.campus = this.campus === campuses[i] ? '' : campuses[i] } })
            Field({ label: '个人简介', value: this.bio, multiline: true, limit: 500, update: (v: string) => { this.bio = v } })
            TagField({ label: '兴趣标签', values: this.interests, text: this.interest,
              typeText: (v: string) => { this.interest = v }, update: (tags: string[]) => { this.interests = tags } })
            TagField({ label: '技能标签', values: this.skills, text: this.skill,
              typeText: (v: string) => { this.skill = v }, update: (tags: string[]) => { this.skills = tags } })
          }.padding({ left: 18, right: 18, top: 12, bottom: 22 }).enabled(!this.busy).width('100%')
        }.layoutWeight(1).align(Alignment.Top)
        Divider().color(Ink.line)
        if (this.error) {
          Text(this.error).fontSize(14).fontColor(Ink.red).margin({ top: 10 })
        }
        Action({ label: '保存个人资料', busy: this.busy, disabled: !!this.uris.length, action: () => this.save() })
          .padding({ top: 10, bottom: 12, left: 16, right: 16 })
      }
    }.width('100%').height('100%')
  }
}
