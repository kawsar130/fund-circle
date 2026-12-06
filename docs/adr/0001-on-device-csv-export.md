# 0001. Export as CSV built on the device

- Status: Accepted
- Date: recorded 2026-12-06 (the decision predates the redesign)

## Context

Members need to take the record out of the app, for a meeting or for their own books. Earlier drafts proposed server-side reports and spreadsheet files built with Apache POI. The backend is the free Firebase Spark plan with no Cloud Functions ([0005](0005-client-only-firebase-backend.md)), and the app must work offline.

## Decision

Reports are RFC 4180 CSV files written on the device by `LedgerCsvGenerator` (`data/reports/`). `ReportFileManager` saves them in the app's cache folder (`cacheDir/reports`) and shares them through the app's `FileProvider` with `Intent.ACTION_SEND` (`text/csv`). The app does not use Apache POI, a server or cloud storage.

## Consequences

- Exports cost nothing and work offline from cached data.
- An export reads the entries already loaded, and is the one place where reading every entry is expected (Invariant 2 allows it).
- Exported files sit in the cache. Account deletion clears them (`ReportFileManager` removes both export folders).
- A richer format (PDF or XLSX) would need a new ADR, because of library size and R8 rules.
