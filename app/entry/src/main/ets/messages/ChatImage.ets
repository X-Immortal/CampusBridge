import { unifiedDataChannel, uniformDataStruct, uniformTypeDescriptor } from '@kit.ArkData'
import { pasteboard } from '@kit.BasicServicesKit'
import { image } from '@kit.ImageKit'
import { upload } from '../business/images'
import { UploadFile } from '../business/multipart'
import { choosePictures, readUploads } from '../ui/Attachments'

const imageType = uniformTypeDescriptor.UniformDataType.IMAGE
const pixelsType = uniformTypeDescriptor.UniformDataType.OPENHARMONY_PIXEL_MAP
const fileType = uniformTypeDescriptor.UniformDataType.FILE_URI
export const pictureTypes: string[] = [imageType, pixelsType, fileType]
export const textTypes: string[] = [uniformTypeDescriptor.UniformDataType.PLAIN_TEXT]
export const inputTypes: string[] = textTypes.concat(pictureTypes)

async function encode(pixels: image.PixelMap): Promise<UploadFile> {
  const packer = image.createImagePacker()
  let bytes: ArrayBuffer
  try {
    bytes = await packer.packToData(pixels, { format: 'image/png', quality: 100 })
  } catch (error) {
    throw new Error('无法处理这张图片，请重新选择')
  } finally {
    await packer.release()
  }
  return upload(bytes, 1)
}

async function fromFile(uri: string): Promise<UploadFile> {
  if (!uri || !/^file:\/\/[^/]+\//.test(uri)) throw new Error('请选择本机图片')
  return (await readUploads([uri]))[0]
}

export async function pickPhoto(documents: boolean): Promise<UploadFile | undefined> {
  const uris = await choosePictures(documents, 1)
  return uris?.length ? (await readUploads(uris))[0] : undefined
}

export async function pastePhoto(): Promise<UploadFile> {
  let data: pasteboard.PasteData
  try {
    // 仅在 PasteButton 授予本次读取权限后调用。
    data = await pasteboard.getSystemPasteboard().getData()
  } catch (error) {
    throw new Error('未能粘贴图片，请重新复制或从相册选择')
  }
  const mime = data.getMimeTypes()
  if (mime.includes(pasteboard.MIMETYPE_PIXELMAP)) return encode(data.getPrimaryPixelMap())
  if (mime.includes(pasteboard.MIMETYPE_TEXT_URI)) return fromFile(data.getPrimaryUri())
  throw new Error('剪贴板里没有可用的图片')
}

export async function droppedPhoto(event: DragEvent): Promise<UploadFile | undefined> {
  let records: unifiedDataChannel.UnifiedRecord[]
  try {
    records = event.getData().getRecords()
  } catch (error) {
    throw new Error('请拖入本机图片')
  }
  if (records.length !== 1) throw new Error('一次只能发送一张图片')
  const record = records[0]
  const types = record.getTypes()
  if (types.length === 1 && textTypes.includes(types[0])) return undefined
  const type = types.includes(pixelsType) ? pixelsType : types.includes(fileType) ? fileType : record.getType()
  const value = record.getEntry(type) ?? record.getValue()
  if (type === pixelsType && value) {
    const map = (value as uniformDataStruct.PixelMap).pixelMap ?? (value as image.PixelMap)
    return encode(map)
  }
  if (typeof value === 'string' && (type === imageType || type === fileType)) return fromFile(value)
  if (type === fileType && value) return fromFile((value as uniformDataStruct.FileUri).oriUri)
  throw new Error('请拖入一张图片')
}
