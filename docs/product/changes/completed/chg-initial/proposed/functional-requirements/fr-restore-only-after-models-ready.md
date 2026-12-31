---
id: FR-RESTORE-ONLY-AFTER-MODELS-READY
type: functional-requirement
title: Restore translation flows only after models are ready
status: draft
derived-from:
  - UC-TRANSLATION-MODEL-READINESS
  - BR-MODEL-READINESS-BEFORE-USE
verification:
  - id: FR-RESTORE-READY
    scenario: When a dependent activity starts with unavailable models, the application opens the loading flow and restores the dependent activity only after initialization succeeds.
provenance:
  source: app/src/main/java/nie/translator/rtranslator/GeneralActivity.java; app/src/main/java/nie/translator/rtranslator/LoadingActivity.java
  confidence: high
  recovered-from: observation
---

## Requirement

Observed: The application shall gate dependent translation activities on successful model and recognizer initialization.

## Rationale

Observed: The lifecycle redirect and loading flow prevent dependent activities from running without their required runtime resources.
