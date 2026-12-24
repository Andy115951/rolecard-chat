import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { createHash } from 'node:crypto'
import { mkdtemp, readFile, readdir, rm } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join, relative, sep } from 'node:path'
import { test } from 'node:test'
import { en, zh } from './copy.mjs'
import { archive, previewFor, project, renderDownloads, validateRelease } from './distribution.mjs'

const run = {
  id: 123, run_number: 42, run_attempt: 2, head_branch: 'main', event: 'push',
  conclusion: 'success', status: 'completed', html_url: project + '/actions/runs/123',
}
const files = ['android', 'macos-arm64'].map((platform, i) => ({
  name: `rolecard-${platform}-test-42-2`, size_in_bytes: 200,
  expired: false, expires_at: `2030-01-0${i + 1}T00:00:00Z`,
}))
const now = Date.parse('2029-12-31T16:00:00Z')
const testing = { android: null, macos: null }

test('build both routes offline and emit only the expected, content-versioned files', async t => {
  const dir = await mkdtemp(join(tmpdir(), 'rolecard-web-'))
  t.after(() => rm(dir, { recursive: true, force: true }))
  execFileSync(process.execPath, ['build.mjs', dir], { cwd: import.meta.dirname })
  const outputs = await readdir(dir, { recursive: true, withFileTypes: true })
  const paths = outputs.filter(entry => entry.isFile()).map(entry => relative(dir, join(entry.parentPath, entry.name)).split(sep).join('/'))
  const screens = ['home', 'library', 'chat', 'settings', 'world', 'mac']
  const assets = ['styles.css', 'demo.js', 'assets/harbor.webp', 'assets/harbor-night.webp',
    'assets/icon.png', 'assets/preview-template.webp']
  for (const { locale } of [en, zh]) {
    for (const view of screens) {
      for (const mode of ['day', 'night']) assets.push(`assets/screens/${locale}-${view}-${mode}.webp`)
    }
  }
  assert.deepEqual(paths.sort(), ['index.html', 'en/index.html', ...assets].sort())
  for (const { locale, lang } of [en, zh]) {
    const page = locale === 'zh' ? 'index.html' : 'en/index.html'
    const html = await readFile(join(dir, page), 'utf8')
    assert.ok(html.includes(`<html lang="${lang}"`))
    assert.ok(html.includes(`class="language" href="${locale === 'zh' ? 'en/' : '../'}"`))
    assert.doesNotMatch(html, /undefined|\/releases|\.apk"|\.dmg"|file:\/\//)
    assert.equal(html.match(/class="screen-panel"/g)?.length, 5)
    assert.equal(html.match(/class="access"/g)?.length, 2)
    assert.equal(html.match(/<details>/g)?.length, 3)
    assert.equal(html.match(/href="[^"]+\/actions\/workflows\/verify-previews\.yml[^"]*"/g)?.length, 3)
    const ids = [...html.matchAll(/ id="([^"]+)"/g)].map(match => match[1])
    assert.equal(ids.length, new Set(ids).size)
    for (const id of ['features', 'showcase', 'experience', 'roadmap', 'get']) assert.ok(ids.includes(id), id)
    assert.ok(html.includes('property="og:title"'))
    for (const [, id] of html.matchAll(/href="#([^"]+)"/g)) assert.ok(ids.includes(id), id)
    for (const file of assets) {
      if (file.startsWith('assets/screens/') && !file.includes('/' + locale + '-')) continue
      const bytes = await readFile(join(dir, file))
      const key = createHash('sha256').update(bytes).digest('hex').slice(0, 12)
      assert.ok(html.includes((locale === 'zh' ? './' : '../') + file + '?v=' + key), file)
      if (file.endsWith('.webp')) assert.equal(bytes.toString('ascii', 8, 12), 'WEBP')
      if (file.startsWith('assets/screens/')) assert.ok(bytes.length < 125 * 1024, file)
    }
  }
})

test('both languages point to the successful run until the earlier expiry', () => {
  const preview = previewFor(run, files, now)
  assert.equal(preview.expiry, Date.parse(files[0].expires_at))
  for (const t of [en, zh]) {
    const html = renderDownloads(t, testing, preview, name => name)
    assert.equal(html.split(`href="${run.html_url}"`).length, 3)
    assert.ok(html.includes(`data-expires="${preview.expiry}"`))
    assert.ok(html.includes(`data-archive="${archive}"`))
    assert.ok(files.every(file => html.includes(file.name)))
  }
  assert.equal(previewFor(run, files, preview.expiry), null)
})

test('reject incomplete, expired, mismatched and non-main artifacts', () => {
  for (const change of [
    { head_branch: 'topic' }, { event: 'pull_request' }, { status: 'in_progress' },
    { conclusion: 'failure' }, { run_attempt: 3 }, { run_number: '42' }, { id: -1 },
    { html_url: 'https://example.org/actions/runs/123' },
  ]) assert.equal(previewFor({ ...run, ...change }, files, now), null)
  assert.equal(previewFor(run, files.slice(1), now), null)
  for (const change of [{ expired: true }, { size_in_bytes: 0 }, { expires_at: 'unknown' }]) {
    assert.equal(previewFor(run, [files[0], { ...files[1], ...change }], now), null)
  }
})

test('an installer requires a published project asset with a matching date and SHA-256', () => {
  const tag = 'v1.2.3-preview'
  const item = {
    tag, version: '1.2.3-preview', published: '2030-01-01', sha256: 'a'.repeat(64),
    url: project + '/releases/download/' + tag + '/example.apk',
  }
  const data = {
    tag_name: tag, draft: false, published_at: item.published + 'T10:00:00Z',
    assets: [{ state: 'uploaded', size: 1, browser_download_url: item.url, digest: 'sha256:' + item.sha256 }],
  }
  const fixture = name => {
    assert.equal(name, tag)
    return data
  }
  validateRelease('android', null, assert.fail)
  validateRelease('android', item, fixture)
  assert.throws(() => validateRelease('macos', item, fixture))
  assert.throws(() => validateRelease('android', { ...item, url: 'https://example.org/example.apk' }, fixture))
  assert.throws(() => validateRelease('android', { ...item, sha256: 'b'.repeat(64) }, fixture))
  assert.throws(() => validateRelease('android', { ...item, published: '2030-01-02' }, fixture))
  assert.throws(() => validateRelease('android', item, () => ({ ...data, draft: true })))
  const html = renderDownloads(en, { ...testing, android: item }, null, name => name)
  assert.ok(html.includes(item.url) && html.includes(item.sha256))
  assert.ok(html.includes('rolecard-macos-arm64-test-*'))
})
