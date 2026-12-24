import type { FormData } from '@ohos/axios'

export interface UploadFile {
  bytes: ArrayBuffer
  filename: string
  type: string
}

export interface MultipartFactory {
  create(): FormData
  encode(json: string): ArrayBuffer
}

interface Parts {
  file?: UploadFile
  files?: UploadFile[]
  data?: object
  context?: object
  note?: string
}

export function multipart(factory: MultipartFactory, parts: Parts): FormData {
  const form = factory.create()
  for (const name of ['data', 'context'] as const) {
    if (parts[name] !== undefined) {
      form.append(name, factory.encode(JSON.stringify(parts[name])), {
        filename: name + '.json', type: 'application/json'
      })
    }
  }
  if (parts.note !== undefined) form.append('note', parts.note)
  if (parts.file) appendFile(form, 'file', parts.file)
  for (const file of parts.files ?? []) appendFile(form, 'files', file)
  return form
}

function appendFile(form: FormData, key: string, file: UploadFile) {
  form.append(key, file.bytes, { filename: file.filename, type: file.type })
}
