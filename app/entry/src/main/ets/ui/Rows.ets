import { issue } from '../business/Campus'
import { Ink } from './Common'
import { distinctRows, FetchRows, refreshPages, Result } from './pagination'
export { Result } from './pagination'

@ObservedV2
export class Rows<T> {
  @Trace items: T[] = []
  @Trace total: number = 0
  @Trace busy: boolean = false
  @Trace refreshing: boolean = false
  @Trace error: string = ''
  @Trace revision: number = 0
  private request: number = 0
  private page: number = 0
  private size: number
  private key?: (item: T) => string | number
  private retryReset: boolean = false

  constructor(size: number, key?: (item: T) => string | number) {
    this.size = size
    this.key = key
  }

  async load(fetch: FetchRows<T>, reset: boolean, keep: boolean = false): Promise<void> {
    if (!reset && this.retryReset) {
      reset = true
      keep = true
    }
    if (!reset && (this.busy || this.items.length >= this.total)) return
    const request = ++this.request
    if (reset && !keep) {
      this.items = []
      this.total = 0
      this.page = 0
    }
    this.busy = true
    this.retryReset = false
    this.error = ''
    const page = reset ? 1 : this.page + 1
    try {
      const result: Result<T> | undefined = reset && keep && this.page > 1 ?
        await refreshPages(fetch, this.size, this.page, () => request === this.request) :
        await fetch(page, this.size, reset ? [] : this.items)
      if (request !== this.request) return
      const items = result?.items ?? []
      this.items = distinctRows(reset ? items : this.items.concat(items), this.key)
      this.total = items.length ? result?.total ?? this.items.length : this.items.length
      this.page = reset ? Math.max(1, Math.ceil(items.length / this.size)) : page
      if (reset) this.revision++
    } catch (error) {
      if (request === this.request) {
        this.error = issue(error as Error)
        this.retryReset = reset
      }
    } finally {
      if (request === this.request) {
        this.busy = false
        this.refreshing = false
      }
    }
  }
}

@ComponentV2
export struct Tail {
  @Param busy: boolean = false
  @Param more: boolean = false
  @Param error: string = ''
  @Event next: () => void = () => {}

  build() {
    Row() {
      if (this.busy) {
        LoadingProgress().color(Ink.brand).width(26).height(26)
      } else if (this.error) {
        Text(this.error + '，点击重试').fontSize(14).fontColor(Ink.red).onClick(this.next)
      } else if (this.more) {
        Text('加载更多').fontSize(14).fontColor(Ink.brand).height(44).onClick(this.next)
      } else {
        Text('已经到底了').fontSize(13).fontColor(Ink.muted)
      }
    }.width('100%').justifyContent(FlexAlign.Center).height(56)
  }
}
