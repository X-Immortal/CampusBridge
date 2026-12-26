import { BusinessError } from '@kit.BasicServicesKit'
import { fileIo, picker } from '@kit.CoreFileKit'
import { photoAccessHelper } from '@kit.MediaLibraryKit'
import { image } from '@kit.ImageKit'
import { Campus, issue, Page } from '../business/Campus'
import { maxFileSize, upload } from '../business/images'
import { UploadFile } from '../business/multipart'
import { IconButton, Ink, toast } from './Common'

export async function readUploads(uris: string[]): Promise<UploadFile[]> {
  const result: UploadFile[] = []
  for (const uri of uris) {
    try {
      const file = await fileIo.open(uri, fileIo.OpenMode.READ_ONLY)
      try {
        const size = (await fileIo.stat(file.fd)).size
        if (size > maxFileSize) throw new Error('单张图片不能超过 5 MB')
        const buffer = new ArrayBuffer(size)
        const length = await fileIo.read(file.fd, buffer)
        if (length !== size) throw new Error('无法完整读取图片，请重新选择')
        result.push(upload(buffer, result.length + 1))
      } finally {
        await fileIo.close(file)
      }
    } catch (error) {
      if (error instanceof Error && !(error as BusinessError).code) throw error as Error
      throw new Error('无法读取所选文件，请重新选择')
    }
  }
  return result
}

export async function choosePictures(documents: boolean, count: number): Promise<string[]> {
  let paths: string[]
  if (documents) {
    const options = new picker.DocumentSelectOptions()
    options.maxSelectNumber = count
    options.fileSuffixFilters = ['图片|.png,.jpg,.jpeg,.webp']
    paths = await new picker.DocumentViewPicker().select(options)
  } else {
    const options = new photoAccessHelper.PhotoSelectOptions()
    options.MIMEType = photoAccessHelper.PhotoViewMIMETypes.IMAGE_TYPE
    options.maxSelectNumber = count
    try {
      paths = (await new photoAccessHelper.PhotoViewPicker().select(options)).photoUris
    } catch (error) {
      throw new Error('选择图片失败，请重试')
    }
  }
  return paths
}

export async function addPictures(current: string[], limit: number, documents: boolean): Promise<string[]> {
  const paths = await choosePictures(documents, limit - current.length)
  if (!paths?.length) return current
  const fresh = paths.filter((uri: string) => !current.includes(uri))
  await readUploads(fresh)
  return current.concat(fresh).slice(0, limit)
}

@ComponentV2
export struct Attachments {
  @Require @Param app: Campus
  @Require @Param uris: string[]
  @Param limit: number = 9
  @Param readSaved: ((uri: string) => Promise<ArrayBuffer>) | undefined = undefined
  @Param label: string = '图片'
  @Event update: (uris: string[]) => void = () => {}
  @Local busy: boolean = false

  private async add(documents: boolean): Promise<void> {
    if (this.busy || this.uris.length >= this.limit) return
    this.busy = true
    try {
      const values = await addPictures(this.uris, this.limit, documents)
      if (values !== this.uris) this.update(values)
    } catch (error) {
      toast(this.getUIContext(), (error as Error).message || '选择图片失败')
    } finally {
      this.busy = false
    }
  }

  build() {
    Column({ space: 6 }) {
      Row({ space: 8 }) {
        Text(this.label + '（' + this.uris.length + '/' + this.limit + '）').fontColor(Ink.text).fontSize(15)
          .fontWeight(FontWeight.Medium).layoutWeight(1)
        if (this.uris.length < this.limit) {
          Button('相册').fontSize(14).fontColor(Ink.brand).backgroundColor(Ink.soft)
            .onClick(() => this.add(false))
          Button('文件').fontSize(14).fontColor(Ink.brand).backgroundColor(Ink.soft)
            .onClick(() => this.add(true))
        }
      }.width('100%').enabled(!this.busy)
      if (this.uris.length) {
        PhotoStrip({ app: this.app, uris: this.uris, readSaved: this.readSaved, update: this.update }).enabled(!this.busy)
      }
      Text('支持 JPG、PNG 和 WebP，单张不超过 5 MB').fontColor(Ink.muted).fontSize(12)
    }.alignItems(HorizontalAlign.Start).width('100%')
  }
}

