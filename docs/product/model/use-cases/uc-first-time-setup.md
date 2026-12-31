---
id: UC-FIRST-TIME-SETUP
type: use-case
title: Complete first-time app setup
status: draft
primary-actor: ACT-APP-USER
supporting-actors: []
governed-by: []
uses-terms: []
provenance:
  source: app/src/main/java/nie/translator/rtranslator/access/AccessActivity.java; app/src/main/java/nie/translator/rtranslator/access/UserDataFragment.java; app/src/main/java/nie/translator/rtranslator/access/NoticeFragment.java
  confidence: high
  recovered-from: observation
---

## Goal

Observed: The user supplies required profile and privacy information before using translation features.

## Trigger

Observed: The app starts without a saved user name or completed initial download.

## Preconditions

Observed: The access activity is available.

## Main Flow

1. The app shows the notice screen.
2. The user proceeds to enter a name, optionally selects a profile image and confirms privacy terms.
3. The app saves the profile data and proceeds to model downloads.

## Alternative Flows

If profile data and downloads already exist, the app opens the model manager instead.

## Failure Conditions

The app remains in setup when the name is empty, unsupported characters are used, or privacy terms are not accepted.

## Postconditions

The user's setup data is stored and the download flow is available.
