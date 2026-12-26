// Uses the page for friends (docs/index.html) in a real browser, with an answer of GitHub made up here.
// Usage: node tools/test_page.cjs [folder for pictures]
const { readFileSync } = require('node:fs')
const { createServer } = require('node:http')
const { extname, join } = require('node:path')
const assert = require('node:assert/strict')
const { chromium } = require(process.env.PLAYWRIGHT ?? 'playwright')

const root = join(__dirname, '../docs')
const pictures = process.argv[2]
const kinds = { '.html': 'text/html', '.css': 'text/css', '.js': 'text/javascript', '.svg': 'image/svg+xml', '.jpg': 'image/jpeg', '.mp4': 'video/mp4', '.woff2': 'font/woff2' }
const news = { English: 'More and better', Nederlands: 'Meer en beter', Français: 'Plus et mieux', Deutsch: 'Mehr und besser' }
const release = {
  tag_name: 'v9.8.7',
  published_at: '2027-02-03T10:00:00Z',
  assets: [{ name: 'cadans.ipa', size: 142_239_216 }, { name: 'cadans.apk', size: 204_074_113 }],
  // The same shape as tools/release.py writes.
  body: Object.entries(news).map(([name, line]) => `### ${name}\n\n- ${line}\n- <b>2</b>`).join('\n\n') + '\n\n---\n\n**Android:** open it.\n- not news',
}
const phones = {
  iphone: 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.6 Mobile/15E148 Safari/604.1',
  android: 'Mozilla/5.0 (Linux; Android 16; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Mobile Safari/537.36',
  desk: 'Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36',
}

