---
id: UC-DETECT-SPOKEN-LANGUAGE
type: use-case
title: Detect the language of spoken input
status: draft
primary-actor: ACT-APP-USER
supporting-actors: []
governed-by: []
uses-terms: []
provenance:
  source: app/src/main/java/nie/translator/rtranslator/voice_translation/neural_networks/translation/LanguageDetector.java
  confidence: high
  recovered-from: observation
---

## Goal

Observed: The application identifies the language of recognized text so it can select the appropriate translation direction.

## Trigger

Observed: Voice input is recognized in a mode that supports automatic language detection.

## Preconditions

Inferred: The language-detection resources and the candidate language set are available.

## Main Flow

Observed: The application normalizes recognized text, applies dictionary or language-model detection strategies, and returns a detected language code.

## Alternative Flows

Observed: For short input, the application may use special-word mappings, dictionaries, or Lingua before FastText; if no language is identified it returns an undefined result.

## Failure Conditions

Observed: Detection can fail to identify a language and return `und`.

## Postconditions

Observed: A detected language is associated with the recognized result when identification succeeds.
