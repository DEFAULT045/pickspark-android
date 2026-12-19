import fs from 'fs'
import path from 'path'
import { pathToFileURL } from 'url'
const HERE = path.dirname(new URL(import.meta.url).pathname)
const core = await import(pathToFileURL(path.join(HERE, '../src/core.js')).href)
const PUB = path.join(HERE, '../public/data')
const tagsData = JSON.parse(fs.readFileSync(path.join(PUB, 'tags_cn.json'), 'utf8'))
const extra = JSON.parse(fs.readFileSync(path.join(PUB, 'chars_extra.json'), 'utf8'))
const charsApp = JSON.parse(fs.readFileSync(path.join(PUB, 'chars_app.json'), 'utf8'))
const lib = core.buildLibrary(tagsData, extra, charsApp, [])
const cases = JSON.parse(fs.readFileSync(path.join(HERE, 'cases.json'), 'utf8'))
const golden = JSON.parse(fs.readFileSync(path.join(HERE, 'golden.json'), 'utf8'))
const out = { generate: {}, parse: {}, guard: {}, sanitize: {} }
for (const c of cases.generate) {
  const req = JSON.parse(JSON.stringify(c.req))
  const { req: req2, res } = core.prepareGenerate(req, lib, charsApp, tagsData)
  out.generate[c.name] = res
}
for (let i = 0; i < cases.parse.length; i++) out.parse[String(i)] = core.parseText(cases.parse[i], lib, core.getIdx())
for (let i = 0; i < cases.guard.length; i++) out.guard[String(i)] = core.buildCharGuard(cases.guard[i], lib)
for (let i = 0; i < cases.sanitize.length; i++) out.sanitize[String(i)] = core.sanitizeNsfwText(cases.sanitize[i], tagsData)
fs.writeFileSync(path.join(HERE, 'js_out.json'), JSON.stringify(out, null, 1))
let bad = 0
function cmp(label, a, b) {
  if (JSON.stringify(a) === JSON.stringify(b)) return
  bad++
  console.log('DIFF', label)
  if (typeof a === 'string' || typeof b === 'string') {
    console.log('  PY:', JSON.stringify(b).slice(0, 600))
    console.log('  JS:', JSON.stringify(a).slice(0, 600))
  } else {
    console.log('  PY:', JSON.stringify(b).slice(0, 800))
    console.log('  JS:', JSON.stringify(a).slice(0, 800))
  }
}
for (const name of Object.keys(golden.generate)) {
  const g = golden.generate[name], j = out.generate[name]
  for (const k of ['moss','neg_moss','neg_zh','wai','neg','pony','neg_pony','krea','neg_krea','anima','neg_anima','negLevel','note']) {
    if (JSON.stringify(g[k]) !== JSON.stringify(j[k])) {
      bad++
      console.log(`DIFF generate/${name}/${k}`)
      console.log('  PY:', JSON.stringify(g[k]).slice(0, 700))
      console.log('  JS:', JSON.stringify(j[k]).slice(0, 700))
    }
  }
}
for (const i of Object.keys(golden.parse)) {
  const g = golden.parse[i], j = out.parse[i]
  // compare chars fields & tags
  const norm = (d) => JSON.stringify({ chars: (d.chars||[]).map(c => ({zh:c.zh,name:c.name,tag:c.tag,features:c.features,features_en:c.features_en,desc:c.desc,app:c.app||null})), tags: d.tags })
  if (norm(g) !== norm(j)) { bad++; console.log('DIFF parse', i); console.log('  PY:', norm(g).slice(0,900)); console.log('  JS:', norm(j).slice(0,900)) }
}
for (const i of Object.keys(golden.guard)) cmp('guard/'+i, out.guard[i], golden.guard[i])
for (const i of Object.keys(golden.sanitize)) cmp('sanitize/'+i, out.sanitize[i], golden.sanitize[i])
console.log(bad ? `TOTAL DIFFS: ${bad}` : 'ALL MATCH')
