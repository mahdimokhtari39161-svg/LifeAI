# WOW AI — Android

A bilingual (Persian/English) AI-powered fun companion for Android, built with Kotlin and Jetpack Compose.

## Features in this starter
- Persian / English interface with RTL support
- Photo picker and AI photo analysis request flow
- Playful modules: apparent-age estimate, photo caption, object spotting, style feedback
- Mini quiz and daily fun card
- Custom adaptive launcher icon
- API endpoint configured outside the app source

## Important
Photo analysis requires the companion backend and an API key. The Android app does not contain or ship a secret API key. Age output is a rough entertainment-only estimate, never identity verification or a factual determination. Do not use it for decisions about a person.

## Build
Open this folder in Android Studio (Giraffe or newer), allow Gradle sync, then run the `app` configuration on Android 8.0+.

For photo analysis, set the backend base URL in the app's settings. The server must expose `POST /api/analyze` as multipart form data with fields `image` and `mode`, and return JSON with an `answer` string.

## Backend
See `backend/README.md`. Keep `OPENAI_API_KEY` on the server only.
