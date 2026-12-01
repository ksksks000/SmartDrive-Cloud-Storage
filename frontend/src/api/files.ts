import http from './http'

export function listFiles(parentId: number, page: number, size: number) {
  return http.get('/files', { params: { parentId, page, size } })
}

export function searchFiles(keyword: string, type: string, page: number, size: number) {
  return http.get('/files/search', { params: { keyword, type: type || undefined, page, size } })
}

export function getBreadcrumb(dirId: number) {
  return http.get('/files/breadcrumb', { params: { dirId } })
}

export function mkdir(parentId: number, name: string) {
  return http.post('/files/mkdir', { parentId, name })
}

export function rename(id: number, name: string) {
  return http.post('/files/rename', { id, name })
}

export function moveFile(id: number, targetParentId: number) {
  return http.post('/files/move', { id, targetParentId })
}

export function removeFile(id: number) {
  return http.delete(`/files/${id}`)
}
