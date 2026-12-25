import type { DiscoveryApi } from '../business/api'
import { campuses, categories, rewardTypes } from '../business/format'

export enum Feed { All, Tasks, Posts, People }

export class Query {
  section = Feed.All
  following = false
  tag = ''
  latest = false
  campus = ''
  category = ''
  reward = ''

  constructor(source?: Query) {
    if (source) Object.assign(this, source)
  }

  select(section: Feed): Query {
    const next = new Query()
    next.section = section
    next.following = section !== Feed.People && this.following
    return next
  }

  get scoped(): boolean {
    return this.section !== Feed.All || this.following
  }

  async fetch(api: DiscoveryApi, keyword: string, page: number) {
    const task = this.section === Feed.Tasks
    const post = this.section === Feed.Posts
    const types: ('TASK' | 'POST')[] | undefined = task ? ['TASK'] : post ? ['POST'] : undefined
    const result = await api.listContent(keyword.trim() || undefined, post && this.tag || undefined,
      types, this.following || undefined,
      task ? categories.find(x => x === this.category) : undefined,
      task ? campuses.find(x => x === this.campus) : undefined,
      task ? rewardTypes.find(x => x === this.reward) : undefined,
      task && !this.latest ? 'DEADLINE' : 'CREATED_AT', page, 15)
    return result.data.data
  }
}
