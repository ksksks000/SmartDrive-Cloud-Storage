import http from './http'

export function login(data: { username: string; password: string }) {
  return http.post('/auth/login', data)
}

export function register(data: { username: string; email: string; password: string; nickname?: string }) {
  return http.post('/auth/register', data)
}

export function getMe() {
  return http.get('/user/me')
}

export function logout(refreshToken: string) {
  return http.post('/auth/logout', { refreshToken })
}

