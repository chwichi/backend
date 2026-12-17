// 가현이 만든 체크리스트 후보 엑셀(활동·장소·음식)에서 "임시(draft) 카탈로그" 마이그레이션 SQL을 만든다.
//
// 사용법 (backend 폴더에서):
//   node tools/catalog/generate-draft-catalog.mjs --act 활동.xlsx --place 장소.xlsx --food 음식.xlsx
//
// 규칙
// - 상위 묶음(group_code) = 활동(ACT)·장소(PLC)·음식(FOD) 3개. 퀘스트·코인의 "카테고리" 단위는 이 상위 묶음이다.
// - 카테고리 = 엑셀 C열 "분야" (활동 12 + 장소 13 + 음식 15 = 40개). D열 "카테고리"는 쓰지 않는다.
// - 항목 = 분야마다 per-category개(기본 10). D열 카테고리를 번갈아 가며 엑셀 순서대로 뽑아 한쪽에 몰리지 않게 한다.
//   같은 입력이면 항상 같은 결과가 나온다.
// - 항목 ID(code)와 이름은 엑셀 값 그대로. 카테고리 코드는 C-ACT-01, C-PLC-01, C-FOD-01처럼 분야 순서대로 붙인다(엑셀에는 없음).
// - 확정 카탈로그가 나오면 이 파일의 결과(V4)를 확정 내용으로 교체하고 DB를 새로 만든다(출시 전에만 가능).
//
// 외부 라이브러리 없이 xlsx(zip)를 직접 읽는다. 읽기만 하고 엑셀 파일은 바꾸지 않는다.
import { readFileSync, writeFileSync } from 'node:fs'
import { inflateRawSync } from 'node:zlib'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const here = dirname(fileURLToPath(import.meta.url))
const args = Object.fromEntries(
  process.argv.slice(2).reduce((acc, token, i, all) => {
    if (token.startsWith('--')) acc.push([token.slice(2), all[i + 1]])
    return acc
  }, []),
)
const perCategory = Number(args['per-category'] ?? 10)
const version = args.version ?? 'draft-v1'
const out = resolve(args.out ?? resolve(here, '../../src/main/resources/db/migration/V4__draft_catalog.sql'))
const SORT_BASE = 100 // 개발용 샘플(sort_order 1·2) 뒤에 오도록
const KINDS = [
  { key: 'act', prefix: 'ACT', label: '활동' },
  { key: 'place', prefix: 'PLC', label: '장소' },
  { key: 'food', prefix: 'FOD', label: '음식' },
]
for (const kind of KINDS) {
  if (!args[kind.key]) {
    console.error(`--${kind.key} <${kind.label} 엑셀 경로>가 필요합니다.`)
    process.exit(1)
  }
}

/** zip(xlsx)에서 파일 하나를 꺼냄 */
function readZipEntry(buffer, wanted) {
  let eocd = buffer.length - 22
  while (eocd >= 0 && buffer.readUInt32LE(eocd) !== 0x06054b50) eocd--
  if (eocd < 0) throw new Error('xlsx(zip) 형식이 아닙니다.')
  const count = buffer.readUInt16LE(eocd + 10)
  let pos = buffer.readUInt32LE(eocd + 16)
  for (let i = 0; i < count; i++) {
    if (buffer.readUInt32LE(pos) !== 0x02014b50) throw new Error('zip 구조가 올바르지 않습니다.')
    const method = buffer.readUInt16LE(pos + 10)
    const compSize = buffer.readUInt32LE(pos + 20)
    const nameLen = buffer.readUInt16LE(pos + 28)
    const extraLen = buffer.readUInt16LE(pos + 30)
    const commentLen = buffer.readUInt16LE(pos + 32)
    const localOffset = buffer.readUInt32LE(pos + 42)
    const name = buffer.toString('utf8', pos + 46, pos + 46 + nameLen)
    if (name === wanted) {
      const dataStart = localOffset + 30 + buffer.readUInt16LE(localOffset + 26) + buffer.readUInt16LE(localOffset + 28)
      const data = buffer.subarray(dataStart, dataStart + compSize)
      return (method === 8 ? inflateRawSync(data) : data).toString('utf8')
    }
    pos += 46 + nameLen + extraLen + commentLen
  }
  return null
}

const unescapeXml = (s) =>
  s.replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&amp;/g, '&')

/** 첫 번째 시트의 행을 {열 글자: 값} 목록으로 읽음 */
function readRows(path) {
  const buffer = readFileSync(path)
  const strip = (xml) => xml.replace(/<(\/?)x:/g, '<$1')
  const sharedXml = readZipEntry(buffer, 'xl/sharedStrings.xml')
  const shared = sharedXml
    ? [...strip(sharedXml).matchAll(/<si>([\s\S]*?)<\/si>/g)].map((m) =>
        unescapeXml([...m[1].matchAll(/<t[^>]*>([\s\S]*?)<\/t>/g)].map((x) => x[1]).join('')),
      )
    : []
  const sheet = readZipEntry(buffer, 'xl/worksheets/sheet1.xml')
  if (!sheet) throw new Error(`${path}: 첫 번째 시트(sheet1)를 찾지 못했습니다.`)
  const rows = []
  for (const row of strip(sheet).matchAll(/<row [^>]*>([\s\S]*?)<\/row>/g)) {
    const cells = {}
    for (const c of row[1].matchAll(/<c r="([A-Z]+)\d+"([^>]*?)(?:\/>|>([\s\S]*?)<\/c>)/g)) {
      const type = (c[2].match(/t="(\w+)"/) ?? [])[1]
      const body = c[3] ?? ''
      const inline = body.match(/<is>[\s\S]*?<t[^>]*>([\s\S]*?)<\/t>/)
      const v = body.match(/<v>([\s\S]*?)<\/v>/)
      const value = inline ? unescapeXml(inline[1]) : v ? (type === 's' ? shared[Number(v[1])] : unescapeXml(v[1])) : ''
      if (value !== '') cells[c[1]] = value
    }
    if (Object.keys(cells).length) rows.push(cells)
  }
  return rows
}

