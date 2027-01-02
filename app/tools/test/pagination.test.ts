import assert from 'node:assert/strict'
import test from 'node:test'
import { uuid } from './uuid'
import { distinctRows, refreshPages } from '../../entry/src/main/ets/ui/pagination'

test('刷新保留已经浏览的记录，并按 100 条的接口上限分批取回', async () => {
  const calls: number[][] = []
  const data = Array.from({ length: 230 }, (_, i) => i + 1)
  const read = async (page: number, size: number) => {
    calls.push([page, size])
    return { items: data.slice((page - 1) * size, page * size), total: data.length }
  }
  assert.deepEqual((await refreshPages(read, 15, 3, () => true))?.items, data.slice(0, 45))
  assert.deepEqual((await refreshPages(read, 15, 8, () => true))?.items, data.slice(0, 120))
  assert.deepEqual(calls, [[1, 45], [1, 100], [2, 100]])
})

test('游标刷新使用这次已读的最后一条记录，数据减少或请求失效后停止', async () => {
  const ledger = Array.from({ length: 119 }, (_, i) => uuid((i * 37) % 119))
  const cursor = async (_page: number, size: number, rows: string[]) => {
    const last = rows.at(-1)
    const left = last ? ledger.slice(ledger.indexOf(last) + 1) : ledger
    return { items: left.slice(0, size), total: left.length + rows.length }
  }
  assert.deepEqual((await refreshPages(cursor, 20, 8, () => true))?.items, ledger)
  let valid = true
  const result = await refreshPages(async () => {
    valid = false
    return { items: [1], total: 1 }
  }, 15, 4, () => valid)
  assert.equal(result, undefined)
})

test('混合内容按类别和业务编号去重，同号任务和帖子各保留一条', () => {
  const task = { type: 'TASK', id: uuid(1) }
  const post = { type: 'POST', id: uuid(1) }
  assert.deepEqual(distinctRows([task, post, task], row => row.type + row.id), [task, post])
})
