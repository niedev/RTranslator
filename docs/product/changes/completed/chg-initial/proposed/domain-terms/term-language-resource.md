---
id: TERM-LANGUAGE-RESOURCE
type: domain-term
title: Language resource
status: draft
defined-in: BC-LOCAL-TRANSLATION-RUNTIME
provenance:
  source: app/src/main/java/nie/translator/rtranslator/voice_translation/neural_networks/translation/LanguageResourcesManager.java
  confidence: high
  recovered-from: observation
---

## Definition

Observed: A model, dictionary, or translation-pair resource loaded for a language and translation mode.

## Distinguish From

Observed: A language resource is not the selected language itself; it is the runtime data needed to process that language.

## Usage

Observed: Resources are loaded, shared between modes when possible, updated when languages change, and unloaded when no longer needed.
