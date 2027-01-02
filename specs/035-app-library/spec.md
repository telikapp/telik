# Feature Specification: The library of all apps for agents

**Feature Branch**: `andrewkomkov/app-library` | **Created**: 2027-01-01 | **Status**: In progress

**Input**: The owner wants an agent to know at once what they watched, in all apps of the TV, with no scroll of the
screen by the agent. KinoPub limits the number of logins, so Telik must use the installed app and no login of its own.

## User Stories

### US1 - What did I watch (P1)
The agent calls one tool and gets the watched titles of all apps with the time, the episode and the position.

**Acceptance**: After one sync, `library` gives the KinoPub history with dates. The answer needs no screen.

### US2 - What can I continue (P1)
The agent gets the unfinished titles, the next episodes and the number of new episodes, each with a link if one exists.

### US3 - A journal for apps with no history (P2)
Netflix, YouTube and Prime Video give no history. The owner can turn on a journal on the TV. It keeps the title, the
time and the position of what plays.

### US4 - Time in apps (P3)
The agent gets the time in each app for the last days, if the owner gives Telik usage access.

## Functional Requirements

- **FR-001**: The tool `library` reads and joins all layers. It changes nothing and does not touch the screen.
- **FR-002**: The tool `library_sync` opens KinoPub, reads the screens "История" and "Я смотрю", and goes Home.
- **FR-003**: `library_sync` does not start while media plays, and not in standby. It stops when another app comes to
  the front.
- **FR-004**: A sync reads only the new part of the history. `full` reads it all. A time limit ends each sync, and the
  answer says if the history can have a gap.
- **FR-005**: Telik makes no login to KinoPub and reads no key, token or private file of an app.
- **FR-006**: The journal is off by default. It keeps an entry after 60 seconds of play. Turning it off deletes it.
- **FR-007**: The library stays on the TV, out of backups. The log holds counts only, no titles.
  `library_sync` with `forget` deletes it.
- **FR-008**: The answer names each app that gives no history, so the agent does not report a false "nothing".

## Success Criteria

- **SC-001**: The first sync reads at least 30 days of the KinoPub history of the owner in one or two calls.
- **SC-002**: `library` answers in less than 1 second.
