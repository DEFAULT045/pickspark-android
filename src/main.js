import './styles.css'
import '@fontsource/archivo-black/400.css'
import '@fontsource/ibm-plex-mono/400.css'
import '@fontsource/ibm-plex-mono/500.css'
import '@fontsource/ibm-plex-mono/600.css'
import * as core from './core.js'
import { initStorage, storeGet, storeSet, copyText, chatCompletion } from './platform.js'

/* ============================================================
   常量 / 状态
   ============================================================ */
const K = {
  api: 'pw_api',
  settings: 'pw_settings',
  sel: 'pw_sel',
  custom: 'pw_custom',
  fav: 'pw_fav',
  hist: 'pw_hist',
  result: 'pw_result',
  draft: 'pw_draft',
  appear: 'pw_appear',
}
const DEFAULT_API = { url: 'https://api.deepseek.com', model: 'deepseek-chat', key: '' }
const DEFAULT_SETTINGS = { density: 'normal', neg: 'full', polish: 'tmpl', nsfwMode: false, showNsfw: false, favTop: false }
// 外观设置：背景图（压缩后 dataURL）、缩放、取景位置、模糊、压暗
const DEFAULT_APPEARANCE = { bg: '', scale: 1, x: 50, y: 50, blur: 6, dim: 50 }
const CATS = ['全部', '角色', '外形', '服装', '动作', '道具', '场景', '自定义']
const CAT_LABEL = { 自定义: '其他' }
const GAME = ['游戏', '原神', '崩坏3', '崩坏星穹铁道', '明日方舟', '蔚蓝档案', '少女前线',
  '鸣潮', '战双帕弥什', '绝区零', '公主连结', '赛马娘', '碧蓝航线', '阴阳师',
  '宝可梦', '女神异闻录5', '最终幻想7', '尼尔', '无期迷途', '重返未来1999',
  '未定事件簿', '恋与制作人', '偶像梦幻祭', 'Fate', 'Fate/stay night', '舰Colle', 'LoveLive',
  '偶像大师', '世界计划', 'BanG Dream', '胜利女神NIKKE', 'NIKKE']
const PAGE = 60

const S = {
  tab: 'library',
  lib: [], idx: [], info: new Map(), alias: new Map(),
  data: { tagsData: null, extra: null, charsApp: {}, styles: [] },
  seriesMap: { roles: {}, kinds: {}, aliases: {} },
  series: null,           // 当前进入的作品名（角色分类目录钻取）
  expandedKinds: new Set(),
  colorGroups: [], colorGroupByEn: new Map(), openGroups: new Set(),
  appear: { ...DEFAULT_APPEARANCE },
  chars: [], global: [],
  settings: { ...DEFAULT_SETTINGS },
  apiCfg: { ...DEFAULT_API },
  apiState: 'idle', // idle | ok | fail
  favs: [], favSet: new Set(),
  hist: [],
  customChars: [],
  result: null, resultFilter: 'all',
  draft: '', parseInfo: null, expandOut: null,
  cat: '全部', sub: '全部', q: '', shown: PAGE,
  scroll: {},
  sheetOnClose: null,
}

/* ============================================================
   基础工具
   ============================================================ */
