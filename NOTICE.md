# Notices

## mimvox

AstraLog Studio can use [mimvox](https://github.com/tarpetos/mimvox) by tarpetos as a voice server. The two are
separate programs: AstraLog Studio contains none of mimvox's source code, scripts or reading texts, and sends
requests to a mimvox server over its local HTTP API (`/health`, `/rpc`, `/files`, `/v1/audio/speech`,
`/v1/audio/voices`). Reading scripts are fetched from the user's own server at run time.

mimvox is licensed under the PolyForm Noncommercial License 1.0.0. Its OmniVoice model weights are licensed
CC BY-NC 4.0. Speech and voices produced by mimvox are therefore for non-commercial use unless the licensor grants a
separate licence. Commercial use of AstraLog Studio with cloned voices needs either such a licence or a voice server
whose models allow commercial use.

## Android

Built against the Android platform APIs. Android is a trademark of Google LLC.
