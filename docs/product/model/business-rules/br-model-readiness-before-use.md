---
id: BR-MODEL-READINESS-BEFORE-USE
type: business-rule
title: Models must be ready before dependent flows
status: draft
applies-to:
  - UC-TRANSLATION-MODEL-READINESS
  - UC-TEXT-TRANSLATION
  - UC-VOICE-CONVERSATION
  - UC-WALKIE-TALKIE
provenance:
  source: app/src/main/java/nie/translator/rtranslator/GeneralActivity.java; app/src/main/java/nie/translator/rtranslator/LoadingActivity.java
  confidence: high
  recovered-from: observation
---

## Rule

Observed: A dependent translation activity must not continue until the required models and resources are loaded.

## Rationale

Observed: GeneralActivity redirects to loading when models are unavailable, and LoadingActivity initializes the translator and recognizer before restoring the requested flow.

## Examples

Observed: Launching a translation activity with unloaded models opens the loading flow first.

## Exceptions

Observed: The loading and access activities bypass this redirect because they are responsible for preparing access and resources.
