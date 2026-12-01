import SparkMD5 from 'spark-md5'
import http from './http'

const CHUNK_SIZE = 5 * 1024 * 1024
const SMALL_THRESHOLD = 50 * 1024 * 1024
const CONCURRENCY = 3

export type UploadStatus = 'waiting' | 'uploading' | 'done' | 'error'

export interface UploadTask {
  key: string
  name: string
  size: number
  progress: number
  status: UploadStatus
  parentDirId: number
}

export function formatSize(size: number): string {
  if (size < 1024) return size + ' B'
  if (size < 1024 * 1024) return (size / 1024).toFixed(1) + ' KB'
  if (size < 1024 * 1024 * 1024) return (size / 1024 / 1024).toFixed(1) + ' MB'
  return (size / 1024 / 1024 / 1024).toFixed(2) + ' GB'
}

function fileMd5(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const spark = new SparkMD5.ArrayBuffer()
    const reader = new FileReader()
    const step = 2 * 1024 * 1024
    let offset = 0
    reader.onload = event => {
      spark.append((event.target as FileReader).result as ArrayBuffer)
      offset += step
      if (offset < file.size) {
        readNext()
      } else {
        resolve(spark.end())
      }
    }
    reader.onerror = () => reject(new Error('读取文件失败'))
    function readNext() {
      reader.readAsArrayBuffer(file.slice(offset, offset + step))
    }
    readNext()
  })
}

export async function uploadFile(
  file: File,
  parentDirId: number,
  onUpdate: (patch: Partial<UploadTask>) => void
) {
  const key = `${file.name}-${file.size}-${Date.now()}-${Math.random()}`
  onUpdate({ key, status: 'uploading', progress: 0 })
  try {
    const md5 = await fileMd5(file)
    const initRes: any = await http.post('/files/upload/init', {
      parentDirId,
      fileName: file.name,
      size: file.size,
      md5
    })
    if (initRes.data.instant) {
      onUpdate({ status: 'done', progress: 100 })
      return
    }
    if (file.size <= SMALL_THRESHOLD) {
      const form = new FormData()
      form.append('file', file)
      form.append('parentDirId', String(parentDirId))
      form.append('fileName', file.name)
      const res: any = await http.post('/files/upload/direct', form, {
        onUploadProgress: event => {
          if (event.total) {
            onUpdate({ progress: Math.round((event.loaded / event.total) * 100) })
          }
        }
      })
      onUpdate({ status: 'done', progress: 100 })
      return
    }

    const uploadId = initRes.data.uploadId
    const uploaded = new Set<number>(initRes.data.uploadedChunks || [])
    const total = Math.ceil(file.size / CHUNK_SIZE)
    let doneCount = uploaded.size
    onUpdate({ progress: Math.round((doneCount / total) * 100) })

    const queue: number[] = []
    for (let i = 0; i < total; i++) {
      if (!uploaded.has(i)) {
        queue.push(i)
      }
    }

    const worker = async () => {
      while (queue.length > 0) {
        const index = queue.shift() as number
        await uploadChunkWithRetry(file, uploadId, index)
        doneCount++
        onUpdate({ progress: Math.round((doneCount / total) * 100) })
      }
    }
    await Promise.all(Array.from({ length: CONCURRENCY }, worker))
    await http.post('/files/upload/merge', { uploadId })
    onUpdate({ status: 'done', progress: 100 })
  } catch (error) {
    onUpdate({ status: 'error' })
    throw error
  }
}

async function uploadChunkWithRetry(file: File, uploadId: string, index: number) {
  let lastError: unknown
  for (let attempt = 0; attempt < 3; attempt++) {
    try {
      const start = index * CHUNK_SIZE
      const blob = file.slice(start, Math.min(start + CHUNK_SIZE, file.size))
      const form = new FormData()
      form.append('chunk', blob)
      await http.post(`/files/upload/chunk?uploadId=${uploadId}&index=${index}`, form)
      return
    } catch (error) {
      lastError = error
      await new Promise(resolve => setTimeout(resolve, 1000))
    }
  }
  throw lastError
}
