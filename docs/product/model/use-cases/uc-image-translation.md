---
id: UC-IMAGE-TRANSLATION
type: use-case
title: Translate text from an image
status: draft
primary-actor: ACT-APP-USER
supporting-actors: []
governed-by: []
uses-terms: []
provenance:
  source: app/src/main/AndroidManifest.xml
  confidence: medium
  recovered-from: inference
---

## Goal

Inferred: The user obtains a translation of text captured from an image.

## Trigger

Observed: The manifest exposes ImageActivity.

## Preconditions

Inferred: The user can provide an image and the translation models are ready.

## Main Flow

Inferred: The user opens image translation, supplies an image, and receives translated text.

## Alternative Flows

Inferred: The image may be supplied through the activity's supported Android entry points.

## Failure Conditions

Observed: Model readiness is a prerequisite for dependent activities.

## Postconditions

Inferred: Translated text is displayed to the user.
