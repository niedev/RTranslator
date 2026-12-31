---
id: UC-VOICE-CONVERSATION
type: use-case
title: Translate a voice conversation
status: draft
primary-actor: ACT-APP-USER
supporting-actors: []
governed-by: []
uses-terms:
  - TERM-LANGUAGE-RESOURCE
  - TERM-TRANSLATION-MODE
provenance:
  source: app/src/main/AndroidManifest.xml
  confidence: medium
  recovered-from: inference
---

## Goal

Inferred: The user conducts a voice conversation using the dedicated conversation activity and service.

## Trigger

Observed: The manifest exposes VoiceTranslationActivity and ConversationService.

## Preconditions

Inferred: The app has loaded the models and the user has granted required audio permissions.

## Main Flow

Inferred: The user starts conversation mode; the app captures and translates speech while the conversation service runs.

## Alternative Flows

Inferred: The user may use the full-screen text activity while conversation mode is active.

## Failure Conditions

Observed: The manifest requires microphone and foreground-service permissions for this capability.

## Postconditions

Inferred: The user receives translated conversation output.
