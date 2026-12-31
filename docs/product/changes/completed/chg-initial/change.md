---
id: CHG-INITIAL
type: product-change
title: Recovered initial product snapshot
status: applied
base-revision: 'ae96b008e31323ba8b75f94e8b5d4c29b8c1307e'
operations:
  add:
    - ACT-APP-USER
    - UC-TRANSLATION-MODEL-READINESS
    - UC-VOICE-CONVERSATION
    - UC-WALKIE-TALKIE
    - UC-IMAGE-TRANSLATION
    - UC-TEXT-TRANSLATION
    - UC-DETECT-SPOKEN-LANGUAGE
    - UC-FIRST-TIME-SETUP
    - UC-DOWNLOAD-LANGUAGE-MODELS
    - UC-BLUETOOTH-PEER-COMMUNICATION
    - UC-MANAGE-SETTINGS-AND-MODELS
    - JRN-FIRST-USE-TO-TRANSLATION
    - BR-MODEL-READINESS-BEFORE-USE
    - BR-DOWNLOAD-INTEGRITY-BEFORE-INSTALL
    - TERM-LANGUAGE-RESOURCE
    - TERM-LANGUAGE-MODEL
    - TERM-TRANSLATION-MODE
    - BC-LOCAL-TRANSLATION-RUNTIME
    - FR-RESTORE-ONLY-AFTER-MODELS-READY
    - FR-RESUME-MODEL-DOWNLOADS
    - QR-LOCAL-RUNTIME
    - QR-FOREGROUND-VOICE-OPERATION
    - CON-DOWNLOAD-MODEL-ASSETS
    - SB-MODEL-DOWNLOAD-COMPLETION
    - SB-REDIRECT-UNREADY-ACTIVITY
  modify: []
  remove: []
---

Schema reference: docs/specification/frontmatter-reference.md#product-change

Every ID under `operations.add` and `operations.modify` needs a complete proposed artifact under `proposed/`, laid out exactly as it will live in the model. Set `base-revision` to the baseline commit this change was created against, quoted so YAML reads an all-digit revision as a string.

Validate the overlay before product approval. `status: approved` authorizes explicit apply; apply materializes the proposal on a working branch but does not accept it. A pull-request merge accepts the resulting baseline. Product-definition work and implementation work may share that pull request or proceed at different times, but Product Change status never records implementation, verification, release or deployment.

## Problem

The repository has no accepted Product Definition; the model directories contain only placeholders.

## Intended Product Outcome

A reviewable draft snapshot of the observable RTranslator product capabilities recovered from authorised repository evidence.

## Rationale

The Android manifest, application lifecycle, UI resources, tests and implementation expose product behaviour that is not yet represented in the accepted model.

## Affected Product Areas

Application startup and model readiness, voice conversation, walkie-talkie communication, image translation, and the person using the app.

## Open Questions

Further questions will be recorded as recovery evidence is processed.

## Product Acceptance

The human reviewer can trace each draft candidate to repository evidence, distinguish observed behaviour from inference, and confirm the candidate set represents the intended product boundary.

## Out of Scope

No implementation changes, external sources, issue history, or Git history are included.
