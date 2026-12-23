# 0014: Insights dashboard, and corrections to the new design

- **Status:** Accepted
- **Date:** 2026-12-23
- **Deciders:** Jenil (owner), Claude (engineering)
- **Related:** [0013](0013-new-design.md)

## Context

The owner used the new design on a phone, kept it, and asked for these changes:

- No green background on the first page.
- The Settings button was not found. It was on Home only, with an icon that looks like
  a filter.
- The theme choice did nothing. The app saved the choice, but `MainActivity` never read it.
- "Report" is not a good name. The tab must show the year, any range of dates, and a
  detailed, interactive dashboard.

## Decision

- **The main figure sits on a plain card.** The selected tab has a grey pill, not a green one.
- **Settings is a gear, on Home only.** It was on all four tabs for one build. The owner did not
  want it there, and the gear is easy to find on the first page.
- **`ChosenTheme` is the app's root.** It reads the choice before the first frame. A test
  sets a dark phone and a light choice, and checks the colours on screen.
- **Insights replaces Report.** A period is a week, a month, a year or any dates. Its name
  always has the year. Any dates have their own "Custom" button in the header, because it
  opens a calendar and the other three do not.
- **One row of filters controls every figure below it.** "Without bills" leaves out rent,
  bills and subscriptions, because one rent payment hides all other columns.
  Categories can be chosen together.
- **Each chart answers one question:**
  - Columns: when did I spend? A tap shows a day's payments or opens a month.
  - Running total: am I ahead of the period before?
  - Bars on one line: where did it go? By category, shop or account. This replaces the
    ring, because the length of a bar is easier to compare than an angle.
  - Bars left and right of a middle line: what changed?
  - Grid of days and times: when do I use Google Pay? Payments added by hand are not in
    it, because their time is not exact.
- **Colour.** One hue for amounts: green in the light theme, blue in the dark theme. It does
  not change with the filter. Orange is an increase. The hues were checked with a validator for contrast and colour blindness. Red still means
  overspend or delete only.
- **Each chart has a list of its figures,** so no value depends on touch or sight.

## Consequences

- **Good:** no database change and no chart library.
- **Good:** a period that is still running is compared with the same number of days before.
- **Cost:** Insights is a long page. The most useful parts come first.
