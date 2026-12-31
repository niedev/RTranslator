---
id: JRN-FIRST-USE-TO-TRANSLATION
type: journey
title: From first launch to translation
status: draft
primary-actor: ACT-APP-USER
steps:
  - use-case: UC-FIRST-TIME-SETUP
  - use-case: UC-DOWNLOAD-LANGUAGE-MODELS
  - use-case: UC-TRANSLATION-MODEL-READINESS
  - use-case: UC-TEXT-TRANSLATION
provenance:
  source: app/src/main/java/nie/translator/rtranslator/access/AccessActivity.java; app/src/main/java/nie/translator/rtranslator/access/DownloadFragment.java; app/src/main/java/nie/translator/rtranslator/LoadingActivity.java; app/src/main/java/nie/translator/rtranslator/voice_translation/_text_translation/TranslationFragment.java
  confidence: high
  recovered-from: observation
---

## Intended Outcome

Inferred: A new user completes setup and model preparation, then translates text.

## Entry Conditions

Observed: The application is launched without completed access/setup state or without required models.

## Journey Narrative

Observed: The application presents access/setup, downloads required language models, initializes the translation runtime, and opens a translation mode.

## Variants and Branches

Observed: Downloads may pause, resume, retry, fail integrity checks, or require another attempt before the translation mode is available.

## Completion Conditions

Observed: The user reaches a translation mode with the required resources loaded.