async function main() {
  const server = createServer((request, response) => {
    const path = join(root, new URL(request.url, 'http://x').pathname.replace(/\/$/, '/index.html'))
    try {
      const body = readFileSync(path)
      response.writeHead(200, { 'content-type': kinds[extname(path)] ?? 'text/plain' }).end(body)
    } catch {
      response.writeHead(404).end()
    }
  })
  await new Promise(ready => server.listen(0, ready))
  const address = `http://localhost:${server.address().port}/`
  const browser = await chromium.launch(process.env.CHROME ? { executablePath: process.env.CHROME } : {})

  /** Opens the page as somebody with this phone and language. Everything that goes wrong in the browser fails the test. */
  async function open(kind, locale, size, { online = true, dark = false, script = true } = {}) {
    const context = await browser.newContext({ userAgent: phones[kind], locale, viewport: size, colorScheme: dark ? 'dark' : 'light', reducedMotion: 'reduce', javaScriptEnabled: script, permissions: ['clipboard-read', 'clipboard-write'] })
    const page = await context.newPage()
    page.wrong = []
    page.on('pageerror', error => page.wrong.push(error.message))
    page.on('console', line => { if (line.type() === 'error' && online) page.wrong.push(line.text()) })
    page.on('request', request => { if (!request.url().startsWith(address) && !request.url().startsWith('https://api.github.com/')) page.wrong.push(`asks ${request.url()}`) })
    await page.route('https://api.github.com/**', route => online ? route.fulfill({ json: release, headers: { 'access-control-allow-origin': '*' } }) : route.abort())
    await page.goto(address)
    await page.evaluate(() => document.fonts.ready)
    if (online && script) await page.locator('#version').waitFor()
    return page
  }

  async function close(page) {
    assert.deepEqual(page.wrong, [])
    await page.context().close()
  }

  // Every language says everything, at every width, without anything that sticks out.
  let words
  for (const [locale, name, version] of [['en-GB', 'English', 'Version 9.8.7 · 3 February 2027'], ['nl-BE', 'Nederlands', 'Versie 9.8.7 · 3 februari 2027'], ['fr-BE', 'Français', 'Version 9.8.7 · 3 février 2027'], ['de-DE', 'Deutsch', 'Version 9.8.7 · 3. Februar 2027']]) {
    for (const width of [320, 390, 768, 1280]) {
      const page = await open('iphone', locale, { width, height: 844 })
      assert.equal(await page.locator('html').getAttribute('lang'), locale.slice(0, 2))
      assert.equal((await page.locator('#version').innerText()).replace(/^Version 9.8.7 · February 3, 2027$/, 'Version 9.8.7 · 3 February 2027'), version)
      assert.deepEqual(await page.locator('#news-list li').allInnerTexts(), [news[name], '<b>2</b>'])
      const texts = await page.locator('[data-text]').evaluateAll(parts => parts.map(part => part.textContent))
      assert.ok(texts.every(one => one && !one.includes('undefined') && !one.includes('{')))
      if (locale === 'en-GB') words = texts
      else assert.ok(texts.filter((one, n) => one === words[n]).length <= 1, `${name} has English in it`)
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), `${name} is too wide at ${width}`)
      const small = await page.locator('main a:visible, main button:visible, nav select, .links a').evaluateAll(parts => parts.filter(part => part.getBoundingClientRect().height < 44).map(part => part.textContent))
      assert.deepEqual(small, [], 'too small for a finger')
      if (pictures && (width === 390 || width === 1280) && locale === 'nl-BE') await page.screenshot({ path: join(pictures, `page-${width}.png`), fullPage: true })
      await close(page)
    }
  }

  // Each phone gets its own way first, and can still find the other.
  for (const [kind, other] of [['iphone', 'android'], ['android', 'iphone']]) {
    const page = await open(kind, 'nl-BE', { width: 390, height: 844 }, { dark: true })
    assert.equal(await page.locator('.big').first().getAttribute('data-phone'), kind)
    assert.ok(await page.locator(`#${kind}`).isVisible() && await page.locator(`#${other}`).isHidden())
    await page.locator(`#tab-${kind}`).press('ArrowRight')
    assert.ok(await page.locator(`#${other}`).isVisible() && await page.locator(`#${kind}`).isHidden())
    if (pictures) await page.screenshot({ path: join(pictures, `page-dark-${kind}.png`), fullPage: true })
    await close(page)
  }

  const page = await open('iphone', 'nl-BE', { width: 390, height: 844 })
  await page.getByRole('button', { name: 'Kopieer' }).first().click()
  await page.getByRole('button', { name: 'Gekopieerd' }).waitFor()
  const source = await page.evaluate(() => navigator.clipboard.readText())
  // The address on the page is the one that tools/release.py writes in the source.
  const tool = readFileSync(join(__dirname, 'release.py'), 'utf8')
  const site = `https://github.com/${tool.match(/^REPO = "(.+)"$/m)[1]}/releases/latest/download`
  assert.equal(source, `${site}/source.json`)
  for (const link of await page.locator('#apps a').evaluateAll(links => links.map(link => link.getAttribute('href')))) assert.ok(decodeURIComponent(link).endsWith(source), link)
  assert.equal(await page.locator('#scarlet').textContent(), `${site}/scarlet.json`)
  assert.equal(await page.locator('#iphone .file').getAttribute('href'), `${site}/cadans.ipa`)
  assert.equal(await page.locator('#android .file').getAttribute('href'), `${site}/cadans.apk`)
  assert.equal(await page.locator('#size-ipa').textContent(), '142 MB')
  await page.locator('#language').selectOption('fr')
  assert.equal(await page.locator('#install h2').innerText(), 'Installe-la sur ton téléphone')
  assert.equal(await page.locator('#news-title').innerText(), 'Nouveau dans la 9.8.7')
  await page.locator('video').evaluate(film => { film.muted = true; return film.play() })
  await page.waitForFunction(() => document.querySelector('video').currentTime > 0.2)
  assert.ok(Math.abs(await page.locator('video').evaluate(film => film.duration) - 111.5) < 1)
  await close(page)

  // Without an answer of GitHub, and even without any script, somebody still gets the app.
  const alone = await open('android', 'de-DE', { width: 390, height: 844 }, { online: false })
  assert.ok(await alone.locator('#news').isHidden() && await alone.locator('#version').isHidden())
  assert.equal(await alone.locator('#android .file').getAttribute('href'), `${site}/cadans.apk`)
  await close(alone)
  const plain = await open('desk', 'nl-BE', { width: 1280, height: 844 }, { script: false })
  assert.ok(await plain.locator('#iphone .file').isVisible() && await plain.locator('#android .file').isVisible())
  await close(plain)

  await browser.close()
  server.close()
  console.log('The page for friends works')
}

main().catch(error => { console.error(error); process.exit(1) })
