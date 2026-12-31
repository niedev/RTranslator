---
id: FR-RESUME-MODEL-DOWNLOADS
type: functional-requirement
title: Resume interrupted model downloads
status: draft
derived-from:
  - UC-DOWNLOAD-LANGUAGE-MODELS
  - BR-DOWNLOAD-INTEGRITY-BEFORE-INSTALL
verification:
  - id: FR-RESUME-DOWNLOAD
    scenario: When a model download is interrupted and the application starts the download group again, completed work is retained and incomplete work resumes or retries before installation.
provenance:
  source: app/src/main/java/nie/translator/rtranslator/downloader/Downloader.java
  confidence: high
  recovered-from: observation
---

## Requirement

Observed: The application shall persist enough download state to resume, retry, decompress, validate, and complete model downloads after interruption.

## Rationale

Observed: Downloader checks completed items, resumes active downloads, and continues the group through extraction and integrity validation.
