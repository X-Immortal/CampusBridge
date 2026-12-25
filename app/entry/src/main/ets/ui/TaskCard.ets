import { Ink } from './Common'
import { A2UIComponent, A2UIComponentProps, AGenUI, CustomView } from '@agenui/agenui'

@ObservedV2
class Task {
  @Trace id: number = 0
  @Trace title: string = ''
}

@ComponentV2
struct TaskCard {
  @Param task: Task = new Task()

  build() {
    Column({ space: 6 }) {
      Text('互助任务 · ' + this.task.id).fontSize(13).fontColor(Ink.brand)
      Text(this.task.title).fontSize(18).fontWeight(FontWeight.Medium)
    }
    .alignItems(HorizontalAlign.Start)
    .padding(16)
    .width('100%')
    .backgroundColor(Ink.soft)
    .borderRadius(12)
  }
}

@Builder
function buildTask(view: CustomView) {
  TaskCard({ task: (view as TaskNode).task })
    .constraintSize({ minHeight: 84 })
    .onAreaChange((_oldArea, area) => {
      const node = view as TaskNode
      node.reportContentHeight(Number(area.height), Number(area.width))
    })
}

class TaskNode extends A2UIComponent {
  readonly task: Task = new Task()

  constructor(surface: string, id: string, type: string, ptr: bigint, instance: number) {
    super(surface, id, type, ptr, wrapBuilder<[CustomView]>(buildTask), instance)
  }

  protected onUpdateProperties(properties: A2UIComponentProps): void {
    const title = properties['title']
    const taskId = properties['taskId']
    if (typeof title === 'string') this.task.title = title
    if (typeof taskId === 'number') this.task.id = taskId
  }
}

let registered: boolean = false

export function registerTaskCard(): void {
  if (registered) return
  registered = true
  AGenUI.registerComponent('TaskCard',
    (surface: string, id: string, type: string, ptr: bigint, instance: number) =>
      new TaskNode(surface, id, type, ptr, instance))
}
