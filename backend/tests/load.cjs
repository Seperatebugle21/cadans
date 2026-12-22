// Many people at once on the local backend. Start that with backend/local.sh up.
// Usage: node backend/tests/load.cjs [people] [rounds]
const { createHash, createHmac, randomBytes, randomUUID } = require('node:crypto')

const people = Number(process.argv[2] ?? 100)
const rounds = Number(process.argv[3] ?? 5)
const server = 'http://localhost:54321'
const encode = value => Buffer.from(JSON.stringify(value)).toString('base64url')
function token(claims) {
  const head = `${encode({ alg: 'HS256', typ: 'JWT' })}.${encode({ aud: 'authenticated', exp: Math.floor(Date.now() / 1000) + 3600, ...claims })}`
  return `${head}.${createHmac('sha256', 'local-test-secret-with-at-least-32-characters').update(head).digest('base64url')}`
}
const service = token({ role: 'service_role' })

const times = {}
const failures = {}
async function send(name, method, path, body, bearer) {
  const start = performance.now()
  const answer = await fetch(server + path, { method, headers: { 'content-type': 'application/json', authorization: `Bearer ${bearer}` }, body: body && JSON.stringify(body) })
  const text = await answer.text()
  ;(times[name] ??= []).push(performance.now() - start)
  if (!answer.ok) {
    const what = `${name}: ${answer.status} ${text.replace(/contains .*?\)/, '').slice(0, 160)}`
    failures[what] = (failures[what] ?? 0) + 1
    return null
  }
  return text ? JSON.parse(text) : null
}
const rpc = (person, name, body = {}) => send(name, 'POST', `/rest/v1/rpc/${name}`, body, person.token)

/** What a phone does when the app is opened after a workout: 20 encrypted items up, the new ones down, and a look at friends. */
async function visit(person, round) {
  const clock = `${String(Date.now()).padStart(15, '0')}-0000-${person.id.slice(0, 8)}`
  await rpc(person, 'push_items', { items: Array.from({ length: 20 }, () => ({ key: randomBytes(32).toString('hex'), clock, body: randomBytes(1500).toString('base64') })) })
  await rpc(person, 'pull_items', { after_seq: round * 20, max_items: 1000 })
  await rpc(person, 'share_moments', { items: [{ key: createHash('sha256').update(person.id + round).digest('hex'), kind: 'Strength', minutes: 45, day: new Date().toISOString().slice(0, 10), by_hand: false }] })
  await rpc(person, 'social_state')
}

async function main() {
  const all = []
  try {
    // Ten at a time: this measures people who use the app, not a crowd that signs up in the same second.
    while (all.length < people) {
      all.push(...await Promise.all(Array.from({ length: Math.min(10, people - all.length) }, async (_, i) => {
        const { id } = await send('make account', 'POST', '/auth/v1/admin/users', { email: `load-${randomUUID()}@example.com`, email_confirm: true }, service)
        return { id, name: `Tester ${all.length + i}`, token: token({ role: 'authenticated', sub: id }) }
      })))
    }
    await Promise.all(all.map(person => rpc(person, 'social_join', { name: person.name, minor: false })))
    await Promise.all(all.map(person => rpc(person, 'social_update', { name: person.name, minor: false, shares: true })))
    // Everybody has a friend, so the answers are not empty.
    for (let i = 0; i + 1 < all.length; i += 2) {
      await rpc(all[i], 'friend_ask', { code: await rpc(all[i + 1], 'friend_code') })
      await rpc(all[i + 1], 'friend_answer', { person: all[i].id, agrees: true })
    }
    const start = performance.now()
    for (const name of Object.keys(times)) delete times[name]
    await Promise.all(all.map(async person => { for (let round = 0; round < rounds; round++) await visit(person, round) }))
    const seconds = (performance.now() - start) / 1000
    const failed = Object.values(failures).reduce((sum, n) => sum + n, 0)
    const count = Object.values(times).reduce((sum, list) => sum + list.length, 0)
    console.log(`${people} people at the same moment, ${count} requests in ${seconds.toFixed(1)} s (${Math.round(count / seconds)} a second), ${failed} failed`)
    for (const [name, list] of Object.entries(times)) {
      list.sort((a, b) => a - b)
      const at = part => `${Math.round(list[Math.min(list.length - 1, Math.floor(list.length * part))])} ms`
      console.log(`${name.padEnd(14)} half within ${at(0.5)}, 95% within ${at(0.95)}, slowest ${at(1)}`)
    }
  } finally {
    for (const { id } of all) await fetch(`${server}/auth/v1/admin/users/${id}`, { method: 'DELETE', headers: { authorization: `Bearer ${service}` } })
    for (const [what, n] of Object.entries(failures)) console.error(`${n} times ${what}`)
  }
  if (Object.keys(failures).length) process.exitCode = 1
}
main().catch(error => { console.error(error); process.exitCode = 1 })
