# NEXUS AI — Android starter project

A JARVIS-inspired Android app built with Kotlin + Jetpack Compose.

## Included
- Futuristic dark/cyan dashboard and animated arc-reactor centerpiece
- Android speech-to-text via the installed speech recognition service
- Text-to-speech responses
- AI chat and image/video generation API client hooks
- Camera capture through the installed camera app
- Local personal notes/memory
- Home, Assistant, Studio, Vision and Memory screens

## Requirements
- Android Studio Ladybug or newer
- JDK 17
- Android SDK 35
- Internet connection

## Open and run
1. Unzip this project.
2. In Android Studio choose **Open** and select the `NexusAI` folder.
3. Allow Gradle sync to finish.
4. Connect an Android phone with USB debugging enabled, or create an emulator.
5. Press **Run**.

## Connect an AI backend
The app intentionally does not embed provider API keys. Never put OpenAI, image-generation, video-generation, or search secrets in an Android APK.

1. Deploy an HTTPS backend you control.
2. In `app/build.gradle.kts`, replace `https://YOUR_BACKEND_URL` in `API_BASE_URL`.
3. Implement these JSON endpoints:

### POST /chat
Request: `{"message":"Hello NEXUS"}`
Response: `{"reply":"Hello. How can I help?"}`

### POST /generate/image
Request: `{"prompt":"A cinematic sci-fi city"}`
Response: `{"reply":"Image job queued. Return a job ID or hosted result URL in your production implementation."}`

### POST /generate/video
Request: `{"prompt":"A cinematic sci-fi city fly-through"}`
Response: `{"reply":"Video job queued. Return a job ID or hosted result URL in your production implementation."}`

Add authenticated endpoints for `/search`, `/weather`, `/news`, `/vision/analyze`, and automation integrations as needed. Add user authentication, rate limits, request validation, and usage limits on the server.

## Important implementation notes
- Voice input uses Android's `RecognizerIntent`; availability and offline support depend on the device speech service.
- Voice output uses Android TextToSpeech.
- Camera capture currently launches the device camera app. The captured thumbnail is not yet uploaded to a vision model.
- Personal memory is local app preference storage and is not cloud-synced or encrypted.
- Smart automation is represented in the UI roadmap; production scheduling, background work and notifications need Android WorkManager/AlarmManager plus notification permission handling.
- Weather, news and web search need live data providers through your backend.
- Image/video generation needs a provider account and backend job handling. Long-running video jobs should use job IDs and polling/webhooks rather than keeping one HTTP request open.

## Suggested production architecture
Android app → authenticated HTTPS backend → model/search/weather/video providers.
Store secrets only on the backend. Use HTTPS, OAuth/JWT, encrypted local storage, consent for camera/microphone, and a clear memory deletion control.
