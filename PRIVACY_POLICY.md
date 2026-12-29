# Pixo Privacy Policy

Pixo processes project, video, AI configuration, and optional Health Connect data locally on the user's device unless the user explicitly uses an online provider.

## Health data

Pixo can request read-only access to steps and heart-rate records through Android Health Connect. Pixo does not write health records. Health data is used only to display requested summaries in the app and is not sold or used for advertising.

Pixo does not upload Health Connect data to Pixo servers or include it in AI prompts. Users can revoke Health Connect access in Android settings.

## AI providers

Gemini and OpenAI API keys are stored in encrypted app preferences. A user prompt and provider request are sent to the selected provider only when the user starts AI generation. Custom providers receive requests only as configured by the user. Veo prompts, output settings, and operation status requests are sent to the configured Pixo backend with Firebase App Check; the backend may forward the request to its configured video-generation provider. Data handling then depends on that backend and provider.

## 3D generation

The Meshy API key is stored in encrypted app preferences. When the user requests model generation, the selected model category and prompt are sent to Meshy; Meshy returns a GLB model that Pixo downloads and stores locally. Meshy may charge the user's account or retain prompt/task data under its own terms. Imported GLB files and turntable videos are processed and stored locally.

## Video and project data

Project and exported video files remain in Android app storage or in the MediaStore location selected by the app. Pixo does not require cloud account storage.

## Data deletion

Users can delete project and app data by clearing app storage or uninstalling Pixo. Health permissions can be revoked independently in Android or Health Connect settings.
