---
id: UC-MANAGE-SETTINGS-AND-MODELS
type: use-case
title: Manage translation settings and language models
status: draft
primary-actor: ACT-APP-USER
supporting-actors: []
governed-by: []
uses-terms:
  - TERM-LANGUAGE-MODEL
  - TERM-LANGUAGE-RESOURCE
provenance:
  source: app/src/main/java/nie/translator/rtranslator/settings/SettingsActivity.java; app/src/main/java/nie/translator/rtranslator/settings/SettingsFragment.java; app/src/main/java/nie/translator/rtranslator/settings/ModelManagerFragment.java; app/src/main/java/nie/translator/rtranslator/settings/MozillaManagerFragment.java; app/src/main/java/nie/translator/rtranslator/settings/ResourceManager.java; app/src/main/java/nie/translator/rtranslator/settings/LanguagePreference.java; app/src/main/java/nie/translator/rtranslator/settings/SeekBarPreference.java
  confidence: high
  recovered-from: observation
---

## Goal

Observed: The user configures languages, speech settings and translation resources.

## Trigger

Observed: The user opens Settings or the model manager.

## Preconditions

Observed: The app has reached a usable state with model resources available.

## Main Flow

1. The user opens settings or model management.
2. The user selects languages, translation quality, speech controls or text-transcription preferences.
3. The user downloads, pauses, resumes or deletes optional language models.
4. The app persists the selected settings and updates available languages.

## Alternative Flows

The user can open the model manager directly after startup or navigate to the Mozilla language manager.

## Failure Conditions

The app reports download, network or text-to-speech errors and can prevent deletion of the last available translation model.

## Postconditions

Selected settings and model availability are reflected in subsequent translation flows.
