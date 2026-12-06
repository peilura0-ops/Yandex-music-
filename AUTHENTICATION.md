# Yandex Music integration and authentication status

## What is officially supported

Yandex publishes OAuth for Yandex ID and developer APIs. An application must be registered by its developer and request scopes documented for the target Yandex service. Yandex's public developer documentation does not document a public Yandex Music catalogue/playback API or a Music OAuth scope for third-party MIDlets.

Therefore this project does **not** pretend that Yandex ID login is equivalent to Yandex Music authorization. It does not embed a shared OAuth client ID, ask for a Yandex password, extract browser tokens/cookies, or call undocumented Music endpoints.

Official references:
- OAuth application registration: https://www.yandex.com/dev/id/doc/en/register-client
- Register an API access application: https://www.yandex.com/dev/id/doc/en/register-api
- Yandex ID API terms: https://yandex.ru/legal/authid_api/

## What is needed for full catalogue integration

A supported Yandex Music partner/developer API specification that explicitly grants this third-party client access to catalogue search, user library, playlists and playback, plus the OAuth client registration and scopes issued for that API. Without those, a standards-compliant OAuth flow can authenticate a Yandex ID but cannot authorize access to an undocumented Music API.

## Current application behaviour

The Java ME app remains a local music player and library manager. Search opens Yandex Music in the phone browser. Direct stream playback is available only for URLs the user is authorized to play and that the Nokia firmware/MMAPI supports.
