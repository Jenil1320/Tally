# 0013: New design with four tabs and two themes

- **Status:** Accepted. Report, the green main card and the place of Settings are replaced by [0014](0014-insights-dashboard.md)
- **Date:** 2026-12-22
- **Deciders:** Jenil (owner), Claude (engineering)
- **Related:** [0003](0003-oklch-token-calibration.md), [0010](0010-eating-out-share.md), [0011](0011-foreign-currency-capture.md)

## Context

A design review found that each screen showed too much. Home had six groups of
content, three screens used accent bars, and five places had small notes. The
faintest text had a contrast of 2.1 to 1; the standard is 4.5 to 1.

It also found two wrong statements:

- The month-end estimate multiplied all spending by the days in the month. Rent
  of £1,450 on day 1 gave an estimate of £7,491 on day 6.
- Reports said "Delivered on the last day of each month". No code did this.

The owner wants an interface that is minimal but easy for the average person, with
no footnotes and no accented bars, in a light and a dark theme. Bank accounts come
next. The owner reviewed the design in Figma and approved it:
[Design 2](https://www.figma.com/design/vIOPg6VXOW3NI1J7IEgq7W?node-id=4-280).

## Decision

- **Four tabs:** Home, Activity, Accounts, Report. Settings opens from Home.
- **Light and dark themes.** The app follows the phone until the user chooses one.
  This replaces the dark-only rule, the choice of accent colours, and ADR-0003.
- **One layout for every screen.** Rows sit in cards. A card starts 16 dp from the
  edge, and all text in it starts at 32 dp, below the screen title.
- **One typeface, Figtree,** with tabular figures. It is in the repository, so a
  build needs no download step.
- **One icon and one colour for each category.** The colours differ in lightness
  too, and the name is always there, so no meaning rests on colour alone.
- **Home** shows this month, the limits as rings, and the three latest payments.
- **Report** replaces Insights and Reports: one ring and one list for each month, by
  category or by account.
- **A payment has its own screen.** Delete acts at once and offers Undo.
- **The estimate counts rent, bills and subscriptions once.** If one is lower than
  last month, last month's figure is used, because it is probably still to come.
  Only other spending is projected. There is no estimate before day 7.
- **Red means overspend or delete.** Nothing else uses it.

- **No small text above a headline, and no footnotes.** The amount comes first and the
  words come below it. The rule applies to the design file too. A group title, such as
  "Limits", is a heading, so it stays above its card. A row has one short line under
  its title at most.
- **Export and import** ([0012](0012-export-and-import.md)) open from one row in
  Settings.

There is no bank data yet, so Accounts shows no balance. It shows what was paid by
Google Pay and what was added by hand. Report uses the same two groups until payments
have an account.

A payment in another currency shows its GBP amount in lists. Its own screen shows what
was charged. Report shows the user's share of eating out only when that category is not
over its limit, because a row has one line for a note.

## Consequences

- **Good:** each screen answers one question, and text stays whole at twice the
  normal font size.
- **Good:** no database change, so saved payments are not affected.
- **Lost:** the six-month trend, day-by-day chart, typical week, unusual payments
  and top shops. Their code is in the git history before this change.
- **Screenshots:** the images were recorded on Linux. A Windows run can differ in
  small font details (see [0004](0004-paparazzi-screenshots.md)).
