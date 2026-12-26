import { campuses, categories, category, reward, rewardTypes } from '../business/format'
import { Action, Ink } from '../ui/Common'
import { ChoiceGroup } from '../ui/ChoiceGroup'
import { Query } from './query'

@ComponentV2
export struct Filters {
  @Require @Param query: Query
  @Param showSort: boolean = false
  @Local latest: boolean = false
  @Event apply: (query: Query) => void = () => {}
  @Local campus: number = -1
  @Local categoryIndex: number = -1
  @Local rewardIndex: number = -1

  aboutToAppear(): void {
    this.sync()
  }

  @Monitor('query')
  sync(): void {
    this.latest = this.query.latest
    this.campus = campuses.findIndex(x => x === this.query.campus)
    this.categoryIndex = categories.findIndex(x => x === this.query.category)
    this.rewardIndex = rewardTypes.findIndex(x => x === this.query.reward)
  }

  build() {
    Column({ space: 14 }) {
      Text('筛选任务').fontColor(Ink.text).fontSize(20).fontWeight(FontWeight.Bold).width('100%')
      if (this.showSort) {
        ChoiceGroup({ title: '排序', options: ['最早截止', '最新发布'], selected: this.latest ? 1 : 0,
          choose: (i: number) => { this.latest = i === 1 } })
      }
      ChoiceGroup({ title: '校区', options: campuses.slice(), selected: this.campus,
        choose: (i: number) => { this.campus = this.campus === i ? -1 : i } })
      ChoiceGroup({ title: '任务类型', options: categories.map((x: string) => category(x)), selected: this.categoryIndex,
        choose: (i: number) => { this.categoryIndex = this.categoryIndex === i ? -1 : i } })
      ChoiceGroup({ title: '报酬', options: rewardTypes.map((x: string) => reward(x)), selected: this.rewardIndex,
        choose: (i: number) => { this.rewardIndex = this.rewardIndex === i ? -1 : i } })
      Row({ space: 12 }) {
        Action({ label: '重置', secondary: true, action: () => {
          if (this.showSort) this.latest = false
          this.campus = -1
          this.categoryIndex = -1
          this.rewardIndex = -1
        } }).layoutWeight(1)
        Action({ label: '应用筛选', action: () => {
          const next = new Query(this.query)
          next.latest = this.latest
          next.campus = campuses[this.campus] ?? ''
          next.category = categories[this.categoryIndex] ?? ''
          next.reward = rewardTypes[this.rewardIndex] ?? ''
          this.apply(next)
        } }).layoutWeight(2)
      }
    }.width('100%').padding({ left: 20, right: 20, top: 10, bottom: 26 })
  }
}
