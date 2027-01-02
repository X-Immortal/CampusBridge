import { uuid } from '../uuid'
import { readFileSync } from 'node:fs'
import type { Page, Route } from 'playwright'
import type { AgentSchema, Canvas } from '@/api/agent'
import { result } from './fixture'

export const catalog = JSON.parse(readFileSync('../agent-service/src/campusbridge_agent/ui/campus_catalog.json', 'utf8'))
export const threadId = uuid(101)
export const url = '/agent/' + threadId
export const api = '**/api/agent/v1'
export const thread = api + '/threads/' + threadId
export const stream = thread + '/runs/stream'
export const message = (page: Page) => page.getByLabel('给校园助手发消息')

export function surfaceSnapshot(
  surfaceId: string, components: AgentSchema<'JsonObject'>[], value: AgentSchema<'JsonObject'> = {}, sendDataModel = false
): AgentSchema<'SurfaceSnapshot'> {
  return { surfaceId, operations: [
    { version: 'v0.9.1', createSurface: { surfaceId, catalogId: catalog.catalogId, sendDataModel } },
    { version: 'v0.9.1', updateComponents: { surfaceId, components } },
    { version: 'v0.9.1', updateDataModel: { surfaceId, path: '', value } }
  ] }
}

export function canvas(location: string, revision: number, open = true, surfaceId = uuid(201)): Canvas {
  const field = { id: 'root', component: 'TextField', label: '地点', value: { path: '/fields/location' } }
  const snapshot = surfaceSnapshot(surfaceId, [field], { fields: { location, rewardAmount: 10 } }, true)
  return { ...snapshot, title: '代取任务', summary: '填写地点和报酬。', revision, open }
}

export function canvasState(...items: Canvas[]) {
  return {
    canvases: items.map(({ surfaceId, title, summary, revision }) => ({ surfaceId, title, summary, revision })),
    activeCanvas: items.find(item => item.open) ?? null
  }
}

export function detail(options: Partial<AgentSchema<'ThreadDetail'>> = {}): AgentSchema<'ThreadDetail'> {
  return {
    threadId, title: '校园互助', confirmImportantActions: true, status: 'ACTIVE', createdAt: '', updatedAt: '',
    executionState: 'idle', isInitiator: false, canContinue: false, pendingInterrupts: [], timeline: [], ...canvasState(), hasMore: false,
    nextBefore: null, ...options
  }
}

export async function setup(page: Page, state: AgentSchema<'ThreadDetail'>) {
  await page.context().route(api + '/threads?*', route => result(route, { items: [state], page: 1, hasMore: false }))
  await page.context().route(thread + '?*', route => result(route, state))
}

export function respond(route: Route, events: object[] = [], terminal = true) {
  const run = { runId: route.request().postDataJSON().runId, threadId }
  const frames = [{ type: 'RUN_STARTED', ...run }, ...events]
  if (terminal) frames.push({ type: 'RUN_FINISHED', ...run })
  return route.fulfill({ contentType: 'text/event-stream', body: frames.map(e => 'data: ' + JSON.stringify(e) + '\n\n').join('') })
}
