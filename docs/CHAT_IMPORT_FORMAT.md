# One-file chat import (ZIP or TXT)

Whatsupp's **Import chat** reads a single `.zip` (or a plain `.txt`) and brings back the whole conversation in one go:
texts, swipe replies, reactions, emojis, photos, videos, GIFs, stickers, files, voice notes, calls (answered, missed,
silenced, declined, cancelled, no answer), the encryption notice and other centred notices, tick state and edited marks.

The same layout is what **Export chat** writes, so any chat exported from the app can be imported again, and a chat
built with `tools/build_chat_zip.py` is imported exactly like a real export.

Nothing here sends anything. Importing only fills the app's own offline database.

## The ZIP

```
WhatsApp Chat with Maya.zip
  WhatsApp Chat with Maya.txt        the chat (exactly one .txt)
  IMG-20260314-WA0001.jpg            every file the chat text names, in the zip root
  PTT-20260314-WA0001.opus
  STK-20260314-WA0001.webp
  GIF-20260314-WA0001.gif
  VID-20260314-WA0001.mp4
  plan.pdf
```

The contact's name is read from the file name (`WhatsApp Chat with <name>`). Without media, a plain `.txt` is enough.
When a file named in the chat is not in the zip, the import screen says so before importing.

## Lines

Every message starts with a header, `DD/MM/YYYY, h:mm am|pm - Name: text`. A message may continue on following lines.
Times of one minute are kept in file order. 24 hour clocks, `MM/DD`, `YYYY/MM/DD` and the iOS `[..]` layout are read too.

| What | Line |
|---|---|
| Text | `14/03/2026, 8:42 pm - Maya: hey` |
| Several lines | the following lines belong to the same message |
| Encryption notice | `14/03/2026, 8:41 pm - Messages and calls are end-to-end encrypted. No one outside of this chat, not even WhatsApp, can read or listen to them.` |
| Other centred notice | `... - Maya changed their phone number` (or `... - <Notice Text: with a colon>`) |
| Photo / video | `... - Maya: IMG-20260314-WA0001.jpg (file attached)` then the caption on the next line |
| GIF | `... - Alex: GIF-20260314-WA0001.gif (file attached)` |
| Sticker | `... - Maya: STK-20260314-WA0001.webp (file attached)` |
| File | `... - Maya: plan.pdf (file attached)` |
| Voice note with sound | `... - Maya: PTT-20260314-WA0001.opus (file attached) <Duration 0:07>` |
| Voice note, length only | `... - Alex: <Voice message (0:23)>` |
| Not played yet | add `<Unplayed>` at the end |
| Calls | `<Voice call (3 mins)>`, `<Video call (No answer)>`, `<Voice call (Declined)>`, `<Voice call (Cancelled)>`, `<Missed video call>`, `<Silenced voice call>` |
| Exact call length | `<Voice call (3 mins)> <Duration 3:05>` |
| Deleted | `... - Maya: This message was deleted` / `You deleted this message` |
| Left out media | `<Media omitted>`, `<GIF omitted>`, `<Sticker omitted>` (kept only when the import option says so) |

### Tags at the end of a message (any order)

| Tag | Meaning |
|---|---|
| `<In reply to Maya: quoted text>` | swipe reply to Maya's message with that text |
| `<Reactions: 👍 ❤️>` | reactions on this message |
| `<Sent>` `<Delivered>` `<Seen>` | tick state of a message you sent (none = the option chosen at import, default blue ticks) |
| `<This message was edited>` | shows "Edited" |
| `<Duration m:ss>` | exact length of a voice note or answered call |
| `<Unplayed>` | voice note not played yet |

### Rules the importer relies on

* **Who is who:** the import screen asks which participant is *you*; that person's lines are right-hand bubbles.
  Calls and voice notes follow the same rule. A call you made can be answered, no answer, declined or cancelled; a call
  you received can be answered, missed or silenced.
* **Replies** are matched by sender and the quoted text: the one-line copy of the replied message (angle brackets become
  `‹ ›`, whitespace collapsed, at most 80 characters, `…` where cut). A reply points to the **latest earlier** message that
  matches, so the quoted message must come before the reply. Quotes of media: the caption, or `Photo`, `Video`, `GIF`,
  `Sticker`, `Document`, `Voice message (0:07)`, `Voice call`, `Missed video call`.
* **No sender names inside a message body** (never `Maya: Maya: hi`), and no body line may look like a new dated line.
* **Names** may not contain `: `, angle brackets or quotes.
* **Media names:** `IMG-` / `VID-` / `PTT-` / `STK-` / `GIF-` followed by `YYYYMMDD-WA0001`. A `STK-` image is a sticker,
  a `.gif` (or `GIF-` webp/png) is a GIF, other images are photos, `.opus/.ogg/.m4a/.mp3/.aac/.amr/.wav` are voice notes.
* Times must never go backwards.

## Building one

```
python3 -I tools/build_chat_zip.py tools/example/example_chat.json -o out
python3 -I tools/build_chat_zip.py --validate "out/WhatsApp Chat with Maya.zip" --me Alex --contact Maya
```

`tools/example/example_chat.json` shows every event type (`python3 -I tools/example/make_example_media.py tools/example/media`
creates its small sample media). The builder refuses chats the app could not read back: unknown or missing media, a call
result that cannot exist for that side, a reply to a message that is not earlier in the chat, a sender name typed inside
a message, times out of order, a voice file whose real length differs from `seconds`.

The text of that example is also a unit-test fixture (`app/src/test/resources/fixtures/example_chat.txt`,
`ChatZipFixtureTest`), so the format cannot drift away from the importer unnoticed.
