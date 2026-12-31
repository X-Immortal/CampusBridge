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

  get filtered(): boolean {
    return !!(this.following || this.tag || this.campus || this.category || this.reward)
  }

  clearFilters(): Query {
    const next = this.select(this.section)
    next.following = false
    next.latest = this.latest
    return next
  }

  async fetch(api: DiscoveryApi, keyword: string, page: number, size = 15) {
    const task = this.section === Feed.Tasks
    const post = this.section === Feed.Posts
    const types: ('TASK' | 'POST')[] | undefined = task ? ['TASK'] : post ? ['POST'] : undefined
    const result = await api.listContent(keyword.trim() || undefined, post && this.tag || undefined,
      types, this.following || undefined,
      task ? categories.find(x => x === this.category) : undefined,
      task ? campuses.find(x => x === this.campus) : undefined,
      task ? rewardTypes.find(x => x === this.reward) : undefined,
      task && !this.latest ? 'DEADLINE' : 'CREATED_AT', page, size)
    return result.data.data
  }
}

export interface Match {
  text: string
  hit: boolean
}

// 与 Web 的 searchExcerpt 一致，长摘要从命中词附近的句子开始。
export function highlight(value = '', keyword = '', excerpt = false): Match[] {
  if (!keyword) return [{ text: value, hit: false }]
  const key = keyword.toLowerCase()
  const first = value.toLowerCase().indexOf(key)
  if (excerpt && first >= 30) {
    const start = Math.max(value.lastIndexOf('。', first - 1), value.lastIndexOf('，', first - 9)) + 1
    value = first - start < 28 ? value.slice(start).trimStart()
      : '…' + Array.from(value.slice(0, first)).slice(-15).join('') + value.slice(first)
  }
  const lower = value.toLowerCase()
  const result: Match[] = []
  let start = 0
  while (start < value.length) {
    const pos = lower.indexOf(key, start)
    if (pos < 0) {
      result.push({ text: value.slice(start), hit: false })
      break
    }
    if (pos > start) result.push({ text: value.slice(start, pos), hit: false })
    start = pos + keyword.length
    result.push({ text: value.slice(pos, start), hit: true })
  }
  return result
}
