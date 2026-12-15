---
id: SB-MODEL-DOWNLOAD-COMPLETION
type: structured-behaviour
title: Complete a model download
status: draft
illustrates:
  - UC-DOWNLOAD-LANGUAGE-MODELS
  - BR-DOWNLOAD-INTEGRITY-BEFORE-INSTALL
when: A configured model download reaches its final byte
given:
  - The download is not paused
  - The model package has configured extraction or integrity checks
then:
  - The package is extracted when required
  - The extracted or downloaded model is integrity-tested when required
  - The download state is persisted as completed only after those checks succeed
provenance:
  source: app/src/main/java/nie/translator/rtranslator/downloader/Downloader.java
  confidence: high
  recovered-from: observation
---

## Intent

Observed: Make a model usable only after the complete download pipeline succeeds.

## Boundaries

Observed: This behaviour covers download completion, extraction, integrity testing, and completion state; it does not define the model's translation quality.
