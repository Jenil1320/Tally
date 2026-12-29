# Architecture Decision Records

Every non-trivial architectural decision lands here as a numbered ADR. The
Definition of Done (PM brief §15.8) makes this enforceable: a feature isn't
done until either there's no architectural choice, or there's an ADR.

## When to write one

Write an ADR when the decision:

- changes the shape of the code in a way a future reader couldn't guess from the source (e.g. choosing one library over another similarly capable one);
- locks in a privacy or security tradeoff;
- has a cost to reverse (e.g. a DB schema choice, a serialisation format);
- contradicts the PM brief or the constitution (and was approved — record the approval).

Skip it for: choices that read directly from the brief, version bumps, refactors that don't change behaviour, formatting decisions captured by ktlint/detekt.

## Template

```markdown
# NNNN — Short imperative title

- **Status:** Proposed | Accepted | Superseded by [NNNN](...) | Deprecated
- **Date:** YYYY-MM-DD
- **Deciders:** Pranav (PM), Claude (engineering)
- **Related:** PR #NN, brief §X, [NNNN](...)

## Context

What forces are at play. Two or three short paragraphs. Quote the brief if
relevant.

## Decision

The single sentence that captures what we chose. Then a paragraph that
elaborates.

## Consequences

- Good: ...
- Bad: ...
- Neutral / future work: ...

## Alternatives considered

- **X** — why not.
- **Y** — why not.
```

## Index

- [0001 — Tech stack selection](0001-tech-stack.md)
- [0002 — Give Pence arithmetic operators, but not division](0002-pence-arithmetic.md)
- [0003 — Calibrate OKLCH tokens to the committed splash hex](0003-oklch-token-calibration.md)
- [0004 — Paparazzi screenshots via JUnit Vintage; goldens excluded on CI for now](0004-paparazzi-screenshots.md)
- [0005 — Transaction amount is signed in spend terms](0005-transaction-amount-sign.md)
- [0006 — Drop the splits feature; log your own share](0006-drop-splits.md)
- [0007 — Categorisation is deterministic and local; learned rules in DataStore](0007-categorisation.md)
- [0008 — Ship the core; defer SMS/CSV import, biometric, and export](0008-ship-core-defer-rest.md)
- [0009 — Auto-capture spending from payment notifications](0009-notification-ingestion.md)
- [0010 — Log your share of an eating-out bill, as a footnote](0010-eating-out-share.md)
- [0011 — Capture payments in every currency, with a GBP amount](0011-foreign-currency-capture.md)
- [0012: Export and import the data as one JSON file](0012-export-and-import.md)
- [0013: New design with four tabs and two themes](0013-new-design.md)
- [0014: Insights dashboard, and corrections to the new design](0014-insights-dashboard.md)
- [0015: Recurring payments that the user types in](0015-recurring-payments.md)
- [0016: An encrypted backup to Google Drive each night](0016-automatic-backup.md)
