# 0012: Export and import the data as one JSON file

- **Status:** Accepted
- **Date:** 2026-12-22
- **Deciders:** Jenil, Claude (engineering)
- **Related:** [0008](0008-ship-core-defer-rest.md), [0011](0011-foreign-currency-capture.md), [PRIVACY](../PRIVACY.md)

## Context

The app turns off Android backup, so its data exists only on the phone. If the
user deletes the app, or loses the phone, the history is gone. The user must be
able to keep a copy and put it back.

## Decision

Settings has Export and Import. An export is one JSON (JavaScript Object
Notation) file, saved through the system file picker. An import only adds.

- **Contents.** Every payment with all its fields, every category, the monthly
  limits, and the learned merchant rules. Deleted payments are in the file, marked
  as deleted, so that they do not come back as new ones. `smsRaw`, the reminder
  setting and the capture switch are left out.
- **An import never changes or deletes a stored row.** Payments are matched by id.
  If the app already has a payment, limit or rule, its own version stays. The same
  file can be imported again with no effect.
- **Categories are matched by id, then by name.** Each install gives the default
  categories new ids, so an id alone does not match on a new phone.
- **All or nothing.** The whole file is checked before a write, and the payments
  and categories go in with one database transaction.
- **The file has a version number.** A file from a later version is refused with a
  message. A change to a field needs a new version, and version 1 must stay
  readable. Version 2 adds accounts and recurring payments, and version 3
  adds the month of a yearly one ([0015](0015-recurring-payments.md)).

## Consequences

- **Good:** The history survives a new phone or a new install. No new permission.
- **Bad:** The file is not encrypted. The Settings screen says that anyone with the
  file can read it. The export is manual, so the copy is as old as the last export.
- **Neutral:** A payment that the user deleted in the app stays deleted after an
  import. A new install also keeps its "Sample coffee" example until the user
  deletes it.

## Alternatives considered

- **Android backup.** Rejected. It sends the data to a cloud account, which
  [PRIVACY](../PRIVACY.md) rules out.
- **A copy of the database file.** Rejected. An import would have to replace all
  the data in the app, not add to it.
- **CSV (comma-separated values).** Rejected for now. It cannot hold categories,
  limits and rules in one file. It can be added later for spreadsheets.
- **A password on the file.** Deferred. A forgotten password would lose the data. The automatic
  backup has one, because it leaves the phone ([0016](0016-automatic-backup.md)).
