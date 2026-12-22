// Uses the moderation page in a real browser, against the local backend. Start that with backend/local.sh up.
// Usage: node backend/tests/admin.cjs [folder for pictures]
const { execFileSync } = require('node:child_process')
const { createHmac, randomUUID } = require('node:crypto')
const { readFileSync } = require('node:fs')
const { createServer } = require('node:http')
const { join } = require('node:path')
const assert = require('node:assert/strict')
const { chromium } = require(process.env.PLAYWRIGHT ?? 'playwright')

const server = 'http://localhost:54321'
const password = 'a-long-test-password'
const encode = value => Buffer.from(JSON.stringify(value)).toString('base64url')
const head = `${encode({ alg: 'HS256', typ: 'JWT' })}.${encode({ role: 'service_role', aud: 'authenticated', exp: Math.floor(Date.now() / 1000) + 3600 })}`
const service = `${head}.${createHmac('sha256', 'local-test-secret-with-at-least-32-characters').update(head).digest('base64url')}`

async function send(method, path, body, token) {
  const answer = await fetch(server + path, { method, headers: { 'content-type': 'application/json', authorization: `Bearer ${token}` }, body: body && JSON.stringify(body) })
  const text = await answer.text()
  assert.ok(answer.ok, `${path}: ${text}`)
  return text ? JSON.parse(text) : null
}

async function person(name) {
  const email = `admin-${name.replace(/\W/g, '')}-${randomUUID()}@example.com`.toLowerCase()
  const { id } = await send('POST', '/auth/v1/admin/users', { email, password, email_confirm: true }, service)
  const { access_token: token } = await send('POST', '/auth/v1/token?grant_type=password', { email, password }, service)
  return { id, email, token, call: (what, body = {}) => send('POST', `/rest/v1/rpc/${what}`, body, token) }
}

