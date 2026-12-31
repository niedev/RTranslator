---
id: UC-DOWNLOAD-LANGUAGE-MODELS
type: use-case
title: Download and prepare language models
status: draft
primary-actor: ACT-APP-USER
supporting-actors: []
governed-by: []
uses-terms: []
provenance:
  source: app/src/main/java/nie/translator/rtranslator/access/DownloadFragment.java; app/src/main/java/nie/translator/rtranslator/Global.java; app/src/main/java/nie/translator/rtranslator/LoadingActivity.java
  confidence: high
  recovered-from: observation
---

## Goal

Observed: The user obtains the model resources required for translation.

## Trigger

Observed: The initial download group is absent or incomplete.

## Preconditions

Observed: The app can access its download service and storage.

## Main Flow

1. The app starts or resumes the initial download group.
2. It displays progress, integrity testing and unzipping status.
3. The user can pause, resume or retry downloads.
4. When all downloads complete, the app opens the model manager or continues initialization.

## Alternative Flows

The app restores saved download status and can warn when available storage is insufficient.

## Failure Conditions

Download or transfer errors are displayed with a retry action; model loading errors can return the user to setup.

## Postconditions

Required model resources are downloaded, checked and available for initialization.
