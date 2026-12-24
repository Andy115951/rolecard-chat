import { execFileSync } from 'node:child_process'
import { icon, escapeHtml as esc } from './elements.mjs'

const repo = 'Andy115951/rolecard-chat'
export const project = 'https://github.com/' + repo
export const archive = project + '/actions/workflows/verify-previews.yml?query=branch%3Amain+event%3Apush+is%3Asuccess'
const platforms = {
  android: { prefix: 'rolecard-android-test-', extension: 'apk', glyph: 'phone' },
  macos: { prefix: 'rolecard-macos-arm64-test-', extension: 'dmg', glyph: 'desktop' },
}

const positiveInteger = value => Number.isSafeInteger(value) && value > 0

function api(endpoint) {
  return JSON.parse(execFileSync('gh', ['api', '--hostname', 'github.com', 'repos/' + repo + '/' + endpoint],
    { encoding: 'utf8', maxBuffer: 4 * 1024 * 1024 }))
}

// A test build is useful only while both artifacts are present and unexpired.
// Produce links to the build page, never to a temporary signed file URL.
export function previewFor(run, artifacts, now = Date.now()) {
  if (!run || !Array.isArray(artifacts) || ![run.id, run.run_number, run.run_attempt].every(positiveInteger) ||
      run.head_branch !== 'main' || run.event !== 'push' || run.conclusion !== 'success' ||
      run.status !== 'completed' ||
      run.html_url !== project + '/actions/runs/' + run.id) return null
  const names = {}
  let expiry = Infinity
  for (const [platform, { prefix }] of Object.entries(platforms)) {
    const name = prefix + run.run_number + '-' + run.run_attempt
    const file = artifacts.find(item => item?.name === name)
    if (!file || file.expired !== false || !positiveInteger(file.size_in_bytes) ||
        typeof file.expires_at !== 'string' || !Number.isFinite(Date.parse(file.expires_at))) return null
    expiry = Math.min(expiry, Date.parse(file.expires_at))
    names[platform] = name
  }
  return expiry > now ? { url: run.html_url, expiry, names } : null
}

export function currentPreview() {
  const runs = api('actions/workflows/verify-previews.yml/runs?branch=main&event=push&status=success&per_page=1')
  const run = runs.workflow_runs[0]
  if (!positiveInteger(run?.id)) throw new Error('No successful main build was found.')
  const current = previewFor(run, api('actions/runs/' + run.id + '/artifacts').artifacts)
  if (!current) throw new Error('The latest main build does not have two active test artifacts.')
  return current
}

export function validateRelease(platform, item, fetchRelease = tag => api('releases/tags/' + tag)) {
  if (item === null) return
  if (!item || !Object.hasOwn(platforms, platform)) throw new Error('Unknown release target')
  const { version, tag, published, url, sha256 } = item
  if (![version, tag, published, url, sha256].every(value => typeof value === 'string')) {
    throw new Error('Incomplete release configuration for ' + platform)
  }
  const file = url.split('/').pop()
  if (!/^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$/.test(version) ||
    !/^v\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$/.test(tag) ||
    !/^\d{4}-\d{2}-\d{2}$/.test(published) || !/^[a-f0-9]{64}$/.test(sha256) ||
    !/^[A-Za-z0-9._-]+$/.test(file) || !file.endsWith('.' + platforms[platform].extension) ||
    url !== project + '/releases/download/' + tag + '/' + file) {
    throw new Error('Invalid release configuration for ' + platform)
  }
  const record = fetchRelease(tag)
  const asset = record.assets.find(a => a.browser_download_url === url)
  if (record.draft !== false || record.tag_name !== tag || record.published_at?.slice(0, 10) !== published ||
      asset?.state !== 'uploaded' || !positiveInteger(asset.size) || asset.digest !== 'sha256:' + sha256) {
    throw new Error('Unverified release asset for ' + platform)
  }
}

export function renderDownloads(t, release, preview, docs) {
  const testing = Object.values(release).includes(null)
  const cards = Object.entries(platforms).map(([platform, config]) => {
    const android = platform === 'android'
    const item = release[platform]
    const name = android ? 'Android' : 'macOS'
    const info = android ? t.android : t.mac
    const note = item ? (android ? t.officialAndroid : t.officialMac) : (android ? t.androidTip : t.macTip)
    const code = preview?.names[platform] || config.prefix + '*'
    const fallback = config.prefix + '*'
    const button = item ? `<a class="button primary" href="${item.url}">
        ${icon('down')}${t.downloadFile} ${config.extension.toUpperCase()}
      </a>
      <details class="checksum">
        <summary>${t.checksum}</summary>
        <code>${item.sha256}</code>
        <button type="button" class="text-action" data-copy data-copied="${t.copied}">${t.copy}</button>
      </details>` :
      `<p class="filename">${t.file} <code data-pattern="${fallback}">${esc(code)}</code></p>
      <a class="button primary" data-archive="${archive}" data-alternative="${t.testLink}"
        href="${preview?.url || archive}"><span>${preview ? t.runLink : t.testLink}</span>${icon('out')}</a>
      <p class="access">${t.access}</p>`
    return `<article id="${platform}" class="download-card" tabindex="-1">
      <div class="platform">${icon(config.glyph)}<h3>${name}</h3>
        <span>${item ? `v${item.version} · <time datetime="${item.published}">${item.published}</time>` : t.preview}</span>
      </div>
      <p class="requirement">${info}</p><p class="install-note">${note}</p>
      ${button}
    </article>`
  })
  return `<section class="section shell downloads" id="get" aria-labelledby="download-title"
    ${preview ? `data-expires="${preview.expiry}"` : ''}>
    <div class="section-intro"><h2 id="download-title">${t.download}</h2>${testing ? `<p data-expired="${esc(t.expired)}">${t.testNote}</p>` : ''}</div>
    <div class="platforms">${cards.join('')}</div>
    <div class="guide-links">
      <a class="text-action" href="${docs('PREVIEW-INSTALL')}">${t.guide} ${icon('out')}</a>
      ${testing ? `<a class="text-action" href="${archive}">${t.runFallback} ${icon('out')}</a>` : ''}
    </div>
  </section>`
}
