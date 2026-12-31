---
id: UC-WALKIE-TALKIE
type: use-case
title: Communicate with walkie-talkie translation
status: draft
primary-actor: ACT-APP-USER
supporting-actors: []
governed-by: []
uses-terms:
  - TERM-LANGUAGE-RESOURCE
  - TERM-TRANSLATION-MODE
provenance:
  source: app/src/main/AndroidManifest.xml
  confidence: medium
  recovered-from: inference
---

## Goal

Inferred: The user exchanges translated speech through walkie-talkie mode.

## Trigger

Observed: The manifest exposes WalkieTalkieService and a walkie-talkie app widget.

## Preconditions

Inferred: The user has enabled the required microphone, Bluetooth and foreground-service access.

## Main Flow

Inferred: The user starts walkie-talkie mode and the app provides translated audio communication.

## Alternative Flows

Observed: The widget provides an alternate entry point for walkie-talkie mode.

## Failure Conditions

Observed: The manifest declares microphone, Bluetooth and foreground-service permissions.

## Postconditions

Inferred: Participants receive translated walkie-talkie communication.
