import { UIAbility } from '@kit.AbilityKit'
import { window } from '@kit.ArkUI'

export default class EntryAbility extends UIAbility {
  onWindowStageCreate(stage: window.WindowStage): void {
    try {
      stage.loadContent('pages/Index').catch(() => console.error('加载对话页失败'))
    } catch (error) {
      console.error('初始化对话窗口失败')
    }
  }
}
