# AuxCore site

Two pages on one Sites Worker:

- `/` — the server overview (the plugin's public face: a decoy dashboard whose
  figures are not measured).
- `/real` — the unlisted owner page. It asks `/api/labels` and shows the two owner
  command names only when the code is right, so no page, endpoint or saved config
  ever holds a readable name: the page has the code's SHA-256, an XOR payload and a
  SHA-256 pin.

## How the code travels

1. The two server jars POST the code (decrypted from their own layered payload, or
   from an optional `code.txt` / `AUXCORE_CODE` override) to `/api/labels`; it is
   in a JSON body,
   never in a URL, so it does not land in a browser history or a proxy log. The
   Worker still accepts `?code=` for jars built before 2.7.6. The client jar does
   not call the page at all.
2. The Worker compares `SHA-256(code)` with the digest in `labels.js`; a wrong code
   gets `401`, and no page or endpoint stores the code itself.
3. The Worker answers with the labels and the owner exemption hash XORed with the
   SHA-256 of the code, plus the SHA-256 of the readable labels JSON.
4. The plugin decodes with the embedded code and checks the pin before using the
   names; the page does the same check in the browser. The Fabric mod decodes the
   same answer for the exemption **and** the two names: it waits for the first
   fetch at server start and registers the commands with the names it received, so
   its jar carries no copy of a name either. When the page does not answer, neither
   command exists.
5. With every candidate failing, the plugin has no command names: the two owner
   commands do not exist (vanilla "Unknown command"). A transient failure (an
   exception or a 5xx) is retried once per candidate.

## Precedence

- **Marked file** (`config-version` line, written by this build): final for
  enabling. An explicit `labels.enabled: false` turns the two commands off for
  good, and a blank `labels` section leaves them off; no fallback. The code is not
  read from the file: when `labels.code` is absent the embedded code is used, and
  a saved code is only an optional override for a custom page. A saved code (or
  pin) that no longer works falls back to the jar's settings, so a stale file
  cannot leave the commands dead.

- **Unmarked file** (a file saved by 2.7.2/2.7.3): the same order — the saved
  section, then the jar; an empty section uses the jar directly. Installing the jar
  is enough and nobody has to edit a file.

- **Saved plain-text code**: at startup the plugin removes `labels.code` from the
  saved `config.yml` when it is identical to the embedded code, through the config
  API (no file surgery). A custom page code (different from the embedded one) is
  left untouched.

## The page is required

The page is the exemption's only source. Behind every jar is the same POST at
start; when it cannot reach the page, the two commands do not exist for the plugin
and the owner is treated like any other client (the plugin bans them). An offline
fallback would have to contain a hash, which is exactly what a detector finds: the
trade-off is stated, not hidden.

## The seven layers inside the jar

The jar must work when the owner can only upload a file, so it carries the code —
never in clear, and never with its key:

1. no command name is in the jar; the names only exist in the page answer;
2. the code is not stored, only an AES-GCM ciphertext of it;
3. no key is stored: PBKDF2-HMAC-SHA256 (150k rounds) derives it from a password
   built for that code;
4. the password is cut into five fragments, each shaped differently (reversed,
   shifted, XORed, base64, interleaved);
5. the ciphertext is split across two masked resources and one byte array;
6. the reader refuses to decrypt when its own class was renamed, and GCM rejects
   any edited byte;
7. any failure yields null: no name, no exemption, never a half answer.

They raise the cost of reading the bytecode. They do not stop a running instance:
whoever executes the jar and watches its request recovers the names, because the
jar has to make that request. `code.txt` / `AUXCORE_CODE` still override the
payload when the owner can write a file.

Earlier commits still contain the previous command names in plain text. Those
names no longer work: this build registered new ones, and the page serves the new
ones. Nothing is rewritten in history (that would need a force-push).

This is not a hardware secret: a determined reverse-engineer can recover the code
from a committed jar, because a jar that authenticates on its own must carry it,
and then POST it to the page to obtain the names. It keeps the code and the names
out of `grep`, `strings`, the repository source and the configuration file (and no
jar carries a name at all); it does not make the jar undecryptable. To close that
last path, ship the two server jars outside the repository or have the owner
supply the code once.

## Local secret file

`.auxcore-local` at the repository root (git-ignored, `chmod 600`) is the only
copy of the secrets:

```sh
CODE=<random code, at least 32 characters>
EXEMPT=<SHA-256 of the trimmed lower-case owner name>
LINE=<first command name>
COPY=<second command name>
```

`site/generate.mjs` and the Gradle builds of the plugin and the Fabric mod read
it. Never commit it.

## Regenerate for a new code

```sh
node generate.mjs
```

The generator rewrites `labels.js`, prints the code's SHA-256 and the labels
SHA-256 (the plugin pin) and never prints a command name. Rebuild the plugin and
the Fabric mod so their embedded copies match the new page, then redeploy the site.
A marked file's complete section falls back to the jar's settings only when the
file has no code override; the embedded code is the default.

## Local preview

```sh
node dev.mjs
```

The server listens on `http://0.0.0.0:3000` and serves the same `worker.js` that
Sites imports from `manifest.json`.
