# Feature Specification: iPhone notifications that behave

**Feature Branch**: `andrewkomkov/ancs-reliability` (PR 1), `andrewkomkov/ancs-panel` (PR 2), `andrewkomkov/ancs-calls`
(PR 3). Stacked pull requests, they merge bottom-up.
**Created**: 2026-12-07
**Status**: In progress.
**Input**: Owner, 2026-12-07: "уведомления иногда странно работают, доработай UX". The owner chose all five proposals
(A to E) of the review below, with no pause of the video on a call.

## Review (2026-12-07)

The logcat buffer of the TV held one `IphoneLink` line after the restart for 3.3.0, so the review comes from the code
and `dumpsys notification`.

1. `IphoneLink` kept the asked uids in a queue (`asked`). The queue gave the number of attributes of the next answer.
   Sometimes iOS refuses a Get Notification Attributes command: the notification went away before the command, as a
   call that ends. Then the uid stayed in the queue, and the next answers used the wrong count. An answer joined the
   next one, and Telik lost a notification or showed the text of another one.
2. When the link drops, the cards of the Home list and the posts in the TV notification list stay. After a reconnect,
   iOS sends the notifications that it still has, with the flag `PreExisting`. Telik ignored them. Thus the cards that
   the owner cleared on the iPhone during the drop stayed. On 2026-12-07 at 20:34 the iPhone had no link, and
   `dumpsys notification` showed 4 iPhone posts (ids 23, 24, 30, 40).
3. Telik asked for 64 bytes of title and 256 bytes of message: about 32 and 128 Cyrillic letters. It did not ask for
   the subtitle (the subject of a mail, the sender in a group chat).
4. Telik ignored `Modified` events: an edited message kept its old text.
5. Silent notifications did not go to the list.
6. A burst of messages of one chat gave up to 4 panels of 8 s, and then a panel "N more" for 8 s more.
7. A panel with a positive action (a call) took all keys of the remote for 30 s, and Back declined the call.
8. The icon of the app came after the first panel, and Telik drew the panel again (a flicker).

## User Scenarios and Testing

### User Story 1 - The list matches the iPhone (Priority: P1, PR 1)

Each notification comes once and with its own text. The owner clears a notification on the iPhone. Then it goes away
from the Home list and from the TV notification list, also when the link was down at that time.

**Independent Test**: Send 3 messages, clear one on the iPhone while Bluetooth of the iPhone is off, turn Bluetooth on.
In 10 s the Home list and `dumpsys notification` hold the 2 other ones only.

### User Story 2 - One panel per chat, small over the video (Priority: P1, PR 2)

New messages of the chat that is on the screen update the panel ("3 new") instead of a new panel. The panel shows how
many wait. Over a playing video the panel is one line.

**Independent Test**: With a video playing, send 4 messages from one chat. One panel of one line shows the last text
and "4 new", for at most 10 s after the last message.

### User Story 3 - A call does not take the remote (Priority: P2, PR 3)

The call panel takes OK (answer) and a long Back (decline). A short Back closes the panel. All other keys go to the
app on the screen.

**Independent Test**: Call the iPhone while a video plays. Left and right seek the video, a short Back closes the
panel and the call rings on, OK answers.

### User Story 4 - Quiet notifications stay quiet (Priority: P2, PR 3)

Silent notifications of the iPhone go to the list with no panel. With "Only calls during video" on, a playing video
shows only call panels.

## Requirements

### PR 1: reliability (US1)

- **FR-001**: Telik finds the asked attributes of an answer by the uid in the answer, not by the order of the requests.
- **FR-002**: A refused Control Point command removes its uid from the asked uids. At most 64 asks wait.
- **FR-003**: After the subscription, Telik collects the uids of the `PreExisting` and new events. 3 s after the last
  of them, it removes the iPhone cards and the TV posts whose uid is not among them.
- **FR-004**: At the start of the feature, Telik removes the iPhone posts of an earlier run from the TV notification
  list. At the stop, it removes all of its iPhone posts.
- **FR-005**: Telik asks for 128 bytes of title, 128 bytes of subtitle and 512 bytes of message. It drops a UTF-8
  sequence that the iPhone cut at the end.
- **FR-006**: The panel and the list show the subtitle under the title.
- **FR-007**: A `Modified` event of a known notification updates its card, its TV post and its panel, with no new panel.
- **FR-009**: A new notification in the burst after the subscription goes to the list only, with no panel. In the TV
  check on 2026-12-07 at 21:20, iOS sent 3 old notifications (Wallet, Photos) in that burst with flags 16 and 48,
  without `PreExisting`. Before this change, they showed a panel again after each reconnect.
- **FR-008**: The log holds the uid, the app id, the flags, the lengths and the error codes only (spec 017 FR-006).
- **FR-015**: The settings list does not stop when a toggle hides rows below the focus. In the TV check on
  2026-12-08, a click on "iPhone notifications" through MCP left the focus on row 13 of 9. The description of the
  row then read past the end of the list (`TvScreens.kt:511`), and the app stopped. The same code is on main.

### PR 2: grouping and the compact panel (US2)

- **FR-010**: A new notification can have the app and the title of the current panel or of a waiting panel. Then it
  updates that panel and counts it ("3 new"). The current panel then stays its full time again from the update.
- **FR-011**: A panel stays 5 s, 1 s more for each 60 characters of text, at most 10 s.
- **FR-012**: The panel shows "+N" when N notifications wait. More than 3 waiting: the oldest one goes to the list only.
  The panel "N more" goes away.
- **FR-013**: A setting "Panel": "Full", "One line during video" (the default), "List only". "During video": a media
  session plays and Telik is not in front.
- **FR-014**: The icon that comes after the first panel replaces the letter in the panel with no new window.

### PR 3: calls and quiet notifications (US3, US4)

- **FR-020**: A panel with a positive action does not take the focus. While it shows, the accessibility service of
  Telik takes three keys: OK (positive action), a Back of 0.6 s or more (negative action), a short Back (close the
  panel). The other keys go to the app on the screen.
- **FR-021**: A notification with the flag `Silent` goes to the list and the TV notification list with no panel.
- **FR-022**: A setting "Only calls during video", off by default. When it is on, only a notification with a positive
  action shows a panel during video.

## Success Criteria

- **SC-001**: After a reconnect, the Home list holds no notification that the iPhone no longer has (US1 test).
- **SC-002**: 4 messages of one chat give one panel (US2 test).
- **SC-003**: During a call panel, the arrows of the remote work in the video app (US3 test).
