import axios, { FormData } from '@ohos/axios'
import { asset } from '@kit.AssetStoreKit'
import { BusinessError } from '@kit.BasicServicesKit'
import { util } from '@kit.ArkTS'
import { RefreshStore, Services } from './session'
import { MultipartFactory } from './multipart'

class Assets implements RefreshStore {
  private query(): asset.AssetMap {
    const map: asset.AssetMap = new Map()
    map.set(asset.Tag.ALIAS, util.TextEncoder.create().encodeInto('campusbridge.refresh'))
    return map
  }

  async read(): Promise<string | undefined> {
    const query = this.query()
    query.set(asset.Tag.RETURN_TYPE, asset.ReturnType.ALL)
    try {
      const rows = await asset.query(query)
      const bytes = rows[0]?.get(asset.Tag.SECRET) as Uint8Array | undefined
      return bytes ? util.TextDecoder.create('utf-8').decodeToString(bytes) : undefined
    } catch (error) {
      if ((error as BusinessError).code === asset.ErrorCode.NOT_FOUND) return undefined
      throw error as Error
    }
  }

  async save(token: string): Promise<void> {
    const item = this.query()
    item.set(asset.Tag.SECRET, util.TextEncoder.create().encodeInto(token))
    item.set(asset.Tag.CONFLICT_RESOLUTION, asset.ConflictResolution.OVERWRITE)
    try {
      await asset.add(item)
    } catch (error) {
      throw new Error('保存刷新令牌失败，错误码 ' + (error as BusinessError).code)
    }
  }

  async clear(): Promise<void> {
    try {
      await asset.remove(this.query())
    } catch (error) {
      if ((error as BusinessError).code !== asset.ErrorCode.NOT_FOUND) throw error as Error
    }
  }
}

class Uploads implements MultipartFactory {
  create(): FormData {
    return new FormData()
  }

  encode(json: string): ArrayBuffer {
    return util.TextEncoder.create().encodeInto(json).buffer as ArrayBuffer
  }
}

let shared: Services | undefined

export function services(origin: string): Services {
  if (!shared) {
    shared = new Services(axios.create({ baseURL: origin, timeout: 15000 }),
      new Assets(), new Uploads(), () => util.generateRandomUUID())
  }
  return shared
}
