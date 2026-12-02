#!/usr/bin/env python3
"""Builds an importable Whatsupp / WhatsApp chat export (.txt or .zip) from a JSON script, and checks it.

    python3 -I tools/build_chat_zip.py script.json -o out_dir          # build (+ validate what was built)
    python3 -I tools/build_chat_zip.py --validate "WhatsApp Chat with Sam.zip" --me You --contact Sam

The text layout is exactly what the app's own "Export chat" writes and what its importer reads back
(see docs/CHAT_IMPORT_FORMAT.md). Nothing here sends anything anywhere; it only writes files.

Script format (JSON):
{
  "me": "You",                    # name of the person who uses the app (right-hand bubbles)
  "contact": "Riya",              # name of the other person (left-hand bubbles)
  "events": [
    {"id": "a", "t": "2026-12-01 21:05", "from": "contact", "type": "text", "text": "kya kr rhe ho"},
    {"id": "b", "t": "2026-12-01 21:06", "from": "me", "type": "text", "text": "kuch nhi", "reply": "a",
     "reactions": ["😂"], "status": "seen"},
    {"t": "2026-12-01 21:07", "from": "me", "type": "image", "file": "media/food.jpg", "text": "caption"},
    {"t": "2026-12-01 21:08", "from": "contact", "type": "voice", "file": "media/vn1.opus", "seconds": 18, "played": false},
    {"t": "2026-12-01 21:09", "from": "me", "type": "voice", "seconds": 9},              # no file: length only
    {"t": "2026-12-01 21:10", "from": "contact", "type": "call", "video": false, "result": "answered", "seconds": 185},
    {"t": "2026-12-01 21:20", "from": "contact", "type": "call", "video": true, "result": "missed"},
    {"t": "2026-12-01 21:21", "from": "me", "type": "sticker", "file": "media/s1.webp"},
    {"t": "2026-12-01 21:22", "from": "contact", "type": "gif", "file": "media/g1.gif"},
    {"t": "2026-12-01 21:23", "from": "me", "type": "file", "file": "media/notes.pdf"},
    {"t": "2026-12-01 21:24", "type": "notice", "style": "encryption"},
    {"t": "2026-12-01 21:25", "type": "notice", "text": "Riya changed their phone number"},
    {"t": "2026-12-01 21:26", "from": "me", "type": "deleted"}
  ]
}
Event fields: t (YYYY-MM-DD HH:MM, 24 h), from (me|contact), type, optional id, reply (id of an EARLIER event),
reactions (list of emoji), status (sent|delivered|seen, only for "me"), edited (true).
Media paths are relative to the script. call results: answered, missed, silenced (incoming only);
no_answer, declined, cancelled (outgoing only).
"""
import argparse
import datetime as dt
import json
import os
import re
import shutil
import subprocess
import sys
import zipfile

TAG_END = re.compile(
    r"[ \n]*<(?:(This message was edited)|(Unplayed)|(Sent|Delivered|Seen)|Duration ([0-9:]+)|"
    r"Reactions: ?([^<>\n]*)|In reply to ([^<>\n]+?): ([^<>\n]*))>[ \n]*$"
)
HEADER = re.compile(r"^(\d{2})/(\d{2})/(\d{4}), (\d{1,2}):(\d{2}) (am|pm) - (.*)$")
ENCRYPTION_TEXT = ("Messages and calls are end-to-end encrypted. No one outside of this chat, "
                   "not even WhatsApp, can read or listen to them.")
IMAGE_EXT = {"jpg", "jpeg", "png", "webp", "heic", "bmp"}
VIDEO_EXT = {"mp4", "3gp", "mkv", "mov", "webm", "avi"}
AUDIO_EXT = {"opus", "ogg", "m4a", "aac", "mp3", "amr", "wav"}
CALL_RESULTS_OUT = {"answered", "no_answer", "declined", "cancelled"}
CALL_RESULTS_IN = {"answered", "missed", "silenced"}


class ScriptError(Exception):
    pass


# ------------------------------------------------------------------ text helpers (mirror the Kotlin code)

def utf16_len(ch):
    return 2 if ord(ch) > 0xFFFF else 1


