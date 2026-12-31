---
id: TERM-LANGUAGE-MODEL
type: domain-term
title: Language model
status: draft
defined-in: BC-LOCAL-TRANSLATION-RUNTIME
provenance:
  source: app/src/main/java/nie/translator/rtranslator/settings/ResourceManager.java; app/src/main/java/nie/translator/rtranslator/downloader/Downloader.java
  confidence: high
  recovered-from: observation
---

## Definition

Observed: A downloadable or bundled model package used by speech recognition or translation at runtime.

## Distinguish From

Observed: A language model is a persisted runtime asset, whereas a language resource is the active loaded representation used by a mode.

## Usage

Observed: Models are downloaded, decompressed, integrity-tested, installed, selected, and loaded before dependent translation flows run.
