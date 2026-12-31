import { A2UIComponent, A2UIComponentProps, AGenUI, CustomView } from '@agenui/agenui'
import { AssistantField } from './AssistantField'
import { AssistantContent } from './AssistantContent'
import { ContentState, contentState, Control, controlState, FieldValue } from '../agent/cards'
import { Campus } from '../business/Campus'

type UpdateField = (id: string, path: string, value: FieldValue) => void

interface Host {
  update: UpdateField
  app?: Campus
}

const hosts: Map<number, Host> = new Map()

@ObservedV2
class Binding {
  @Trace field?: Control
  @Trace content?: ContentState
  readonly host?: Host
  readonly type: string
  readonly surface: string
  readonly component: string

  constructor(instance: number, surface: string, component: string, type: string) {
    this.host = hosts.get(instance)
    this.type = type
    this.surface = surface
    this.component = component
  }

}

@ComponentV2
struct CardContent {
  @Require @Param binding: Binding

  build() {
    if (this.binding.content) {
      AssistantContent({ content: this.binding.content, app: this.binding.host?.app })
    } else if (this.binding.field) {
      AssistantField({ field: this.binding.field, update: (value: FieldValue) => {
        if (this.binding.field?.path) this.binding.host?.update(this.binding.surface, this.binding.field.path, value)
      } })
    }
  }
}

@Builder
function buildCard(view: CustomView) {
  // 外层由 AGenUI 分配高度，内层按可用宽度测出完整正文并通知引擎。
  Scroll() {
    CardContent({ binding: (view as CardNode).binding })
      .onAreaChange((_oldArea, area) => {
        (view as CardNode).measure(Number(area.height), Number(area.width))
      })
  }.width('100%').scrollBar(BarState.Off).enableScrollInteraction(false)
    .onSizeChange((_old, next) => {
      if (Number(next.height) === 0) (view as CardNode).remeasure(Number(next.width))
    })
}

class CardNode extends A2UIComponent {
  readonly binding: Binding
  private width: number = 0
  private height: number = 0

  constructor(surface: string, id: string, type: string, ptr: bigint, instance: number) {
    super(surface, id, type, ptr, wrapBuilder<[CustomView]>(buildCard), instance)
    this.binding = new Binding(instance, surface, id, type)
  }

  measure(height: number, width: number): void {
    if (!width || !height || (this.width === width && this.height === height)) return
    this.width = width
    this.height = height
    this.reportContentHeight(height, width)
  }

  // 引擎重置高度时，仅同宽的容器能复用测量值。折叠换行后由正文上报新的宽高。
  remeasure(width: number): void {
    if (this.height && Math.abs(width - this.width) < 0.5) this.reportContentHeight(this.height, this.width)
  }

  protected onUpdateProperties(properties: A2UIComponentProps): void {
    if (this.binding.type === 'CampusContent') {
      this.binding.content = contentState(properties)
      return
    }
    if (this.binding.type === 'CampusField') {
      this.binding.field = controlState(properties)
      return
    }
  }
}

let registered: boolean = false

export function attachCards(instance: number, app: Campus | undefined,
  update: UpdateField): void {
  hosts.set(instance, { app, update })
  if (registered) return
  registered = true
  AGenUI.registerDeepParseProperty('Button', 'action')
  AGenUI.registerDeepParseProperty('CampusField', 'options')
  const components: string[] = ['CampusField', 'CampusContent']
  components.forEach((name: string) => {
    AGenUI.registerComponent(name, (surface: string, id: string, type: string, ptr: bigint, instance: number) =>
      new CardNode(surface, id, type, ptr, instance))
  })
}

export function detachCards(instance: number): void {
  hosts.delete(instance)
}
