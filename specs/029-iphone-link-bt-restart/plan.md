# Implementation Plan: The iPhone link comes back after a Bluetooth restart

**Branch**: `andrewkomkov/iphone-link-bt-restart` | **Date**: 2026-12-07 | **Spec**: [spec.md](spec.md)

## Cause

`IphoneLink.open()` opens the GATT server and starts the advertisement one time. A restart of the Bluetooth stack
removes both in the stack, but `IphoneLink` keeps the dead objects and its status. Nothing in Telik listened to the
adapter state. From `NO_BLUETOOTH` there was no new try.

## Changes

- `ancs/LinkRules.kt` (new): the pure rules. The step for an adapter state, the wait for the next open, the wait for the
  next advertisement start. Unit tests in `LinkRulesTest.kt`.
- `ancs/IphoneLink.kt`: `start()` registers a receiver for `ACTION_STATE_CHANGED` on the link thread, `stop()` removes
  it. `open()` posts a new try while Bluetooth is not ready. `AdvertiseCallback.onStartFailure` posts a new start.
  `close()` and `stop()` remove the pending tries.

- `ancs/LinkRules.kt`: `foreign()` (HID without ANCS) and `newClient()` (at most 3 new clients). `ancs/IphoneLink.kt`:
  the `ignored` addresses, `takeNextLink()` from `getConnectedDevices(GATT_SERVER)`, and a new client after a refused
  operation before `CONNECTED`. The refused log line has the code of the last ANCS write.

- `ancs/IphoneLink.kt`: after the fast tries without ANCS, keep the link and set `NO_ANCS`. Look again every 30 s,
  with one pending look for each client. Remove the drop and the restart (`drops`, `cancelConnection`).

## Constitution Check

No new permission: `ACTION_STATE_CHANGED` needs none. The log holds only states and error codes (III). The logic has
unit tests, the behavior is checked on the TV (V). A Bluetooth restart for the check stops a Bluetooth headset and the
remote for a few seconds: the check is done when nothing plays on a headset (VI).