async function main() {
  const people = await Promise.all(['Moderator', 'Anna', 'Bram'].map(person))
  const [moderator, anna, bram] = people
  const name = `Bram <b>${bram.id.slice(0, 6)}`
  const sql = text => execFileSync('docker', ['compose', 'exec', '-T', '-e', 'PGPASSWORD=local-test-only', 'db', 'psql', '-h', 'localhost', '-U', 'postgres', '-d', 'postgres', '-c', text], { cwd: join(__dirname, '..') })
  const page = createServer((_, answer) => answer.setHeader('content-type', 'text/html').end(readFileSync(join(__dirname, '../../admin/index.html')))).listen(0, '127.0.0.1')
  const browser = await chromium.launch({ executablePath: process.env.CHROME })
  try {
    const nasty = '<img src=x onerror="document.title=1">'
    await anna.call('social_join', { name: 'Anna', minor: false })
    await bram.call('social_join', { name, minor: true })
    await anna.call('friend_ask', { code: await bram.call('friend_code') })
    await bram.call('friend_answer', { person: anna.id, agrees: true })
    await anna.call('person_report', { person: bram.id, reason: 'harassment', note: nasty })
    await anna.call('send_feedback', { kind: 'idea', message: 'A graph of my longest streak', about: 'Cadans test' })
    sql(`insert into app.moderator values ('${moderator.id}')`)

    const tab = await browser.newPage({ viewport: { width: 900, height: 1100 }, deviceScaleFactor: 2, colorScheme: 'light' })
    const errors = []
    tab.on('pageerror', error => errors.push(error.message))
    await tab.goto(`http://127.0.0.1:${page.address().port}/`)
    const signIn = async (email, secret) => {
      await tab.getByLabel('Address of the Supabase project').fill(server)
      await tab.getByLabel('Public key of the project').fill('local')
      await tab.getByLabel('E-mail address').fill(email)
      await tab.getByLabel('Password').fill(secret)
      await tab.getByRole('button', { name: 'Sign in' }).click()
    }
    await signIn(anna.email, 'not-the-password')
    await tab.getByText('Wrong e-mail address or password.').waitFor()
    await signIn(anna.email, password)
    await tab.getByText('This account is not a moderator.').waitFor()
    assert.equal(await tab.getByRole('heading', { name: 'Reports' }).isVisible(), false)

    await signIn(moderator.email, password)
    const report = tab.locator('#reports article').filter({ hasText: name })
    await report.getByText('Somebody under 18 is involved').waitFor()
    await report.getByText(nasty).waitFor()
    assert.equal(await tab.title(), 'Cadans moderation', 'what people type never runs')
    await report.getByLabel('Decision').selectOption('suspension')
    const decide = report.getByRole('button', { name: 'Decide' })
    assert.equal(await decide.isDisabled(), true, 'a decision needs a reason')
    await report.getByLabel('Reason').fill('You kept bothering somebody who asked you to stop.')
    await report.getByLabel('Number of days').fill('3')
    if (process.argv[2]) await tab.screenshot({ path: join(process.argv[2], 'admin.png'), fullPage: true })
    await decide.click()
    await report.waitFor({ state: 'detached' })

    const [decision] = (await bram.call('social_state')).decisions
    assert.equal(decision.kind, 'suspension')
    assert.ok(Math.abs(Date.parse(decision.until) - Date.now() - 3 * 86400e3) < 60e3)
    await bram.call('decision_appeal', { decision: decision.id, note: 'That was my little brother.' })
    await tab.getByRole('button', { name: 'Refresh' }).click()
    const appeal = tab.locator('#appeals article').filter({ hasText: 'That was my little brother.' })
    await appeal.getByLabel('Answer').fill('Thank you for explaining, that is clear.')
    await appeal.getByRole('button', { name: 'Take the decision back' }).click()
    await appeal.waitFor({ state: 'detached' })
    const after = await bram.call('social_state')
    assert.equal(after.decisions[0].overturned, true)
    assert.equal(after.me.suspended, false)

    // A reported post with a photo. Only anna can have one, because bram is under 18.
    const file = `${anna.id}/${randomUUID()}.jpg`
    const pixel = Buffer.from('/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDABQODxIPDRQSEBIXFRQYHjIhHhwcHj0sLiQySUBMS0dARkVQWnNiUFVtVkVGZIhlbXd7gYKBTmCNl4x9lnN+gXz/2wBDARUXFx4aHjshITt8U0ZTfHx8fHx8fHx8fHx8fHx8fHx8fHx8fHx8fHx8fHx8fHx8fHx8fHx8fHx8fHx8fHx8fHz/wAARCAAIAAgDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwCCiiiuA9g//9k=', 'base64')
    const sent = await fetch(`${server}/storage/v1/object/media/${file}`, { method: 'POST', headers: { authorization: 'Bearer ' + anna.token, 'content-type': 'image/jpeg' }, body: pixel })
    assert.equal(sent.status, 200, await sent.text())
    const post = await anna.call('post_create', { body: nasty, card: null, media: file, width: 1, height: 1, circle: null, challenge: null })
    await bram.call('content_report', { post, comment: null, reason: 'content', note: `Look, ${bram.email}` })
    await tab.getByRole('button', { name: 'Refresh' }).click()
    const content = tab.locator('#reports article').filter({ hasText: `Look, ${bram.email}` })
    await content.locator('blockquote').getByText(nasty).waitFor()
    await content.getByRole('button', { name: 'Show the photo or video' }).click()
    await content.getByAltText('The reported photo').waitFor()
    await content.getByLabel('Decision').selectOption('removal')
    await content.getByLabel('Reason').fill('This does not belong between friends.')
    await content.getByRole('button', { name: 'Decide' }).click()
    await content.waitFor({ state: 'detached' })
    assert.equal(await bram.call('post_open', { post }), null, 'a removed post is gone')
    assert.equal(await tab.title(), 'Cadans moderation', 'what people type never runs')

    const idea = tab.locator('#feedback article').filter({ hasText: 'A graph of my longest streak' })
    await idea.getByRole('button', { name: 'Done' }).click()
    await idea.waitFor({ state: 'detached' })

    await tab.reload()
    assert.equal(await tab.getByLabel('Password').isVisible(), true, 'reloading signs out')
    assert.equal(await tab.getByLabel('Address of the Supabase project').inputValue(), server)
    assert.deepEqual(errors, [])
    console.log('ok: the moderation page works')
  } finally {
    await browser.close()
    page.close()
    sql(`delete from app.report where reporter = '${anna.id}'`)
    for (const { id } of people) await send('DELETE', `/auth/v1/admin/users/${id}`, undefined, service)
  }
}

main().catch(error => { console.error(error); process.exitCode = 1 })
