---
id: UC-TRANSLATION-MODEL-READINESS
type: use-case
title: Prepare translation models before restoring the app
status: draft
primary-actor: ACT-APP-USER
supporting-actors: []
governed-by: []
uses-terms:
  - TERM-LANGUAGE-MODEL
  - TERM-LANGUAGE-RESOURCE
provenance:
  source: app/src/main/java/nie/translator/rtranslator/GeneralActivity.java; app/src/main/AndroidManifest.xml
  confidence: high
  recovered-from: observation
---

## Goal

Observed: The user reaches a usable activity after required translation models are loaded.

## Trigger

Observed: The system restores or launches an activity while the global application reports that models are not loaded.

## Preconditions

Observed: The application is running and a user-facing activity is being created.

## Main Flow

1. The application detects that models are unavailable.
2. It starts the loading activity instead of restoring the dependent activity.
3. After loading, it restores the latest fragment or activity state.

## Alternative Flows

The loading activity and access activity bypass this redirect.

## Failure Conditions

If models remain unavailable, the dependent activity is not continued.

## Postconditions

The requested activity can operate with models loaded.
