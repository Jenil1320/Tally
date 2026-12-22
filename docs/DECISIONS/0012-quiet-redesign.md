# 0012: Quiet redesign with four tabs

- **Status:** Accepted
- **Date:** 2026-12-22
- **Deciders:** Jenil (owner), Claude (engineering)
- **Related:** [0003](0003-oklch-token-calibration.md), [0010](0010-eating-out-share.md), [0011](0011-foreign-currency-capture.md)

## Context

A design review found that each screen showed too much. Home had six groups of
content. Three screens used accent bars, and five places had small notes. The
faintest text had a contrast of 2.1 to 1; the standard is 4.5 to 1.

It also found two wrong statements:

- The month-end estimate multiplied all spending by the days in the month. Rent
  of £1,450 on day 1 gave an estimate of £7,491 on day 6.
- Reports said "Delivered on the last day of each month". No code did this.

The owner wants a minimal interface with no footnotes and no accented bars, and
wants to add bank accounts next.

## Decision

- **Four tabs:** Home, Activity, Accounts, Report. Settings is an icon on Home.
- **One main number and one sentence** on Home, Accounts and Report.
- **No cards, dividers, bars, donuts, capital labels or footnotes.** Space
  separates groups. A dot shows the category.
- **One typeface, Geist.** Amounts use its tabular figures. Geist Mono is gone.
- **The accent colour is only for the main action** of a screen. White shows what
  is selected. Amber shows what needs attention.
- **Report replaces Insights and Reports.** It has one dot for each payment. A tap
  on a category keeps only its dots lit.
- **The estimate counts rent, bills and subscriptions once.** If one is lower than
  last month, last month's figure is used, because it is probably still to come.
  Only other spending is projected. There is no estimate before day 7.
- **The share of an eating-out bill** is in the payment details and in the Report
  sentence. It is no longer under the amount in a list. This changes how ADR-0010
  shows the share, not how it is stored.

There is no bank data yet. Accounts shows only Google Pay and shows no balance.
Report groups payments by how they arrived. When payments have an account, Report
can group them by account.

## Consequences

- **Good:** each screen answers one question. All text to read has a contrast of
  at least 4.5 to 1.
- **Good:** no database change, so saved payments are not affected.
- **Lost:** the six-month trend, day-by-day chart, typical week, unusual payments
  and top shops. Their code was removed. It is in the git history before this
  change if the owner wants a part of it back.
- **Screenshots:** the images were recorded on Linux. A Windows run can differ in
  small font details (see [0004](0004-paparazzi-screenshots.md)).
