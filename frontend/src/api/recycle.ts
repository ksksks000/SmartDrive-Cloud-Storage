import http from './http'

export function listRecycle(keyword: string, page: number, size: number) {
  return http.get('/files/recycle', { params: { keyword: keyword || undefined, page, size } })
}

export function restoreRecycleItem(id: number) {
  return http.post(`/files/recycle/${id}/restore`)
}

export function purgeRecycleItem(id: number) {
  return http.delete(`/files/recycle/${id}`)
}

export function clearRecycle() {
  return http.delete('/files/recycle/clear')
}
