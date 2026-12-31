---
id: UC-TEXT-TRANSLATION
type: use-case
title: Translate typed text
status: draft
primary-actor: ACT-APP-USER
supporting-actors: []
governed-by: []
uses-terms:
  - TERM-LANGUAGE-RESOURCE
  - TERM-TRANSLATION-MODE
provenance:
  source: app/src/main/java/nie/translator/rtranslator/voice_translation/_text_translation/TranslationFragment.java
  confidence: high
  recovered-from: observation
---

## Goal

Observed: The user translates entered text between selected languages.

## Trigger

Observed: The user opens the text translation mode and submits text for translation.

## Preconditions

Inferred: The required language resources and translation models are ready.

## Main Flow

Observed: The user selects source and target languages, enters text, submits it, and receives translated text in the conversation view.

## Alternative Flows

Observed: The user can change the selected languages and use the text input controls before submitting another translation.

## Failure Conditions

Observed: Translation depends on the application having the required language resources available.

## Postconditions

Observed: The translated text is displayed as a message associated with the selected language pair.
