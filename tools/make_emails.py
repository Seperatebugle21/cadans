"""Writes the e-mails with a code to backend/emails. Supabase fills in the code and the language.

    python3 tools/make_emails.py

Programs for e-mail understand little: no pictures from the internet (many block them, and they tell the sender that
somebody reads the message), no fonts of our own, and tables instead of a modern layout. So the logo is made of cells.
"""
from pathlib import Path

LANGUAGES = ("en", "nl", "fr", "de")
SAFE = {
    "en": "Nobody of Cadans ever asks for this code.",
    "nl": "Niemand van Cadans vraagt ooit naar deze code.",
    "fr": "Personne chez Cadans ne te demandera jamais ce code.",
    "de": "Niemand von Cadans fragt dich je nach diesem Code.",
}

# field, ink, the accent in the logo: the colours of Training, Friends and Health in the app.
MAILS = {
    "code": (("#ff6540", "#210600", "#ffffff"), {
        "en": ("Your code for Cadans", "Enter this code on the device that asks for it.", "You did not ask for this code? Then choose a new password: somebody else used yours."),
        "nl": ("Je code voor Cadans", "Vul deze code in op het toestel dat erom vraagt.", "Heb je deze code niet zelf gevraagd? Kies dan een nieuw wachtwoord: iemand anders heeft het jouwe gebruikt."),
        "fr": ("Ton code pour Cadans", "Saisis ce code sur l’appareil qui le demande.", "Tu n’as pas demandé ce code ? Choisis un nouveau mot de passe : quelqu’un d’autre a utilisé le tien."),
        "de": ("Dein Code für Cadans", "Gib diesen Code auf dem Gerät ein, das danach fragt.", "Du hast diesen Code nicht angefordert? Dann wähle ein neues Passwort: Jemand anders hat deines benutzt."),
    }),
    "confirmation": (("#6fe3ae", "#04251a", "#ffffff"), {
        "en": ("Welcome to Cadans", "Enter this code in the app and your account is ready.", "You did not ask for this? Then you can ignore this e-mail."),
        "nl": ("Welkom bij Cadans", "Vul deze code in de app in en je account is klaar.", "Heb je dit niet gevraagd? Dan mag je deze e-mail negeren."),
        "fr": ("Bienvenue chez Cadans", "Saisis ce code dans l’app et ton compte est prêt.", "Tu n’as rien demandé ? Ignore cet e-mail."),
        "de": ("Willkommen bei Cadans", "Gib diesen Code in der App ein, und dein Konto ist fertig.", "Du hast das nicht angefordert? Dann ignoriere diese E-Mail."),
    }),
    "recovery": (("#1f3fe0", "#ffffff", "#ffc62e"), {
        "en": ("Choose a new password", "Enter this code in the app. Then you choose a new one.", "You did not ask for this? Then you can ignore this e-mail. Your password stays the same."),
        "nl": ("Kies een nieuw wachtwoord", "Vul deze code in de app in. Daarna kies je een nieuw.", "Heb je dit niet gevraagd? Dan mag je deze e-mail negeren. Je wachtwoord blijft hetzelfde."),
        "fr": ("Choisis un nouveau mot de passe", "Saisis ce code dans l’app. Tu en choisis ensuite un nouveau.", "Tu n’as rien demandé ? Ignore cet e-mail. Ton mot de passe reste le même."),
        "de": ("Wähle ein neues Passwort", "Gib diesen Code in der App ein. Danach wählst du ein neues.", "Du hast das nicht angefordert? Dann ignoriere diese E-Mail. Dein Passwort bleibt gleich."),
    }),
}

PAGE = """{{- /* Made by tools/make_emails.py */ -}}
WORDS
<!doctype html>
<html lang="{{ $lang }}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width">
<meta name="color-scheme" content="light dark">
<meta name="supported-color-schemes" content="light dark">
<meta name="format-detection" content="telephone=no,date=no">
<title>{{ $title }}</title>
<style>
:root { color-scheme: light dark }
a[x-apple-data-detectors] { color: inherit !important; text-decoration: none !important }
@media (prefers-color-scheme: dark) {
  .page { background: #120d0b !important }
  .note { background: #292321 !important; color: #f6ece7 !important }
}
</style>
</head>
<body class="page" style="margin:0;padding:0;background:#ffffff">
<div style="display:none;max-height:0;overflow:hidden">{{ .Token }} · {{ $what }}</div>
<table role="presentation" class="page" width="100%" cellpadding="0" cellspacing="0" style="background:#ffffff">
<tr><td align="center" style="padding:16px 12px 32px">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="max-width:500px;font-family:-apple-system,BlinkMacSystemFont,Roboto,'Segoe UI',Helvetica,Arial,sans-serif;text-align:left">
<tr><td bgcolor="FIELD" style="background:FIELD;color:INK;border-radius:36px;padding:36px 24px 24px">
<table role="presentation" cellpadding="0" cellspacing="0" aria-hidden="true"><tr>
LOGO
</tr></table>
<h1 style="margin:32px 0 0;font-size:36px;line-height:1.08;font-weight:800;letter-spacing:-1px;color:INK">{{ $title }}</h1>
<p style="margin:12px 0 28px;font-size:17px;line-height:1.45;color:INK">{{ $what }}</p>
<table role="presentation" width="100%" cellpadding="0" cellspacing="0"><tr>
<td align="center" bgcolor="#ffffff" style="background:#ffffff;color:CODE;border-radius:24px;padding:24px 4px 24px 7px;font-size:36px;line-height:1.1;font-weight:800;letter-spacing:3px;white-space:nowrap">{{ .Token }}</td>
</tr></table>
</td></tr>
<tr><td height="12" style="height:12px;font-size:0;line-height:0">&nbsp;</td></tr>
<tr><td class="note" style="background:#f1f1f0;color:#1b0f0b;border-radius:28px;padding:20px 24px;font-size:15px;line-height:1.5">
<strong>{{ $safe }}</strong><br>{{ $else }}</td></tr>
</table>
</td></tr>
</table>
</body>
</html>
"""


def words(texts):
    def give(sign, language):
        title, what, otherwise = texts[language]
        return "".join(f'{{{{- ${name} {sign} "{text}" -}}}}\n' for name, text in (("lang", language), ("title", title), ("what", what), ("safe", SAFE[language]), ("else", otherwise)))

    lines = give(":=", "en") + '{{- $asked := printf "%v" .Data.language -}}\n'
    for number, language in enumerate(LANGUAGES[1:]):
        lines += f'{{{{- {"else " if number else ""}if eq $asked "{language}" -}}}}\n' + give("=", language)
    return lines + "{{- end -}}"


def logo(ink, accent):
    """The four strokes, in the proportions of the icon."""
    cells = []
    for height, colour in ((40, ink), (80, ink), (120, accent), (60, ink)):
        cells.append(f'<td valign="middle" height="120" style="height:120px;padding-right:9px"><div style="width:24px;height:{height}px;border-radius:12px;background:{colour};font-size:0;line-height:0">&nbsp;</div></td>')
    return "\n".join(cells)


def main():
    folder = Path(__file__).parent.parent / "backend/emails"
    for name, ((field, ink, accent), texts) in MAILS.items():
        # On white the code needs a dark colour, also where the words around it are white.
        code = field if ink == "#ffffff" else ink
        page = PAGE.replace("WORDS", words(texts)).replace("LOGO", logo(ink, accent)).replace("FIELD", field).replace("INK", ink).replace("CODE", code)
        (folder / f"{name}.html").write_text(page)


if __name__ == "__main__":
    main()
