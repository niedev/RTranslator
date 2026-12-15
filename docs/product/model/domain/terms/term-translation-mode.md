---
id: TERM-TRANSLATION-MODE
type: domain-term
title: Translation mode
status: draft
defined-in: BC-LOCAL-TRANSLATION-RUNTIME
provenance:
  source: app/src/main/java/nie/translator/rtranslator/Global.java; app/src/main/java/nie/translator/rtranslator/voice_translation/neural_networks/translation/LanguageResourcesManager.java
  confidence: high
  recovered-from: observation
---

## Definition

Observed: An application operating mode that determines the language pair and resource set used for translation, including text, walkie-talkie, and conversation modes.

## Distinguish From

Observed: A translation mode is not a single translation request; it scopes persistent language selections and runtime resources.

## Usage

Observed: The application changes mode, loads mode-specific resources, and routes recognized or entered text through the selected mode.
