# Security

StockBuddy runs entirely on your own computer or phone. It has no server and no user accounts.

## What it protects

- **Your data stays local.** Watchlist, alerts, paper portfolio, track record, imported CSV files and API keys are kept in the
  `data` folder on your device and are listed in `.gitignore`.
- **API keys** (Finnhub, Alpha Vantage) are stored only in `data/settings.properties`. On Mac/Linux the file is readable by your
  user only; on Android it sits in the app's private storage and app backups are turned off. Keys are masked in any log line.
- **Web content is treated as untrusted.** Everything shown from websites, feeds, Reddit and CSV files is escaped. Links from
  feeds only open `http(s)` pages (never `sb://` app actions, files or other apps). JavaScript is turned off in the Android page view,
  and HTML is disabled in desktop tables.
- **Downloads** are HTTPS, time out after 15 seconds and are capped at 12 MB; imported files on Android are capped at 20 MB.
- **Exports**: CSV reports neutralise cells that start like a spreadsheet formula (`=`, `+`, `-`, `@`).
- **Android**: background services are not exported, notifications and the widget use immutable PendingIntents, outside apps can
  only open known pages, and the widget's refresh can be triggered at most once a minute.

## Known limits

- The desktop installers and `StockBuddy.jar` are not code-signed yet, so Windows SmartScreen may warn. Check the SHA-256 published
  with each release.
- Keys are stored unencrypted on the desktop (protected by your account's file permissions only).

## Reporting a problem

Please open a private security advisory on GitHub (Security → Report a vulnerability) rather than a public issue.
