# 0015: Recurring payments that the user types in

- **Status:** Accepted
- **Date:** 2026-12-23
- **Deciders:** Jenil (owner), Claude (engineering)
- **Related:** [0009](0009-notification-ingestion.md), [0012](0012-export-and-import.md), [PRIVACY](../PRIVACY.md)

## Context

Rent, bills and subscriptions leave a bank account without a Google Pay notification, so
the app does not see them. The owner does not want a third-party service to link bank
accounts, and the app must never hold a bank password.

The first build called them "auto debits", asked for an account, and had a list of accounts.
The owner used it and asked for changes: a better name, no accounts for now, payments once a
year, the add button at the top, and pounds and pence typed separately.

## Decision

- **The name is "Recurring payment", and the tab is "Recurring".** The code and the database
  keep the name `AutoDebit`, because the phone already holds those rows.
- **The user types each one once:** name, amount, every month or every year, and the date. The
  app records the payment on that day. This works with every bank.
- **It is a mark on the payment, not a category.** Rent stays in Rent. Insights has a
  "Recurring" filter.
- **No accounts on screen.** An account did nothing yet. The `accounts` table and the
  `accountId` columns stay for later, and the app keeps what they hold.
- **The main figure is what is due in the next 30 days.** A monthly payment always falls in it
  exactly once. A yearly payment is in it only when it is near.
- **A credit card bill is not spending.** The form no longer offers this choice. A payment that
  was saved as a card bill keeps it, and is never recorded as spending.
- **The payment id is the recurring payment id with the year and month.** The recorder can run
  many times and adds each one once. If the user edits or deletes a payment, it stays so.
- **Recording starts on the day that it is typed.** A new date or frequency also counts from
  that day. No payment is ever added in the past, because the user can have typed it by hand.
- **A short month uses its last day.** Day 31 is 30 April.
- **Deletes keep the history.** A deleted recurring payment keeps the payments it recorded.
- **The month-end estimate counts it once.** It does not grow with the days.
- **An amount has two halves.** A tap on the left half types pounds, and a tap on the right half,
  or the "." key, types pence. This is the same in every form (`AmountTyping`).

## Consequences

- **Good:** no new permission, no network request and no bank data.
- **Cost:** the app records what the user typed, not what the bank took. The user corrects a
  changed amount.
- **Cost:** database version 5 (4 added the tables, 5 the month) and export file version 3. Both
  only add. An older build cannot open the new database.
- **Later:** weekly payments, accounts and balances.
