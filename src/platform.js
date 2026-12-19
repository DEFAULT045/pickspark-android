// 平台适配层：存储（Capacitor Preferences / localStorage）、剪贴板、HTTP（CapacitorHttp 绕过 CORS）
import { Capacitor, CapacitorHttp } from '@capacitor/core'
import { Clipboard } from '@capacitor/clipboard'
import { Preferences } from '@capacitor/preferences'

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
