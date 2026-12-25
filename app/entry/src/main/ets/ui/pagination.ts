export interface Result<T> {
  items?: T[]
  total?: number
}

export type FetchRows<T> = (page: number, size: number, loaded: T[]) => Promise<Result<T> | undefined>

// 刷新时按已浏览的页数重取，最多每次取 100 条。游标分页从本轮已读数据中取上一条记录。
export async function refreshPages<T>(fetch: FetchRows<T>, size: number, pages: number, current: () => boolean) {
  const limit = Math.max(pages, 1) * size
  const batch = Math.min(limit, 100)
  const loaded: T[] = []
  for (let page = 1; current(); page++) {
    const result = await fetch(page, batch, loaded)
    if (!current()) return
    const items = result?.items ?? []
    if (items.length > batch) return result
    loaded.push(...items)
    if (items.length < batch || loaded.length >= Math.min(limit, result?.total ?? limit)) {
      return { items: loaded.slice(0, limit), total: result?.total }
    }
  }
}

export function distinctRows<T>(items: T[], key?: (row: T) => string | number): T[] {
  if (!key) return items
  const seen = new Set<string | number>()
  return items.filter(row => {
    const id = key(row)
    if (seen.has(id)) return false
    seen.add(id)
    return true
  })
}
