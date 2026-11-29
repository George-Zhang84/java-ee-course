import http from './http'

export const authApi = {
  login: (data) => http.post('/auth/login', data),
  register: (data) => http.post('/auth/register', data),
  logout: () => http.post('/auth/logout'),
  me: () => http.get('/auth/me')
}

export const newsApi = {
  page: (params) => http.get('/news', { params }),
  hot: (limit = 10) => http.get('/news/hot', { params: { limit } }),
  detail: (id) => http.get(`/news/${id}`),
  related: (id, categoryId, limit = 6) =>
    http.get(`/news/${id}/related`, { params: { categoryId, limit } })
}

export const categoryApi = {
  list: () => http.get('/categories')
}

export const favoriteApi = {
  page: (params) => http.get('/favorites', { params }),
  add: (newsId) => http.post(`/favorites/${newsId}`),
  remove: (newsId) => http.delete(`/favorites/${newsId}`)
}

export const statsApi = {
  crawl: () => http.get('/stats/crawl')
}

export const adminApi = {
  dashboard: () => http.get('/admin/dashboard'),
  metrics: () => http.get('/admin/metrics'),
  auditLogs: (params) => http.get('/admin/audit-logs', { params }),

  sources: (params) => http.get('/admin/sources', { params }),
  source: (id) => http.get(`/admin/sources/${id}`),
  createSource: (data) => http.post('/admin/sources', data),
  updateSource: (id, data) => http.put(`/admin/sources/${id}`, data),
  deleteSource: (id) => http.delete(`/admin/sources/${id}`),
  testSource: (id) => http.post(`/admin/sources/${id}/test`, {}, { timeout: 60000 }),
  testSourceConfig: (data) => http.post('/admin/sources/test', data, { timeout: 60000 }),

  tasks: (params) => http.get('/admin/tasks', { params }),
  startTask: (data) => http.post('/admin/tasks', data),
  task: (id) => http.get(`/admin/tasks/${id}`),
  cancelTask: (id) => http.post(`/admin/tasks/${id}/cancel`),
  resumeTask: (id) => http.post(`/admin/tasks/${id}/resume`),
  taskItems: (id, params) => http.get(`/admin/tasks/${id}/items`, { params }),
  taskLogs: (id, params) => http.get(`/admin/tasks/${id}/logs`, { params }),

  schedules: () => http.get('/admin/schedules'),
  updateSchedule: (sourceId, data) => http.put(`/admin/schedules/${sourceId}`, data),
  runSchedule: (sourceId) => http.post(`/admin/schedules/${sourceId}/run`),

  categories: () => http.get('/admin/categories'),
  createCategory: (data) => http.post('/admin/categories', data),
  updateCategory: (id, data) => http.put(`/admin/categories/${id}`, data),
  deleteCategory: (id) => http.delete(`/admin/categories/${id}`)
}
