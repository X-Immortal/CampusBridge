import { fileIo } from '@kit.CoreFileKit'
import { CanvasDrafts, LocalEdit } from './canvas'

export class LocalCanvases implements CanvasDrafts {
  private prefix: string

  constructor(directory: string, user: number, thread: string) {
    this.prefix = directory + '/assistant-' + user + '-' + encodeURIComponent(thread) + '.'
  }

  static clear(directory: string, user: number, thread?: string): void {
    const prefix = 'assistant-' + user + '-' + (thread ? encodeURIComponent(thread) + '.' : '')
    try {
      fileIo.listFileSync(directory).filter(name => name.startsWith(prefix)).forEach(name => {
        fileIo.unlinkSync(directory + '/' + name)
      })
    } catch (error) {
      console.warn('无法清理本机编辑记录')
    }
  }

  read(id: string): LocalEdit | undefined {
    const path = this.prefix + id
    if (!fileIo.accessSync(path)) return undefined
    return JSON.parse(fileIo.readTextSync(path)) as LocalEdit
  }

  write(id: string, value?: LocalEdit): void {
    const path = this.prefix + id
    if (!value) {
      if (fileIo.accessSync(path)) fileIo.unlinkSync(path)
      return
    }
    const temp = path + '.tmp'
    const file = fileIo.openSync(temp, fileIo.OpenMode.CREATE | fileIo.OpenMode.TRUNC | fileIo.OpenMode.WRITE_ONLY)
    try {
      fileIo.writeSync(file.fd, JSON.stringify(value))
    } finally {
      fileIo.closeSync(file)
    }
    fileIo.renameSync(temp, path)
  }
}
