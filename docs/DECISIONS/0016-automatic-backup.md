# 0016: An encrypted backup to Google Drive each night

- **Status:** Accepted
- **Date:** 2026-12-29
- **Deciders:** Jenil (owner), Claude (engineering)
- **Related:** [0012](0012-export-and-import.md), [PRIVACY](../PRIVACY.md)

## Context

An export is as old as the last time that the user made one. The owner wants a backup that
needs no action, and asked for a copy in Google Drive. The data must stay private.

## Decision

Settings has "Automatic backup". The user types a password and picks a place once. The app then
saves an encrypted export over the same file each night.

- **The place is one document from the system file picker.** The app keeps access to that document
  only. It cannot see the rest of Google Drive, and it holds no Google sign-in.
- **The file is encrypted on the phone.** AES-256-GCM (Advanced Encryption Standard, Galois/Counter
  Mode), with a key made from the password by PBKDF2 (Password-Based Key Derivation Function 2) with
  SHA-256 (Secure Hash Algorithm) and 600,000 rounds.
- **The password is not stored.** The key goes in the Android Keystore, where it can encrypt but
  cannot be read out. A restore makes the key again from the password.
- **Each save is read back and compared.** Only a copy that is the same counts as a backup.
- **A smaller copy never replaces a larger one.** The app marks payments as deleted and never removes
  them, so fewer payments mean that something is wrong.
- **A failure is visible.** After three days with no good backup, Settings shows "Not working" and the
  app posts a notification.
- **Import opens the backup.** It asks for the password, then adds the data as in ADR-0012.
- **The outer file has its own version number.** Version 1 must stay readable. The export inside keeps
  its own version.

## Consequences

- **Good:** no new permission, no new library, no server, and no change to the database.
- **Bad:** a lost password makes the backup useless. The user can turn the backup off and on again with a
  new password while the phone still works.
- **Bad:** if the file is moved out of reach or deleted, the user must pick a place again.
- **Neutral:** the time is about 03:00, but Android decides. It needs a network connection.

## Alternatives considered

- **PostgreSQL on a server.** Rejected. It costs money, needs care, and is one more place that can leak.
- **Android's own backup.** Rejected. Google stores it out of sight, and the user cannot check it or
  open it with another build of the app.
- **The Google Drive programming interface.** Rejected. It needs a Google Cloud project and a Google
  sign-in in the app.
- **A new file each night.** Rejected. We expect that the Google Drive app does not offer whole folders to other apps,
  so each new file would need the file picker.
