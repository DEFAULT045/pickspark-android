// 平台适配层：存储（Capacitor Preferences / localStorage）、剪贴板、HTTP（CapacitorHttp 绕过 CORS）
import { Capacitor, CapacitorHttp } from '@capacitor/core'
import { Clipboard } from '@capacitor/clipboard'
import { Preferences } from '@capacitor/preferences'
import { LocalNotifications } from '@capacitor/local-notifications'

const cache = new Map()
const isNative = Capacitor.isNativePlatform()

export async function initStorage(keys) {
  for (const k of keys) {
    let v = null
    try { v = localStorage.getItem(k) } catch (e) { /* ignore */ }
    if (isNative) {
      try {
        const r = await Preferences.get({ key: k })
        if (r && r.value != null) v = r.value
      } catch (e) { /* ignore */ }
    }
    if (v != null) cache.set(k, v)
  }
}

export function storeGet(key, fallback) {
  const v = cache.get(key)
  if (v == null) return fallback
  try { return JSON.parse(v) } catch (e) { return fallback }
}

export function storeSet(key, value) {
  const s = JSON.stringify(value)
  cache.set(key, s)
  try { localStorage.setItem(key, s) } catch (e) { /* ignore */ }
  if (isNative) Preferences.set({ key, value: s }).catch(() => {})
}

export async function copyText(text) {
  const s = String(text == null ? '' : text)
  if (isNative) {
    try { await Clipboard.write({ string: s }); return true } catch (e) { /* fall through */ }
  }
  try {
    if (navigator.clipboard && window.isSecureContext) {
      await navigator.clipboard.writeText(s)
      return true
    }
  } catch (e) { /* fall through */ }
  try {
    const ta = document.createElement('textarea')
    ta.value = s
    ta.setAttribute('readonly', '')
    ta.style.cssText = 'position:fixed;left:-9999px;top:0;opacity:0'
    document.body.appendChild(ta)
    ta.select()
    ta.setSelectionRange(0, s.length)
    const ok = document.execCommand('copy')
    ta.remove()
    return ok
  } catch (e) { return false }
}

export function normalizeChatUrl(url) {
  let u = String(url || '').trim().replace(/\/+$/, '')
  if (!u) u = 'https://api.deepseek.com'
  if (/\/chat\/completions$/.test(u)) return u
  if (/\/v1$/.test(u)) return u + '/chat/completions'
  return u + '/v1/chat/completions'
}

function errText(data, status) {
  if (data && typeof data === 'object') {
    const e = data.error
    if (e && typeof e === 'object') return e.message || e.msg || JSON.stringify(e).slice(0, 180)
    if (typeof e === 'string') return e
    if (data.message) return String(data.message)
  }
  if (typeof data === 'string' && data.trim()) return data.trim().slice(0, 180)
  return `HTTP ${status}`
}

export async function chatCompletion(cfg, messages, opts = {}) {
  const url = normalizeChatUrl(cfg && cfg.url)
  const key = String((cfg && cfg.key) || '').trim()
  if (!key) throw new Error('未配置 API Key')
  const body = {
    model: (cfg && cfg.model) || 'deepseek-chat',
    messages,
    temperature: opts.temperature == null ? 0.7 : opts.temperature,
    max_tokens: opts.maxTokens || 800,
    stream: false,
  }
  const headers = {
    'Content-Type': 'application/json',
    Authorization: 'Bearer ' + key,
  }
  const timeout = opts.timeout || 120000
  let status = 0, data = null
  if (isNative) {
    try {
      const res = await CapacitorHttp.request({
        url, method: 'POST', headers, data: body,
        connectTimeout: 20000, readTimeout: timeout,
      })
      status = res.status
      data = res.data
      if (typeof data === 'string') { try { data = JSON.parse(data) } catch (e) { /* keep string */ } }
    } catch (e) {
      throw new Error('网络请求失败：' + (e && e.message ? e.message : String(e)))
    }
  } else {
    const ctl = new AbortController()
    const timer = setTimeout(() => ctl.abort(), timeout)
    try {
      const res = await fetch(url, { method: 'POST', headers, body: JSON.stringify(body), signal: ctl.signal })
      status = res.status
      const txt = await res.text()
      try { data = JSON.parse(txt) } catch (e) { data = txt }
    } catch (e) {
      const msg = e && e.name === 'AbortError' ? '请求超时' : (e && e.message ? e.message : String(e))
      throw new Error('网络请求失败：' + msg)
    } finally {
      clearTimeout(timer)
    }
  }
  if (status >= 400 || status === 0 || (data && data.error)) {
    throw new Error(errText(data, status))
  }
  const content = data && data.choices && data.choices[0] && data.choices[0].message && data.choices[0].message.content
  if (!content) throw new Error('API 返回为空')
  return String(content).trim()
}

export function isNativePlatform() { return isNative }

/* ---------- 联网检测：启动 / 恢复时探测外网可达 ---------- */
const PROBE_URLS = [
  'https://www.baidu.com/favicon.ico',
  'https://api.github.com/zen',
]
async function probeOne(url, timeout) {
  if (isNative) {
    const res = await CapacitorHttp.get({ url, connectTimeout: Math.min(2500, timeout), readTimeout: timeout })
    if (!res || !(res.status > 0)) throw new Error('no response')
    return true
  }
  const ctl = new AbortController()
  const timer = setTimeout(() => ctl.abort(), timeout)
  try {
    await fetch(url, { mode: 'no-cors', cache: 'no-store', signal: ctl.signal })
    return true
  } finally {
    clearTimeout(timer)
  }
}
export async function checkOnline(timeout = 2500) {
  if (typeof navigator !== 'undefined' && navigator.onLine === false) return false
  const probes = PROBE_URLS.map(u => probeOne(u, timeout))
  try {
    if (typeof Promise.any === 'function') {
      await Promise.any(probes)
      return true
    }
    const rs = await Promise.all(probes.map(p => p.then(() => true).catch(() => false)))
    return rs.some(Boolean)
  } catch (e) { return false }
}

