---
id: UC-BLUETOOTH-PEER-COMMUNICATION
type: use-case
title: Communicate with nearby peers over Bluetooth
status: draft
primary-actor: ACT-APP-USER
supporting-actors: []
governed-by: []
uses-terms: []
provenance:
  source: app/src/main/java/nie/translator/rtranslator/Global.java; app/src/main/java/nie/translator/rtranslator/bluetooth/BluetoothCommunicator.java; app/src/main/java/nie/translator/rtranslator/bluetooth/BluetoothConnection.java; app/src/main/java/nie/translator/rtranslator/bluetooth/BluetoothConnectionClient.java
  confidence: high
  recovered-from: observation
---

## Goal

Observed: The user can discover, connect to and exchange text or data with nearby peers.

## Trigger

Observed: The Bluetooth communicator is initialized and advertising or discovery is started.

## Preconditions

Observed: Bluetooth permissions and a supported Bluetooth Low Energy device are available.

## Main Flow

1. The app advertises or discovers nearby peers.
2. The user accepts or initiates a connection.
3. The app establishes a peer connection and exchanges messages or data.
4. The app attempts reconnection after temporary connection loss.

## Alternative Flows

The user can reject a connection, disconnect a peer, or communicate with multiple connected peers.

## Failure Conditions

The app reports unsupported Bluetooth, rejected connections, connection failures and disconnections.

## Postconditions

Messages or data are delivered to connected peers, or the peer remains queued for reconnection.
