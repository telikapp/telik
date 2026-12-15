# Feature Specification: Keep the Home screen when the crash guard trips

**Feature Branch**: `andrewkomkov/home-guard`
**Created**: 2026-12-15
**Status**: Code done
**Input**: Owner, 2026-12-15: "ща чето просто черный экран на телевизоре - чекани". After a reboot, the TV showed the
black `FallbackHome` of the system. The crash guard (spec 012 FR-017) had disabled the Home alias of Telik. The maker
Home screen on this TV is disabled, so nothing was left.

## User Scenarios and Testing

### User Story 1 - The TV always has a Home screen (Priority: P1)

The crash guard drops the Home role only when another Home screen is installed and enabled. Without one, a dropped role
gives only a black screen, so Telik keeps it.

**Independent Test**: On a TV with no other Home screen, make three starts fail. Home still opens Telik.

### User Story 2 - Telik repairs a dropped role (Priority: P1)

When the Home screen of Telik draws its first frame, and the alias is off, and no other Home screen exists, Telik turns
the alias on again. This repairs TVs where the guard already tripped.

### User Story 3 - A normal end is not a failed start (Priority: P2)

A start counts as failed only when the activity ends without its first frame and without `onDestroy`. A configuration
change or a finish during boot does not count.

## Requirements

- **FR-001**: `CrashGuard` drops the alias only when `otherHomes > 0`. Other Home screens are HOME activities of other
  packages with a priority of 0 or more. The system `FallbackHome` has a negative priority.
- **FR-002**: On the first frame, if the alias is off and `otherHomes == 0`, turn the alias on.
- **FR-003**: `onDestroy` of the Home activity sets the failure count to 0.

## Success Criteria

- **SC-001**: After a reboot of the TV, Home opens Telik.
