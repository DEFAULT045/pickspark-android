// 标签预览图：Safebooru（全年龄插画站，标签体系与 SD 词库同源）按需搜索 + IndexedDB 本地缓存
import { httpGetJson, isNativePlatform, fetchImageDataUrlNative } from './platform.js'

const SEARCH_API = 'https://safebooru.org/index.php?page=dapi&s=post&q=index&json=1'
const DB_NAME = 'pw_preview'
const DB_VER = 1
const MAX_IMAGES = 120   // 最多缓存 120 张图（约 15MB 以内）
const MAX_TAGS = 300     // 最多缓存 300 个标签的候选列表

export function toTag(en) {
  return String(en || '').trim().toLowerCase().replace(/\s+/g, '_').replace(/^_+|_+$/g, '')
}

export function toPool(raw) {
  if (!Array.isArray(raw)) return []
  const out = []
  const seen = new Set()
  for (const p of raw) {
    if (!p || p.id == null) continue
    const id = String(p.id)
    if (seen.has(id)) continue
    const url = p.sample_url || p.preview_url || p.file_url
    if (!url || !/^https?:\/\//.test(url)) continue
    seen.add(id)
    out.push({
      id,
      url,
      preview: p.preview_url || url,
      w: Number(p.width) || 0,
      h: Number(p.height) || 0,
    })
  }
  return out
}

export async function searchTag(en, { limit = 24, timeout = 15000 } = {}) {
  const tag = toTag(en)
  if (!tag) return []
  const url = `${SEARCH_API}&tags=${encodeURIComponent(tag)}&limit=${limit}&pid=0`
  const raw = await httpGetJson(url, {}, timeout)
  return toPool(raw)
}

// 下载图片为 dataURL：原生走 CapacitorHttp（绕 CORS），浏览器走 fetch（无 CORS 时会失败）
export async function fetchImageData(url) {
  if (isNativePlatform()) return fetchImageDataUrlNative(url)
  const res = await fetch(url)
  if (!res.ok) throw new Error('HTTP ' + res.status)
  const blob = await res.blob()
  if (!/^image\//.test(blob.type)) throw new Error('不是图片')
  return await new Promise((resolve, reject) => {
    const fr = new FileReader()
    fr.onload = () => resolve(String(fr.result || ''))
    fr.onerror = () => reject(new Error('图片读取失败'))
    fr.readAsDataURL(blob)
  })
}

/* ---------- IndexedDB 缓存 ---------- */
let dbPromise = null

function openDb() {
  if (dbPromise) return dbPromise
  dbPromise = new Promise((resolve, reject) => {
    if (typeof indexedDB === 'undefined') { reject(new Error('不支持本地缓存')); return }
    let req
    try { req = indexedDB.open(DB_NAME, DB_VER) } catch (e) { reject(e); return }
    req.onupgradeneeded = () => {
      const db = req.result
      if (!db.objectStoreNames.contains('imgs')) {
        const s = db.createObjectStore('imgs', { keyPath: 'key' })
        s.createIndex('tag', 'tag', { unique: false })
        s.createIndex('ts', 'ts', { unique: false })
      }
      if (!db.objectStoreNames.contains('tags')) db.createObjectStore('tags', { keyPath: 'tag' })
    }
    req.onsuccess = () => resolve(req.result)
    req.onerror = () => reject(req.error || new Error('无法打开缓存'))
  })
  dbPromise.catch(() => { dbPromise = null })
  return dbPromise
}

const reqP = (r) => new Promise((res, rej) => { r.onsuccess = () => res(r.result); r.onerror = () => rej(r.error) })
const txDone = (tx) => new Promise((res) => {
  tx.oncomplete = () => res(true)
  tx.onerror = () => res(false)
  tx.onabort = () => res(false)
})

export async function cacheGetTag(tag) {
  try {
    const db = await openDb()
    const r = await reqP(db.transaction('tags', 'readonly').objectStore('tags').get(tag))
    if (!r || !Array.isArray(r.items) || !r.items.length) return null
    return { items: r.items, ts: Number(r.ts) || 0 }
  } catch (e) { return null }
}

export async function cachePutTag(tag, items) {
  try {
    const db = await openDb()
    const tx = db.transaction('tags', 'readwrite')
    const store = tx.objectStore('tags')
    store.put({ tag, items, ts: Date.now() })
    // 超量时剪掉最旧的标签候选（同一事务内串行发起请求，保持事务活跃）
    const cntReq = store.count()
    let pruned = false
    cntReq.onsuccess = () => {
      const extra = cntReq.result - MAX_TAGS
      if (extra <= 0 || pruned) return
      pruned = true
      const idx = store.index('ts')
      let n = 0
      const cur = idx.openCursor()
      cur.onsuccess = () => {
        const c = cur.result
        if (!c || n >= extra) return
        c.delete(); n += 1; c.continue()
      }
    }
    return await txDone(tx)
  } catch (e) { return false }
}

export async function cacheGetImage(tag, id) {
  try {
    const db = await openDb()
    const r = await reqP(db.transaction('imgs', 'readonly').objectStore('imgs').get(tag + '#' + id))
    return r && typeof r.data === 'string' && r.data.startsWith('data:image/') ? r.data : null
  } catch (e) { return null }
}

export async function cachePutImage(tag, id, data) {
  if (!data || typeof data !== 'string' || !data.startsWith('data:image/')) return false
  try {
    const db = await openDb()
    const tx = db.transaction('imgs', 'readwrite')
    const store = tx.objectStore('imgs')
    store.put({
      key: tag + '#' + id, tag, id, data,
      bytes: Math.round(data.length * 0.75), ts: Date.now(),
    })
    const cntReq = store.count()
    let pruned = false
    cntReq.onsuccess = () => {
      const extra = cntReq.result - MAX_IMAGES
      if (extra <= 0 || pruned) return
      pruned = true
      let n = 0
      const cur = store.index('ts').openCursor()
      cur.onsuccess = () => {
        const c = cur.result
        if (!c || n >= extra) return
        c.delete(); n += 1; c.continue()
      }
    }
    return await txDone(tx)
  } catch (e) { return false }
}

export async function cacheStats() {
  try {
    const db = await openDb()
    const tx = db.transaction(['imgs', 'tags'], 'readonly')
    const imgs = tx.objectStore('imgs')
    const [count, tagCount, rows] = await Promise.all([
      reqP(imgs.count()), reqP(tx.objectStore('tags').count()), reqP(imgs.getAll()),
    ])
    let bytes = 0
    for (const r of rows) bytes += Number(r.bytes) || Math.round((r.data ? r.data.length * 0.75 : 0))
    return { count, tags: tagCount, bytes }
  } catch (e) { return { count: 0, tags: 0, bytes: 0 } }
}

export async function cacheClear() {
  try {
    const db = await openDb()
    const tx = db.transaction(['imgs', 'tags'], 'readwrite')
    tx.objectStore('imgs').clear()
    tx.objectStore('tags').clear()
    return await txDone(tx)
  } catch (e) { return false }
}
