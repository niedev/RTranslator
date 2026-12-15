---
id: QR-FOREGROUND-VOICE-OPERATION
type: quality-requirement
title: Maintain voice operation while foreground service is active
status: draft
quality-attribute: availability
applies-to:
  - UC-VOICE-CONVERSATION
  - UC-WALKIE-TALKIE
verification:
  - id: QR-VOICE-SERVICE
    scenario: While voice translation is active, the service runs as a foreground microphone service and continues handling recognition, translation, and speech output.
provenance:
  source: app/src/main/AndroidManifest.xml; app/src/main/java/nie/translator/rtranslator/voice_translation/VoiceTranslationService.java
  confidence: high
  recovered-from: observation
---

## Requirement

Observed: Active voice translation shall run through a foreground service configured for microphone and data synchronization work.

## Measurement

Inferred: During an active voice session, the service remains bound and its foreground notification remains present while recognition is running.