@ComponentV2
export struct PhotoStrip {
  @Require @Param app: Campus
  @Require @Param uris: string[]
  @Param readSaved: ((uri: string) => Promise<ArrayBuffer>) | undefined = undefined
  @Event update: (uris: string[]) => void = () => {}

  private move(index: number): void {
    const next = this.uris.slice()
    const uri = next.splice(index, 1)[0]
    next.splice(index - 1, 0, uri)
    this.update(next)
  }

  build() {
    Scroll() {
      Row({ space: 10 }) {
        ForEach(this.uris, (uri: string, i: number) => {
          Column() {
            if (this.readSaved && uri.startsWith('/api/v1/')) {
              PrivatePhoto({ app: this.app, read: () => this.readSaved!(uri) })
            } else {
              Image(uri).width(94).height(94).objectFit(ImageFit.Cover).borderRadius(10)
                .backgroundColor(Ink.faint)
                .onClick(() => {
                  const local = this.uris.filter((path: string) => !path.startsWith('/api/v1/'))
                  this.app.open(Page.Images, { images: local, index: local.indexOf(uri) })
                })
            }
            Row() {
              if (i > 0 && uri.startsWith('/api/v1/') === this.uris[i - 1].startsWith('/api/v1/')) {
                IconButton({ icon: $r('sys.symbol.arrow_left'), label: '前移', diameter: 16, action: () => this.move(i) })
              }
              IconButton({ icon: $r('sys.symbol.trash'), label: '移除', tint: Ink.red, diameter: 16,
                action: () => this.update(this.uris.filter((other: string) => other !== uri)) })
            }
          }
        }, (uri: string, i: number) => i + ':' + uri)
      }
    }.width('100%').scrollable(ScrollDirection.Horizontal).align(Alignment.Start).scrollBar(BarState.Off)
  }
}

@ComponentV2
export struct PrivatePhoto {
  @Require @Param app: Campus
  @Require @Param read: () => Promise<ArrayBuffer>
  @Param wide: boolean = false
  @Event ready: () => void = () => {}
  @Local picture: image.PixelMap | undefined = undefined
  @Local error: string = ''
  private disposed: boolean = false

  aboutToAppear(): void {
    this.disposed = false
    this.load()
  }

  aboutToDisappear(): void {
    this.disposed = true
  }

  private async load(): Promise<void> {
    const owner = this.app.userId
    this.error = ''
    try {
      const bytes = await this.read()
      if (owner !== this.app.userId || this.disposed) return
      const picture = await decodePhoto(bytes, 512)
      if (owner === this.app.userId && !this.disposed) this.picture = picture
    } catch (error) {
      this.error = issue(error as Error)
    }
  }

  build() {
    Stack() {
      if (this.picture) {
        Image(this.picture).width('100%').height('100%').objectFit(this.wide ? ImageFit.Contain : ImageFit.Cover)
          .onComplete(() => this.ready())
          .onClick(() => this.app.open(Page.Images, { read: this.read }))
      } else if (this.error) {
        Text('重新加载').fontColor(Ink.brand).fontSize(13).onClick(() => this.load())
      } else {
        LoadingProgress().width(24).height(24).color(Ink.brand)
      }
    }.width(this.wide ? 172 : 94).height(this.wide ? 136 : 94).borderRadius(10).backgroundColor(Ink.faint).clip(true)
  }
}

export async function decodePhoto(bytes: ArrayBuffer, limit: number): Promise<image.PixelMap> {
  const source = image.createImageSource(bytes)
  try {
    const info = await source.getImageInfo()
    const ratio = Math.min(1, limit / Math.max(info.size.width, info.size.height))
    return await source.createPixelMap({ desiredSize: { width: Math.max(1, Math.round(info.size.width * ratio)),
      height: Math.max(1, Math.round(info.size.height * ratio)) } })
  } finally {
    await source.release()
  }
}