const sqlText = (s) => `'${s.replace(/'/g, "''")}'`
const categories = []
const items = []

for (const kind of KINDS) {
  const rows = readRows(args[kind.key])
  const headerAt = rows.findIndex((r) => r.B === '항목 ID' && r.C === '분야' && r.E === '항목명')
  if (headerAt < 0) throw new Error(`${args[kind.key]}: "항목 ID / 분야 / 항목명" 머리글 행을 찾지 못했습니다.`)
  const data = rows.slice(headerAt + 1).filter((r) => r.B && r.C && r.E)
  const fields = new Map() // 분야 → (D열 카테고리 → 항목 목록), 엑셀 등장 순서 유지
  for (const r of data) {
    if (!fields.has(r.C)) fields.set(r.C, new Map())
    const groups = fields.get(r.C)
    if (!groups.has(r.D)) groups.set(r.D, [])
    groups.get(r.D).push(r)
  }
  let n = 0
  for (const [field, groups] of fields) {
    n++
    const code = `C-${kind.prefix}-${String(n).padStart(2, '0')}`
    categories.push({ code, name: field, kind: kind.label, group: kind.prefix })
    const queues = [...groups.values()].map((list) => [...list])
    const picked = []
    while (picked.length < perCategory && queues.some((q) => q.length)) {
      for (const q of queues) {
        if (picked.length >= perCategory) break
        if (q.length) picked.push(q.shift())
      }
    }
    picked.sort((a, b) => a.B.localeCompare(b.B))
    for (const r of picked) items.push({ category: code, code: r.B, name: r.E })
  }
}

const codes = new Set()
for (const it of items) {
  if (codes.has(it.code)) throw new Error(`항목 ID 중복: ${it.code}`)
  codes.add(it.code)
}

const lines = []
lines.push(`-- 임시(draft) 카탈로그: 가현의 체크리스트 후보 엑셀에서 분야(C열)별 ${perCategory}개씩 뽑은 것 (카테고리 ${categories.length}개, 항목 ${items.length}개)`)
lines.push('-- tools/catalog/generate-draft-catalog.mjs로 만든 파일이라 손으로 고치지 말고 스크립트를 다시 실행할 것')
lines.push('-- 확정 카탈로그가 나오면 이 파일을 확정 내용으로 교체하고 DB를 새로 만든다 (출시 전에만 가능. 사용자 기록이 생긴 뒤에는 V5로 추가)')
lines.push('-- 카테고리 = 엑셀 "분야", 항목 ID·이름 = 엑셀 값 그대로, 카테고리 코드는 임시 부여, 항목 선별은 미검토 상태의 후보 중 자동 선택')
lines.push('')
lines.push('-- 상위 묶음: 활동(ACT)·장소(PLC)·음식(FOD). 개발용 샘플 카테고리가 이미 있는 DB도 같은 묶음으로 맞춤')
lines.push('ALTER TABLE category ADD COLUMN group_code VARCHAR(10);')
lines.push("UPDATE category SET group_code = 'ACT' WHERE code = 'C-ACT';")
lines.push("UPDATE category SET group_code = 'FOD' WHERE code = 'C-FOOD';")
lines.push('')
lines.push('-- 개발용 샘플(id 1·2번 등)과 id가 겹치지 않게 번호를 띄워서 시작')
lines.push("SELECT setval('category_id_seq', GREATEST((SELECT last_value FROM category_id_seq), 1000));")
lines.push("SELECT setval('item_id_seq', GREATEST((SELECT last_value FROM item_id_seq), 10000));")
lines.push('')
lines.push('INSERT INTO category (code, name, group_code, sort_order, catalog_version) VALUES')
lines.push(
  categories
    .map((c, i) => `    (${sqlText(c.code)}, ${sqlText(c.name)}, ${sqlText(c.group)}, ${SORT_BASE + i + 1}, ${sqlText(version)})`)
    .join(',\n') + ';',
)
lines.push('')
lines.push('INSERT INTO item (category_id, code, name, catalog_version)')
lines.push(`SELECT c.id, v.code, v.name, ${sqlText(version)}`)
lines.push('FROM (VALUES')
lines.push(items.map((it) => `    (${sqlText(it.category)}, ${sqlText(it.code)}, ${sqlText(it.name)})`).join(',\n'))
lines.push(') AS v (category_code, code, name)')
lines.push('JOIN category c ON c.code = v.category_code')
lines.push('ORDER BY v.code;')
lines.push('')
lines.push('ALTER TABLE category ALTER COLUMN group_code SET NOT NULL;')
writeFileSync(out, lines.join('\n') + '\n', 'utf8')
console.log(`카테고리 ${categories.length}개, 항목 ${items.length}개 → ${out}`)