def normalize(text):
    """ReplyRefs.normalize: one line, no angle brackets, at most 80 UTF-16 units with an ellipsis when cut."""
    out = []
    pending = False
    for c in text:
        if c.isspace() or c == "​":
            pending = bool(out)
            continue
        if pending:
            out.append(" ")
            pending = False
        out.append("‹" if c == "<" else "›" if c == ">" else c)
        if sum(utf16_len(x) for x in out) > 84:
            break
    flat = "".join(out).strip()
    units = sum(utf16_len(x) for x in flat)
    if units <= 80:
        return flat
    cut, used = [], 0
    for c in flat:
        if used + utf16_len(c) > 79:
            break
        cut.append(c)
        used += utf16_len(c)
    return "".join(cut).rstrip() + "…"


def clock(seconds):
    h, rest = divmod(int(seconds), 3600)
    m, s = divmod(rest, 60)
    return f"{h}:{m:02d}:{s:02d}" if h else f"{m}:{s:02d}"


def duration_label(seconds):
    s = max(0, int(seconds))
    if s < 60:
        return f"{s} {'sec' if s == 1 else 'secs'}"
    if s < 3600:
        m = s // 60
        return f"{m} {'min' if m == 1 else 'mins'}"
    h, m = s // 3600, (s % 3600) // 60
    hours = f"{h} {'hr' if h == 1 else 'hrs'}"
    return hours if m == 0 else f"{hours} {m} {'min' if m == 1 else 'mins'}"


def call_title(video, result):
    noun = "video call" if video else "voice call"
    if result == "missed":
        return f"Missed {noun}"
    if result == "silenced":
        return f"Silenced {noun}"
    return noun[0].upper() + noun[1:]


def call_subtitle(result, seconds):
    return {
        "answered": duration_label(seconds),
        "missed": "Tap to call back",
        "silenced": 'While in "Do Not Disturb"',
        "no_answer": "No answer",
        "declined": "Declined",
        "cancelled": "Cancelled",
    }[result]


def call_label(video, result, seconds):
    if result in ("missed", "silenced"):
        return call_title(video, result)
    return f"{call_title(video, result)} ({call_subtitle(result, seconds)})"


def quote_text(ev):
    t = ev["type"]
    body = ev.get("text") or ""
    if t == "image":
        raw = body or "Photo"
    elif t == "video":
        raw = body or "Video"
    elif t == "gif":
        raw = body or "GIF"
    elif t == "sticker":
        raw = "Sticker"
    elif t == "voice":
        raw = f"Voice message ({clock(ev['seconds'])})" if ev.get("seconds", 0) > 0 else "Voice message"
    elif t == "call":
        raw = call_title(ev.get("video", False), ev["result"])
    elif t == "file":
        raw = body or "Document"
    elif t == "deleted":
        raw = "This message was deleted"
    else:
        raw = body
    return normalize(raw)


def tag_safe_name(name):
    return name.replace("<", "‹").replace(">", "›").replace(": ", " ").replace("\n", " ").strip()


# ------------------------------------------------------------------ building

def parse_time(value, where):
    try:
        return dt.datetime.strptime(value, "%Y-%m-%d %H:%M")
    except (TypeError, ValueError):
        raise ScriptError(f"{where}: time must look like 2026-12-01 21:05, got {value!r}")


def header(when):
    h12 = when.hour % 12 or 12
    return f"{when:%d/%m/%Y}, {h12}:{when.minute:02d} {'am' if when.hour < 12 else 'pm'}"


