---
id: ACT-APP-USER
type: actor
title: App user
status: draft
actor-kind: human
provenance:
  source: app/src/main/AndroidManifest.xml; app/src/main/java/nie/translator/rtranslator/GeneralActivity.java
  confidence: medium
  recovered-from: inference
---

## Purpose

Observed: The application exposes user-facing activities for translation and configuration. 
Inferred: A human app user initiates and consumes these interactions.

## Goals

Observed: The app provides activities for voice, conversation, walkie-talkie, image translation and settings.

## Responsibilities

Observed: The user can enter the app through its launcher and interact with the exposed translation activities.

## Boundaries

Inferred: The user is not responsible for model loading or native cache management.
