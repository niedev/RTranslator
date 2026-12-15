---
id: BR-DOWNLOAD-INTEGRITY-BEFORE-INSTALL
type: business-rule
title: Downloads must pass integrity checks before installation
status: draft
applies-to:
  - UC-DOWNLOAD-LANGUAGE-MODELS
  - UC-TRANSLATION-MODEL-READINESS
provenance:
  source: app/src/main/java/nie/translator/rtranslator/downloader/Downloader.java; app/src/main/java/nie/translator/rtranslator/access/DownloadFragment.java
  confidence: high
  recovered-from: observation
---

## Rule

Observed: A downloaded model package must be decompressed and pass its configured integrity check before it is treated as ready.

## Rationale

Observed: Downloader resumes incomplete work, unzips packages, tests integrity, and reports errors before completion is persisted.

## Examples

Observed: A completed archive enters decompression and integrity testing before the download group reports completion.

## Exceptions

Observed: A non-archive file can complete without archive extraction, but still follows its configured completion path.
