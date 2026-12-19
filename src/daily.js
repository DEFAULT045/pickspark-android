/* ============================================================
   每日一图（Civitai 公开图片接口）
   - 按「常用模型」过滤：匹配 Civitai 的 baseModel / 生成资源名
   - 日期作种子的 PRNG 选图：同一天固定，刷新换下一张
   ============================================================ */
import { httpGetJson } from './platform.js'

export const DAILY_MODEL_RE = {
  moss: /\bmoss\b/i,
  wai: /illustrious|noob[\s_-]*ai|\bwai\b/i,
  pony: /\bpony\b/i,
  anima: /\banima(?:gine)?\b/i,
  krea: /\bkrea\b/i,
}

export const PERIOD_STEPS = ['Week', 'Month', 'AllTime']

export function todayKey(d = new Date()) {
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}

export function dateLabel(key) {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(key || ''))
  if (!m) return String(key || '')
  return `${Number(m[2])} 月 ${Number(m[3])} 日`
}

export function seedOf(str) {
  let h = 2166136261 >>> 0
  const s = String(str || '')
  for (let i = 0; i < s.length; i++) {
    h ^= s.charCodeAt(i)
    h = Math.imul(h, 16777619)
  }
  return h >>> 0
}

export function pickIndex(len, key) {
  if (!len || len < 1) return 0
  return seedOf(key) % len
}

export function buildImagesUrl({ period = 'Week', nsfw = 'None', cursor = '' } = {}) {
  const p = new URLSearchParams()
  p.set('limit', '100')
  p.set('withMeta', 'true')
  p.set('sort', 'Most Reactions')
  p.set('period', period)
  p.set('nsfw', nsfw)
  if (cursor) p.set('cursor', cursor)
  return 'https://civitai.com/api/v1/images?' + p.toString()
}

export function scaleUrl(url, width = 720) {
  const u = String(url || '')
  if (!u) return ''
  if (/\/original=true\//.test(u)) return u.replace('/original=true/', `/width=${width}/`)
  return u
}

export function isImageCandidate(it, models, allowSoft = false) {
  if (!it || it.type !== 'image') return false
  if (!it.meta || !String(it.meta.prompt || '').trim()) return false
  const level = String(it.nsfwLevel || (it.nsfw ? 'Mature' : 'None'))
  if (!allowSoft) { if (level !== 'None') return false }
  else if (!['None', 'Soft'].includes(level)) return false
  const meta = it.meta || {}
  const res = Array.isArray(meta.resources) ? meta.resources.map(r => (r && r.name) || '') : []
  const hay = [it.baseModel || '', meta.baseModel || '', ...res].join(' ')
  return (models || []).some(k => DAILY_MODEL_RE[k] && DAILY_MODEL_RE[k].test(hay))
}

export function simplifyItem(it) {
  const m = it.meta || {}
  const seedRaw = m.seed
  const seed = seedRaw === undefined || seedRaw === null || seedRaw === '' ? '' : String(seedRaw)
  const w = Number(it.width || m.width) || 0
  const h = Number(it.height || m.height) || 0
  return {
    id: it.id,
    imageUrl: scaleUrl(it.url, 720),
    pageUrl: `https://civitai.com/images/${it.id}`,
    prompt: String(m.prompt || '').trim(),
    negativePrompt: String(m.negativePrompt || '').trim(),
    steps: m.steps != null ? m.steps : '',
    cfg: m.cfgScale != null ? m.cfgScale : (m.cfg != null ? m.cfg : ''),
    seed,
    sampler: m.sampler || '',
    model: it.baseModel || m.baseModel || '',
    author: it.username || '',
    size: w && h ? `${w}×${h}` : '',
    likes: it.stats && it.stats.likeCount != null ? it.stats.likeCount : null,
    nsfwLevel: it.nsfwLevel || 'None',
  }
}

export function promptCopyText(item) {
  if (!item) return ''
  const parts = []
  if (item.prompt) parts.push(item.prompt)
  if (item.negativePrompt) parts.push('Negative prompt: ' + item.negativePrompt)
  const kv = []
  if (item.steps !== '' && item.steps != null) kv.push('Steps: ' + item.steps)
  if (item.cfg !== '' && item.cfg != null) kv.push('CFG scale: ' + item.cfg)
  if (item.seed !== '' && item.seed != null) kv.push('Seed: ' + item.seed)
  if (item.size) kv.push('Size: ' + item.size.replace('×', 'x'))
  if (item.sampler) kv.push('Sampler: ' + item.sampler)
  if (item.model) kv.push('Model: ' + item.model)
  if (kv.length) parts.push(kv.join(', '))
  return parts.join('\n')
}

/**
 * 依次从本周 → 本月 → 全站热门拉取，直到候选足够（最多 2 页/档）
 * @returns {Promise<{items:Array, period:string}>}
 */
export async function fetchDailyPool({ models, token = '', fetchJson = httpGetJson } = {}) {
  const allowSoft = !!token
  const nsfw = allowSoft ? 'Soft' : 'None'
  const headers = allowSoft ? { Authorization: 'Bearer ' + token } : {}
  const map = new Map()
  let lastPeriod = PERIOD_STEPS[0]
  for (const period of PERIOD_STEPS) {
    lastPeriod = period
    let cursor = ''
    for (let page = 0; page < 2; page++) {
      const data = await fetchJson(buildImagesUrl({ period, nsfw, cursor }), headers)
      const items = (data && Array.isArray(data.items)) ? data.items : []
      for (const it of items) {
        if (!it || map.has(it.id)) continue
        if (!isImageCandidate(it, models, allowSoft)) continue
        map.set(it.id, simplifyItem(it))
      }
      cursor = data && data.metadata ? data.metadata.nextCursor : ''
      if (!cursor || map.size >= 30) break
    }
    if (map.size >= 8) break
  }
  return { items: Array.from(map.values()), period: lastPeriod }
}

export function periodLabel(p) {
  return ({ Week: '本周热门', Month: '本月热门', Day: '今日热门', AllTime: '全站热门' })[p] || '本周热门'
}
