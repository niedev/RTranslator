---
id: SB-REDIRECT-UNREADY-ACTIVITY
type: structured-behaviour
title: Redirect an activity whose models are unavailable
status: draft
illustrates:
  - UC-TRANSLATION-MODEL-READINESS
  - BR-MODEL-READINESS-BEFORE-USE
when: A dependent translation activity is created while models are not loaded
given:
  - The application is running
  - The requested activity is not the loading or access flow
then:
  - The application starts the loading activity
  - The requested activity is not continued immediately
  - The requested activity can be restored after model initialization succeeds
provenance:
  source: app/src/main/java/nie/translator/rtranslator/GeneralActivity.java
  confidence: high
  recovered-from: observation
---

## Intent

Observed: Prevent a dependent translation screen from operating without initialized models.

## Boundaries

Observed: This behaviour covers lifecycle gating and restoration; it does not define how individual models are downloaded.
