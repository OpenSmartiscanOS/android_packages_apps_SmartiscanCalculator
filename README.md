# SmartiscanCalculator (`org.smartiscan.calculator`)

Rewrite of the A11 calculator (CalculatorSmartisan, SmartisanOS 8.5.3) in Kotlin, P0.7.

- Portrait: basic keys; landscape: scientific keys (2nd, rad/deg, memory, ...).
- Dot matrix input row (drag to see the start of a long expression) and 7-segment result row.
- Long press on the result row shows the copy bubble; copying shines the digits (A11 ShineValueAnimator,
  run on the result row as intended).
- Over the lock screen: `SecureCalculator` with extra `CALLER=KEYGUARD|PANEL_LOCK`.

All pictures, colours and the key sound come from the theme (`ThemeManager`, keys `app.calculator.*`,
contract `frameworks/smartiscan/theme/contract/app.calculator.toml`). The screen is built in code in 1080
design pixels (`org.smartiscan.ui.Design`). Public API only (`sdk_version: "current"`).

`logic/` is plain Kotlin (no Android classes) and was compared with the A11 Java code on a host JVM
(5666 cases, identical output); see smartiscan_open `port-a16/tools/calcdiff/`.

Not ported: Smartisan PC/TNT mode, sidebar drag and drop, usage tracker, the customized status bar level.
