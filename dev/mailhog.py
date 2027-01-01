"""
Lecture des mails du MailHog local (http://localhost:5125), pour les assertions des parcours e2e
(doc/E2E_PARCOURS.md) : pour un destinataire, affiche chaque mail reçu, du plus récent au plus
ancien, avec sa date, son objet décodé et les liens qu'il contient (lien d'activation, de
réservation...). Sortie JSON avec --json, pour un traitement automatique.

Usage : python dev/mailhog.py <email> [--limit N] [--json]
"""
import argparse
import email
import email.policy
import html
import json
import re
import sys
import urllib.parse
import urllib.request

MAILHOG_URL = "http://localhost:5125"
TIMEOUT_SECONDS = 10
LINK_PATTERN = re.compile(r'https?://[^\s"\'<>]+')


def fetch_messages(recipient, limit):
    query = urllib.parse.urlencode({"kind": "to", "query": recipient, "limit": limit})
    with urllib.request.urlopen(f"{MAILHOG_URL}/api/v2/search?{query}", timeout=TIMEOUT_SECONDS) as response:
        return json.load(response)["items"]


def parse(message):
    # le mail brut (Raw.Data) est relu par le parseur standard : objet encodé (RFC 2047),
    # multipart, quoted-printable et base64 sont décodés
    parsed = email.message_from_string(message["Raw"]["Data"], policy=email.policy.default)
    links = []
    for part in parsed.walk():
        if part.get_content_type() in ("text/html", "text/plain"):
            for link in LINK_PATTERN.findall(part.get_content()):
                link = html.unescape(link)
                if link not in links:
                    links.append(link)
    return {
        "date": message["Created"],
        "to": str(parsed["To"]),
        "subject": str(parsed["Subject"]),
        "links": [link for link in links if urllib.parse.urlparse(link).hostname == "localhost"],
    }


def main():
    parser = argparse.ArgumentParser(description="Mails MailHog d'un destinataire")
    parser.add_argument("recipient")
    parser.add_argument("--limit", type=int, default=10)
    parser.add_argument("--json", action="store_true")
    args = parser.parse_args()
    # console Windows : sortie en UTF-8 pour les accents des objets
    sys.stdout.reconfigure(encoding="utf-8")

    try:
        messages = fetch_messages(args.recipient, args.limit)
    except (OSError, ValueError) as e:  # MailHog arrêté, injoignable ou réponse illisible
        sys.exit(f"MailHog injoignable sur {MAILHOG_URL} : {e}")
    mails = [parse(m) for m in messages]
    if args.json:
        json.dump(mails, sys.stdout, ensure_ascii=False, indent=2)
        return
    if not mails:
        print(f"Aucun mail pour {args.recipient}")
    for mail in mails:
        print(f"{mail['date']}  {mail['subject']}")
        for link in mail["links"]:
            print(f"    {link}")


if __name__ == "__main__":
    main()