/* ---------- 通用 GET JSON（每日一图等公开接口） ---------- */
export async function httpGetJson(url, headers = {}, timeout = 25000) {
  if (isNative) {
    try {
      const res = await CapacitorHttp.get({ url, headers, connectTimeout: 12000, readTimeout: timeout })
      let data = res.data
      if (typeof data === 'string') { try { data = JSON.parse(data) } catch (e) { /* keep string */ } }
      if (res.status >= 400) throw new Error(errText(data, res.status))
      return data
    } catch (e) {
      const msg = e && e.message ? e.message : String(e)
      if (/^HTTP \d+/.test(msg)) throw new Error(msg)
      throw new Error('网络请求失败：' + msg)
    }
  }
  const ctl = new AbortController()
  const timer = setTimeout(() => ctl.abort(), timeout)
  try {
    const res = await fetch(url, { headers, signal: ctl.signal })
    const txt = await res.text()
    let data = txt
    try { data = JSON.parse(txt) } catch (e) { /* keep string */ }
    if (!res.ok) throw new Error(errText(data, res.status))
    return data
  } catch (e) {
    const msg = e && e.name === 'AbortError' ? '请求超时' : (e && e.message ? e.message : String(e))
    throw new Error('网络请求失败：' + msg)
  } finally {
    clearTimeout(timer)
  }
}

/* ---------- 图片下载为 dataURL（可离线缓存的每日一图） ---------- */
export async function fetchImageDataUrl(url, timeout = 25000) {
  const ctl = new AbortController()
  const timer = setTimeout(() => ctl.abort(), timeout)
  try {
    const res = await fetch(url, { signal: ctl.signal })
    if (!res.ok) throw new Error('HTTP ' + res.status)
    const blob = await res.blob()
    const dataUrl = await new Promise((resolve, reject) => {
      const fr = new FileReader()
      fr.onload = () => resolve(String(fr.result || ''))
      fr.onerror = () => reject(new Error('图片读取失败'))
      fr.readAsDataURL(blob)
    })
    if (!dataUrl.startsWith('data:image/')) throw new Error('不是图片')
    return dataUrl
  } finally {
    clearTimeout(timer)
  }
}

/* ---------- 原生下载图片为 dataURL（CapacitorHttp 绕过 CORS / Referer 校验） ---------- */
export async function fetchImageDataUrlNative(url, timeout = 20000) {
  if (!isNative) throw new Error('仅原生可用')
  const res = await CapacitorHttp.get({
    url, responseType: 'arraybuffer',
    connectTimeout: 12000, readTimeout: timeout,
  })
  if (res.status >= 400) throw new Error('HTTP ' + res.status)
  const data = res.data
  if (typeof data !== 'string' || !data) throw new Error('图片下载为空')
  if (data.startsWith('data:image/')) return data
  const headers = res.headers || {}
  let ct = ''
  for (const k of Object.keys(headers)) {
    if (k.toLowerCase() === 'content-type') { ct = String(headers[k] || ''); break }
  }
  if (/^image\//i.test(ct)) ct = ct.split(';')[0].trim()
  else ct = 'image/jpeg'
  const b64 = data.replace(/\s+/g, '')
  return `data:${ct};base64,${b64}`
}

/* ---------- 本地通知：每日一图提醒 ---------- */
const DAILY_NOTI_ID = 1201

export async function scheduleDailyNotification(hour, minute, { ask = false } = {}) {
  if (!isNative) return { native: false, ok: false }
  try {
    let perm = await LocalNotifications.checkPermissions()
    let granted = perm && perm.display === 'granted'
    if (!granted && ask) {
      perm = await LocalNotifications.requestPermissions()
      granted = perm && perm.display === 'granted'
    }
    if (!granted) return { native: true, ok: false, reason: 'denied' }
    await LocalNotifications.cancel({ notifications: [{ id: DAILY_NOTI_ID }] }).catch(() => {})
    const h = Math.max(0, Math.min(23, Number(hour) || 0))
    const m = Math.max(0, Math.min(59, Number(minute) || 0))
    await LocalNotifications.schedule({
      notifications: [{
        id: DAILY_NOTI_ID,
        title: '每日一图已就绪',
        body: '今天的随机图片与提示词已备好，点开查看。',
        schedule: { on: { hour: h, minute: m, second: 0 }, allowWhileIdle: true },
        extra: { kind: 'daily' },
        autoCancel: true,
      }],
    })
    return { native: true, ok: true, granted: true }
  } catch (e) {
    return { native: true, ok: false, reason: 'error', message: e && e.message ? e.message : String(e) }
  }
}

export async function cancelDailyNotification() {
  if (!isNative) return
  try { await LocalNotifications.cancel({ notifications: [{ id: DAILY_NOTI_ID }] }) } catch (e) { /* ignore */ }
}

export function onDailyNotificationTap(cb) {
  if (!isNative) return
  try {
    LocalNotifications.addListener('localNotificationActionPerformed', (ev) => {
      const extra = ev && ev.notification && ev.notification.extra
      if (extra && extra.kind === 'daily') cb()
    })
  } catch (e) { /* ignore */ }
}
