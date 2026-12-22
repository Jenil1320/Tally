# 0011 — Capture payments in every currency, with a GBP amount

- **Status:** Accepted
- **Date:** 2026-12-22
- **Deciders:** Jenil (owner/PM), Claude (engineering)
- **Related:** [0002](0002-pence-arithmetic.md), [0009](0009-notification-ingestion.md), [0010](0010-eating-out-share.md)

## Context

Capture (0009) read only `£` amounts, so a payment abroad was ignored. The owner
asked to log payments in all currencies, with the amount in both the currency of
the payment and GBP, and asked for Google's rates.

Google has no public exchange-rate API. It
[closed the Finance API in 2012](https://groups.google.com/g/google-finance-apis/c/q-DbjbzQDGQ),
and `GOOGLEFINANCE` works only inside Google Sheets.

## Decision

Store what was charged next to the GBP amount, and get the rate from
[Frankfurter](https://frankfurter.dev), which publishes central-bank reference
rates for about 200 currencies, with history and no key.

- **`amount` stays in GBP pence.** Every total, chart and report works as before.
  Schema v3 adds `originalAmount`, `originalCurrency` and `gbpRate`, all null for
  a GBP payment.
- **The payment is stored first and converted second.** Abroad there is often no
  data. A row with no rate yet shows its own currency and "GBP to follow", and
  counts as zero in totals. `ConversionWorker` converts it when the phone is
  online.
- **The rate is for the day of the payment.** A payment made today uses the
  latest rate.
- **The user's figure wins.** The GBP amount is an estimate, because the card
  sets its own rate and may add a fee. If the user types the amount from the
  bank, it is kept and the stored rate is dropped.
- **Shared symbols.** `$`, `kr`, `¥` and `Rs` belong to several currencies. The
  currency of the country the phone is in wins, then a default (USD, SEK, JPY,
  INR). `US$` and ISO codes are exact.
- **First network call.** The app now has the INTERNET permission. A request holds
  a currency code and a date only. See [PRIVACY](../PRIVACY.md).

## Consequences

- **Good:** No payment is lost abroad, and old rows and totals do not change.
- **Bad:** The GBP amount can differ from the bank statement. Totals are low until
  a waiting payment gets its rate.
- **Neutral:** The wording of a foreign Google Wallet notification is not yet
  confirmed on a device. The parser accepts the formats Android uses for money.
  The app still has one home currency; manual entry stays in GBP.

## Alternatives considered

- **Read rates from Google's web pages.** Rejected. There is no supported
  interface, so it can break at any time.
- **European Central Bank rates only.** Rejected. They cover about 30 currencies.
- **Wait for the rate before storing.** Rejected. A payment with no data
  connection would be lost.
