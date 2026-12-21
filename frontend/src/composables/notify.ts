import { CircleAlert, CircleCheck, TriangleAlert } from '@lucide/vue'
import { ElMessage } from 'element-plus'

const icons = { success: CircleCheck, warning: TriangleAlert, error: CircleAlert }

export function notify(type: keyof typeof icons, message: string) {
  return ElMessage({ type, message, icon: icons[type], duration: type === 'success' ? 2000 : 4000 })
}
