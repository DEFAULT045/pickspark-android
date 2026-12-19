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
const cases = JSON.parse(fs.readFileSync(path.join(HERE, 'fuzz_cases.json'), 'utf8'))
const golden = JSON.parse(fs.readFileSync(path.join(HERE, 'fuzz_golden.json'), 'utf8'))
let bad = 0
for (const c of cases.generate) {
  const { res } = core.prepareGenerate(JSON.parse(JSON.stringify(c.req)), lib, charsApp, tagsData)
  const g = golden.generate[c.name]
  for (const k of ['moss','neg_moss','neg_zh','wai','neg','pony','neg_pony','krea','neg_krea','anima','neg_anima','negLevel','note']) {
    if (JSON.stringify(g[k]) !== JSON.stringify(res[k])) {
      bad++
      console.log(`DIFF ${c.name}/${k}`)
      console.log('  PY:', JSON.stringify(g[k]).slice(0,500))
      console.log('  JS:', JSON.stringify(res[k]).slice(0,500))
      break
    }
  }
}
for (let i = 0; i < cases.parse.length; i++) {
  const j = core.parseText(cases.parse[i], lib, core.getIdx())
  const g = golden.parse[String(i)]
  const norm = (d) => JSON.stringify({ chars: (d.chars||[]).map(c => ({zh:c.zh,name:c.name,tag:c.tag,features:c.features,features_en:c.features_en,desc:c.desc,app:c.app||null})), tags: d.tags })
  if (norm(g) !== norm(j)) { bad++; console.log('DIFF parse', i); console.log(' PY:', norm(g).slice(0,600)); console.log(' JS:', norm(j).slice(0,600)) }
}
for (let i = 0; i < cases.polish.length; i++) {
  const c = cases.polish[i]
  const j = core.polishModelOutput(c.raw, c.names, c.hint)
  if (j !== golden.polish[i].out) { bad++; console.log('DIFF polish', i); console.log(' PY:', JSON.stringify(golden.polish[i].out)); console.log(' JS:', JSON.stringify(j)) }
}
console.log(bad ? `FUZZ DIFFS: ${bad}` : 'FUZZ ALL MATCH')
