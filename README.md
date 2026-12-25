# AstraLog Studio

An offline voice agent studio for Android. Design voice agents on the phone, talk to them hands-free, keep a spoken
log, and give them a cloned voice from a voice server on your own network, such as
[mimvox](https://github.com/tarpetos/mimvox) on your PC.

Nothing goes to the internet: speech recognition runs on the device, agents run on the device, and the app only
ever talks to a voice server whose address is on your local network.

## What's in it

| Tab | What it does |
| --- | --- |
| **Converse** | Tap the orb and speak. The agent answers in its voice. Hands-free mode listens again after each answer. Typing works too. Timers run as chips you can cancel. |
| **Studio** | Your agents. Each one has a name, colour, greeting, fallback line, voice and a list of skills. Export or share an agent as an `.astra.json` file; import one back. |
| **Voice Lab** | Connect to your voice server, list its voices, play samples, and record a brand-new cloned voice from the phone using the server's reading scripts, part by part. |
| **Log** | Everything you logged by voice, grouped by day, searchable by words and `#tags`, exportable as Markdown. |

The app also has an **Embedded voice** mode and a local mimvox runtime boundary. That mode keeps
its runtime under the app's private storage and never contacts a server. On phones where the
Android-native mimvox backend is not installed yet, it falls back explicitly to the phone's
offline text-to-speech engine. The existing LAN workflow remains available as an optional path.

### Agents and skills

A skill is a set of trigger phrases, an action and the lines it answers with.

- Triggers are plain phrases with slots: `log {text}`, `set a timer for {amount:number} {unit}`,
  `move {thing} to {place}`. Slots catch words; `:number` slots only catch numbers, said as digits or words
  ("twenty five"). Extra words around a trigger are fine ("hey, could you set a timer for ten minutes please").
  Long words may be one letter off, since recognizers misspell.
- Actions: say a line, save a log entry, read today's log, log summary, time, date, calculate a spoken sum
  ("15 percent of 80", "square root of 81"), start a timer, repeat the last answer, list skills, end the conversation.
- Responses are picked at random and can use placeholders: `{agent}`, `{time}`, `{date}`, `{count}`, the trigger's
  slots, and the action's own values (`{result}`, `{duration}`, `{entries}`, `{skills}`…).
- The **test console** in the editor shows which skills match a sentence, their scores, the slot values and the reply,
  without logging anything or starting timers.

Two starter agents come built in: **Astra** (voice journal and helper) and **Focus** (work sprints and wins).

### Voices

Each agent speaks with the **phone's voice**, an **embedded voice engine**, or an optional **server voice**:

- The app sends the line to the server's OpenAI-style `POST /v1/audio/speech` and plays the WAV it gets back.
- **Offline phrase packs:** every line of an agent that never changes (greeting, fallback, fixed responses) can be
  rendered once in the server voice and kept on the phone. Those lines then play in the cloned voice with the PC
  switched off. Lines with live values (times, sums, your log) use the server when it's reachable and the phone's
  voice otherwise.

- **Embedded voice:** the app selects the local engine boundary and falls back to Android TTS until an
  Android-native mimvox runtime and model are installed in the app's private storage.

## Using it with mimvox

1. On your PC, in mimvox, open **Settings → API**, turn it on for the **local network**, and copy the token.
   Headless instead: `mimvox-server token new`, then `mimvox-server --bind 0.0.0.0:8765`.
2. On the phone, in **Voice Lab**, enter the PC's address (for example `192.168.1.20:8765`) and the token, then
   **Save and test**.
3. Pick a voice for an agent in **Studio → Edit → Voice → Server voice**, then **Render offline phrase pack**.
4. To clone a new voice from the phone: **Voice Lab → Record a new voice**, choose a language and a script, and read
   each part. Each take goes to mimvox, which checks it (and says why when a take is unusable). Scripts that train a
   model offer to start the training on the PC at the end.

Any other server that speaks OpenAI's `/v1/audio/speech` and lists voices at `/v1/audio/voices` works for speaking
and phrase packs; the recording tools need mimvox's `/rpc` and `/files`.

Clone only your own voice, or a voice whose owner gave you explicit permission.

## Install

Grab `AstraLog-Studio-0.1.0-debug.apk` from a release (or build it, below), copy it to the phone and open it.
Android asks once to allow installs from that app. Android 8.0 (API 26) or newer.

For offline listening, install the offline speech pack for your language: on most phones, **Settings → System →
Languages → On-device recognition** (or Google app → Settings → Voice → Offline speech recognition).

## Build

### Windows

```
build.cmd -AcceptLicenses   (first time: accepts the Android SDK licences, then builds)
build.cmd                   (runs the core tests and builds dist\AstraLog-Studio-0.1.0-debug.apk)
build.cmd -CheckOnly        (checks Java and the SDK only)
```

### Linux / macOS

```
./build.sh --accept-licenses
./build.sh
./build.sh --install-missing --accept-licenses
./build.sh --clean
./build.sh --check-only
```

Both need JDK 17+ and the Android SDK (Android Studio installs both; its bundled `jbr` folder is a JDK). Gradle comes
through the wrapper. `--install-missing` uses `sdkmanager` to install Android 34 and build-tools 35.0.0 when available;
the script validates `javac`, the platform, `aapt2`, `d8`, `zipalign`, and `apksigner` before building. The APK is
copied to `dist/AstraLog-Studio-0.1.0-debug.apk` only after Gradle produces a non-empty artifact.

### Without the Android SDK

`tools/cloud-build.sh` builds the same APK with only a JDK and distribution packages
(`sudo apt-get install aapt apksigner zipalign dalvik-exchange`); it fetches the Android 14 framework jar from Maven
Central once and validates the signed APK. `tools/test-core.sh` runs the unit tests with only a JDK.

## Layout

```
core/   Plain Java, no Android: agent engine, trigger matcher, spoken numbers and sums, log, JSON format,
        phrase plan, voice-server protocol, local-network guard. Unit tests in core/src/test.
app/    The Android app: framework widgets only (no AndroidX), so it builds anywhere.
tools/  Cloud build and test scripts.
```

## Privacy

- Agents, the log and phrase packs live in the app's private storage; backups are off.
- The app refuses any voice server whose address resolves outside loopback, private (10/8, 172.16/12, 192.168/16),
  link-local or 100.64/10 (Tailscale) ranges. Plain HTTP is allowed for that reason only.
- Listening prefers the on-device recognizer; on Android 12+ with an on-device model it uses it exclusively.

## Licence

[Business Source License 1.1](LICENSE), © 2026 HermiTech Holdings LLC. Personal, educational and research use is free;
commercial production use needs a licence from HermiTech Holdings LLC. Each version becomes Apache 2.0 four years after
it is published.

AstraLog Studio contains no code or text from mimvox. It talks to a mimvox server over mimvox's documented local
HTTP API, as it would to any compatible voice server. mimvox itself is a separate program under the PolyForm
Noncommercial licence, and its OmniVoice model weights are CC BY-NC 4.0: voices made with mimvox are for
non-commercial use unless its author grants otherwise. See [NOTICE.md](NOTICE.md).
