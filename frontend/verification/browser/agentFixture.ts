import { readFileSync } from 'node:fs'
import type { Page, Route } from 'playwright'
import type { AgentSchema } from '@/api/agent'
import { result } from './fixture'

export const catalog = JSON.parse(readFileSync('../agent-service/src/campusbridge_agent/ui/campus_catalog.json', 'utf8'))
export const threadId = 'conversation'
export const url = '/workspace/agent/' + threadId
export const api = '**/api/agent/v1'
export const thread = api + '/threads/' + threadId
export const stream = thread + '/runs/stream'
export const message = (page: Page) => page.getByLabel('给校园助手发消息')

export function detail(options: Partial<AgentSchema<'ThreadDetail'>> = {}): AgentSchema<'ThreadDetail'> {
  return {
    threadId, title: '校园互助', status: 'ACTIVE', createdAt: '', updatedAt: '',
    executionState: 'idle', isInitiator: false, canContinue: false, pendingInterrupts: [], timeline: [], canvases: [], hasMore: false,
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
