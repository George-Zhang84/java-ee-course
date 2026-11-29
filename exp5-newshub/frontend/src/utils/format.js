export function formatDate (value, withTime = false) {
  if (!value) return '—'
  const date = new Date(String(value).replace('T', ' ').replace(/-/g, '/'))
  if (Number.isNaN(date.getTime())) return String(value).slice(0, 10)
  const pad = (n) => String(n).padStart(2, '0')
  const datePart = `${date.getFullYear()}.${pad(date.getMonth() + 1)}.${pad(date.getDate())}`
  if (!withTime) return datePart
  return `${datePart} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function fromNow (value) {
  if (!value) return ''
  const date = new Date(String(value).replace(/-/g, '/'))
  const diff = Date.now() - date.getTime()
  if (Number.isNaN(diff)) return ''
  const minutes = Math.floor(diff / 60000)
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes} 分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时前`
  const days = Math.floor(hours / 24)
  if (days < 30) return `${days} 天前`
  return formatDate(value)
}

export function formatNumber (value) {
  const number = Number(value || 0)
  if (number >= 10000) return `${(number / 10000).toFixed(1)} 万`
  return number.toLocaleString('zh-CN')
}

export function formatDuration (ms) {
  if (ms == null) return '—'
  if (ms < 1000) return `${ms} ms`
  if (ms < 60000) return `${(ms / 1000).toFixed(1)} s`
  const minutes = Math.floor(ms / 60000)
  const seconds = Math.round((ms % 60000) / 1000)
  return `${minutes} 分 ${seconds} 秒`
}

export function formatShort (value) {
  if (!value) return '—'
  const date = new Date(String(value).replace(/-/g, '/'))
  if (Number.isNaN(date.getTime())) return '—'
  const pad = (n) => String(n).padStart(2, '0')
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export const TASK_STATUS = {
  PENDING: { label: '排队中', type: 'info' },
  RUNNING: { label: '运行中', type: 'warning' },
  SUCCESS: { label: '成功', type: 'success' },
  PARTIAL: { label: '部分成功', type: 'warning' },
  FAILED: { label: '失败', type: 'danger' },
  CANCELED: { label: '已取消', type: '' },
  STOPPED: { label: '已中断', type: 'info' }
}

export const ITEM_STATUS = {
  PENDING: { label: '待抓取', type: 'info' },
  FETCHING: { label: '抓取中', type: 'warning' },
  PARSING: { label: '解析中', type: 'warning' },
  SUCCESS: { label: '成功', type: 'success' },
  SKIPPED: { label: '跳过', type: 'info' },
  FAILED: { label: '失败', type: 'danger' }
}
