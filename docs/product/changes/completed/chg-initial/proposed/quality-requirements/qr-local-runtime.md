---
id: QR-LOCAL-RUNTIME
type: quality-requirement
title: Keep translation processing local
status: draft
quality-attribute: offline-capability
applies-to:
  - UC-TEXT-TRANSLATION
  - UC-VOICE-CONVERSATION
  - UC-WALKIE-TALKIE
  - UC-IMAGE-TRANSLATION
verification:
  - id: QR-LOCAL-PROCESSING
    scenario: With the required models and language resources installed, a translation request is processed by the local translator and does not require a remote translation service.
provenance:
  source: app/src/main/java/nie/translator/rtranslator/voice_translation/neural_networks/translation/Translator.java; app/src/main/java/nie/translator/rtranslator/voice_translation/neural_networks/translation/BergamotTranslator.java
  confidence: high
  recovered-from: observation
---

## Requirement

Observed: Translation modes shall process input using locally loaded translation resources and native or ONNX model engines.

## Measurement

Inferred: An installed-model translation run completes without a network request to a remote translation endpoint.
