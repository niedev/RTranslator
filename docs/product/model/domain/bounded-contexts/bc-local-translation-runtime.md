---
id: BC-LOCAL-TRANSLATION-RUNTIME
type: bounded-context
title: Local translation runtime
status: draft
provenance:
  source: app/src/main/java/nie/translator/rtranslator/voice_translation/neural_networks/translation/Translator.java; app/src/main/java/nie/translator/rtranslator/voice_translation/neural_networks/translation/LanguageResourcesManager.java
  confidence: high
  recovered-from: observation
---

## Responsibility

Observed: Manage local speech recognition, language detection, translation models, dictionaries, and language resources used by the application's translation modes.

## Language

Observed: The implementation distinguishes translation modes, source and target languages, language resources, translation models, dictionaries, and detected languages.

## Boundaries

Observed: The context owns model/resource initialization, loading, reuse, unloading, translation, and language detection; Android UI and Bluetooth transport invoke it through service and activity APIs.

## External Relationships

Observed: It integrates with Android application storage, ONNX/native translation engines, FastText/Lingua language detection, and the voice and Bluetooth communication flows.