def build(script_path, out_dir, force_zip=False):
    base = os.path.dirname(os.path.abspath(script_path))
    with open(script_path, encoding="utf-8") as fh:
        script = json.load(fh)
    me, contact = script["me"], script["contact"]
    if not me.strip() or not contact.strip() or me.strip().lower() == contact.strip().lower():
        raise ScriptError("'me' and 'contact' must be two different non-empty names")
    for name in (me, contact):
        if ": " in name or "<" in name or ">" in name or '"' in name or name.endswith(":"):
            raise ScriptError(f"name {name!r} cannot contain ': ', angle brackets or quotes (the importer could not read it)")

    events = script["events"]
    by_id, media, counters, used_names = {}, [], {}, set()
    lines, last = [], None

    def add_media(ev, prefix, where):
        rel = ev.get("file")
        path = os.path.normpath(os.path.join(base, rel))
        if not os.path.isfile(path) or os.path.getsize(path) == 0:
            raise ScriptError(f"{where}: media file {rel!r} is missing or empty")
        ext = os.path.splitext(path)[1].lower().lstrip(".")
        when = ev["_when"]
        if prefix == "DOC":
            name = re.sub(r"[^A-Za-z0-9._ -]", "_", os.path.basename(path))
            stem, dot, e = name.rpartition(".")
            n = 1
            while name.lower() in used_names:
                n += 1
                name = f"{stem or name}-{n}{dot}{e}" if dot else f"{name}-{n}"
        else:
            key = f"{prefix}-{when:%Y%m%d}"
            counters[key] = counters.get(key, 0) + 1
            name = f"{key}-WA{counters[key]:04d}.{ext}"
        used_names.add(name.lower())
        media.append((path, name))
        return name, ext

    for i, ev in enumerate(events, 1):
        where = f"event {i}" + (f" ({ev['id']})" if ev.get("id") else "")
        when = parse_time(ev.get("t"), where)
        if last and when < last:
            raise ScriptError(f"{where}: {ev['t']} is earlier than the event before it (events must be in time order)")
        last = when
        ev["_when"] = when
        kind = ev.get("type")
        if ev.get("id"):
            if ev["id"] in by_id:
                raise ScriptError(f"{where}: duplicate id {ev['id']!r}")

        if kind == "notice":
            text = ENCRYPTION_TEXT if ev.get("style") == "encryption" else (ev.get("text") or "").strip()
            text = re.sub(r"\s+", " ", text)
            if not text:
                raise ScriptError(f"{where}: notice needs text or style 'encryption'")
            if ":" in text:
                text = f"<Notice {text}>"
            lines.append(f"{header(when)} - {text}")
            if ev.get("id"):
                by_id[ev["id"]] = ev
            continue

        who = ev.get("from")
        if who not in ("me", "contact"):
            raise ScriptError(f"{where}: 'from' must be 'me' or 'contact'")
        outgoing = who == "me"
        sender = me if outgoing else contact
        text = ev.get("text") or ""
        tails = []
        extra_tag = None
        unplayed = False

        if kind == "text":
            if not text.strip():
                raise ScriptError(f"{where}: empty text message")
            body = text
        elif kind in ("image", "video", "gif"):
            prefix = {"image": "IMG", "video": "VID", "gif": "GIF"}[kind]
            name, ext = add_media(ev, prefix, where)
            allowed = {"image": IMAGE_EXT - {"gif"}, "video": VIDEO_EXT, "gif": {"gif", "webp", "png"}}[kind]
            if ext not in allowed:
                raise ScriptError(f"{where}: a {kind} cannot be a .{ext} file")
            body = f"{name} (file attached)" + (f"\n{text}" if text.strip() else "")
        elif kind == "sticker":
            name, ext = add_media(ev, "STK", where)
            if ext not in {"webp", "png", "gif", "jpg", "jpeg"}:
                raise ScriptError(f"{where}: a sticker cannot be a .{ext} file")
            body = f"{name} (file attached)"
        elif kind == "file":
            name, ext = add_media(ev, "DOC", where)
            if ext in IMAGE_EXT | VIDEO_EXT | AUDIO_EXT | {"gif"}:
                raise ScriptError(f"{where}: a .{ext} file would be imported as media, not as a document")
            body = f"{name} (file attached)"
        elif kind == "voice":
            seconds = int(ev.get("seconds", 0))
            if ev.get("file"):
                name, ext = add_media(ev, "PTT", where)
                if ext not in AUDIO_EXT:
                    raise ScriptError(f"{where}: a voice note cannot be a .{ext} file")
                real = probe_seconds(os.path.join(base, ev["file"]))
                if real is not None:
                    if seconds == 0:
                        seconds = round(real)
                    elif abs(real - seconds) > 1.5:
                        raise ScriptError(f"{where}: says {seconds}s but the audio file is {real:.1f}s long")
                body = f"{name} (file attached)"
                if seconds > 0:
                    extra_tag = f"<Duration {clock(seconds)}>"
            else:
                if seconds <= 0:
                    raise ScriptError(f"{where}: a voice note without a file needs 'seconds'")
                body = f"<Voice message ({clock(seconds)})>"
            ev["seconds"] = seconds
            unplayed = ev.get("played", True) is False
        elif kind == "call":
            video = bool(ev.get("video", False))
            result = ev.get("result", "answered")
            allowed = CALL_RESULTS_OUT if outgoing else CALL_RESULTS_IN
            if result not in allowed:
                raise ScriptError(f"{where}: a call from {'me' if outgoing else 'the contact'} cannot be {result!r}; use one of {sorted(allowed)}")
            seconds = int(ev.get("seconds", 0))
            if result == "answered" and seconds <= 0:
                raise ScriptError(f"{where}: an answered call needs 'seconds'")
            ev["video"], ev["result"], ev["seconds"] = video, result, seconds
            body = f"<{call_label(video, result, seconds)}>"
            if result == "answered" and seconds >= 60 and seconds % 60:
                extra_tag = f"<Duration {clock(seconds)}>"
        elif kind == "deleted":
            body = "You deleted this message" if outgoing else "This message was deleted"
        else:
            raise ScriptError(f"{where}: unknown type {kind!r}")

        if kind in ("text", "image", "video", "gif") and text.strip():
            check_body_text(text, where, me, contact)

        if ev.get("reply"):
            target = by_id.get(ev["reply"])
            if target is None:
                raise ScriptError(f"{where}: reply target {ev['reply']!r} does not exist before this message")
            if target["type"] == "notice":
                raise ScriptError(f"{where}: a notice cannot be replied to")
            tname = tag_safe_name(me if target.get("from") == "me" else contact)
            q = quote_text(target)
            if not q:
                raise ScriptError(f"{where}: the replied-to message has no quotable text")
            tails.append(f"<In reply to {tname}: {q}>")
        reactions = [r.strip() for r in ev.get("reactions", []) if r.strip()]
        if reactions:
            if any("<" in r or ">" in r for r in reactions):
                raise ScriptError(f"{where}: reactions cannot contain angle brackets")
            tails.append("<Reactions: " + " ".join(dict.fromkeys(reactions)) + ">")
        if extra_tag:
            tails.append(extra_tag)
        if unplayed:
            tails.append("<Unplayed>")
        status = ev.get("status", "seen")
        if status not in ("sent", "delivered", "seen"):
            raise ScriptError(f"{where}: status must be sent, delivered or seen")
        if outgoing and kind != "call":
            if status == "sent":
                tails.append("<Sent>")
            elif status == "delivered":
                tails.append("<Delivered>")
        if ev.get("edited"):
            tails.append("<This message was edited>")

        lines.append(f"{header(when)} - {sender}: {body}" + "".join(" " + t for t in tails))
        ev["from"] = who
        if ev.get("id"):
            by_id[ev["id"]] = ev

    text = "\n".join(lines) + "\n"
    problems = validate_text(text, {n for _, n in media} if media else None, me, contact)
    errors = [p for p in problems if p.startswith("ERROR")]
    for p in problems:
        print(p, file=sys.stderr)
    if errors:
        raise ScriptError(f"{len(errors)} problem(s) in the generated text, nothing was written")

    os.makedirs(out_dir, exist_ok=True)
    title = f"WhatsApp Chat with {re.sub(r'[\\\\/:*?\"<>|]', '_', contact)}"
    if media or force_zip:
        target = os.path.join(out_dir, title + ".zip")
        with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as z:
            z.writestr(title + ".txt", text)
            for path, name in media:
                z.write(path, name)
        # read it back the way the app does
        with zipfile.ZipFile(target) as z:
            assert z.testzip() is None
            names = {n for n in z.namelist() if not n.endswith(".txt")}
            again = z.read(title + ".txt").decode("utf-8")
        leftovers = validate_text(again, names, me, contact)
        if any(p.startswith("ERROR") for p in leftovers):
            raise ScriptError("the zip did not validate after writing:\n" + "\n".join(leftovers))
    else:
        target = os.path.join(out_dir, title + ".txt")
        with open(target, "w", encoding="utf-8", newline="\n") as fh:
            fh.write(text)
    return target, text, media