const $ = (sel, root = document) => root.querySelector(sel)
const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel))
const esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]))
const norm = (s) => String(s || '').toLowerCase().replace(/[\s_\-()（）]/g, '')
const fmtInt = (n) => Number(n).toLocaleString('en-US')
const clampW = (v) => Math.max(0.1, Math.min(2, Math.round(Number(v) * 10) / 10))
const charKey = (zh, en) => {
  const s = String(en || '').trim().toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_+|_+$/g, '')
  return s || String(zh || '').trim()
}
function debounce(fn, ms) {
  let t = null
  return (...args) => { clearTimeout(t); t = setTimeout(() => fn(...args), ms) }
}
function timeNow(ts = Date.now()) {
  const d = new Date(ts)
  const p = (n) => String(n).padStart(2, '0')
  return `${p(d.getHours())}:${p(d.getMinutes())}`
}
function dateTime(ts = Date.now()) {
  const d = new Date(ts)
  const p = (n) => String(n).padStart(2, '0')
  return `${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
}

let toastTimer = null
function toast(msg, ms = 1800) {
  const t = $('#toast')
  if (!t) return
  t.textContent = msg
  t.classList.add('show')
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => t.classList.remove('show'), ms)
}
function showBusy(title, sub) {
  hideBusy()
  const d = document.createElement('div')
  d.className = 'busy-overlay'
  d.id = 'busyOverlay'
  d.innerHTML = `<div class="busy-card"><div class="spin"></div><b>${esc(title)}</b><span>${esc(sub || '')}</span></div>`
  document.body.appendChild(d)
}
function hideBusy() { const b = $('#busyOverlay'); if (b) b.remove() }

const ICONS = {
  search: '<circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/>',
  close: '<path d="M5 5l14 14M19 5L5 19"/>',
  copy: '<rect x="8" y="8" width="11" height="11" rx="2"/><path d="M5 15V5a2 2 0 0 1 2-2h10"/>',
  check: '<path d="M4 12.5l5 5L20 6.5"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  arrow: '<path d="M4 12h15M13 6l6 6-6 6"/>',
  edit: '<path d="M4 20l4-1 11-11-3-3L5 16l-1 4z"/><path d="M14.5 6.5l3 3"/>',
  trash: '<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/>',
  spark: '<path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8L12 3z"/><path d="M19 16l.8 2.2L22 19l-2.2.8L19 22l-.8-2.2L16 19l2.2-.8L19 16z"/>',
  eye: '<path d="M2 12s3.6-6.5 10-6.5S22 12 22 12s-3.6 6.5-10 6.5S2 12 2 12z"/><circle cx="12" cy="12" r="2.8"/>',
  eyeoff: '<path d="M3 3l18 18"/><path d="M10.6 6.1A10.8 10.8 0 0 1 12 6c6.4 0 10 6 10 6a17 17 0 0 1-3 3.7M6.5 7.2A17 17 0 0 0 2 12s3.6 6 10 6c1.5 0 2.8-.3 4-.8"/>',
  refresh: '<path d="M20 11a8 8 0 0 0-14.5-4M4 4v4h4M4 13a8 8 0 0 0 14.5 4M20 20v-4h-4"/>',
  image: '<rect x="3" y="4" width="18" height="16" rx="2"/><circle cx="8.5" cy="9.5" r="1.5"/><path d="M4 17l5-4 4 3 3-2 4 3"/>',
  alert: '<path d="M12 3l9.5 17h-19L12 3z"/><path d="M12 10v4M12 17.2v.2"/>',
  book: '<path d="M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2V5z"/><path d="M4 19a2 2 0 0 0 2 2h13"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 7.5v.2"/>',
  chev: '<path d="M9 5l7 7-7 7"/>',
  sliders: '<path d="M4 7h10M18 7h2M4 17h2M10 17h10"/><circle cx="16" cy="7" r="2.3"/><circle cx="8" cy="17" r="2.3"/>',
}
function ico(name, size = 18) {
  return `<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICONS[name] || ''}</svg>`
}

/* ============================================================
   启动与数据
   ============================================================ */
async function fetchJson(url) {
  const r = await fetch(url)
  if (!r.ok) throw new Error(`${url} 加载失败 (${r.status})`)
  return r.json()
}

async function boot() {
  try {
    await initStorage(Object.values(K))
    S.settings = { ...DEFAULT_SETTINGS, ...storeGet(K.settings, {}) }
    S.apiCfg = { ...DEFAULT_API, ...storeGet(K.api, {}) }
    S.favs = storeGet(K.fav, []) || []
    S.favSet = new Set(S.favs)
    S.hist = storeGet(K.hist, []) || []
    S.customChars = storeGet(K.custom, []) || []
    S.draft = storeGet(K.draft, '') || ''
    S.result = storeGet(K.result, null)
    const savedAp = storeGet(K.appear, {}) || {}
    S.appear = { ...DEFAULT_APPEARANCE, ...savedAp }
    S.appear.scale = Math.max(1, Math.min(2.6, Number(S.appear.scale) || 1))
    S.appear.x = Math.max(0, Math.min(100, Number(S.appear.x) || 0))
    S.appear.y = Math.max(0, Math.min(100, Number(S.appear.y) || 0))
    S.appear.blur = Math.max(0, Math.min(30, Number(S.appear.blur) || 0))
    S.appear.dim = Math.max(0, Math.min(85, Number(S.appear.dim) || 0))
    if (typeof S.appear.bg !== 'string') S.appear.bg = ''
    applyAppearance()
    loadBgNatural()
    const sel = storeGet(K.sel, { chars: [], global: [] }) || {}
    S.chars = Array.isArray(sel.chars) ? sel.chars : []
    S.global = Array.isArray(sel.global) ? sel.global : []
    S.chars.forEach(c => {
      c.tags = Array.isArray(c.tags) ? c.tags : []
      c.tags.forEach(t => { t.w = clampW(t.w || 1) })
    })
    S.global.forEach(t => { t.w = clampW(t.w || 1) })

    $('#bootNote').textContent = '正在装填词库…'
    const [tagsData, extra, charsApp, styles, seriesMap] = await Promise.all([
      fetchJson('./data/tags_cn.json'),
      fetchJson('./data/chars_extra.json'),
      fetchJson('./data/chars_app.json'),
      fetchJson('./data/styles.json'),
      fetchJson('./data/series_map.json').catch(() => ({ roles: {}, kinds: {}, aliases: {} })),
    ])
    S.data = { tagsData, extra, charsApp, styles }
    S.seriesMap = seriesMap || { roles: {}, kinds: {}, aliases: {} }
    rebuildLibrary()

    // 初次加载预计算 NSFW 词表
    core.nsfwWords(tagsData)

    $('#boot').remove()
    ;['#topbar', '#issuebar', '#view', '#tabbar'].forEach(sel => { $(sel).hidden = false })
    bindShell()
    updateShell()
    switchTab(S.tab, true)
  } catch (e) {
    console.error(e)
    const n = $('#bootNote')
    if (n) { n.textContent = '启动失败：' + (e.message || e); n.style.color = '#9E2613' }
  }
}

function rebuildLibrary() {
  S.lib = core.buildLibrary(S.data.tagsData, S.data.extra, S.data.charsApp, S.customChars)
  S.idx = core.getIdx()
  S.info = core.getInfo()
  // 作品归属（角色 → 作品）：内置角色查 series_map；自定义角色优先用其填写的「作品」字段
  const sm = S.seriesMap || { roles: {}, kinds: {}, aliases: {} }
  const sAliases = sm.aliases || {}
  for (const e of S.lib) {
    if (e.cat !== '角色') continue
    const mapped = sm.roles ? sm.roles[e.en] : ''
    const sub = String(e.sub || '').trim()
    if (e.custom) {
      if (sub && sub !== '图反推' && sub !== '自定义') e.series = sAliases[sub] || sub
      else if (sub === '自定义') e.series = '自定义'
      else e.series = mapped || '其他'
    } else if (mapped) e.series = mapped
    else if (sub && sub !== '图反推') e.series = sAliases[sub] || sub
    else e.series = '其他'
  }
  buildColorGroups()
  const alias = new Map()
  for (const e of S.lib) {
    const k = e.en || e.zh
    alias.set(k, (alias.get(k) || '') + '|' + norm(e.zh) + '|' + norm(e.sub))
  }
  S.alias = alias
  updateShell()
}

function updateShell() {
  const total = S.alias.size || S.lib.length
  const roles = S.lib.filter(e => e.cat === '角色').length
  const st = $('#statTags'), sr = $('#statRoles')
  if (st) st.textContent = `${fmtInt(total)} 词条`
  if (sr) sr.textContent = `${fmtInt(roles)} 角色`
  // api pill
  const dot = $('#apiDot'), txt = $('#apiPillText')
  if (dot && txt) {
    const has = !!(S.apiCfg.key && S.apiCfg.key.trim())
    dot.className = 'api-dot' + (has ? (S.apiState === 'fail' ? ' fail' : S.apiState === 'ok' ? ' ok' : '') : '')
    txt.textContent = has ? (S.apiState === 'fail' ? 'API 异常' : S.apiState === 'ok' ? 'API 已连接' : 'API 已配置') : 'API 未配置'
  }
  // tab badges
  const selCount = S.global.length + S.chars.reduce((n, c) => n + (c.tags ? c.tags.length : 0), 0)
  const bSel = $('#badgeSel'), bRes = $('#badgeRes')
  if (bSel) { bSel.hidden = !selCount; bSel.textContent = selCount > 99 ? '99+' : String(selCount) }
  if (bRes) bRes.hidden = !(S.result && S.tab !== 'results')
  // tab active
  $$('#tabbar .tab').forEach(b => {
    const on = b.dataset.tab === S.tab
    b.classList.toggle('active', on)
    b.setAttribute('aria-current', on ? 'page' : 'false')
  })
  const dock = $('#genDock')
  if (dock) {
    const show = S.tab === 'selected'
    dock.hidden = !show
    if (show) renderDock()
  }
  const view = $('#view')
  if (view) view.classList.toggle('tab-selected', S.tab === 'selected')
}

function bindShell() {
  $$('#tabbar .tab').forEach(btn => {
    btn.addEventListener('click', () => switchTab(btn.dataset.tab))
  })
  $('#btnSettings').addEventListener('click', openSettings)
  $('#apiPill').addEventListener('click', openApiSettings)
  $('#genDock').addEventListener('click', (e) => {
    const a = e.target.closest('[data-act]')
    if (a) handleAction(a.dataset.act, a, e)
  })
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') closeSheet()
    if ((e.key === 'Enter' || e.key === ' ') && e.target && e.target.matches && e.target.matches('.tag-row')) {
      e.preventDefault(); e.target.click()
    }
  })
  const view = $('#view')
  view.addEventListener('scroll', onViewScroll, { passive: true })
  // long-press / right-click on library rows -> detail sheet
  let lpTimer = null, lpFired = false
  view.addEventListener('pointerdown', (e) => {
    const row = e.target.closest && e.target.closest('.tag-row')
    if (!row || S.tab !== 'library') return
    lpFired = false
    clearTimeout(lpTimer)
    lpTimer = setTimeout(() => { lpFired = true; openTagDetail(row.dataset.en) }, 520)
  })
  const cancelLp = () => clearTimeout(lpTimer)
  view.addEventListener('pointerup', cancelLp)
  view.addEventListener('pointercancel', cancelLp)
  view.addEventListener('pointermove', cancelLp)
  view.addEventListener('contextmenu', (e) => {
    const row = e.target.closest && e.target.closest('.tag-row')
    if (!row || S.tab !== 'library') return
    e.preventDefault(); openTagDetail(row.dataset.en)
  })
  view.addEventListener('click', (e) => { if (lpFired) { lpFired = false; e.stopPropagation(); e.preventDefault() } }, true)
}

/* ============================================================
   导航
   ============================================================ */
function switchTab(tab, initial = false) {
  if (!S.scroll) S.scroll = {}
  if (!initial && S.tab) S.scroll[S.tab] = $('#view').scrollTop
  S.tab = tab
  updateShell()
  if (tab === 'library') renderLibrary()
  else if (tab === 'selected') renderSelected()
  else if (tab === 'results') renderResults()
  else if (tab === 'draft') renderDraft()
  const v = $('#view')
  const keep = initial ? 0 : (S.scroll[tab] || 0)
  requestAnimationFrame(() => { v.scrollTop = keep })
}

function renderCurrent() {
  if (S.tab === 'library') renderLibrary()
  else if (S.tab === 'selected') renderSelected()
  else if (S.tab === 'results') renderResults()
  else if (S.tab === 'draft') renderDraft()
  updateShell()
}

function onViewScroll() {
  if (S.tab !== 'library') return
  const v = $('#view')
  if (v.scrollTop + v.clientHeight >= v.scrollHeight - 140) loadMoreTags()
  // 记录滚动位置，供切换 restore
  if (S.tab) S.scroll[S.tab] = v.scrollTop
}

/* ============================================================
   词库
   ============================================================ */
/* ---------- 发色 / 瞳色：颜色组数据 ---------- */
const SWATCH = {
  // 发色 · 基础色
  black_hair: '#211C17', brown_hair: '#6B4A2F', blonde_hair: '#E3BE58', silver_hair: '#BFC3C9', white_hair: '#F4EFE2',
  red_hair: '#C1332B', blue_hair: '#3C63C7', pink_hair: '#E995AE', purple_hair: '#7C4BA0', green_hair: '#3F8F52',
  grey_hair: '#8E8D88', orange_hair: '#E08A2E', aqua_hair: '#3FB6B0',
  // 发色 · 特殊（渐变 / 挑染）
  'two-tone_hair': 'linear-gradient(135deg,#211C17 0 48%,#F4EFE2 48% 100%)',
  gradient_hair: 'linear-gradient(135deg,#E995AE,#8FB2E3)',
  streaked_hair: 'linear-gradient(120deg,#3C63C7 0 26%,#E3BE58 26% 52%,#E995AE 52% 74%,#211C17 74%)',
  colored_inner_hair: 'linear-gradient(180deg,#F4EFE2 0 46%,#E995AE 46%)',
  'split-color_hair': 'linear-gradient(90deg,#211C17 50%,#E3BE58 50%)',
  rainbow_hair: 'conic-gradient(from 210deg,#D23A20,#F2B63C,#3F8F52,#3C63C7,#7C4BA0,#E995AE,#D23A20)',
  gradient_pink_hair: 'linear-gradient(135deg,#E995AE,#F4C1CE)',
  gradient_blue_hair: 'linear-gradient(135deg,#3C63C7,#8FB2E3)',
  pink_highlights: 'linear-gradient(120deg,#E995AE 0 38%,#211C17 38%)',
  blue_highlights: 'linear-gradient(120deg,#3C63C7 0 38%,#211C17 38%)',
  inner_pink_highlights: 'linear-gradient(180deg,#6B4A2F 0 56%,#E995AE 56%)',
  inner_blue_highlights: 'linear-gradient(180deg,#6B4A2F 0 56%,#3C63C7 56%)',
  split_color_hair_deep: 'linear-gradient(90deg,#D23A20 50%,#2039B8 50%)',
  multicolored_hair: 'conic-gradient(from 40deg,#D23A20,#F2B63C,#3F8F52,#3C63C7,#7C4BA0,#D23A20)',
  // 发色 · 金 / 银 / 白 / 灰
  platinum_blonde_hair: '#F0E3B8', ash_blonde_hair: '#C9B98F', strawberry_blonde_hair: '#E8A884', honey_blonde_hair: '#E8C468',
  sandy_blonde_hair: '#D8B878', grey_blonde_hair: '#CFC39E', pale_blonde_hair: '#F3E3A6', flaxen_hair: '#DCC48A',
  silver_white_hair: '#E2E1DC', platinum_white_hair: '#EFE8D6', ash_white_hair: '#CBCAC2', pearl_white_hair: '#EFE9DC',
  smoky_grey_hair: '#6E6E6C',
  // 发色 · 蓝 / 青
  dark_blue_hair: '#24397A', light_blue_hair: '#8FB2E3', navy_blue_hair: '#1C2A55', blue_black_hair: '#141A2E',
  grey_blue_hair: '#7C8FA6', dusty_blue_hair: '#7F97AC', indigo_hair: '#3C3F8F', sapphire_hair: '#2956B3', ice_blue_hair: '#BCE0EE',
  lake_blue_hair: '#3E86B8', black_blue_hair: '#1A2338', teal_hair: '#2A9D8F', blue_green_hair: '#2E9C97', cyan_green_hair: '#37B5A8',
  dark_teal_hair: '#1F5A55',
  // 发色 · 绿
  mint_hair: '#9FD8B4', mint_green_hair: '#A7D8BD', lime_hair: '#B7E34A', lime_green_hair: '#B2DC6A', olive_hair: '#7A8A3A',
  olive_green_hair: '#7F9048', emerald_hair: '#1F8A5B', dark_green_hair: '#285C3D', apple_green_hair: '#8CC84B', light_green_hair: '#A8D8A0',
  // 发色 · 红 / 粉 / 橙 / 黄
  crimson_hair: '#A3182A', scarlet_hair: '#D2361F', wine_red_hair: '#722030', rose_red_hair: '#C2305A', dark_red_hair: '#8A1F1F',
  peach_red_hair: '#E0684F', purple_red_hair: '#9B2B4C', maroon_hair: '#6E2B2B', maroon_brown_hair: '#5B2A26', auburn_hair: '#7E3B22',
  rose_hair: '#E58CA2', peach_hair: '#F4B79A', peach_pink_hair: '#F1B3B5', sakura_pink_hair: '#F4C1CE', misty_pink_hair: '#E7B8C2',
  magenta_pink_hair: '#D2438C', rose_gold_hair: '#D89A86', coral_hair: '#F08A7A', apricot_hair: '#F0B183',
  lemon_yellow_hair: '#EBEA7E', pale_yellow_hair: '#F0E3A0', honey_hair: '#DDA94A',
  // 发色 · 棕
  light_brown_hair: '#B08968', dark_brown_hair: '#4A3223', chestnut_hair: '#6E3F2B', chestnut_brown_hair: '#6D4430',
  caramel_hair: '#B5763E', caramel_brown_hair: '#9A6235', chocolate_hair: '#5B3A28', chocolate_brown_hair: '#5C3B2A',
  honey_brown_hair: '#8A5A47', mocha_hair: '#7A5A45', milk_tea_hair: '#C3A382', milk_brown_hair: '#A98D6F', cool_brown_hair: '#6E5A4C',
  // 发色 · 紫
  lavender_hair: '#B9A3D9', violet_hair: '#6A4FB3', lilac_hair: '#C7B0E0', deep_purple_hair: '#4B2B6B', black_purple_hair: '#2B1E38',
  grey_purple_hair: '#8E8299', taro_purple_hair: '#A88FB8', light_purple_hair: '#C2A9DC', magenta_hair: '#C22B7A',
  // 瞳色
  black_eyes: '#211C17', brown_eyes: '#6B4A2F', blue_eyes: '#3C63C7', red_eyes: '#C1332B', green_eyes: '#3F8F52',
  yellow_eyes: '#E8C63C', purple_eyes: '#7C4BA0', pink_eyes: '#E995AE', orange_eyes: '#E08A2E', grey_eyes: '#8E8D88', aqua_eyes: '#3FB6B0',
}
const EYE_COLOR_RE = /^(aqua|black|blue|brown|green|grey|orange|pink|purple|red|yellow)_eyes$/
function swatchCss(e) { return SWATCH[e.en] || '#B9B1A0' }

function buildColorGroups() {
  const hair = [], eyes = []
  const seenH = new Set(), seenE = new Set()
  for (const e of S.lib) {
    if (e.cat !== '外形') continue
    const en = e.en || ''
    if (e.sub === '发色' && /(hair|highlights)/.test(en)) {
      if (seenH.has(en)) continue
      seenH.add(en); hair.push(e)
    } else if (e.sub === '眼睛' && EYE_COLOR_RE.test(en)) {
      if (seenE.has(en)) continue
      seenE.add(en); eyes.push(e)
    }
  }
  S.colorGroups = [
    { key: 'hair', name: '发色', sub: '发色', items: hair, icon: ['#211C17', '#E3BE58', '#E995AE', '#3C63C7'] },
    { key: 'eyes', name: '瞳色', sub: '眼睛', items: eyes, icon: ['#3C63C7', '#C1332B', '#3F8F52', '#E8C63C'] },
  ].filter(g => g.items.length)
  S.colorGroupByEn = new Map()
  for (const g of S.colorGroups) for (const it of g.items) S.colorGroupByEn.set(it.en, g)
}

function groupVisibleItems(g, q) {
  const nq = norm(q)
  const nameHit = !nq || norm(g.name).includes(nq) || norm('颜色').includes(nq)
  return nq && !nameHit ? g.items.filter(it => norm(it.zh).includes(nq) || norm(it.en).includes(nq)) : g.items
}

function colorGroupHtml(g) {
  const nq = norm(S.q)
  const items = groupVisibleItems(g, S.q)
  const open = S.openGroups.has(g.key) || !!nq
  const selected = g.items.filter(it => S.global.some(x => x.en === it.en))
  const chips = items.map(it => {
    const on = S.global.some(x => x.en === it.en)
    return `<button class="color-chip ${on ? 'on' : ''}" type="button" data-color-tag="${esc(it.en)}" aria-pressed="${on ? 'true' : 'false'}" title="${esc(it.zh)}">
      <span class="swatch" style="background:${swatchCss(it)}"><span class="cc-mark">${on ? '✓' : ''}</span></span>
      <span class="cc-name">${esc(it.zh)}</span>
    </button>`
  }).join('')
  return `<div class="color-group ${open ? 'open' : ''}" data-cg="${g.key}">
    <button class="cg-head" type="button" data-cg-toggle="${g.key}" aria-expanded="${open ? 'true' : 'false'}" aria-label="${esc(g.name)}，${g.items.length} 种颜色，点击展开选择">
      <span class="cg-ico" aria-hidden="true">${g.icon.map(c => `<i style="background:${c}"></i>`).join('')}</span>
      <span class="cg-main"><span class="cg-title">${esc(g.name)}</span><span class="cg-sub">${g.items.length} 种颜色${selected.length ? ' · 已选 ' + selected.length : ''} · 点开选择</span></span>
      <span class="cg-picked" aria-hidden="true">${selected.slice(0, 4).map(it => `<i style="background:${swatchCss(it)}"></i>`).join('')}</span>
      <span class="cg-chev" aria-hidden="true"><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9l6 6 6-6"/></svg></span>
    </button>
    <div class="cg-panel" ${open ? '' : 'inert'}><div class="cg-panel-in"><div class="cg-scroll"><div class="cg-grid">${chips || '<div class="cg-none">没有匹配的颜色</div>'}</div></div></div></div>
  </div>`
}

function toggleColorGroup(key) {
  const willOpen = !S.openGroups.has(key)
  if (willOpen) S.openGroups.add(key); else S.openGroups.delete(key)
  const box = $(`.color-group[data-cg="${key}"]`)
  if (!box) return
  box.classList.toggle('open', willOpen)
  const head = box.querySelector('[data-cg-toggle]')
  if (head) head.setAttribute('aria-expanded', String(willOpen))
  const panel = box.querySelector('.cg-panel')
  if (panel) { if (willOpen) panel.removeAttribute('inert'); else panel.setAttribute('inert', '') }
}

function toggleColorTag(en) {
  const t = S.lib.find(e => e.en === en)
  if (!t) return
  if (!S.settings.showNsfw && t.nsfw) { toast('这是 NSFW 标签，先打开「显示 NSFW」'); return }
  const i = S.global.findIndex(x => x.en === en)
  if (i >= 0) { S.global.splice(i, 1); toast('已取消选择：' + t.zh, 1200) }
  else { S.global.push({ zh: t.zh, en: t.en, w: 1 }); toast('已选择：' + t.zh, 1200) }
  saveSel(); updateShell(); updateColorRowState(en)
}

function updateColorRowState(en) {
  const g = S.colorGroupByEn.get(en)
  if (!g) return
  const on = S.global.some(x => x.en === en)
  $$('.color-chip').forEach(ch => {
    if (ch.dataset.colorTag !== en) return
    ch.classList.toggle('on', on)
    ch.setAttribute('aria-pressed', String(on))
    const mk = ch.querySelector('.cc-mark')
    if (mk) mk.textContent = on ? '✓' : ''
  })
  const box = $(`.color-group[data-cg="${g.key}"]`)
  if (!box) return
  const selected = g.items.filter(it => S.global.some(x => x.en === it.en))
  const sub = box.querySelector('.cg-sub')
  if (sub) sub.textContent = `${g.items.length} 种颜色${selected.length ? ' · 已选 ' + selected.length : ''} · 点开选择`
  const picked = box.querySelector('.cg-picked')
  if (picked) picked.innerHTML = selected.slice(0, 4).map(it => `<i style="background:${swatchCss(it)}"></i>`).join('')
}

/* ---------- 角色 → 作品目录 ---------- */
const SERIES_KINDS = [['game', '游戏'], ['anime', '动漫'], ['vtuber', '虚拟主播'], ['other', '原创与其他']]
const SERIES_OTHER = ['MOSS原创', '自定义', '原创', '其他']
function seriesKind(name) {
  const k = S.seriesMap && S.seriesMap.kinds ? S.seriesMap.kinds[name] : ''
  return k || (SERIES_OTHER.includes(name) ? 'other' : 'anime')
}
function matchSubSeries(kind, name) {
  switch (S.sub) {
    case '游戏': return kind === 'game'
    case '动漫': return kind === 'anime'
    case '虚拟主播': return kind === 'vtuber'
    case 'MOSS原创': return name === 'MOSS原创'
    case '自定义': return name === '自定义'
    default: return true
  }
}
function seriesStats() {
  const map = new Map()
  const seen = new Set()
  for (const e of S.lib) {
    if (e.cat !== '角色') continue
    const key = e.en || e.zh
    if (seen.has(key)) continue
    seen.add(key)
    if (!S.settings.showNsfw && e.nsfw) continue
    const s = e.series || '其他'
    let o = map.get(s)
    if (!o) { o = { name: s, count: 0, kind: seriesKind(s), peek: [] }; map.set(s, o) }
    o.count++
    if (o.peek.length < 3) o.peek.push(e.zh)
  }
  return Array.from(map.values()).sort((a, b) => b.count - a.count || a.name.localeCompare(b.name, 'zh'))
}
function seriesCardHtml(x) {
  return `<button class="series-card k-${x.kind}" type="button" data-series="${esc(x.name)}" aria-label="${esc(x.name)}，${x.count} 位角色">
    <span class="series-accent" aria-hidden="true"></span>
    <span class="series-name">${esc(x.name)}</span>
    <span class="series-meta"><b>${x.count}</b> 位角色</span>
    <span class="series-peek">${esc(x.peek.join(' · '))}</span>
  </button>`
}
function seriesDirHtml(stats) {
  const out = []
  for (const [k, label] of SERIES_KINDS) {
    const arr = stats.filter(x => x.kind === k)
    if (!arr.length) continue
    const roles = arr.reduce((n, x) => n + x.count, 0)
    const limit = S.expandedKinds.has(k) ? arr.length : 12
    const shown = arr.slice(0, limit)
    const rest = arr.length - shown.length
    out.push(`<section class="series-sec">
      <div class="series-sec-head"><span class="sec-dot ${k}"></span><h3>${label}</h3><span class="sec-meta">${arr.length} 部 · ${fmtInt(roles)} 位</span></div>
      <div class="series-grid">${shown.map(seriesCardHtml).join('')}</div>
      ${rest > 0 ? `<button class="btn sm ghost block series-more" data-series-more="${k}" type="button">展开其余 ${rest} 部作品</button>` : ''}
    </section>`)
  }
  return out.length ? `<div class="series-dir">${out.join('')}</div>` : `<div class="list-empty"><b>这个分类下没有作品</b>换个作品类型看看</div>`
}
function matchedRolesByQuery(q, seriesName = null) {
  const nq = norm(q)
  const out = []
  const seen = new Set()
  for (const e of S.lib) {
    if (e.cat !== '角色') continue
    const key = e.en || e.zh
    if (seen.has(key)) continue
    seen.add(key)
    if (!S.settings.showNsfw && e.nsfw) continue
    if (seriesName) {
      if (e.series !== seriesName) continue
    } else {
      const s = e.series || '其他'
      if (!matchSubSeries(seriesKind(s), s)) continue
    }
    if (nq) {
      const hay = norm(e.zh) + '|' + norm(e.en) + '|' + norm(e.series || '')
      if (!hay.includes(nq)) continue
    }
    out.push(e)
  }
  if (S.settings.favTop) out.sort((a, b) => (S.favSet.has(b.en || b.zh) ? 1 : 0) - (S.favSet.has(a.en || a.zh) ? 1 : 0))
  return out
}
function computeSeriesRoles() { return matchedRolesByQuery(S.q, S.series) }

function renderSeriesSearch(area) {
  const nq = norm(S.q)
  const stats = seriesStats().filter(x => matchSubSeries(x.kind, x.name) && norm(x.name).includes(nq))
  const roles = matchedRolesByQuery(S.q)
  const cnt = $('#libCount')
  if (cnt) cnt.innerHTML = `<b>${fmtInt(stats.length)}</b> 部作品 · <b>${fmtInt(roles.length)}</b> 位角色`
  if (!stats.length && !roles.length) {
    S.all = []; S.shown = 0
    area.innerHTML = `<div class="list-empty"><b>没有匹配的结果</b>换个关键词，或切换作品类型试试</div>`
    return
  }
  let html = ''
  if (stats.length) html += `<div class="dir-block-title"><span>作品</span><b>${stats.length}</b></div><div class="series-grid">${stats.map(seriesCardHtml).join('')}</div>`
  if (roles.length) html += `<div class="dir-block-title"><span>角色</span><b>${fmtInt(roles.length)}</b></div><div class="tag-list" id="tagList"></div><div class="load-more" id="loadMore" hidden><button class="btn sm" data-act="load-more" type="button">加载更多</button></div>`
  area.innerHTML = html
  S.all = roles
  if (roles.length) {
    const box = $('#tagList')
    box.innerHTML = roles.slice(0, PAGE).map(entryHtml).join('')
    S.shown = Math.min(PAGE, roles.length)
    const more = $('#loadMore')
    if (more) {
      more.hidden = S.shown >= roles.length
      const btn = more.querySelector('button')
      if (btn) btn.textContent = `加载更多 · 已显示 ${S.shown} / ${roles.length}`
    }
  } else { S.shown = 0 }
}

function renderRoleArea(area) {
  if (S.series) {
    const total = matchedRolesByQuery('', S.series).length
    const kind = seriesKind(S.series)
    const kLabel = (SERIES_KINDS.find(x => x[0] === kind) || ['', '其他'])[1]
    area.innerHTML = `
      <div class="series-crumb">
        <button class="crumb-back" data-series-back type="button">← 作品目录</button>
        <div class="crumb-main"><span class="crumb-kicker">SERIES · ${kLabel}</span><h3>${esc(S.series)}</h3></div>
        <span class="crumb-count"><b>${fmtInt(total)}</b>位</span>
      </div>
      <div class="tag-list" id="tagList"></div>
      <div class="load-more" id="loadMore" hidden><button class="btn sm" data-act="load-more" type="button">加载更多</button></div>`
    const cnt = $('#libCount')
    if (cnt) cnt.innerHTML = `<b>${fmtInt(total)}</b> 位角色 · ${esc(S.series)}`
    S.shown = PAGE
    renderTagList(true)
    return
  }
  if (S.q) { renderSeriesSearch(area); return }
  S.all = null; S.shown = 0
  const stats = seriesStats().filter(x => matchSubSeries(x.kind, x.name))
  const totalRoles = stats.reduce((n, x) => n + x.count, 0)
  const cnt = $('#libCount')
  if (cnt) cnt.innerHTML = `<b>${fmtInt(stats.length)}</b> 部作品 · ${fmtInt(totalRoles)} 位角色`
  area.innerHTML = seriesDirHtml(stats)
}

function renderListArea() {
  const area = $('#listArea')
  if (!area) return
  if (S.cat === '角色') { renderRoleArea(area); return }
  area.innerHTML = `<div class="tag-list" id="tagList"></div><div class="load-more" id="loadMore" hidden><button class="btn sm" data-act="load-more" type="button">加载更多</button></div>`
  renderTagList(true)
}

function enterSeries(name) {
  S.series = name; S.q = ''; S.shown = PAGE
  renderLibrary()
  const v = $('#view'); if (v) v.scrollTop = 0
}
function exitSeries() {
  S.series = null; S.q = ''; S.shown = PAGE
  renderLibrary()
  const v = $('#view'); if (v) v.scrollTop = 0
}

function computeList() {
  const q = norm(S.q)
  const seen = new Set()
  const out = []
  const wantGroup = (g) => {
    if (S.sub !== '全部' && S.sub !== g.sub) return false
    if (!q) return true
    if (norm(g.name).includes(q) || norm('颜色').includes(q)) return true
    return g.items.some(it => norm(it.zh).includes(q) || norm(it.en).includes(q))
  }
  // 颜色分组固定置顶（发色在前、瞳色在后），其余标签按原顺序排在后面
  if (S.cat === '全部' || S.cat === '外形') {
    for (const g of S.colorGroups) {
      if (wantGroup(g)) out.push({ __group: true, key: g.key, name: g.name, sub: g.sub, items: g.items, icon: g.icon })
    }
  }
  for (const e of S.lib) {
    const key = e.en || e.zh
    if (seen.has(key)) continue
    seen.add(key)
    if (!S.settings.showNsfw && e.nsfw) continue
    const cat = e.cat || ''
    if (S.cat !== '全部' && cat !== S.cat) continue
    if (S.colorGroupByEn.has(key)) continue
    if (S.sub !== '全部' && (e.sub || '全部') !== S.sub) continue
    if (q) {
      const hay = norm(e.zh).includes(q) || norm(e.en).includes(q) || norm(e.sub).includes(q) || (S.alias.get(key) || '').includes(q)
      if (!hay) continue
    }
    out.push(e)
  }
  if (S.settings.favTop) {
    const groups = out.filter(x => x.__group)
    const rest = out.filter(x => !x.__group).sort((a, b) => (S.favSet.has(b.en || b.zh) ? 1 : 0) - (S.favSet.has(a.en || a.zh) ? 1 : 0))
    return groups.concat(rest)
  }
  return out
}

function entryHtml(e) { return e && e.__group ? colorGroupHtml(e) : tagRowHtml(e) }

function catLabel(c) { return CAT_LABEL[c] || c || '其他' }

function catCounts() {
  const map = new Map()
  const seen = new Set()
  for (const e of S.lib) {
    const key = e.en || e.zh
    if (seen.has(key)) continue
    seen.add(key)
    if (!S.settings.showNsfw && e.nsfw) continue
    const c = e.cat || ''
    map.set(c, (map.get(c) || 0) + 1)
  }
  return map
}

function subsForCat(cat) {
  if (cat === '角色') {
    const arr = ['全部', '游戏', '动漫', '虚拟主播', 'MOSS原创']
    if (S.lib.some(e => e.cat === '角色' && e.series === '自定义')) arr.push('自定义')
    return arr
  }
  const m = new Map()
  const seen = new Set()
  for (const e of S.lib) {
    const key = e.en || e.zh
    if (seen.has(key)) continue
    seen.add(key)
    if (e.cat !== cat) continue
    if (!S.settings.showNsfw && e.nsfw) continue
    const s = e.sub || '全部'
    if (s === 'NSFW' && !S.settings.showNsfw) continue
    m.set(s, (m.get(s) || 0) + 1)
  }
  return ['全部', ...Array.from(m.entries()).sort((a, b) => b[1] - a[1]).slice(0, 12).map(x => x[0])]
}

function tagRowHtml(e) {
  const role = e.cat === '角色'
  const en = e.en || e.zh
  const selected = role ? S.chars.some(c => c.name === e.zh) : S.global.some(x => x.en === en)
  const fav = S.favSet.has(en)
  const cat = catLabel(e.cat)
  const appTxt = role && e.app ? [e.app.hair, e.app.eyes, e.app.outfit].filter(Boolean).join(' / ') : ''
  const subTxt = [e.en || '', e.sub && e.sub !== '全部' ? e.sub : ''].filter(Boolean).join(' · ')
  return `<div class="tag-row ${selected ? 'selected' : ''} ${role ? 'role-tag' : ''}" data-en="${esc(en)}" role="button" tabindex="0" aria-pressed="${selected}" aria-label="${esc(e.zh)}">
    <span class="tag-main">
      <span class="tag-line"><span class="tag-zh">${esc(e.zh)}</span><span class="cat-badge" data-cat="${esc(cat)}">${esc(cat)}</span></span>
      <span class="tag-en">${esc(subTxt)}</span>
      ${appTxt ? `<span class="tag-app">${esc(appTxt)}</span>` : ''}
    </span>
    <span class="tag-acts">
      <button class="fav-btn ${fav ? 'on' : ''}" type="button" data-fav="${esc(en)}" aria-label="${fav ? '取消收藏' : '收藏'}">${fav ? '★' : '☆'}</button>
      <span class="add-mark" aria-hidden="true">${selected ? '✓' : '＋'}</span>
    </span>
  </div>`
}

function renderLibrary() {
  const view = $('#view')
  const counts = catCounts()
  const subList = subsForCat(S.cat)
  if (S.sub !== '全部' && !subList.includes(S.sub)) S.sub = '全部'
  if (S.cat !== '角色') S.series = null
  const catHtml = CATS.map(c => {
    const n = c === '全部' ? Array.from(counts.values()).reduce((a, b) => a + b, 0) : (counts.get(c) || 0)
    if (!n && c !== '全部') return ''
    return `<button class="chip ${S.cat === c ? 'on' : ''}" data-cat="${esc(c)}" type="button">${esc(CAT_LABEL[c] || c)}<span class="chip-n">${fmtInt(n)}</span></button>`
  }).join('')
  const subHtml = subList.length > 1 ? subList.map(s =>
    `<button class="chip sub ${S.sub === s ? 'on' : ''}" data-sub="${esc(s)}" type="button">${esc(s)}</button>`).join('') : ''
  const ph = S.cat === '角色' ? '搜角色 / 作品名 / English' : '搜中文 / English / 分类名'
  view.innerHTML = `
    <div class="lib-head">
      <div class="search-wrap">
        <span class="s-ic">${ico('search', 19)}</span>
        <input id="searchInput" type="search" inputmode="search" enterkeyhint="search" autocomplete="off" autocapitalize="off" spellcheck="false"
          placeholder="${ph}" value="${esc(S.q)}" aria-label="搜索词库" />
        <button class="search-clear" id="searchClear" type="button" aria-label="清空搜索" ${S.q ? '' : 'hidden'}>${ico('close', 18)}</button>
      </div>
      <div class="scroll-x" id="catScroll">${catHtml}</div>
      ${subHtml ? `<div class="scroll-x" id="subScroll">${subHtml}${S.cat === '角色' ? '<button class="chip sub dashed" data-act="new-role" type="button">＋ 新角色</button>' : ''}</div>` : ''}
      <div class="lib-tools">
        <div class="lib-count" id="libCount">—</div>
        <div class="tool-btns">
          <button class="tool-btn ${S.settings.favTop ? 'on' : ''}" data-act="toggle-fav-filter" type="button" aria-pressed="${S.settings.favTop}">★ 收藏</button>
          <button class="tool-btn" data-act="open-styles" type="button">${ico('image', 13)} 画风</button>
          <button class="tool-btn ${S.settings.showNsfw ? 'nsfw-on' : ''}" data-act="toggle-nsfw-lib" type="button" aria-pressed="${S.settings.showNsfw}">${S.settings.showNsfw ? 'NSFW 开' : 'NSFW 隐'}</button>
        </div>
      </div>
    </div>
    <div id="listArea"></div>
  `
  S.shown = PAGE
  renderListArea()
  const inp = $('#searchInput')
  const onSearch = debounce(() => {
    S.q = inp.value.trim()
    S.shown = PAGE
    const sc = $('#searchClear'); if (sc) sc.hidden = !inp.value
    renderListArea()
  }, 140)
  inp.addEventListener('input', onSearch)
  const clr = $('#searchClear')
  if (clr) clr.addEventListener('click', () => {
    inp.value = ''; S.q = ''; S.shown = PAGE; clr.hidden = true; renderListArea(); inp.focus()
  })
  view.querySelectorAll('.chip[data-cat]').forEach(el => el.addEventListener('click', () => {
    S.cat = el.dataset.cat; S.sub = '全部'; S.q = ''; S.series = null; S.shown = PAGE
    view.scrollTop = 0
    renderLibrary()
  }))
  view.querySelectorAll('[data-sub]').forEach(el => el.addEventListener('click', () => {
    S.sub = el.dataset.sub; S.series = null; S.shown = PAGE
    renderLibrary()
  }))
}

function paintRows(list, reset, countHtml) {
  S.all = list
  const box = $('#tagList'), more = $('#loadMore'), cnt = $('#libCount')
  if (cnt && countHtml) cnt.innerHTML = countHtml
  if (!box) return
  if (!list.length) {
    box.innerHTML = `<div class="list-empty"><b>没有匹配的结果</b>换个关键词，或切换分类试试</div>`
    if (more) more.hidden = true
    S.shown = 0
    return
  }
  if (reset) {
    box.innerHTML = list.slice(0, PAGE).map(entryHtml).join('')
    S.shown = Math.min(PAGE, list.length)
  }
  if (more) {
    more.hidden = S.shown >= list.length
    const btn = more.querySelector('button')
    if (btn) btn.textContent = `加载更多 · 已显示 ${S.shown} / ${list.length}`
  }
}

function renderTagList(reset = false) {
  if (!$('#tagList')) return
  if (S.cat === '角色') {
    paintRows(computeSeriesRoles(), reset, '')
    return
  }
  const list = computeList()
  const n = list.reduce((sum, x) => sum + (x && x.__group ? groupVisibleItems(x, S.q).length : 1), 0)
  paintRows(list, reset, `<b>${fmtInt(n)}</b> 条结果 / 共 ${fmtInt(S.alias.size)}`)
}

function loadMoreTags() {
  if (!S.all || S.shown >= S.all.length) return
  const box = $('#tagList'); if (!box) return
  const start = S.shown
  const next = S.all.slice(start, start + PAGE)
  box.insertAdjacentHTML('beforeend', next.map(entryHtml).join(''))
  S.shown += next.length
  const more = $('#loadMore')
  if (more) {
    more.hidden = S.shown >= S.all.length
    const btn = more.querySelector('button')
    if (btn) btn.textContent = `加载更多 · 已显示 ${S.shown} / ${S.all.length}`
  }
}

function updateRowState(en) {
  const rows = $$('#view .tag-row')
  const row = rows.find(r => r.dataset.en === en)
  if (!row) return
  const e = S.lib.find(x => (x.en || x.zh) === en)
  if (!e) return
  const role = e.cat === '角色'
  const selected = role ? S.chars.some(c => c.name === e.zh) : S.global.some(x => x.en === en)
  row.classList.toggle('selected', selected)
  row.setAttribute('aria-pressed', String(selected))
  const mark = row.querySelector('.add-mark')
  if (mark) mark.textContent = selected ? '✓' : '＋'
  const fav = row.querySelector('.fav-btn')
  if (fav) {
    const on = S.favSet.has(en)
    fav.classList.toggle('on', on)
    fav.textContent = on ? '★' : '☆'
    fav.setAttribute('aria-label', on ? '取消收藏' : '收藏')
  }
}

function toggleTag(en) {
  const t = S.lib.find(e => (e.en || e.zh) === en)
  if (!t) return
  if (t.cat === '角色') {
    if (S.chars.some(c => c.name === t.zh)) { toast('已在角色框里：' + t.zh); return }
    S.chars.push({ name: t.zh, en: t.en, app: t.app ? { ...t.app } : null, desc: '', tags: [] })
    saveSel(); updateShell(); updateRowState(en)
    toast('已建立角色框：' + t.zh)
    return
  }
  if (!S.settings.showNsfw && t.nsfw) { toast('这是 NSFW 标签，先打开「显示 NSFW」'); return }
  const i = S.global.findIndex(x => x.en === en)
  if (i >= 0) S.global.splice(i, 1)
  else S.global.push({ zh: t.zh, en: t.en, w: 1 })
  saveSel(); updateShell(); updateRowState(en)
}

function toggleFav(en) {
  if (S.favSet.has(en)) S.favSet.delete(en)
  else S.favSet.add(en)
  S.favs = Array.from(S.favSet)
  storeSet(K.fav, S.favs)
  updateRowState(en)
  if (S.settings.favTop) renderTagList(true)
  toast(S.favSet.has(en) ? '已收藏' : '已取消收藏', 1100)
}

/* 词库行 / 收藏 / 加载更多：统一事件委托 */
$('#view').addEventListener('click', (e) => {
  const t = e.target
  const sMore = t.closest('[data-series-more]')
  if (sMore) { S.expandedKinds.add(sMore.dataset.seriesMore); renderListArea(); return }
  const sCard = t.closest('[data-series]')
  if (sCard) { enterSeries(sCard.dataset.series); return }
  const sBack = t.closest('[data-series-back]')
  if (sBack) { exitSeries(); return }
  const cg = t.closest('[data-cg-toggle]')
  if (cg) { toggleColorGroup(cg.dataset.cgToggle); return }
  const ct = t.closest('[data-color-tag]')
  if (ct) { toggleColorTag(ct.dataset.colorTag); return }
  const fav = t.closest('[data-fav]')
  if (fav && S.tab === 'library') { e.stopPropagation(); toggleFav(fav.dataset.fav); return }
  const row = t.closest('.tag-row')
  if (row && S.tab === 'library') { toggleTag(row.dataset.en); return }
  const act = t.closest('[data-act]')
  if (act) { handleAction(act.dataset.act, act, e); return }
  const tabGo = t.closest('[data-go]')
  if (tabGo) { switchTab(tabGo.dataset.go); return }
})

/* 详情浮层（长按 / 右键） */
function openTagDetail(en) {
  const e = S.lib.find(x => (x.en || x.zh) === en)
  if (!e) return
  const role = e.cat === '角色'
  const selected = role ? S.chars.some(c => c.name === e.zh) : S.global.some(x => x.en === en)
  const fav = S.favSet.has(en)
  const app = e.app ? [['发', e.app.hair], ['瞳', e.app.eyes], ['服', e.app.outfit], ['体', e.app.body], ['胸', e.app.chest]]
    .filter(x => x[1]).map(x => `<span class="app-chip"><b>${x[0]}</b><span>${esc(x[1])}</span></span>`).join('') : ''
  openSheet({
    title: e.zh,
    kicker: role ? 'CHARACTER' : 'TAG DETAIL',
    html: `
      <div class="tag-line"><span class="cat-badge" data-cat="${esc(catLabel(e.cat))}">${esc(catLabel(e.cat))}</span>
        ${e.sub ? `<span class="tag-en">${esc(e.sub)}</span>` : ''}${e.nsfw ? '<span class="cat-badge" data-cat="角色">18+</span>' : ''}</div>
      <div style="margin-top:6px;font-family:var(--font-mono);font-size:12px;word-break:break-all;color:var(--ink-soft)">${esc(e.en || '')}</div>
      ${app ? `<div class="char-apps" style="margin-top:12px">${app}</div>` : ''}
      <div class="btn-row" style="margin-top:14px">
        <button class="btn primary" data-detail-tag="toggle" type="button">${selected ? (role ? '已在角色框' : '移出已选') : (role ? '加入角色框' : '加入已选')}</button>
        <button class="btn" data-detail-tag="fav" type="button">${fav ? '取消收藏' : '收藏'}</button>
      </div>
      <div class="btn-row">
        <button class="btn ghost" data-detail-tag="copy-zh" type="button">复制中文</button>
        <button class="btn ghost" data-detail-tag="copy-en" type="button">复制英文</button>
      </div>
      ${role ? `<div class="btn-row"><button class="btn ink" data-detail-tag="edit" type="button">${ico('edit', 15)} 编辑外观</button></div>` : ''}
    `,
    onOpen(body) {
      $$('[data-detail-tag]', body).forEach(btn => btn.addEventListener('click', async () => {
        const mode = btn.dataset.detailTag
        if (mode === 'toggle') {
          if (role) {
            if (!S.chars.some(c => c.name === e.zh)) {
              S.chars.push({ name: e.zh, en: e.en, app: e.app ? { ...e.app } : null, desc: '', tags: [] })
              saveSel(); updateShell(); updateRowState(en); refreshVisibleRow(en); toast('已建立角色框：' + e.zh)
            } else toast('已在角色框里')
          } else { toggleTag(en); refreshVisibleRow(en) }
          closeSheet()
        } else if (mode === 'fav') { toggleFav(en); refreshVisibleRow(en); closeSheet() }
        else if (mode === 'copy-zh') { const ok = await copyText(e.zh); toast(ok ? '已复制：' + e.zh : '复制失败') }
        else if (mode === 'copy-en') { const ok = await copyText(e.en || ''); toast(ok ? '已复制：' + (e.en || '') : '复制失败') }
        else if (mode === 'edit') { closeSheet(); setTimeout(() => openRoleSheet({ entry: e }), 60) }
      }))
    },
  })
}
function refreshVisibleRow(en) { if (S.tab === 'library') updateRowState(en) }

/* ============================================================
   已选
   ============================================================ */
function saveSel() {
  storeSet(K.sel, { chars: S.chars, global: S.global })
}

function detectConflicts() {
  const PAIR = [
    [['裸体', '全裸', '裸体围裙'], ['校服', '连衣裙', '衬衫', '制服', '女仆', '和服', '泳装', '比基尼']],
    [['室内', '卧室', '教室', '客厅'], ['室外', '街道', '公园', '海滩']],
    [['一个人', '1girl'], ['两个', '2girls', '多人']],
    [['笑'], ['哭']],
  ]
  const all = S.global.map(t => t.zh).concat(...S.chars.map(c => (c.tags || []).map(t => t.zh)))
  const out = []
  for (const [A, B] of PAIR) {
    const a = all.find(z => A.some(k => z.includes(k)))
    const b = all.find(z => B.some(k => z.includes(k)) && z !== a)
    if (a && b) out.push(`${a} × ${b}`)
  }
  if (S.chars.length >= 2) {
    const seen = new Set()
    S.chars.forEach(c => { if (c.name) { if (seen.has(c.name)) out.push('重复角色：' + c.name); seen.add(c.name) } })
  }
  return out
}

const APP_FIELDS = [['hair', '发'], ['eyes', '瞳'], ['outfit', '服'], ['body', '体'], ['chest', '胸']]

function renderSelected() {
  const view = $('#view')
  const count = S.global.length + S.chars.reduce((n, c) => n + c.tags.length, 0)
  const conflicts = detectConflicts()
  if (!count && !S.chars.length) {
    view.innerHTML = `
      <div class="view-kicker">02 / COMPOSE</div>
      <div class="empty-state">
        <div class="empty-stamp">选</div>
        <h2>还没选任何东西</h2>
        <p>去词库挑标签或角色，也可以新建一个自定义角色；选好后回到这里生成提示词。</p>
        <button class="btn primary" data-go="library" type="button">去词库挑标签 ${ico('arrow', 16)}</button>
        <div class="btn-row" style="max-width:240px;margin:12px auto 0">
          <button class="btn ghost sm" data-act="new-role" type="button">＋ 新建自定义角色</button>
        </div>
      </div>`
    return
  }
  const charsHtml = S.chars.map((c, i) => {
    const libEntry = S.lib.find(e => e.cat === '角色' && (e.zh === c.name || (c.en && e.en === c.en)))
    const sub = libEntry ? (libEntry.sub || '') : ''
    const app = c.app || null
    const appHtml = app && Object.values(app).some(v => v)
      ? APP_FIELDS.filter(([k]) => app[k]).map(([k, lb]) => `<span class="app-chip"><b>${lb}</b><span>${esc(app[k])}</span></span>`).join('')
      : `<span class="app-none">未设置外观，可点「编辑外观」补全</span>`
    const tagsHtml = (c.tags || []).map((t, j) =>
      `<button class="ctag" data-ctag="${i},${j}" type="button" aria-label="${esc(t.zh)} 权重 ${Number(t.w).toFixed(1)}">${esc(t.zh)}<span class="w">${Number(t.w).toFixed(1)}</span></button>`).join('')
    return `<article class="char-card" data-char="${i}">
      <header class="char-head">
        <span class="char-no">${String(i + 1).padStart(2, '0')}</span>
        <div class="char-title">
          <h3>${esc(c.name)}</h3>
          <p>${esc([c.en || '', sub].filter(Boolean).join(' · ') || '自定义角色')}</p>
        </div>
        <button class="btn xs" data-edit-char="${i}" type="button">${ico('edit', 12)} 外观</button>
        <button class="icon-x" data-del-char="${i}" type="button" aria-label="移除角色 ${esc(c.name)}">×</button>
      </header>
      <div class="char-apps">${appHtml}</div>
      <textarea class="char-desc" data-char-desc="${i}" rows="2" placeholder="补充动作、表情、场景…（写进 MOSS 与角色描述）">${esc(c.desc || '')}</textarea>
      <div class="char-tags">
        ${tagsHtml}
        <button class="add-chip" data-pick-char="${i}" type="button">＋ 专属标签</button>
      </div>
    </article>`
  }).join('')

  const globalHtml = S.global.length
    ? S.global.map((t, j) => `<div class="gchip" role="button" tabindex="0" data-gtag="${j}" aria-label="${esc(t.zh)} 权重 ${Number(t.w).toFixed(1)}">
        <span>${esc(t.zh)}</span><span class="gw ${Math.abs(t.w - 1) < .01 ? 'one' : ''}">${Math.abs(t.w - 1) < .01 ? '★' : Number(t.w).toFixed(1)}</span>
        <span class="rmx" data-gdel="${j}" role="button" aria-label="移除 ${esc(t.zh)}">×</span>
      </div>`).join('')
    : ''

  view.innerHTML = `
    <div class="view-kicker">02 / COMPOSE</div>
    <div class="sel-summary">
      <div class="sel-count-wrap"><span class="sel-big">${count}</span><span class="sel-count-label">已选<br>条目</span></div>
      <div class="sel-title-group">
        <h2 class="view-title">待生成</h2>
      </div>
      <span class="sel-status ${conflicts.length ? 'warn' : 'ok'}">${conflicts.length ? '冲突 ' + conflicts.length : '无冲突'}</span>
    </div>
    <div class="sel-actions">
      <span class="tag-en">${S.global.length} 全局标签 · ${S.chars.length} 角色框</span>
      <button class="link-btn danger" data-act="clear-all-sel" type="button">清空全部</button>
    </div>
    ${conflicts.length ? `<div class="conflict-box">${ico('alert', 16)}<div>检测到可能冲突：${esc(conflicts.join('；'))}</div></div>` : ''}
    ${charsHtml}
    ${S.chars.length ? `<button class="add-chip" data-pick-role="1" type="button" style="width:100%;height:42px;justify-content:center;margin-top:12px">＋ 添加角色框</button>` : ''}
    <section class="glob-block">
      <div class="block-head">
        <h3>全局标签</h3><span class="cnt">${S.global.length}</span><span class="spacer"></span>
        ${S.global.length ? '<button class="link-btn danger" data-act="clear-global" type="button">清空</button>' : ''}
      </div>
      ${S.global.length ? `<div class="chip-wrap">${globalHtml}</div>` : `<div class="add-box" style="margin-top:10px"><b>全局标签还是空的</b>点词库里的标签就会出现在这里，也可以给角色单独加标签</div>`}
      <div class="btn-row" style="margin-top:12px">
        <button class="btn ghost sm" data-go="library" type="button">${ico('plus', 14)} 去词库加标签</button>
        ${!S.chars.length ? '<button class="btn ghost sm" data-act="new-role" type="button">新建自定义角色</button>' : ''}
      </div>
    </section>
  `
  // desc textarea autosize + save
  view.querySelectorAll('[data-char-desc]').forEach(ta => {
    const grow = () => { ta.style.height = 'auto'; ta.style.height = Math.min(160, ta.scrollHeight + 2) + 'px' }
    grow()
    ta.addEventListener('input', () => {
      const i = +ta.dataset.charDesc
      if (S.chars[i]) S.chars[i].desc = ta.value
      grow()
      saveSelDebounced()
    })
  })
  view.querySelectorAll('[data-edit-char],[data-del-char],[data-pick-char],[data-pick-role],[data-gtag],[data-ctag]').forEach(el => {
    el.addEventListener('click', (e) => {
      if (el.dataset.editChar != null) { openRoleSheet({ charName: S.chars[+el.dataset.editChar].name, fromChar: +el.dataset.editChar }); return }
      if (el.dataset.delChar != null) {
        if (e.target.closest('.icon-x') === null && !e.target.closest('[data-del-char]')) return
        const i = +el.dataset.delChar; const nm = S.chars[i] && S.chars[i].name
        S.chars.splice(i, 1); saveSel(); updateShell(); renderSelected(); toast('已移除角色：' + (nm || ''))
        return
      }
      if (el.dataset.pickChar != null) { openPickerSheet({ charIdx: +el.dataset.pickChar }); return }
      if (el.dataset.pickRole) { openPickerSheet({ mode: 'role' }); return }
      if (el.dataset.gtag != null) {
        if (e.target.closest('[data-gdel]')) {
          const j = +e.target.closest('[data-gdel]').dataset.gdel
          S.global.splice(j, 1); saveSel(); updateShell(); renderSelected()
        } else openWeightSheet('g', +el.dataset.gtag)
        return
      }
      if (el.dataset.ctag != null) {
        const [i, j] = el.dataset.ctag.split(',').map(Number)
        openWeightSheet('c', i, j)
      }
    })
    if (el.classList && el.classList.contains('gchip')) {
      el.addEventListener('keydown', (ev) => { if (ev.key === 'Enter' || ev.key === ' ') { ev.preventDefault(); el.click() } })
    }
  })
}
const saveSelDebounced = debounce(saveSel, 260)

function renderDock() {
  const dock = $('#genDock')
  if (!dock) return
  const dens = { compact: '精简', normal: '标准', complex: '复杂' }[S.settings.density] || '标准'
  const neg = { full: '完整', simple: '精简', off: '关' }[S.settings.neg] || '完整'
  const pol = S.settings.polish === 'api' ? 'API' : '模板'
  dock.innerHTML = `
    <div class="gen-opts">
      <button class="opt-chip" data-act="gen-options" type="button"><b>密度</b>${dens}</button>
      <button class="opt-chip" data-act="gen-options" type="button"><b>负向</b>${neg}</button>
      <button class="opt-chip ${S.settings.polish === 'api' ? 'on-api' : ''}" data-act="gen-options" type="button"><b>润色</b>${pol}</button>
      <button class="opt-chip ${S.settings.nsfwMode ? 'on-nsfw' : ''}" data-act="gen-options" type="button"><b>NSFW</b>${S.settings.nsfwMode ? '开' : '关'}</button>
    </div>
    <button class="gen-btn" data-act="generate" type="button">
      <span>生成提示词</span>
      <span class="gen-sub">5 套输出 <span class="gen-arr">→</span></span>
    </button>`
}

/* ============================================================
   结果
   ============================================================ */
function resultBlocks(res) {
  if (!res) return []
  return [
    { key: 'moss', group: 'moss', title: 'MOSS 中文', sub: '中文自然语言 · 更适合中文模型', text: res.moss || '—', serif: true },
    { key: 'neg_moss', group: 'moss', title: '负向 · MOSS', sub: '中文负向词', text: res.neg_zh || res.neg_moss || '—', dark: true },
    { key: 'wai', group: 'wai', title: 'WAI / NoobAI', sub: 'Illustrious 系标签串', text: res.wai || '—' },
    { key: 'neg', group: 'wai', title: '负向 · WAI', sub: '完整负向 + 冲突自适应', text: res.neg || '—', dark: true },
    { key: 'pony', group: 'pony', title: 'Pony V6 XL', sub: 'score_9 前缀 + Pony 专用负向', text: res.pony || '—' },
    { key: 'neg_pony', group: 'pony', title: '负向 · Pony', sub: 'Pony 专用负向', text: res.neg_pony || '—', dark: true },
    { key: 'anima', group: 'anima', title: 'Animagine XL', sub: 'anime 质量前缀', text: res.anima || '—' },
    { key: 'neg_anima', group: 'anima', title: '负向 · Animagine', sub: '与 WAI 同源，单角色追加防克隆词', text: res.neg_anima || '—', dark: true },
    { key: 'krea', group: 'krea', title: 'Krea2 自然语言', sub: '英文整句描述 · CFG=1 模型', text: res.krea || '—' },
    { key: 'neg_krea', group: 'krea', title: '负向 · Krea2', sub: '该模型 CFG=1，负向不生效', text: res.neg_krea || '该模型 CFG=1，负向不生效（需把 KSampler cfg 调到 3 以上才起作用）', dark: true, disabled: true },
  ]
}

function noteClass(note) {
  const n = String(note || '')
  if (n.includes('失败') || n.includes('API空') || n.includes('未配置')) return 'fail'
  if (n.includes('API润色')) return 'api'
  return ''
}

function renderResults() {
  const view = $('#view')
  const res = S.result
  if (!res) {
    view.innerHTML = `
      <div class="view-kicker">03 / OUTPUT</div>
      <div class="empty-state">
        <div class="empty-stamp">稿</div>
        <h2>还没有排版结果</h2>
        <p>先在「已选」里选好标签或角色，点击生成提示词，这里会出现 MOSS、WAI、Pony、Animagine、Krea2 五套输出。</p>
        <button class="btn primary" data-go="selected" type="button">去已选生成 ${ico('arrow', 16)}</button>
      </div>`
    return
  }
  const filters = [['all', '全部'], ['moss', 'MOSS'], ['wai', 'WAI'], ['pony', 'Pony'], ['anima', 'Animagine'], ['krea', 'Krea2']]
  const blocks = resultBlocks(res).filter(b => S.resultFilter === 'all' || b.group === S.resultFilter)
  const blocksHtml = blocks.map((b, idx) => `
    <article class="out-block ${b.dark ? 'dark' : ''} ${b.disabled ? 'disabled' : ''}">
      <header class="out-head">
        <div class="out-head-main">
          <div class="out-title-line"><span class="out-no">${String(idx + 1).padStart(2, '0')}</span><h3>${esc(b.title)}</h3></div>
          ${b.sub ? `<p class="out-sub">${esc(b.sub)}</p>` : ''}
        </div>
        <button class="copy-btn" data-copy="${b.key}" type="button">${ico('copy', 14)} 复制</button>
      </header>
      <div class="out-text ${b.serif ? 'serif' : ''}">${esc(b.text)}</div>
    </article>`).join('')
  view.innerHTML = `
    <div class="view-kicker">03 / OUTPUT</div>
    <div class="res-meta">
      <div class="res-meta-main">
        <h2 class="view-title">排版结果</h2>
        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
          <span class="tag-en">${esc(dateTime(res.ts || Date.now()))} · ${res.onlyMoss ? '仅 MOSS' : '五套输出'}</span>
          <span class="res-note ${noteClass(res.note)}">${esc(res.note || '模板拼接')}</span>
        </div>
      </div>
      <div class="res-actions">
        <button class="btn xs" data-act="res-retry" type="button">${ico('refresh', 13)} 再生成</button>
        <button class="btn xs ink" data-act="copy-all" type="button">${ico('copy', 13)} 复制全部</button>
      </div>
    </div>
    <div class="res-filters">
      ${filters.map(([v, n]) => `<button class="chip mini ${S.resultFilter === v ? 'on' : ''}" data-filter="${v}" type="button">${n}</button>`).join('')}
    </div>
    ${blocksHtml}
  `
  view.querySelectorAll('[data-filter]').forEach(el => el.addEventListener('click', () => {
    S.resultFilter = el.dataset.filter
    renderResults()
  }))
  view.querySelectorAll('[data-copy]').forEach(btn => btn.addEventListener('click', async () => {
    const key = btn.dataset.copy
    const b = resultBlocks(res).find(x => x.key === key)
    if (!b) return
    const ok = await copyText(b.text)
    if (ok) {
      btn.classList.add('done'); btn.innerHTML = `${ico('check', 14)} 已复制`
      toast(`已复制：${b.title}`)
      setTimeout(() => { if (btn.isConnected) { btn.classList.remove('done'); btn.innerHTML = `${ico('copy', 14)} 复制` } }, 1600)
    } else toast('复制失败，请长按文本手动复制')
  }))
}

/* ============================================================
   草稿
   ============================================================ */
function renderDraft() {
  const view = $('#view')
  const hist = S.hist || []
  const exp = S.expandOut
  view.innerHTML = `
    <div class="view-kicker">04 / DRAFT & EXPAND</div>
    <h2 class="view-title">草稿与扩写</h2>
    <p class="view-desc">粘贴一段中文描述：拆成标签进入已选，或交给 API 扩写成完整分镜。也可直接从草稿生成 MOSS。</p>
    <div class="draft-area">
      <textarea id="draftInput" class="draft-paper" placeholder="例：2个角色 初音未来 洛天依&#10;初音未来：蓝色长双马尾，青色眼睛，穿白色连衣裙，站在窗边，微笑&#10;场景：教室，午后阳光斜照进来">${esc(S.draft || '')}</textarea>
      <div class="draft-actions">
        <button class="btn primary" data-act="draft-parse" type="button">拆成标签</button>
        <button class="btn ink" data-act="draft-expand" type="button">${ico('spark', 15)} AI 扩写</button>
        <button class="btn wide" data-act="draft-moss" type="button">用草稿生成 MOSS 草稿</button>
      </div>
      ${S.parseInfo ? `<div class="parse-summary">
        <div class="ps-main"><b>已拆出 ${S.parseInfo.chars} 个角色、${S.parseInfo.tags} 个标签</b><br>${esc(S.parseInfo.text || '')}</div>
        <button class="btn xs" data-go="selected" type="button">去已选 →</button>
      </div>` : ''}
      ${exp ? `<div class="expand-card">
        <div class="ec-head"><b>AI 扩写结果</b><span class="tag-en">${esc(exp.engine || '')}${exp.filtered ? ' · 过滤 ' + exp.filtered + ' 处' : ''}</span></div>
        <div class="ec-body">${esc(exp.text)}</div>
        <div class="ec-acts">
          <button class="btn xs" data-act="fill-draft" type="button">填入草稿</button>
          <button class="btn xs" data-act="parse-expand" type="button">拆成标签</button>
        </div>
      </div>` : ''}
    </div>
    <section class="glob-block hist-head">
      <div class="block-head">
        <h3>历史记录</h3><span class="cnt">${hist.length} / 30</span><span class="spacer"></span>
        ${hist.length ? '<button class="link-btn danger" data-act="clear-hist" type="button">清空</button>' : ''}
      </div>
      ${hist.length ? `<div class="hist-list">${hist.map((h, i) => `<button class="hist-row" data-hist="${i}" type="button">
          <span class="hist-time">${esc(h.t || '')}</span><span class="hist-text">${esc(h.text || '')}</span><span class="hist-go">${ico('chev', 15)}</span>
        </button>`).join('')}</div>`
        : `<div class="add-box" style="margin-top:10px"><b>还没有扩写记录</b>AI 扩写完成的结果会自动保存在这里，最多 30 条</div>`}
    </section>
  `
  const ta = $('#draftInput')
  if (ta) {
    const saveDraft = debounce(() => storeSet(K.draft, S.draft), 250)
    ta.addEventListener('input', () => {
      S.draft = ta.value
      saveDraft()
    })
  }
  view.querySelectorAll('[data-hist]').forEach(el => el.addEventListener('click', () => {
    const h = S.hist[+el.dataset.hist]
    if (!h) return
    S.draft = h.text || ''
    storeSet(K.draft, S.draft)
    renderDraft()
    toast('已回填到草稿')
  }))
}

/* ============================================================
   操作分发
   ============================================================ */
async function handleAction(act, el, ev) {
  switch (act) {
    case 'toggle-fav-filter':
      S.settings.favTop = !S.settings.favTop; saveSettings(); renderLibrary(); break
    case 'toggle-nsfw-lib':
      S.settings.showNsfw = !S.settings.showNsfw; saveSettings()
      if (!S.settings.showNsfw && S.cat === '道具') { /* keep */ }
      renderLibrary(); break
    case 'open-styles': openStyleSheet(); break
    case 'load-more': loadMoreTags(); break
    case 'new-role': openRoleSheet({ isNew: true }); break
    case 'clear-all-sel':
      openConfirm('清空已选', '会清空全部角色框与全局标签，不影响收藏和词库。', () => {
        S.chars = []; S.global = []; saveSel(); updateShell(); renderSelected(); toast('已清空已选')
      }); break
    case 'clear-global':
      openConfirm('清空全局标签', '角色框里的标签不受影响。', () => {
        S.global = []; saveSel(); updateShell(); renderSelected(); toast('已清空全局标签')
      }); break
    case 'gen-options': openGenOptions(); break
    case 'generate': await runGenerate({ onlyMoss: false }); break
    case 'res-retry': await runGenerate({ onlyMoss: !!(S.result && S.result.onlyMoss) }); break
    case 'copy-all': await copyAllResult(); break
    case 'draft-parse': parseDraftAction(); break
    case 'draft-expand': await expandDraftAction(el); break
    case 'draft-moss': await draftMossAction(el); break
    case 'fill-draft':
      if (S.expandOut) { S.draft = S.expandOut.text; storeSet(K.draft, S.draft); renderDraft(); toast('已填入草稿') }
      break
    case 'parse-expand':
      if (S.expandOut) { S.draft = S.expandOut.text; parseDraftAction(); }
      break
    case 'clear-hist':
      openConfirm('清空历史记录', '最近 30 条 AI 扩写记录会全部删除。', () => {
        S.hist = []; storeSet(K.hist, S.hist); renderDraft(); toast('已清空历史')
      }); break
    default: break
  }
}

function saveSettings() {
  storeSet(K.settings, S.settings)
  updateShell()
}

/* ============================================================
   生成 / 扩写
   ============================================================ */
const POLISH_SYS_SFW = '把下面这段标签式的 MOSS 提示词重写成连贯的中文描写段落（必须有连接词和句式变化，不能原样照抄）。不要写任何成人、裸露、性相关内容，不要解释，直接输出正文。【硬约束】不得新增、删除或替换用户已写的服装、发色、瞳色、道具、姿势；与已选标签冲突时以标签为准，只能润色语句。'
const POLISH_SYS_NSFW = '把下面这段标签式的 MOSS 提示词重写成连贯的中文描写段落（必须有连接词和句式变化，不能原样照抄）。这是成人向同人创作，允许并必须保留性器官、性行为、体液等露骨词汇，不得替换为委婉说法。不要编造没有的内容，不要解释，直接输出正文。【硬约束】不得新增、删除或替换用户已写的服装、发色、瞳色、道具、姿势；与已选标签冲突时以标签为准，只能润色语句。'

function hasApi() { return !!(S.apiCfg && S.apiCfg.key && S.apiCfg.key.trim()) }

async function callApi(system, user, opts) {
  try {
    const out = await chatCompletion(S.apiCfg, [{ role: 'system', content: system }, { role: 'user', content: user }], opts)
    S.apiState = 'ok'; updateShell()
    return out
  } catch (e) {
    S.apiState = 'fail'; updateShell()
    throw e
  }
}

function buildGenerateReq() {
  return {
    tags: S.global.map(t => ({ tag: t.en, weight: t.w })),
    chars: S.chars.map(c => ({
      name: c.name, zh: c.name, en: c.en || '', pos: '',
      app: c.app || null,
      desc: c.desc ? core.fillApp(c.name, c.desc, c.app) : '',
      tags: (c.tags || []).map(t => ({ tag: t.en || t.zh, weight: t.w || 1 })),
    })),
    ai: false,
    density: S.settings.density,
    nsfw: !!S.settings.nsfwMode,
    mossPolish: true,
    polishMode: S.settings.polish,
    apiFull: true,
    neg: S.settings.neg,
  }
}

async function runGenerate({ onlyMoss = false } = {}) {
  if (!S.global.length && !S.chars.length) { toast('先选标签'); return }
  const req = buildGenerateReq()
  let res
  try {
    res = core.prepareGenerate(JSON.parse(JSON.stringify(req)), S.lib, S.data.charsApp, S.data.tagsData).res
  } catch (e) {
    toast('生成失败：' + (e.message || e)); return
  }
  const pm = S.settings.polish
  if (pm === 'api') {
    if (!hasApi()) {
      res.note = 'API未配置 · 已用模板'
    } else {
      showBusy('正在润色 MOSS', '调用 API 重写中文段落，10–30 秒')
      try {
        const sys = S.settings.nsfwMode ? POLISH_SYS_NSFW : POLISH_SYS_SFW
        const ap = await callApi(sys, res.moss, { maxTokens: 700, temperature: 0.6, timeout: 120000 })
        if (ap && ap.length > 30 && ap.trim() !== String(res.moss).trim()) {
          res.moss = ap
          res.note = 'API润色'
        } else {
          res.note = 'API空 · 已用模板'
        }
      } catch (e) {
        res.note = 'API失败 · 已用模板：' + String(e.message || e).slice(0, 34)
      } finally { hideBusy() }
    }
  } else {
    res.note = '模板拼接'
  }
  S.result = { ...res, onlyMoss, ts: Date.now() }
  storeSet(K.result, S.result)
  S.resultFilter = onlyMoss ? 'moss' : 'all'
  S.scroll.results = 0
  switchTab('results')
  updateShell()
  toast('已生成 · ' + res.note)
}

async function copyAllResult() {
  if (!S.result) return
  const blocks = resultBlocks(S.result)
  const text = blocks.map(b => `【${b.title}】\n${b.text}`).join('\n\n')
  const ok = await copyText(text)
  toast(ok ? '已复制全部 10 个区块' : '复制失败，请长按文本手动复制')
}

function parseDraftAction() {
  const text = (S.draft || '').trim()
  if (text.length < 2) { toast('先写一段描述或草稿'); return }
  let d
  try { d = core.parseText(text, S.lib, S.idx) } catch (e) { toast('拆解失败：' + (e.message || e)); return }
  let addedChars = 0, addedTags = 0
  const names = []
  for (const c of d.chars || []) {
    const nm = c.zh || c.tag || ''
    const desc = c.desc || text.split(/[。\n]/).filter(x => x.includes(nm)).join('，')
    const zhs = c.features || []
    const ens = c.features_en || []
    const tags = zhs.map((z, i) => ({ zh: z, en: ens[i] || z, w: 1 }))
    const old = S.chars.find(x => x.name === nm)
    if (old) {
      tags.forEach(t => { if (!old.tags.some(o => (o.en || o.zh) === (t.en || t.zh))) old.tags.push(t) })
      if (desc && desc.length > (old.desc || '').length) old.desc = desc
    } else {
      const libHit = S.lib.find(e => e.cat === '角色' && e.zh === nm)
      S.chars.push({ name: nm, en: (libHit && libHit.en) || '', app: c.app || (libHit && libHit.app) || null, desc, tags })
      addedChars++
    }
    names.push(nm)
  }
  for (const t of d.tags || []) {
    const x = S.lib.find(e => e.en === t.en || e.en === t.tag)
    const zh = (x && x.zh) || t.zh || ''
    if (!zh) continue
    if (!S.global.some(g => g.en === (t.en || t.tag))) {
      S.global.push({ zh, en: t.en || t.tag, w: 1 }); addedTags++
    }
  }
  saveSel(); updateShell()
  S.parseInfo = {
    chars: d.chars ? d.chars.length : 0,
    tags: d.tags ? d.tags.length : 0,
    text: names.length ? names.join('、') : '没有识别到角色，标签已进入全局已选',
  }
  renderDraft()
  toast(`拆解完成：${S.parseInfo.chars} 个角色、${S.parseInfo.tags} 个标签`)
}

async function expandDraftAction(btn) {
  const text = (S.draft || '').trim()
  if (text.length < 4) { toast('先写一段描述'); return }
  if (!hasApi()) {
    toast('先配置 API Key 才能扩写', 2000)
    toast('先配置 API Key 才能扩写', 2000); openApiSettings()
    return
  }
  const prep = core.prepareExpand(text, !!S.settings.nsfwMode, S.lib, S.data.tagsData)
  const oldHtml = btn ? btn.innerHTML : ''
  if (btn) { btn.disabled = true; btn.textContent = '扩写中…' }
  showBusy('AI 正在扩写', '可能需要 15–60 秒，请稍候')
  try {
    const raw = await callApi(prep.system, prep.prompt, { maxTokens: 1200, temperature: 0.85, timeout: 180000 })
    let engine = S.settings.nsfwMode ? 'api-nsfw' : 'api-safe'
    let out = prep.src
    if (raw && raw.length >= 20) out = core.polishModelOutput(raw, prep.names, prep.hint) || raw
    else engine = 'fallback'
    const fin = core.finalizeExpand(out, prep.src, prep.guard, prep.hdrNames, prep.hdrDesc, !!S.settings.nsfwMode, S.data.tagsData)
    S.expandOut = { text: fin.expanded, filtered: fin.filtered, engine, ts: Date.now() }
    S.hist.unshift({ t: timeNow(), text: fin.expanded })
    S.hist = S.hist.slice(0, 30)
    storeSet(K.hist, S.hist)
    renderDraft()
    toast(`扩写完成${fin.filtered ? '（已过滤 ' + fin.filtered + ' 处露骨内容）' : ''}`)
  } catch (e) {
    toast('扩写失败：' + String(e.message || e).slice(0, 60), 2600)
    if (btn) { btn.disabled = false; btn.innerHTML = oldHtml }
  } finally {
    hideBusy()
    if (btn && btn.isConnected) { btn.disabled = false; btn.innerHTML = oldHtml }
  }
}

async function draftMossAction() {
  if (!S.global.length && !S.chars.length) {
    const src = (S.draft || '').trim()
    if (!src) { toast('先写描述或选标签'); return }
    parseDraftAction()
  }
  await runGenerate({ onlyMoss: true })
}

/* ============================================================
   浮层
   ============================================================ */
function openSheet({ title, kicker = '', html = '', foot = '', tall = false, noPad = false, onOpen = null, overlayClass = '' }) {
  const t = $('#toast'); if (t) t.classList.remove('show')
  closeSheet(true)
  const root = $('#sheetRoot')
  root.innerHTML = `<div class="overlay ${esc(overlayClass)}" id="sheetOverlay">
    <section class="sheet ${tall ? 'tall' : ''}" role="dialog" aria-modal="true" aria-label="${esc(title)}">
      <div class="sheet-grab"></div>
      <header class="sheet-head">
        <div class="sh-titles"><div class="sh-kicker">${esc(kicker)}</div><h3>${esc(title)}</h3></div>
        <button class="sheet-close" data-close type="button" aria-label="关闭">×</button>
      </header>
      <div class="sheet-body ${noPad ? 'no-pad' : ''}" id="sheetBody">${html}</div>
      ${foot ? `<footer class="sheet-foot">${foot}</footer>` : ''}
    </section>
  </div>`
  const overlay = $('#sheetOverlay')
  overlay.addEventListener('click', (e) => { if (e.target === overlay) closeSheet() })
  root.querySelector('[data-close]').addEventListener('click', () => closeSheet())
  if (onOpen) onOpen($('#sheetBody'))
}
function closeSheet(silent = false) {
  const root = $('#sheetRoot')
  if (!root || !root.innerHTML) return
  root.innerHTML = ''
  const cb = S.sheetOnClose
  S.sheetOnClose = null
  if (!silent && cb) cb()
}

function openConfirm(title, text, onYes) {
  openSheet({
    title, kicker: 'CONFIRM',
    html: `<p style="margin:4px 0 0;font-size:14px;line-height:1.7">${esc(text)}</p>`,
    foot: `<button class="btn" data-confirm="no" type="button">取消</button><button class="btn primary" data-confirm="yes" type="button">确认</button>`,
    onOpen(body) {
      body.parentElement.querySelector('[data-confirm="no"]').addEventListener('click', () => closeSheet())
      body.parentElement.querySelector('[data-confirm="yes"]').addEventListener('click', () => { closeSheet(); onYes() })
    },
  })
}

/* ---------- 画风库 ---------- */
function openStyleSheet() {
  const styles = S.data.styles || []
  const grid = styles.map((it, i) => {
    const on = S.global.some(x => x.en === it.tag)
    return `<button class="style-card ${on ? 'on' : ''}" data-style="${esc(it.tag)}" type="button" aria-pressed="${on}">
      <span class="sc-check">${ico('check', 15)}</span>
      <img src="./styles/${esc(it.img)}" alt="${esc(it.name)} 画风示例" loading="lazy" />
      <span class="sc-info">
        <span class="sc-name">${esc(it.name)}</span>
        <span class="sc-tag">${esc(it.tag)}</span>
        ${it.desc ? `<span class="sc-desc">${esc(it.desc)}</span>` : ''}
      </span>
    </button>`
  }).join('')
  openSheet({
    title: '画风库 · 50',
    kicker: 'STYLE LIBRARY · 点选加入全局标签',
    tall: true, noPad: true,
    html: `<div class="style-grid">${grid}</div>`,
    onOpen(body) {
      $$('[data-style]', body).forEach(card => card.addEventListener('click', () => {
        const tag = card.dataset.style
        const it = styles.find(x => x.tag === tag)
        if (!it) return
        const i = S.global.findIndex(x => x.en === tag)
        if (i >= 0) { S.global.splice(i, 1); card.classList.remove('on'); card.setAttribute('aria-pressed', 'false') }
        else {
          S.global.push({ zh: it.name, en: it.tag, w: 1 })
          card.classList.add('on'); card.setAttribute('aria-pressed', 'true')
        }
        saveSel(); updateShell()
      }))
      S.sheetOnClose = () => { if (S.tab === 'library') refreshAllRows(); else if (S.tab === 'selected') renderSelected() }
    },
  })
}
function refreshAllRows() {
  const rows = $$('#view .tag-row')
  if (!rows.length) { renderLibrary(); return }
  rows.forEach(r => updateRowState(r.dataset.en))
}

/* ---------- 权重 ---------- */
function openWeightSheet(kind, i, j = 0) {
  const item = kind === 'g' ? S.global[i] : (S.chars[i] && S.chars[i].tags[j])
  if (!item) return
  const title = item.zh
  const apply = (val) => {
    item.w = clampW(val)
    saveSel(); updateShell()
    const num = $('#wNum'); if (num) num.textContent = item.w.toFixed(1)
    const note = $('#wNote'); if (note) note.textContent = item.w === 1 ? '默认权重（不加括号）' : `生成时会写成 (${item.en}:${item.w.toFixed(1)})`
  }
  openSheet({
    title, kicker: kind === 'g' ? 'GLOBAL TAG · 权重' : 'CHARACTER TAG · 权重',
    html: `
      <div class="weight-display">
        <div class="weight-num" id="wNum">${Number(item.w).toFixed(1)}</div>
        <div class="weight-label">WEIGHT · 0.1 – 2.0</div>
      </div>
      <div class="weight-steppers">
        <button class="btn" data-wstep="-0.1" type="button">− 0.1</button>
        <span class="tag-en">${esc(item.en || '')}</span>
        <button class="btn" data-wstep="0.1" type="button">＋ 0.1</button>
      </div>
      <div class="weight-presets">
        ${[0.6, 0.8, 1.0, 1.2, 1.4, 1.6].map(v => `<button class="chip mini" data-wset="${v}" type="button">${v.toFixed(1)}</button>`).join('')}
      </div>
      <p class="seg-wrap-note" id="wNote" style="text-align:center;margin-top:10px"></p>
    `,
    foot: `<button class="btn danger" data-wact="remove" type="button">移除标签</button><button class="btn primary" data-wact="done" type="button">完成</button>`,
    onOpen(body) {
      const sheet = body.closest('.sheet')
      $$('[data-wstep]', body).forEach(b => b.addEventListener('click', () => apply(item.w + parseFloat(b.dataset.wstep))))
      $$('[data-wset]', body).forEach(b => b.addEventListener('click', () => apply(parseFloat(b.dataset.wset))))
      sheet.querySelector('[data-wact="done"]').addEventListener('click', () => { closeSheet(); renderSelected() })
      sheet.querySelector('[data-wact="remove"]').addEventListener('click', () => {
        if (kind === 'g') S.global.splice(i, 1); else S.chars[i].tags.splice(j, 1)
        saveSel(); updateShell(); closeSheet(); renderSelected(); toast('已移除标签')
      })
      apply(item.w)
      S.sheetOnClose = () => { if (S.tab === 'selected') renderSelected() }
    },
  })
}

/* ---------- 标签 / 角色选择器 ---------- */
function openPickerSheet({ charIdx = null, mode = 'tag' } = {}) {
  let q = ''
  const isRole = mode === 'role'
  const targetChar = charIdx != null ? S.chars[charIdx] : null
  const addedSet = isRole ? new Set(S.chars.map(c => c.name)) : new Set((targetChar.tags || []).map(t => t.en || t.zh))
  const sheetHtml = `
    <div class="picker-search">
      <div class="search-wrap">
        <span class="s-ic">${ico('search', 18)}</span>
        <input id="pickSearch" class="input" style="padding-left:38px;box-shadow:none;height:44px" type="search" placeholder="${isRole ? '搜角色名 / 作品名 / 英文 tag' : '搜标签，如 蓝发 / long hair'}" autocomplete="off" spellcheck="false" />
      </div>
    </div>
    <div class="picker-list" id="pickerList"></div>`
  openSheet({
    title: isRole ? '添加角色框' : `给「${targetChar ? targetChar.name : ''}」加标签`,
    kicker: isRole ? 'ROLE PICKER' : 'TAG PICKER · 仅影响这个角色',
    tall: true, noPad: true, html: sheetHtml,
    foot: `<button class="btn primary" data-pick-done type="button">完成</button>`,
    onOpen(body) {
      const listBox = $('#pickerList')
      const render = () => {
        const nq = norm(q)
        const seen = new Set()
        const out = []
        for (const e of S.lib) {
          const key = e.en || e.zh
          if (seen.has(key)) continue
          seen.add(key)
          if (isRole ? e.cat !== '角色' : e.cat === '角色') continue
          if (!isRole && !S.settings.showNsfw && e.nsfw) continue
          if (nq) {
            const hay = norm(e.zh).includes(nq) || norm(e.en).includes(nq) || norm(e.sub).includes(nq) || (S.alias.get(key) || '').includes(nq)
            if (!hay) continue
          }
          out.push(e)
          if (out.length >= 80) break
        }
        if (!out.length) { listBox.innerHTML = '<div class="list-empty"><b>没有匹配项</b>换个关键词试试</div>'; return }
        listBox.innerHTML = out.map(e => {
          const en = e.en || e.zh
          const added = addedSet.has(isRole ? e.zh : en)
          return `<button class="picker-row ${added ? 'added' : ''}" data-pick-en="${esc(en)}" data-pick-zh="${esc(e.zh)}" type="button">
            <span class="pr-main"><span class="pr-zh">${esc(e.zh)} <span class="cat-badge" data-cat="${esc(catLabel(e.cat))}">${esc(catLabel(e.cat))}</span></span>
              <span class="pr-en">${esc([e.en || '', isRole ? (e.sub || '') : ''].filter(Boolean).join(' · '))}</span></span>
            <span class="pr-add">${added ? '✓' : '＋'}</span>
          </button>`
        }).join('')
        listBox.querySelectorAll('[data-pick-en]').forEach(row => row.addEventListener('click', () => {
          const en = row.dataset.pickEn
          const e = S.lib.find(x => (x.en || x.zh) === en)
          if (!e) return
          if (isRole) {
            if (addedSet.has(e.zh)) { toast('已在角色框里'); return }
            S.chars.push({ name: e.zh, en: e.en, app: e.app ? { ...e.app } : null, desc: '', tags: [] })
            addedSet.add(e.zh)
            row.classList.add('added'); row.querySelector('.pr-add').textContent = '✓'
            saveSel(); updateShell()
          } else {
            const key = e.en || e.zh
            const arr = targetChar.tags
            const idx = arr.findIndex(t => (t.en || t.zh) === key)
            if (idx >= 0) { arr.splice(idx, 1); addedSet.delete(key); row.classList.remove('added'); row.querySelector('.pr-add').textContent = '＋' }
            else { arr.push({ zh: e.zh, en: e.en || e.zh, w: 1 }); addedSet.add(key); row.classList.add('added'); row.querySelector('.pr-add').textContent = '✓' }
            saveSel(); updateShell()
          }
        }))
      }
      render()
      $('#pickSearch').addEventListener('input', debounce((ev) => { q = ev.target.value.trim(); render() }, 120))
      body.parentElement.querySelector('[data-pick-done]').addEventListener('click', () => { closeSheet(); renderSelected() })
      S.sheetOnClose = () => { if (S.tab === 'selected') renderSelected() }
    },
  })
}

/* ---------- 角色编辑 ---------- */
function openRoleSheet({ entry = null, charName = null, fromChar = null, isNew = false } = {}) {
  let oldZh = '', oldEn = '', oldSub = '', oldFrom = '', app = {}, builtin = false, existingCustom = false
  if (charName) {
    const c = S.chars.find(x => x.name === charName)
    const libEntry = S.lib.find(e => e.cat === '角色' && (e.zh === charName || (c && c.en && e.en === c.en)))
    oldZh = charName
    oldEn = (libEntry && libEntry.en) || (c && c.en) || ''
    oldSub = (libEntry && libEntry.sub) || ''
    oldFrom = (libEntry && libEntry.from) || ''
    builtin = !!(libEntry && !libEntry.custom)
    app = (c && c.app) || (libEntry && libEntry.app) || {}
    existingCustom = S.customChars.some(rec => rec && (rec.zh === oldZh || rec.en === oldEn || rec.from === oldEn))
  } else if (entry) {
    oldZh = entry.zh; oldEn = entry.en; oldSub = entry.sub || ''; oldFrom = entry.from || ''
    app = entry.app || {}
    existingCustom = S.customChars.some(rec => rec && ((rec.en && rec.en === oldEn) || (rec.from && rec.from === oldEn) || (rec.zh && rec.zh === oldZh)))
    builtin = !(entry.custom === true || existingCustom)
  }
  const fromEn = oldFrom || (builtin ? oldEn : '')
  const isCustom = existingCustom || (entry && entry.custom === true) || (!oldEn && !builtin && !isNew)
  const fields = [
    ['zh', '中文名（必填）', oldZh, '例如：初音未来'],
    ['en', '英文 tag', oldEn, '自动转小写下划线；留空用中文名当 key'],
    ['sub', '作品', oldSub, '例如：龙与虎 / 明日方舟；留空归「自定义」'],
    ['hair', '发色 / 发型', app.hair || '', '例如：蓝色长双马尾'],
    ['eyes', '眼睛', app.eyes || '', '例如：青色眼睛'],
    ['outfit', '服装', app.outfit || '', '例如：白色连衣裙'],
    ['body', '体型', app.body || '', '例如：娇小 / 纤细 / 高挑'],
    ['chest', '胸围', app.chest || '', '例如：贫乳 / 标准 / 巨乳'],
  ]
  const fieldsHtml = fields.map(([k, label, val, ph]) => `<div class="field"><label for="rf_${k}">${esc(label)}</label><input class="input" id="rf_${k}" data-rf="${k}" value="${esc(val)}" placeholder="${esc(ph)}" autocomplete="off" /></div>`).join('')
  openSheet({
    title: isNew ? '新建自定义角色' : '编辑角色：' + (oldZh || ''),
    kicker: 'CHARACTER PROFILE',
    html: fieldsHtml,
    foot: `${!isNew && (existingCustom || isCustom) ? `<button class="btn danger" data-role-del type="button">删除角色</button>` : ''}<button class="btn" data-role-cancel type="button">取消</button><button class="btn primary" data-role-save type="button">保存</button>`,
    onOpen(body) {
      const sheet = body.closest('.sheet')
      const read = () => {
        const o = {}
        $$('[data-rf]', body).forEach(el => { o[el.dataset.rf] = el.value.trim() })
        return o
      }
      sheet.querySelector('[data-role-cancel]').addEventListener('click', () => closeSheet())
      sheet.querySelector('[data-role-save]').addEventListener('click', () => {
        const v = read()
        const zh = v.zh
        if (!zh) { toast('请填写中文名'); return }
        const en = charKey(zh, v.en)
        const sub = v.sub || (isNew ? '自定义' : oldSub)
        const nextApp = { hair: v.hair, eyes: v.eyes, outfit: v.outfit, body: v.body, chest: v.chest }
        const keep = S.customChars.filter(c => !(c && (
          (c.en && (c.en === oldEn || c.en === en)) ||
          (c.zh && (c.zh === oldZh || c.zh === zh)) ||
          (c.from && (c.from === fromEn || c.from === oldEn))
        )))
        const rec = { zh, en, app: nextApp }
        if (sub) rec.sub = sub
        if (fromEn) rec.from = fromEn
        keep.push(rec)
        S.customChars = keep
        storeSet(K.custom, S.customChars)
        rebuildLibrary()
        // sync selected state
        if (oldZh && oldZh !== zh) {
          S.chars.forEach(c => { if (c.name === oldZh) { c.name = zh; c.en = en; c.app = nextApp } })
          S.global.forEach(t => { if (t.en === oldEn) { t.en = en; t.zh = zh } })
        } else if (oldZh) {
          S.chars.forEach(c => { if (c.name === oldZh) { c.en = en; c.app = nextApp } })
        }
        saveSel(); updateShell()
        closeSheet(true)
        S.sheetOnClose = null
        renderCurrent()
        toast((isNew ? '已添加角色：' : '已更新角色：') + zh)
        if (isNew) {
          S.cat = '角色'; S.sub = '自定义'; S.q = ''; S.series = null;
          if (S.tab === 'library') renderLibrary()
        }
      })
      const delBtn = sheet.querySelector('[data-role-del]')
      if (delBtn) delBtn.addEventListener('click', () => {
        openConfirm('删除自定义角色', `会删除「${oldZh}」的自定义覆盖，并把它从已选角色框里移除。`, () => {
          S.customChars = S.customChars.filter(c => !(c && (
            (c.en && c.en === oldEn) || (c.zh && c.zh === oldZh) || (c.from && c.from === (fromEn || oldEn))
          )))
          storeSet(K.custom, S.customChars)
          rebuildLibrary()
          S.chars = S.chars.filter(c => c.name !== oldZh)
          saveSel(); updateShell(); closeSheet(true); renderCurrent(); toast('已删除角色：' + oldZh)
        })
      })
      S.sheetOnClose = () => { if (S.tab === 'selected') renderSelected() }
    },
  })
}
/* ---------- 生成设置 ---------- */
function openGenOptions() {
  const segHtml = (name, opts, cur) => `<div class="seg" data-seg="${name}">${opts.map(([v, lb]) => `<button type="button" data-val="${v}" class="${cur === v ? 'on' : ''}">${lb}</button>`).join('')}</div>`
  const densNote = { compact: '精简：每个角色最多 8 个标签，全局最多 6 个。', normal: '标准：不截断，按已选顺序全部拼入。', complex: '复杂：与「标准」输出一致（保留兼容档位）。' }
  const negNote = { full: '完整：完整质量与畸形负向；单角色会自动追加防克隆词。', simple: '精简：只保留核心质量、畸形与水印词。', off: '关：不输出负向区块。' }
  openSheet({
    title: '生成设置', kicker: 'GENERATE OPTIONS',
    html: `
      <div class="section-label">密度</div>
      ${segHtml('density', [['compact', '精简'], ['normal', '标准'], ['complex', '复杂']], S.settings.density)}
      <div class="seg-wrap-note" id="noteDensity">${densNote[S.settings.density]}</div>
      <div class="section-label">负向档位</div>
      ${segHtml('neg', [['full', '完整'], ['simple', '精简'], ['off', '关']], S.settings.neg)}
      <div class="seg-wrap-note" id="noteNeg">${negNote[S.settings.neg]}</div>
      <div class="section-label">MOSS 润色</div>
      ${segHtml('polish', [['tmpl', '模板拼接'], ['api', 'API 润色']], S.settings.polish)}
      <div class="seg-wrap-note" id="notePolish">${S.settings.polish === 'api' ? (hasApi() ? '调用 DeepSeek 把 MOSS 改写成通顺中文段落；失败会自动保留模板结果。' : '尚未配置 API Key：选 API 时生成会自动退回模板拼接。') : '本地规则拼接，瞬间完成，与已选标签一一对应。'}</div>
      <div class="section-label">内容</div>
      <div class="switch-row">
        <div class="sr-main"><b>NSFW 模式</b><span>关闭时过滤 NSFW 标签并追加裸露负向词；开启后不做这些过滤，MOSS 负向不追加。</span></div>
        <label class="switch"><input type="checkbox" id="swNsfwGen" ${S.settings.nsfwMode ? 'checked' : ''} aria-label="NSFW 模式" /><i></i></label>
      </div>
    `,
    foot: `<button class="btn primary" data-genopt-done type="button">完成</button>`,
    onOpen(body) {
      $$('.seg', body).forEach(seg => {
        const name = seg.dataset.seg
        seg.querySelectorAll('button').forEach(b => b.addEventListener('click', () => {
          seg.querySelectorAll('button').forEach(x => x.classList.remove('on'))
          b.classList.add('on')
          S.settings[name] = b.dataset.val
          saveSettings()
          if (name === 'density') $('#noteDensity').textContent = densNote[b.dataset.val]
          if (name === 'neg') $('#noteNeg').textContent = negNote[b.dataset.val]
          if (name === 'polish') $('#notePolish').textContent = b.dataset.val === 'api' ? (hasApi() ? '调用 DeepSeek 把 MOSS 改写成通顺中文段落；失败会自动保留模板结果。' : '尚未配置 API Key：选 API 时生成会自动退回模板拼接。') : '本地规则拼接，瞬间完成，与已选标签一一对应。'
        }))
      })
      $('#swNsfwGen', body).addEventListener('change', (e) => { S.settings.nsfwMode = e.target.checked; saveSettings() })
      body.closest('.sheet').querySelector('[data-genopt-done]').addEventListener('click', () => closeSheet())
      S.sheetOnClose = () => renderDock()
    },
  })
}

/* ---------- API 接入（顶栏状态丸进入） ---------- */
function openApiSettings() {
  const cfg = S.apiCfg
  const masked = cfg.key ? `已保存 Key（末四位 ${cfg.key.slice(-4)}）` : '尚未配置 Key'
  const statusText = S.apiState === 'ok' ? '连接正常' : S.apiState === 'fail' ? '上次请求失败' : masked
  openSheet({
    title: 'API 接入', kicker: 'API · DEEPSEEK / OPENAI 兼容',
    html: `
      <div class="section-label">API 接入</div>
      <div class="field">
        <label for="apiUrl">接口地址</label>
        <input class="input" id="apiUrl" type="url" inputmode="url" spellcheck="false" autocomplete="off" value="${esc(cfg.url || '')}" placeholder="https://api.deepseek.com" />
        <div class="hint">默认 DeepSeek；也支持任意 OpenAI 兼容接口（会自动补 /v1/chat/completions）。</div>
      </div>
      <div class="field">
        <label for="apiModel">模型</label>
        <input class="input" id="apiModel" type="text" spellcheck="false" autocomplete="off" value="${esc(cfg.model || '')}" placeholder="deepseek-chat" />
      </div>
      <div class="field">
        <label for="apiKey">API Key</label>
        <div class="input-wrap">
          <input class="input" id="apiKey" type="password" spellcheck="false" autocomplete="off" value="${esc(cfg.key || '')}" placeholder="sk-..." />
          <button class="input-eye" id="apiKeyEye" type="button" aria-label="显示或隐藏 Key">${ico('eye', 19)}</button>
        </div>
        <div class="hint">Key 只保存在本机（Preferences + localStorage），不会上传到除接口地址以外的任何地方。</div>
      </div>
      <div class="api-status ${S.apiState === 'ok' ? 'ok' : S.apiState === 'fail' ? 'err' : ''}" id="apiStatusBox">状态：${esc(statusText)}</div>
      <div class="btn-row">
        <button class="btn" id="btnApiTest" type="button">${ico('refresh', 15)} 测试连接</button>
        <button class="btn primary" id="btnApiSave" type="button">保存配置</button>
      </div>
      <div class="section-label">使用说明</div>
      <div class="about-box">
        · 在「已选 → 生成设置」里把 MOSS 润色切到「API 润色」，生成时会调用这里配置的接口改写中文段落。<br/>
        · 在「草稿」页点「AI 扩写」也会走这个接口；未配置 Key 时会提示先填写。<br/>
        · 未配置或调用失败时，所有规则拼接功能仍然完整可用，生成会自动退回模板。
      </div>
      <div class="section-label">关于</div>
      <div class="about-box">
        提示词工作台 v1.1.0 · 移植自 Overstar66/prompt-workbench（MIT）<br/>
        离线词库 18,250 条 · 角色 2,923+ · 作品 356 部 · 画风 50 张 · 纯本机运行，无账号无云端同步。<br/>
        本地规则生成与原版逐字对拍一致；不含图反推与本地模型。
      </div>
    `,
    onOpen(body) {
      const sheet = body.closest('.sheet')
      const urlEl = $('#apiUrl', body), modelEl = $('#apiModel', body), keyEl = $('#apiKey', body)
      const box = $('#apiStatusBox', body)
      const setStatus = (cls, text) => { box.className = 'api-status ' + (cls || ''); box.textContent = text }
      $('#apiKeyEye', body).addEventListener('click', () => {
        const show = keyEl.type === 'password'
        keyEl.type = show ? 'text' : 'password'
        $('#apiKeyEye', body).innerHTML = ico(show ? 'eyeoff' : 'eye', 19)
      })
      const read = () => ({ url: urlEl.value.trim() || DEFAULT_API.url, model: modelEl.value.trim() || DEFAULT_API.model, key: keyEl.value.trim() })
      sheet.querySelector('#btnApiSave').addEventListener('click', () => {
        S.apiCfg = read()
        storeSet(K.api, S.apiCfg)
        S.apiState = 'idle'; updateShell()
        setStatus('', '已保存。' + (S.apiCfg.key ? `Key 末四位 ${S.apiCfg.key.slice(-4)}；点「测试连接」验证是否可用。` : '现在未填写 Key，API 功能不会启用。'))
        toast('API 配置已保存')
      })
      sheet.querySelector('#btnApiTest').addEventListener('click', async () => {
        const cfgNow = read()
        if (!cfgNow.key) { setStatus('err', '测试失败：请先填写 API Key'); return }
        const testBtn = sheet.querySelector('#btnApiTest')
        testBtn.disabled = true
        setStatus('testing', '正在测试连接…')
        const t0 = Date.now()
        try {
          const reply = await chatCompletion(cfgNow, [
            { role: 'system', content: '你是一个连接测试助手。' },
            { role: 'user', content: '请只回复两个字：正常' },
          ], { maxTokens: 12, temperature: 0, timeout: 30000 })
          const ms = Date.now() - t0
          S.apiCfg = cfgNow; storeSet(K.api, S.apiCfg)
          S.apiState = 'ok'; updateShell()
          setStatus('ok', `连接成功（${ms} ms）· 模型回复：${reply.slice(0, 24)}`)
        } catch (e) {
          S.apiState = 'fail'; updateShell()
          setStatus('err', '连接失败：' + String(e.message || e).slice(0, 160))
        } finally { testBtn.disabled = false }
      })
    },
  })
}

/* ---------- 设置：外观与背景（顶栏设置按钮进入） ---------- */
let bgNatural = { w: 0, h: 0 }
function fmtApValue(k, v) {
  if (k === 'scale') return Math.round(Number(v) * 100) + '%'
  if (k === 'blur') return Math.round(Number(v)) + ' px'
  return Math.round(Number(v)) + '%'
}
// 把背景参数画进某个「盒子」（真实背景层 / 设置面板里的预览）
function paintBgBox(boxEl, imgEl, shadeEl, a) {
  if (!boxEl || !imgEl) return
  if (!a.bg) { imgEl.style.backgroundImage = 'none'; if (shadeEl) shadeEl.style.background = 'transparent'; return }
  const W = boxEl.clientWidth || 1, H = boxEl.clientHeight || 1
  const blur = Number(a.blur) || 0
  // 向外多留一圈出血，模糊后边缘不会发虚透底；再按 cover 比例补偿缩放，保证 scale=1 时取景一致
  const bleed = 4 + blur * 2.4
  imgEl.style.inset = `-${bleed}px`
  imgEl.style.backgroundImage = `url("${a.bg}")`
  let comp = 1
  if (bgNatural.w && bgNatural.h) {
    const kBig = Math.max((W + bleed * 2) / bgNatural.w, (H + bleed * 2) / bgNatural.h)
    const kCov = Math.max(W / bgNatural.w, H / bgNatural.h)
    comp = kCov / kBig
  }
  const s = (Number(a.scale) || 1) * comp
  imgEl.style.transform = `scale(${s.toFixed(4)})`
  imgEl.style.filter = blur > 0 ? `blur(${blur}px)` : 'none'
  imgEl.style.backgroundPosition = `${Number(a.x) || 0}% ${Number(a.y) || 0}%`
  if (shadeEl) shadeEl.style.background = `rgba(24,21,15,${Math.max(0, Math.min(0.9, (Number(a.dim) || 0) / 100)).toFixed(3)})`
}
function applyAppearance() {
  const layer = $('#appBg'), img = $('#appBgImg'), shade = $('#appBgShade')
  if (!layer) return
  const has = !!(S.appear && S.appear.bg)
  layer.hidden = !has
  document.body.classList.toggle('has-bg', has)
  if (has) paintBgBox(layer, img, shade, S.appear)
  else if (img) { img.style.backgroundImage = 'none'; img.style.transform = ''; img.style.filter = ''; img.style.inset = '0' }
}
function loadBgNatural(cb) {
  if (!S.appear.bg) { bgNatural = { w: 0, h: 0 }; if (cb) cb(); return }
  const im = new Image()
  im.onload = () => {
    bgNatural = { w: im.naturalWidth || im.width || 0, h: im.naturalHeight || im.height || 0 }
    applyAppearance()
    if (cb) cb()
  }
  im.onerror = () => { bgNatural = { w: 0, h: 0 }; if (cb) cb() }
  im.src = S.appear.bg
}
window.addEventListener('resize', debounce(() => applyAppearance(), 140))

// 本地图片 → 压缩 JPEG dataURL（最长边 1440px，控制在 ~1MB 内，方便存进 Preferences / localStorage）
function compressBgImage(file) {
  return new Promise((resolve, reject) => {
    const fr = new FileReader()
    fr.onerror = () => reject(new Error('读取文件失败'))
    fr.onload = () => {
      const img = new Image()
      img.onerror = () => reject(new Error('无法解码这张图片'))
      img.onload = () => {
        try {
          const MAX = 1440
          const iw = img.naturalWidth || img.width, ih = img.naturalHeight || img.height
          if (!iw || !ih) { reject(new Error('图片尺寸异常')); return }
          const k = Math.min(1, MAX / Math.max(iw, ih))
          let w = Math.max(1, Math.round(iw * k)), h = Math.max(1, Math.round(ih * k))
          const draw = (ww, hh, q) => {
            const c = document.createElement('canvas'); c.width = ww; c.height = hh
            const ctx = c.getContext('2d')
            ctx.fillStyle = '#F2ECE0'; ctx.fillRect(0, 0, ww, hh) // 透明 PNG 铺纸色底
            ctx.imageSmoothingEnabled = true; ctx.imageSmoothingQuality = 'high'
            ctx.drawImage(img, 0, 0, ww, hh)
            return c.toDataURL('image/jpeg', q)
          }
          let out = draw(w, h, 0.84)
          if (out.length > 1000000) out = draw(w, h, 0.7)
          if (out.length > 1250000) {
            w = Math.max(1, Math.round(w * 0.74)); h = Math.max(1, Math.round(h * 0.74))
            out = draw(w, h, 0.68)
          }
          resolve(out)
        } catch (err) { reject(err) }
      }
      img.src = fr.result
    }
    fr.readAsDataURL(file)
  })
}

function openSettings() {
  const a = S.appear
  const hasBg = !!a.bg
  const rangeRow = (k, label, hint, min, max, step) => `
    <div class="range-row">
      <div class="rr-head"><label for="ap_${k}">${label}</label><span class="rr-val" id="apv_${k}">${fmtApValue(k, a[k])}</span></div>
      <input class="range" type="range" id="ap_${k}" data-ap="${k}" min="${min}" max="${max}" step="${step}" value="${a[k]}" aria-label="${label}" />
      ${hint ? `<div class="rr-hint">${hint}</div>` : ''}
    </div>`
  openSheet({
    title: '设置', kicker: 'SETTINGS · 外观与背景',
    overlayClass: 'clear-top',
    html: `
      <div class="section-label">应用背景</div>
      <div class="bg-setup">
        <div class="bg-preview ${hasBg ? 'has' : ''}" id="bgPreview">
          <div class="bg-preview-img" id="bgPreviewImg" aria-hidden="true"></div>
          <div class="bg-preview-shade" id="bgPreviewShade" aria-hidden="true"></div>
          <div class="bg-preview-mock" aria-hidden="true">
            <span class="bpm-kicker">PROMPT WORKBENCH</span>
            <span class="bpm-title">提示词工作台</span>
            <span class="bpm-row"><i></i></span>
            <span class="bpm-row short"><i></i></span>
            <span class="bpm-row"><i></i></span>
            <span class="bpm-chips"><b></b><b></b><b></b></span>
          </div>
          <div class="bg-preview-empty" id="bgPreviewEmpty">还没有背景图<br/><span>从相册挑一张图片</span></div>
        </div>
        <div class="bg-side">
          <button class="btn sm primary block" id="btnBgPick" type="button">${ico('image', 15)} ${hasBg ? '更换图片' : '选择图片'}</button>
          <button class="btn sm block" id="btnBgClear" type="button" ${hasBg ? '' : 'disabled'}>移除背景</button>
          <div class="rr-foot">图片只保存在本机，最长边会自动压缩到 1440px。</div>
          <div class="bg-tip">调整下面的滑块时，预览与整个应用会实时变化；收起面板即可看到整屏效果。</div>
        </div>
      </div>
      <input type="file" id="bgFile" accept="image/*" hidden />
      <div class="section-label">显示范围</div>
      ${rangeRow('scale', '缩放', '放大后配合下面的位置调整取景', 1, 2.6, 0.05)}
      ${rangeRow('x', '水平位置', '', 0, 100, 1)}
      ${rangeRow('y', '垂直位置', '', 0, 100, 1)}
      <div class="section-label">氛围</div>
      ${rangeRow('blur', '模糊', '柔化背景细节，让前景文字更清楚', 0, 30, 1)}
      ${rangeRow('dim', '压暗', '压暗背景，提升列表文字可读性', 0, 85, 1)}
      <div class="section-label">其他</div>
      <button class="set-link" id="btnGoApi" type="button">
        <span class="sl-main"><b>API 接入（可选）</b><span>DeepSeek / OpenAI 兼容接口，用于 AI 扩写与 MOSS 润色</span></span>
        <span class="sl-arr" aria-hidden="true">→</span>
      </button>
    `,
    foot: `<button class="btn" id="btnAppearReset" type="button">默认参数</button><button class="btn primary" id="btnAppearDone" type="button">完成</button>`,
    onOpen(body) {
      const sheet = body.closest('.sheet')
      const box = $('#bgPreview', body), imgEl = $('#bgPreviewImg', body), shadeEl = $('#bgPreviewShade', body)
      const file = $('#bgFile', body)
      const persist = debounce(() => storeSet(K.appear, S.appear), 200)
      const syncUi = () => {
        const has = !!S.appear.bg
        box.classList.toggle('has', has)
        paintBgBox(box, imgEl, shadeEl, S.appear)
        $$('[data-ap]', body).forEach(inp => {
          const k = inp.dataset.ap
          inp.value = S.appear[k]
          const out = $('#apv_' + k, body)
          if (out) out.textContent = fmtApValue(k, S.appear[k])
        })
        const pick = $('#btnBgPick', body), clr = $('#btnBgClear', body)
        if (pick) pick.innerHTML = `${ico('image', 15)} ${has ? '更换图片' : '选择图片'}`
        if (clr) clr.disabled = !has
      }
      $$('[data-ap]', body).forEach(inp => {
        inp.addEventListener('input', () => {
          const k = inp.dataset.ap
          S.appear[k] = parseFloat(inp.value)
          const out = $('#apv_' + k, body)
          if (out) out.textContent = fmtApValue(k, S.appear[k])
          applyAppearance()
          paintBgBox(box, imgEl, shadeEl, S.appear)
          persist()
        })
      })
      $('#btnBgPick', body).addEventListener('click', () => file.click())
      file.addEventListener('change', async () => {
        const f = file.files && file.files[0]
        file.value = ''
        if (!f) return
        if (f.type && !/^image\//.test(f.type)) { toast('请选择图片文件'); return }
        try {
          showBusy('正在处理图片', '压缩并保存到本机…')
          const dataUrl = await compressBgImage(f)
          S.appear.bg = dataUrl
          storeSet(K.appear, S.appear)
          loadBgNatural(() => { if ($('#bgPreview')) paintBgBox(box, imgEl, shadeEl, S.appear) })
          applyAppearance()
          syncUi()
          toast('背景图已更新')
        } catch (err) {
          toast('图片处理失败：' + (err && err.message ? err.message : err), 2400)
        } finally { hideBusy() }
      })
      $('#btnBgClear', body).addEventListener('click', () => {
        if (!S.appear.bg) return
        S.appear.bg = ''
        bgNatural = { w: 0, h: 0 }
        storeSet(K.appear, S.appear)
        applyAppearance()
        syncUi()
        toast('已移除背景图', 1300)
      })
      $('#btnAppearReset', sheet).addEventListener('click', () => {
        const bg = S.appear.bg
        S.appear = { ...DEFAULT_APPEARANCE, bg }
        storeSet(K.appear, S.appear)
        applyAppearance()
        syncUi()
        toast('已恢复默认参数', 1300)
      })
      $('#btnAppearDone', sheet).addEventListener('click', () => closeSheet())
      $('#btnGoApi', body).addEventListener('click', () => {
        storeSet(K.appear, S.appear)
        closeSheet(true)
        S.sheetOnClose = null
        openApiSettings()
      })
      S.sheetOnClose = () => { storeSet(K.appear, S.appear) }
    },
  })
}

/* ============================================================
   启动
   ============================================================ */
boot()
