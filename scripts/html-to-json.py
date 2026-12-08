#!/usr/bin/env python3
"""Turns a saved acestream link page (providers > channels > options) into a list Zigurat Player can import.

    python3 scripts/html-to-json.py test.txt [output.json]

Each provider becomes a group; each option of a channel becomes one entry
("M+ LALIGA", "M+ LALIGA (Opción 2)", ...). Repeated links are kept once.
"""
import html, json, re, sys
from html.parser import HTMLParser


def cls(attrs):
    return (dict(attrs).get("class") or "").split()


class Page(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.groups = []          # ordered provider names
        self.items = []           # (group, channel, option, hash, logo)
        self.group = None
        self.channel = None
        self.logo = ""
        self.mode = None          # what text we are collecting
        self.buf = ""
        self.option_label = ""
        self.pending = None

    def handle_starttag(self, tag, attrs):
        c = cls(attrs); a = dict(attrs)
        if tag == "h4" and "provider-header" in c:
            self.mode, self.buf = "group", ""
        elif tag == "h5" and "channel-name" in c:
            self.mode, self.buf = "channel", ""
        elif tag == "div" and "channel-card" in c:
            self.channel, self.logo, self.n_opts = None, "", 0
        elif tag == "img" and "channel-logo" in c:
            src = a.get("src", "")
            self.logo = src if src.startswith("http") else ""
        elif tag == "a" and "option-link" in c:
            m = re.match(r"acestream://([0-9a-fA-F]{40})", a.get("href", ""))
            self.pending = m.group(1).lower() if m else None
            self.mode, self.buf = "option", ""
        elif tag == "span" and self.mode == "group" and a.get("style"):
            self.mode = "group_end"   # the "(9)" counter: stop collecting the name

    def handle_data(self, data):
        if self.mode in ("group", "channel", "option"):
            self.buf += data

    def handle_endtag(self, tag):
        if tag == "h4" and self.mode in ("group", "group_end"):
            self.group = re.sub(r"\s+", " ", html.unescape(self.buf)).strip()
            if self.group and self.group not in self.groups:
                self.groups.append(self.group)
            self.mode = None
        elif tag == "h5" and self.mode == "channel":
            self.channel = re.sub(r"\s+", " ", self.buf).strip()
            self.mode = None
        elif tag == "a" and self.mode == "option":
            if self.pending and self.channel:
                self.n_opts += 1
                self.items.append([self.group or "", self.channel, self.n_opts, self.pending, self.logo])
            self.mode = None


def main():
    src = sys.argv[1] if len(sys.argv) > 1 else "test.txt"
    out = sys.argv[2] if len(sys.argv) > 2 else re.sub(r"\.\w+$", "", src) + ".json"
    p = Page(); p.feed(open(src, encoding="utf-8", errors="replace").read())
    per_channel = {}
    for g, ch, n, h, logo in p.items:
        per_channel[(g, ch)] = max(per_channel.get((g, ch), 0), n)
    seen, channels = set(), []
    for g, ch, n, h, logo in p.items:
        if h in seen:
            continue
        seen.add(h)
        title = ch if per_channel[(g, ch)] == 1 else f"{ch} (Opción {n})"
        e = {"title": title, "channel": ch, "hash": h}
        if g: e["group"] = g
        if logo: e["logo"] = logo
        channels.append(e)
    doc = {"app": "Zigurat Player", "version": 1, "groups": p.groups, "channels": channels}
    json.dump(doc, open(out, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    print(f"{len(channels)} enlaces en {len(p.groups)} grupos -> {out}")


main()