def check_body_text(text, where, me, contact):
    stripped = text.strip()
    for name in (me, contact):
        if re.match(rf"^\s*{re.escape(name)}\s*:", stripped, re.IGNORECASE):
            raise ScriptError(f"{where}: the message starts with a sender name ({name}:), the sender must not be written into the text")
    for ln in text.split("\n"):
        if HEADER.match(ln):
            raise ScriptError(f"{where}: a line of the message looks like a new chat line, it would split the message")
    if TAG_END.search(text.rstrip()):
        raise ScriptError(f"{where}: the message ends with something that looks like a tag (<Seen>, <Reactions: ...>); change it")


def probe_seconds(path):
    exe = shutil.which("ffprobe")
    if not exe:
        return None
    try:
        out = subprocess.run([exe, "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path],
                             capture_output=True, text=True, timeout=30).stdout.strip()
        return float(out) if out else None
    except (OSError, ValueError, subprocess.SubprocessError):
        return None


# ------------------------------------------------------------------ validation of the finished text

def validate_text(text, media_names, me, contact):
    """Checks an export like the importer reads it. media_names None = plain text (attachments are not expected)."""
    problems = []
    previous = None
    seen_attachments = set()
    count = 0
    pieces = text.rstrip("\n").split("\n")
    current = None
    for number, line in enumerate(pieces, 1):
        m = HEADER.match(line)
        if not m:
            if current is None:
                problems.append(f"ERROR line {number}: text before the first dated line")
            continue
        day, month, year, hour, minute, ampm, rest = m.groups()
        hour = int(hour)
        if not 1 <= hour <= 12 or int(minute) > 59:
            problems.append(f"ERROR line {number}: impossible time {hour}:{minute}")
            continue
        try:
            when = dt.datetime(int(year), int(month), int(day), hour % 12 + (12 if ampm == "pm" else 0), int(minute))
        except ValueError:
            problems.append(f"ERROR line {number}: impossible date {day}/{month}/{year}")
            continue
        if previous and when < previous:
            problems.append(f"ERROR line {number}: time goes backwards ({when} after {previous})")
        previous = when
        current = number
        count += 1
        idx = rest.find(": ")
        if idx <= 0 or rest.startswith("<Notice "):
            continue  # a system line
        sender, body = rest[:idx], rest[idx + 2:]
        if sender not in (me, contact):
            problems.append(f"ERROR line {number}: unknown sender {sender!r}")
        for name in (me, contact):
            if re.match(rf"^{re.escape(name)}\s*:", body):
                problems.append(f"ERROR line {number}: sender name repeated inside the message")
        att = re.match(r"^(.+?) \(file attached\)", body)
        if att:
            seen_attachments.add(att.group(1))
            if media_names is not None and att.group(1) not in media_names:
                problems.append(f"ERROR line {number}: attachment {att.group(1)!r} is not in the zip")
            if media_names is None:
                problems.append(f"WARN line {number}: attachment {att.group(1)!r} but this is a plain text file (no media)")
    if media_names is not None:
        for unused in sorted(media_names - seen_attachments):
            problems.append(f"WARN: {unused!r} is in the zip but no chat line points at it")
    if count == 0:
        problems.append("ERROR: no chat lines found")
    return problems


def validate_file(path, me, contact):
    if path.lower().endswith(".zip"):
        with zipfile.ZipFile(path) as z:
            bad = z.testzip()
            if bad:
                return [f"ERROR: corrupt zip entry {bad}"]
            txts = [n for n in z.namelist() if n.lower().endswith(".txt")]
            if not txts:
                return ["ERROR: no .txt inside the zip"]
            text = z.read(txts[0]).decode("utf-8").lstrip("﻿")
            names = {n.rsplit("/", 1)[-1] for n in z.namelist() if not n.endswith("/") and not n.lower().endswith(".txt")}
            return validate_text(text, names, me, contact)
    with open(path, encoding="utf-8") as fh:
        return validate_text(fh.read().lstrip("﻿"), None, me, contact)


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("script", nargs="?", help="JSON script to build from")
    ap.add_argument("-o", "--out", default="out", help="output folder")
    ap.add_argument("--zip", action="store_true", help="write a zip even when there is no media")
    ap.add_argument("--validate", metavar="FILE", help="check an existing .txt/.zip instead of building")
    ap.add_argument("--me", default="You")
    ap.add_argument("--contact", default="")
    args = ap.parse_args(argv)
    try:
        if args.validate:
            if not args.contact:
                raise ScriptError("--validate needs --contact (the other person's name as written in the chat)")
            problems = validate_file(args.validate, args.me, args.contact)
            for p in problems:
                print(p)
            bad = [p for p in problems if p.startswith("ERROR")]
            print("valid" if not bad else f"{len(bad)} error(s)")
            return 1 if bad else 0
        if not args.script:
            ap.error("give a script or --validate")
        target, text, media = build(args.script, args.out, args.zip)
        print(f"wrote {target}  ({len(text.splitlines())} lines, {len(media)} media files)")
        return 0
    except ScriptError as e:
        print(f"ERROR: {e}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
