# 0015: Accounts and auto debits that the user types in

- **Status:** Accepted
- **Date:** 2026-12-23
- **Deciders:** Jenil (owner), Claude (engineering)
- **Related:** [0009](0009-notification-ingestion.md), [0012](0012-export-and-import.md), [PRIVACY](../PRIVACY.md)

## Context

Rent, bills and subscriptions leave a bank account without a Google Pay notification, so
the app does not see them. The owner does not want a third-party service to link bank
accounts, and the app must never hold a bank password.

## Decision

- **The user types each auto debit once:** name, amount, day of the month and account. The
  app records the payment on that day. This works with every bank.
- **Auto debit is a mark on the payment, not a category.** Rent stays in Rent. Insights has
  an "Auto debits" filter.
- **A credit card bill is not spending.** The purchases on the card are the spending. A bill
  is listed in Accounts, but no payment is recorded.
- **The payment id is the auto debit id with the year and month.** The recorder can run
  many times and adds each month once. If the user edits or deletes a payment, it stays so.
- **Recording starts on the day that the auto debit is typed.** Earlier months are not added,
  because the user can have typed them by hand already.
- **A short month uses its last day.** Day 31 is 30 April.
- **Deletes keep the history.** A deleted auto debit keeps its payments. A deleted account
  leaves its payments and auto debits with no account.
- **The month-end estimate counts an auto debit once.** It does not grow with the days.

## Consequences

- **Good:** no new permission, no network request and no bank data.
- **Cost:** the app records what the user typed, not what the bank took. The user corrects a
  changed amount.
- **Cost:** database version 4 and export file version 2. Both only add. An older build cannot
  open the new database.
- **Later:** yearly and weekly debits, and balances.
