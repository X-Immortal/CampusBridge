import { renderMarkdown } from '@a2ui/markdown-it'
import { basicCatalog } from '@a2ui/lit/v0_9'
import { MessageProcessor, setMarkdownRenderer, type ActionPayload, type A2uiMessage } from '@a2ui/web_core/v0_9'
import { uuidPattern } from '@/api/uuid'
import { markRaw, toRaw, type InjectionKey } from 'vue'
import type { Canvas, AgentSchema } from '@/api/agent'

setMarkdownRenderer(renderMarkdown)

export const campusCatalog = basicCatalog.derive({
  catalogId: 'https://campusbridge.local/a2ui/v0_9/campus_catalog.json',
  components: [
    'Column', 'Row', 'Card', 'List', 'Tabs', 'Divider', 'Text', 'Icon', 'Image',
    'TextField', 'CheckBox', 'ChoicePicker', 'DateTimeInput', 'Slider', 'Button'
  ],
  functions: []
})

const surfaceLink = new RegExp('^cb://surface/(' + uuidPattern + ')$')

export function surfaceLinkId(href: string) {
  return surfaceLink.exec(href)?.[1]
}

export const conversationSurfaces: InjectionKey<{
  canvas: (id: string) => { disabled: boolean; open: () => Promise<void> } | undefined
  inline: (id: string) => AgentSchema<'SurfaceSnapshot'> | undefined
  submitted: (id: string) => boolean
  readonly disabled: boolean
  submit: (action: AgentSchema<'UserAction'>) => void
}> = Symbol('conversationSurfaces')

export type SurfaceFrame = Pick<Canvas, 'surfaceId'> & {
  a2ui_operations: Canvas['operations']
} & (
  | { presentation: 'inline' }
  | ({ presentation: 'canvas'; baseRevision?: number } & Pick<Canvas, 'title' | 'summary' | 'revision' | 'open'>)
)

export function createSurface(id: string, operations: Canvas['operations'], submit: (action: AgentSchema<'UserAction'>) => void) {
  const processor = new MessageProcessor([campusCatalog], (action: ActionPayload) => {
    const { name, surfaceId, sourceComponentId, timestamp, context } = action
    submit({ name, surfaceId, sourceComponentId, timestamp, context })
  })
  function apply(batch: Canvas['operations']) {
    // The SDK validates the operation envelopes and catalog properties at the wire boundary.
    processor.processMessages(toRaw(batch) as A2uiMessage[])
  }
  try {
    apply(operations)
    const model = processor.getSurface(id)
    if (!model) throw new Error('界面未加载')
    return markRaw({
      model, apply,
      data: () => structuredClone(model.dataModel.get('')) as AgentSchema<'JsonObject'>,
      dispose: () => processor.dispose()
    })
  } catch (error) {
    processor.dispose()
    throw error
  }
}

export type Surface = ReturnType<typeof createSurface>
