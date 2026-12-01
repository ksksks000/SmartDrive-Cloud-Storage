import http from './http'

export function listUsers(keyword: string, page: number, size: number) {
  return http.get('/admin/users', { params: { keyword: keyword || undefined, page, size } })
}

export function updateUserStatus(id: number, status: number) {
  return http.put(`/admin/users/${id}/status`, { status })
}

export function listTenants(page: number, size: number) {
  return http.get('/admin/tenants', { params: { page, size } })
}

export function updateTenantQuota(id: number, capacityTotal: number) {
  return http.put(`/admin/tenants/${id}/quota`, { capacityTotal })
}
