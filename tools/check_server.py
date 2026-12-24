"""Looks from outside whether a Supabase project is ready for Cadans. Makes no account and changes no data.

    CADANS_CLOUD_URL=https://….supabase.co CADANS_CLOUD_KEY=sb_publishable_… python3 tools/check_server.py
"""
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request

# One thing from every file. A stranger must be refused, and can still see the difference between closed and missing.
PARTS = {
    "0001_sync.sql": ("GET", "rest/v1/key_envelope?select=salt&limit=0", None),
    "0002_social.sql": ("POST", "rest/v1/rpc/social_state", {}),
    "0003_together.sql": ("POST", "rest/v1/rpc/social_feed", {"before": None, "circle": None, "challenge": None}),
}
# The app works without these, but then lacks what they add.
LATER = {
    "0004_growing.sql": (("POST", "rest/v1/rpc/server_level", {}), "challenges with a goal that goes up"),
    "0005_admin.sql": (("POST", "rest/v1/rpc/admin_state", {}), "the developer pages for admins"),
    "0006_code.sql": (("POST", "rest/v1/rpc/key_kept", {}), "a code by e-mail on a new phone and challenges in seconds"),
    "0007_products.sql": (("POST", "rest/v1/rpc/admin_products", {}), "products that people add, encouragement in challenges, and a code before an account is deleted"),
    "0008_routines.sql": (("POST", "rest/v1/rpc/routine_close", {"ids": []}), "routines that friends send each other"),
}
CLOSED = "42501"
BACK = "cadans://login"
COMPANIES = ("google", "azure", "apple", "facebook", "discord", "github")


class Stay(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *_):
        return None


def base(address):
    """The dashboard shows the address of the data interface. The app and this script take that one too."""
    return re.sub(r"(/(rest|auth|storage)/v1)?/*$", "", address.strip())


def ask(address, key, method, path, body):
    request = urllib.request.Request(
        f"{address}/{path}", None if body is None else json.dumps(body).encode(), {"apikey": key, "Content-Type": "application/json"}, method=method)
    try:
        with urllib.request.urlopen(request, timeout=30) as answer:
            status, text = answer.status, answer.read()
    except urllib.error.HTTPError as refusal:
        status, text = refusal.code, refusal.read()
    try:
        return status, json.loads(text or b"null")
    except ValueError:
        return status, None


def goes_to(url):
    try:
        urllib.request.build_opener(Stay).open(url, timeout=30).close()
    except urllib.error.HTTPError as answer:
        return answer.headers.get("Location") or ""
    return ""


def returns_to_the_app(address, company):
    """Starts signing in and stops at once, like somebody who presses Cancel. The server then sends the browser back."""
    there = goes_to(f"{address}/auth/v1/authorize?" + urllib.parse.urlencode({"provider": company, "redirect_to": BACK}))
    state = urllib.parse.parse_qs(urllib.parse.urlparse(there).query).get("state")
    if not state:
        return None
    question = {"error": "access_denied", "error_description": "check", "state": state[0]}
    return goes_to(f"{address}/auth/v1/callback?" + urllib.parse.urlencode(question)).startswith(BACK)


def check(address, key):
    """What is wrong, as a list. Prints what is right."""
    if key.startswith("sb_secret_"):
        return ["This is the secret key. Put the publishable key in its place, and make a new secret key in Supabase."]
    try:
        status, settings = ask(address, key, "GET", "auth/v1/settings", None)
    except OSError as error:
        return [f"The server does not answer ({error}). A free project pauses after a week without use: open it in Supabase to wake it."]
    if status != 200 or not isinstance(settings, dict):
        return [f"The server does not accept the address or the key (answer {status})."]
    wrong = []
    ways = [name for name, on in settings.get("external", {}).items() if on is True]
    print("Signing in with:", ", ".join(ways) or "nothing")
    print("New people confirm their address first:", "no" if settings.get("mailer_autoconfirm") else "yes")
    if settings.get("disable_signup"):
        wrong.append("Nobody can make an account. Turn on 'Allow new users to sign up' in Supabase.")
    if "email" not in ways:
        wrong.append("Signing in with an e-mail address is off.")
    for company in COMPANIES:
        if company not in ways:
            continue
        back = returns_to_the_app(address, company)
        if back:
            print(f"After {company} the browser returns to the app")
        elif back is None:
            wrong.append(f"Signing in with {company} does not start. Look at its client ID in Supabase.")
        else:
            wrong.append(f"After {company} the browser does not return to the app. Add {BACK} under Authentication, URL Configuration, Redirect URLs.")
    for name, question in {**PARTS, **{name: question for name, (question, _) in LATER.items()}}.items():
        status, answer = ask(address, key, *question)
        if isinstance(answer, dict) and answer.get("code") == CLOSED:
            print(f"{name}: done, and closed to strangers")
        elif status == 404 and name in LATER:
            print(f"::warning::{name} has not been run yet. Everything else works, only {LATER[name][1]} are not there.")
        elif status == 404:
            wrong.append(f"{name} has not been run.")
        elif status < 300:
            wrong.append(f"{name} was run, but a stranger gets an answer. Do not let anybody in before this is closed.")
        else:
            wrong.append(f"{name}: answer {status} was not expected.")
    return wrong


if __name__ == "__main__":
    address, key = base(os.environ.get("CADANS_CLOUD_URL", "")), os.environ.get("CADANS_CLOUD_KEY", "").strip()
    if not address or not key:
        sys.exit("Set CADANS_CLOUD_URL and CADANS_CLOUD_KEY first.")
    problems = check(address, key)
    for problem in problems:
        print("WRONG:", problem)
    print("Not ready yet." if problems else "The server is ready.")
    sys.exit(1 if problems else 0)
