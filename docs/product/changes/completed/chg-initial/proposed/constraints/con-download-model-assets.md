---
id: CON-DOWNLOAD-MODEL-ASSETS
type: constraint
title: Model assets depend on Android download capabilities
status: draft
applies-to:
  - UC-DOWNLOAD-LANGUAGE-MODELS
  - UC-TRANSLATION-MODEL-READINESS
provenance:
  source: app/src/main/AndroidManifest.xml; app/src/main/java/nie/translator/rtranslator/downloader/Downloader.java
  confidence: high
  recovered-from: observation
---

## Constraint

Observed: Model acquisition and background download processing operate within Android storage, network, notification, and foreground-service capabilities declared by the application.

## Rationale

Observed: The manifest declares internet, network state, notification, data-sync foreground service, and storage-related integration needed by the download flow.

## Consequences

Inferred: Model preparation may be unavailable or incomplete when the required Android permissions, storage, network, or service execution conditions are not available.
