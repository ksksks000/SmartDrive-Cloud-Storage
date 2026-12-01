import http from './http'

export function listShares() {
  return http.get('/shares')
}

export function createShare(fileId: number, expireDays: number, extractCode: string) {
  return http.post('/shares', {
    fileId,
    expireDays,
    extractCode: extractCode || undefined
  })
}

export function cancelShare(id: number) {
  return http.post(`/shares/${id}/cancel`)
}

export function deleteShare(id: number) {
  return http.delete(`/shares/${id}`)
}

export function clearRemovedShares() {
  return http.delete('/shares/removed')
}

export function getPublicShare(code: string) {
  return http.get(`/public/shares/${code}`)
}

export function publicDownloadUrl(code: string, extractCode: string) {
  const params = new URLSearchParams()
  if (extractCode) {
    params.set('extractCode', extractCode)
  }
  const query = params.toString()
  return `/api/public/shares/${code}/download${query ? `?${query}` : ''}`
}
