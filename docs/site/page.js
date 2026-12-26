"use strict"
const find = id => document.getElementById(id)
const all = what => [...document.querySelectorAll(what)]
const english = Object.fromEntries(all("[data-text]").map(part => [part.dataset.text, part.textContent]))
const names = { en: "English", nl: "Nederlands", fr: "Français", de: "Deutsch" }
const phone = /android/i.test(navigator.userAgent) ? "android" : /iphone|ipad|ipod/i.test(navigator.userAgent) || (/mac/i.test(navigator.userAgent) && navigator.maxTouchPoints > 1) ? "iphone" : null
let language = "en"
let release = null

const text = (key, values = {}) => (texts[language][key] ?? english[key] ?? texts.en[key]).replace(/\{(\w+)\}/g, (_, name) => values[name])

function speak(chosen) {
  language = chosen
  document.documentElement.lang = chosen
  find("language").value = chosen
  for (const part of all("[data-text]")) part.textContent = text(part.dataset.text)
  for (const picture of all("[data-alt]")) picture.alt = text(picture.dataset.alt)
  for (const part of all("[data-label]")) part.setAttribute("aria-label", text(part.dataset.label))
  tell()
}

/** What GitHub says about the newest version. Without it, every link on the page still works. */
function tell() {
  if (!release) return
  const version = release.tag_name.replace(/^v/, "")
  const date = new Date(release.published_at).toLocaleDateString(language === "nl" ? "nl-BE" : language, { day: "numeric", month: "long", year: "numeric" })
  find("version").textContent = text("version", { version, date })
  find("version").hidden = false
  for (const kind of ["ipa", "apk"]) {
    const file = release.assets.find(asset => asset.name === `cadans.${kind}`)
    if (file) find(`size-${kind}`).textContent = `${Math.round(file.size / 1e6)} MB`
  }
  for (const link of all("[data-at]")) link.href = `https://github.com/Seperatebugle21/cadans/${link.dataset.at.replace("*", release.tag_name)}`
  // tools/release.py writes the news of every language under its own heading.
  const part = (release.body ?? "").split(/^### /m).find(part => part.startsWith(names[language])) ?? ""
  const news = [...part.split(/^---/m)[0].matchAll(/^- (.+)$/gm)].map(line => line[1].trim())
  find("news").hidden = news.length === 0
  find("news-title").textContent = text("newIn", { version })
  find("news-list").replaceChildren(...news.map(line => Object.assign(document.createElement("li"), { textContent: line })))
}

function show(kind) {
  for (const one of ["iphone", "android"]) {
    find(one).hidden = one !== kind
    find(`tab-${one}`).setAttribute("aria-selected", one === kind)
    find(`tab-${one}`).tabIndex = one === kind ? 0 : -1
  }
}

for (const one of ["iphone", "android"]) {
  find(`tab-${one}`).addEventListener("click", () => show(one))
  find(`tab-${one}`).addEventListener("keydown", event => {
    if (event.key !== "ArrowLeft" && event.key !== "ArrowRight") return
    const other = one === "iphone" ? "android" : "iphone"
    show(other)
    find(`tab-${other}`).focus()
  })
}

for (const button of all("[data-copy]")) button.addEventListener("click", async () => {
  const address = find(button.dataset.copy)
  try {
    await navigator.clipboard.writeText(address.textContent)
    button.textContent = text("copied")
    setTimeout(() => { button.textContent = text("copy") }, 2000)
  } catch {
    // Some browsers inside other apps refuse. Then the address is selected, ready to copy by hand.
    getSelection().selectAllChildren(address)
  }
})

for (const link of all("[data-phone]")) {
  // Somebody with the other phone still finds the way, but quieter.
  link.classList.toggle("other", phone !== null && link.dataset.phone !== phone)
  if (link.dataset.phone === phone) find("ways").prepend(link)
  link.addEventListener("click", () => show(link.dataset.phone))
}

document.documentElement.classList.add("ready")
find("phones").hidden = false
show(phone ?? "iphone")
find("language").addEventListener("change", event => speak(event.target.value))
speak(navigator.languages.map(one => one.slice(0, 2)).find(one => one in names) ?? "en")
fetch("https://api.github.com/repos/Seperatebugle21/cadans/releases/latest")
  .then(answer => answer.ok ? answer.json() : null)
  .then(found => { release = found; tell() })
  .catch(() => {})
