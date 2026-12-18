# MASTER BUILD PROMPT: "Tracer" (trade journal + risk calculator + trading education)

Paste this whole file into Claude Code, Cursor or any coding AI. If the tool struggles with the length, paste Sections 0-3 plus the Phase 1 items from Section 21, then say "continue to Phase 2" when each phase works.

---

## 0. HOW TO WORK

- Build a working app, not a mockup. Follow the phases in Section 21 strictly. Do not build items marked v2.
- Define APP_NAME in one constant (default "Tracer"). Use it everywhere, including legal text and store copy, so renaming is a one-line change.
- Do not ask me questions unless you are blocked. Make sensible choices, state them in one line, and continue.
- After each phase: run flutter analyze and all tests, fix problems, then summarize in 5 lines what works and what is left.
- At the very end give me: commands to run the app and build the APK locally, the GitHub secrets needed for signed builds, every {PLACEHOLDER} I must fill in, every web page I must publish, and a list of anything you were unsure about or left out.

## 1. PRODUCT

A mobile trade journal and risk calculator for forex, crypto, stock and index traders, with a built-in learning section. Android first, iOS-ready. Offline-first. Sold worldwide in USD via subscription.

It is a record-keeping, calculation and education tool. It is NOT a broker, exchange, signal service or adviser. It never executes trades, never holds funds, never recommends trades, and never promises results.

Personality: calm, precise, quiet confidence. A professional instrument, not a game.

v2 (do NOT build, keep architecture ready): live price alerts, broker API auto-sync, social or community features, AI trade review, live economic calendar, Android home-screen widget, weekly summary notification. Reason: live price and calendar feeds are paid or unreliable. Do not fake or promise them.

## 2. TECH STACK

- Flutter (stable), Riverpod, go_router, freezed + json_serializable
- Local DB: Drift (SQLite). Local DB is the source of truth. Fully usable offline.
- Backend: Supabase (auth, Postgres, storage) for sync and backup, Pro only
- Subscriptions: RevenueCat
- Charts: fl_chart plus CustomPainter for custom charts and animations
- Animation: AnimationController, flutter_animate, CustomPainter (PathMetric)
- Icons: phosphor_flutter, "regular" weight, only this set
- Fonts: Geist and Geist Mono, bundled in assets/fonts (never fetched from the network)
- Crash reporting: Sentry or Firebase Crashlytics (opt-in, see Section 17)
- Analytics: PostHog or Firebase (opt-in, events only, see Section 18)
- No ad SDKs. No third-party trackers.
- CI: GitHub Actions builds a signed release APK and AAB on push to main, after running flutter analyze and tests
- All settings live in one typed SettingsRepository (Drift table plus in-memory cache). No scattered SharedPreferences keys.
- Localization-ready from day one (ARB files). Ship English first.

## 3. BRAND AND LOGO

- The logo file is at assets/brand/logo.jpg: a white glyph on pure black. The glyph is an upward zigzag trend line ending in a rounded arrowhead, with two short parallel diagonal speed lines below it. All stroke ends are rounded.
- Trace it into a clean SVG (assets/brand/logo.svg) with the exact proportions and stroke weight. This is the only brand mark. Do not add text, gradients, shadows or extra shapes to it.
- Generate: Android adaptive icon (white glyph on #000000, glyph inside the safe zone), monochrome themed icon, splash screen, 512x512 store icon. Use flutter_launcher_icons and flutter_native_splash.

## 4. DESIGN SYSTEM

Goal: clean, smooth, minimalist, and instantly familiar to traders.

**Icons:** Phosphor only, regular weight. Sizes: 20 inline, 24 navigation, 28 primary actions. Every icon-only button has a semantic label and a 48dp touch target. Draw any missing custom icons (long, short, partial close, risk rule, mistake tag, session clock) as SVG in the same style. NO EMOJIS anywhere: UI, notifications, share cards, store listing, code strings, localization files. Add a test that fails the build if emoji code points are found under lib/ or in the localization files.

**Colors (dark, OLED-first, follows system by default):**
background #000000, surface #0B0D10, raised surface #12151A, hairline #1C2026, text primary #E8ECEF, text secondary #8A929C, text disabled #4A515A, profit #2EBD85, loss #F0616D, accent #7DA8FF, warning #E0A93B. Light theme with the same structure. Profit and loss colors are used only for numbers and small indicators, never large filled areas. Also provide a color-blind friendly palette (blue/orange) selectable in Settings. Never rely on color alone: also show +/- signs.

**Typography:** Geist for text, Geist Mono with tabular figures for every number. Scale: 11 / 13 / 15 / 17 / 24 / 40. Weights 400 and 600 only. Labels: 11sp uppercase, letter-spacing 0.8, secondary color. Line height 1.4 text, 1.1 numbers. Max 3 text sizes per screen.

**Layout:** 4dp grid, side margins 20dp, section gap 24dp, corner radius 10 containers / 8 inputs / pill chips. No drop shadows; depth comes from surface color and hairlines. Lists are dense (56dp rows) with hairline dividers instead of cards; Home and landing screens are airy. Right-aligned tabular numbers. Charts: 1.5dp lines, gradient fills no heavier than 8% opacity, subtle grid, crosshair with floating readout. One-hand design: primary actions in the bottom third; top bars are titles only.

**Minimalism rules:** one primary action per screen; max 2 levels of navigation depth; no tutorial overlays, carousels, "new" badges or in-app marketing banners (except the paywall); every screen works with 0, 1 and 5,000 trades; if a screen has two primary ideas, split it.

**Copy:** plain and specific. Banned words: unleash, elevate, seamless, journey, empower, supercharge, revolutionize, guaranteed. Real data on every screen, never lorem ipsum. Decimals follow the instrument (2 stocks, 5 most forex, 3 JPY pairs).

**Accessibility:** WCAG AA contrast in both themes, 48dp touch targets, system font scaling supported, works at 360dp width with the largest font without overflow, screen readers announce results immediately.

## 5. GESTURES AND INTERACTION

- Trade list row: swipe right to close/edit, swipe left to delete with an Undo snackbar (no confirm dialogs for reversible actions). Long-press enters multi-select (bulk tag, export, delete).
- Charts: touch-drag scrubs a crosshair with a light haptic tick at each point; pinch to zoom the time range; double-tap resets. Period chips (1W, 1M, 3M, YTD, All) also switch by horizontal swipe.
- Add trade is a draggable bottom sheet with a handle: half height for quick entry, drag up for details, drag down to dismiss. Drafts autosave, input is never lost.
- Custom numeric keypad inside the sheet for price and size fields, with quick buttons (+/- tick, x2, 1/2, last value). No system keyboard for numbers.
- Calculator: results recalculate live as the user types (no Calculate button). Tap a result to copy it.
- Back-swipe works everywhere. Pull-to-refresh only where a sync exists.
- Long-press the Home hero number to toggle "hide balances".
- Haptics: light tick for keypad and chart scrub, medium for save, double-tap pattern for a risk rule breach. All can be turned off.

## 6. MOTION AND LOADING EXPERIENCE

Principle: motion reveals information, it never delays it. Real content never waits for an animation. Every animation can be skipped by a tap and respects system "reduce motion". Never block input during animation. Timing values live in one AppMotion class.

Base timings: 120ms micro, 200ms standard, 300ms max for screen transitions (the special sequences below are the only exceptions). Easing easeOutCubic in, easeInCubic out. No bounce, overshoot or parallax. Animate opacity and transforms, not layout. Wrap charts and animated painters in RepaintBoundary. Hold 60fps on a low-end Android phone.

**6.1 Signature: the logo draws itself.** Rebuild the glyph as vector paths. On cold start draw it stroke by stroke with PathMetric: zigzag line (450ms, easeInOutCubic), arrowhead tip (120ms), then the two speed lines sliding in from bottom-left (160ms each, 60ms apart) as if accelerating. Hold 150ms, then the glyph shrinks to 24dp and moves to its Home position (Hero transition, 350ms) while Home fades in. Splash max 1.2s; it ends as soon as local data is ready and is never artificially extended. Skip it on warm start. The same drawing motion at 28dp, looping slowly, is the only "busy" indicator for long tasks. No default circular spinners anywhere.

**6.2 Home reveal (cold start only).** Staggered entrance, 60ms between elements, 220ms each, 12dp upward drift plus fade: top row, hero label, hero number, sparkline, risk meter, recent rows. The hero number resolves like a ticker: digits roll from blurred to sharp, left to right, over 500ms (real value available from frame one for accessibility). The sparkline draws left to right over 600ms, ending with one pulse of a dot at the latest point. The risk meter fills over 400ms. On later visits content appears instantly and only changed values animate.

**6.3 Charts.** Equity curve draws left to right over 700ms with a soft leading glow; drawdown regions fade in after (250ms). Bars grow from the baseline with a 30ms stagger. Switching period morphs the old line into the new one (interpolate points, 350ms). Crosshair tracks linearly, readout slides smoothly.

**6.4 Stats "analysis reveal".** Never a blank screen. Show staged, honest status lines that fade in one at a time in secondary color, each tied to a real computation step (no fake timers): "Reading 214 trades", "Matching sessions", "Measuring risk", "Comparing outcomes". Each dims when its step really completes. Metric cards appear in place as soon as computed, in order of importance, numbers resolving as on Home. If computing takes under 400ms skip the staging and use the normal stagger. Last, if a notable finding exists, reveal it as one plain line, e.g. "Biggest leak: moving your stop (-8.4R)". No hype.

**6.5 Import and export.** Thin progress bar tied to rows processed with live counters ("Rows read", "Trades found", "Duplicates skipped", "Problems") above the busy glyph. On finish counters settle and a summary bottom sheet slides up with a check icon that draws itself (300ms) and one "View trades" button. PDF generation uses the same staged lines ("Building charts", "Formatting pages", "Finishing") with real step completion.

**6.6 Sync.** Never blocking. A small cloud icon in the top bar: idle, syncing (arrow slides continuously), done (check draws in, fades after 1.5s), error (warning color, tappable Retry).

**6.7 Micro-interactions.** Buttons scale to 0.97 on press (100ms). Toggles and chips crossfade 150ms. The add button expands into the bottom sheet (container transform 280ms); on save the new row drops into the list with a highlight fading over 800ms. Closing a trade: the R result counts up from 0 (350ms) tinted profit/loss with a medium haptic. Delete: row collapses (200ms) as the Undo snackbar rises. Risk breach: the risk meter shakes once horizontally (4dp, 240ms) with the double-tap haptic. Pro unlock: quick glyph draw (600ms) and locked sections' blur dissolving (400ms), no confetti. Calculator: 150ms number tween and a brief accent underline on the changed field. Empty states: the glyph's speed lines drift slowly (one 4s loop, 4dp). Skeleton rows with slow shimmer (1.4s, low contrast) for any list taking over 150ms.

**6.8 Transitions.** Tabs: crossfade with 6dp shared-axis slide (220ms). Drill-down: shared-axis horizontal with instrument name and result as Hero elements. Sheets: slide up easeOutCubic (240ms), scrim to 60% black.

**6.9 Controls and guardrails.** Settings > Animations: Full / Reduced / Off (defaults to system). Haptics toggle separate. Dev-only overlay logs frames over 16ms.

## 7. SCREENS AND NAVIGATION

Bottom navigation: Home, Journal, Stats, Tools. One circular add button (56dp, accent, plus icon) floats bottom-right above the nav bar; it is the only filled button on Home. Learn lives inside Tools as a segmented control "Calculators | Learn". No fifth tab.

**7.1 First launch screen.** Black background. Logo glyph centered (~96dp), APP_NAME at 24sp, one secondary-color line: "Journal your trades. Know your risk." Bottom: "Get started" (filled) and "Continue without account" (text). Small line under: "By continuing you agree to the Terms and Privacy Policy" with both linked. No carousels, feature lists, screenshots or rating badges. Mostly empty is fine. Glyph fades in 400ms, text and buttons 200ms. Consent screens follow (Section 17).

**7.2 Onboarding (max 3 screens).** Account currency and starting balance; instruments traded; default risk %. A "Try with sample data" button loads 60 realistic demo trades (labeled demo, deletable in one tap).

**7.3 Home (max 4 elements above the fold, 24dp between them).**
1. Top row: 24dp logo glyph left; period switcher right (Day / Week / Month as text; swipe on the hero also switches).
2. Hero: label "NET RESULT", one large number in R (40sp Geist Mono 600, unit at 15sp secondary), currency amount below in secondary, thin sparkline (40dp, no axes). Tap opens Stats.
3. Risk meter: one 4dp bar for today's risk used vs the daily limit with one line "1.2R of 3R today". Warning color above 80%, loss color above 100%. Hidden if no rule set.
4. "RECENT": up to 3 trade rows (instrument, side icon, result in R, time), "View all" link. Hairline dividers, no cards.
Home does not scroll except at very large font sizes. No ticker strip, no streaks, no win rate here, no banners. Empty state (0 trades): glyph, "No trades yet", secondary line "Log a trade or try sample data", buttons "Log a trade" (filled) and "Load sample data" (text).

**7.4 Journal.** Trade list (open trades first, then closed), filters (account, instrument, strategy, tag, date), search, multi-select. Add/Edit trade, Trade detail (legs, screenshots, notes, tags, emotion, checklist score), Daily review entries.

**7.5 Stats.** Period chips, equity/drawdown chart, core metrics, breakdowns, Insights (Section 12.5). Pro sections show a blurred real preview of the user's own data (or demo data).

**7.6 Tools.** Calculators first: position size, then the teaching tools (Section 12.3), session clock, and the Learn segment.

**7.7 Paywall (one screen).** Title "Go Pro", three short benefit lines with icons (Unlimited trades, Advanced stats, Cloud sync), three plans as selectable rows (yearly preselected, "Best value"), one filled button, footer with Restore, Terms, Privacy. Real price, trial length and renewal date visible before the button. No fake timers or fake discounts.

## 8. CORE FEATURES

**8.1 Position size calculator (free).** Inputs: account balance, account currency, risk % or fixed amount, entry, stop loss, optional take-profit, instrument. Output: position size (lots/units/shares), risk amount, pip/point value, reward amount, risk-reward ratio. size = risk amount / (stop distance x value per unit). Correct for JPY pairs, XAUUSD, indices, crypto spot, crypto futures, stocks, and pairs where the account currency is not the quote currency (user can type a conversion rate). Instrument presets with contract sizes and decimals, user-editable. Unit tests for EURUSD, USDJPY, GBPJPY, XAUUSD, US30, BTCUSDT, AAPL. Copy-on-tap results.

**8.2 Trade log (free: 30 trades per month).** Fields: instrument, long/short, entry, exit, stop, target, size, commission, swap/funding, open/close time, strategy, mistake tags, emotion rating (1-5), confidence (1-5), followed-plan toggle, optional pre-trade checklist score, notes, up to 3 screenshots. Partial closes and scale-ins: a trade has multiple legs; average price and P&L computed from legs. Open trades listed separately. Closing computes P&L and R. Add trade must be completable in under 20 seconds with remembered defaults.

**8.3 Basic stats (free).** Win rate, average win, average loss, profit factor, expectancy, total R, current streak.

**8.4 Daily review (free).** End-of-day prompt: "Did you follow your plan? Biggest mistake? One thing for tomorrow." Plus a rotating reflective prompt (Section 12.6). Saved, searchable.

**8.5 Risk rules.** Max daily loss, max trades per day (details in Settings). Breach shows a warning banner. Warning only, never blocks the user.

**8.6 Pro features.** Equity curve and max drawdown (R or currency toggle); breakdowns by instrument, strategy, session (user timezone), weekday, hour; mistake cost report; plan adherence report; emotion report; risk analytics (average risk, largest loss in R, longest losing streak, risk-of-ruin estimate with a clear explanation of its limits); CSV import; monthly PDF and CSV export; cloud backup and sync; unlimited trades and screenshots; shareable stats card (win rate, profit factor, R only; no balances or account numbers; small watermark and "Not financial advice").

## 9. IMPORT REALITIES

- Brokers differ in column names, date formats, decimal separators and timezones. Detect them and let the user confirm.
- Supported: MT4/MT5 statement CSV and HTML, Binance spot and futures history, generic CSV with column mapping saved per broker profile.
- Preview screen: first 10 parsed rows, detected columns, detected timezone, count of rows to be skipped.
- Deduplicate on (instrument, open time, entry, size).
- Bad rows are skipped and listed in a report, never a crash.
- Store all timestamps in UTC, display in the user's timezone, with a setting for the broker server offset.

## 10. STAT DEFINITIONS (implement exactly, with tests)

- R = P&L / initial risk (entry-to-stop distance x size). Trades without a stop have no R: exclude them from R stats and say so in the UI.
- Profit factor = gross profit / gross loss
- Expectancy (R) = (win% x avg win R) - (loss% x avg loss R)
- Max drawdown = largest peak-to-trough fall of the equity curve
- Show "Low sample (under 30 trades)" beside any stat from fewer than 30 trades

## 11. PRICING AND PAYWALL

Free: calculator, 30 trades/month, basic stats, daily review, glossary and explainers, a starter set of lessons.
Pro Monthly $5.99. Pro Yearly $39.99 (shown as $3.33/month, marked best value). Lifetime $99 (shown below the others). 7-day free trial on yearly only. Use store price tiers so prices are reasonable in lower-income markets. A cancelled user gets a one-time yearly offer of $29.99 after 7 days, configured in RevenueCat, not hardcoded.
Paywall triggers: reaching the trade limit, tapping a locked chart or report, trying to import. Never on first launch. Restore Purchases always available. When a subscription ends, data stays accessible and Pro features lock; nothing is deleted.

## 12. LEARNING AND TRADING KNOWLEDGE

Goal: make every number understandable and help traders build better habits. Educational only. Never recommend a trade, direction, instrument, broker or strategy, and never promise results.

**12.1 Contextual explainers (highest value).** Every stat, label and field has a small info icon opening a bottom sheet: one-sentence definition, formula, worked example (with the user's own numbers if available, else sample numbers), "what it doesn't tell you", and a "Learn more" link. Cover at least: R-multiple, expectancy, profit factor, win rate, average win/loss, drawdown, max drawdown, risk per trade, risk-reward, position size, lot, pip, pip value, point, tick, spread, commission, swap/funding, leverage, margin, free margin, margin level, stop loss, take profit, slippage, equity vs balance, sample size, streaks, session, risk of ruin.

**12.2 Lesson library (bundled offline, original writing).** 2-4 minutes each, one idea, one worked example with hypothetical numbers, a "common mistake" box, a 3-question quiz, footer "Educational content, not financial advice. Trading involves a high risk of loss." Stored as versioned Markdown/JSON in assets/learn/, searchable, with progress and bookmarks. Starter curriculum (at least 30 lessons):
- Foundations: how markets work; what a broker does; market hours and sessions; reading a quote and bid/ask; pip, lot, tick; leverage and margin with a worked example; order types (market, limit, stop, stop-limit); long vs short; spread and costs; swaps and funding.
- Risk management: why risk per trade comes first; position sizing step by step; fixed fractional sizing; risk-reward vs win rate (break-even table); expectancy; drawdown recovery math (10% loss needs +11.1%, 20% needs +25%, 30% needs +42.9%, 50% needs +100%); risk of ruin as an estimate; correlation and hidden double risk; daily loss limits; why stops get moved and what it costs; leverage as a risk amplifier.
- Psychology: fear, greed, FOMO; revenge trading; overtrading; loss aversion; tilt; decision fatigue; routines; handling losing streaks with the probability of streaks at different win rates; why journaling works; how to review a week.
- Analysis basics (concepts only): support/resistance; trends and ranges; candlesticks; timeframes; moving averages; RSI and MACD basics; volume; economic releases (CPI, NFP, rate decisions); why indicators lag. State in each that no indicator or pattern is reliable alone.
- Journaling and performance: what to record; tagging setups and mistakes; reading stats honestly; sample size (why 20 trades prove little); process vs outcome; monthly review; process goals vs profit goals.
- Crypto: spot vs futures vs perpetuals; funding rates; liquidation; exchange and custody risk described neutrally; slippage in thin markets.
- Stocks and indices: shares, ETFs, indices; market vs limit orders; earnings and gaps; dividends and corporate actions.
- Prop firm basics: how evaluations typically work; daily and total drawdown rules; why the rules are the real risk. Neutral, no endorsement of any firm.

**12.3 Tools that teach.** Drawdown recovery calculator; win rate vs risk-reward chart (break-even curve); losing-streak simulator (labeled a simulation, not a prediction); compounding vs fixed risk visualizer (labeled "Hypothetical illustration"); margin and leverage calculator with plain-language output; session clock (quiet horizontal bar, no price data). Do NOT build a live economic calendar; use a lesson explaining major releases instead.

**12.4 Learn home (airy, max 4 elements).** Search field; "Today's concept" (one short card, rotates daily, offline); "Continue" (unfinished lesson); category list with icons and lesson counts.

**12.5 Insights on Stats ("your data, explained").** Neutral factual observations from the user's own data with sample size shown, e.g. "Trades where you moved your stop averaged -0.9R (11 trades)." "Results after two consecutive losses: 38% win rate (24 trades)." Show an insight only if its group has at least 15 trades; otherwise show nothing. Describe what happened, never what to do: no "you should", no predictions. Each links to the related lesson. Computed locally; nothing is sent to a server or AI service.

**12.6 Reflection prompts.** 60 bundled reflective questions rotating in the daily review (e.g. "Which trade today would you take again, and why?", "Did you break any rule? What triggered it?"). Editable pre-trade checklist templates (context, risk, news, emotional check) presented as examples, not requirements. A 5-prompt weekly review template saved as a journal entry.

**12.7 Quizzes and progress.** 3 questions per lesson with an explanation for each answer, one retry, private and local. Progress ring per category. No points, streak pressure, badges or leaderboards; quiet check icons only.

**12.8 Glossary.** 150+ terms, A-Z with fast scroll, search, related terms. Long-press a term in a lesson to preview it.

**12.9 Content rules.** All content original; do not copy books, courses, broker sites or apps. Examples use hypothetical, clearly labeled fictional numbers; never present a real past trade as a recommendation or as typical. Banned: "guaranteed", "sure win", "secret", "holy grail", "always", "never fails", "make money", "beat the market", price-direction predictions. Never name or recommend specific brokers, exchanges, prop firms, signal groups or paid courses (platform names only as neutral format or terminology examples). Keep a hidden "sources" field per lesson in the content JSON for reviewers. Show "Reviewed by {REVIEWER_NAME}" only if a real experienced trader or educator actually reviewed it; otherwise omit. Every lesson shows content version and last reviewed date.

**12.10 Content updates.** Ships bundled and works offline. Silent updates from a Supabase "learn_content" table when online, cached with a version number; the app never breaks if unreachable. Learn analytics only: lesson_opened, lesson_completed, quiz_completed.

**12.11 Learn design.** Same system: Geist, Phosphor icons, whitespace, one idea per screen. Lessons use 17sp reading size, 1.5 line height, max one illustration (thin monochrome lines, one accent). Diagrams drawn natively (CustomPainter/SVG), drawing in over 400ms, skippable, respecting Reduced motion. Thin reading-progress line at the top.

**Deliverable for this section:** generate the full starter content (30+ lessons, 150+ glossary terms, 60 prompts, checklist templates) and list every factual claim and every example number that needs human verification.

## 13. SETTINGS

Top-level Settings: a search field (finds by name, keyword and synonyms; "dark" finds Theme, "backup" finds Sync, "pin" finds App lock), then grouped rows, each with a Phosphor icon, title and one-line current value in secondary color. Group labels 11sp uppercase. Settings persist immediately (no Save button), have sensible defaults and "Reset to default" per sub-page, and sync for Pro users. Each setting that affects trading logic shows a one-line explanation. Destructive actions need clear confirmation and, where possible, Undo. Settings are included in the JSON export and restored on import.

Groups and rows, in order:
- PROFILE: Account
- TRADING: Trading defaults, Accounts, Instruments, Strategies and tags, Risk rules, Sessions and time
- APP: Appearance, Animations and haptics, Notifications, Language and region
- SECURITY AND DATA: Security, Data and privacy, Backup and sync, Import and export
- SUPPORT: Subscription, Help and feedback, About and legal

**Account:** email, change password, sign-in methods (email, Google, Apple), sign out, sign out of all devices, active devices list (last seen, remove), display name, local-only banner with "Create account to enable backup", delete account link.

**Trading defaults:** default account, instrument, risk % (0.1-5, step 0.1), risk mode (percent or fixed), side, strategy; default commission per instrument type; remember last values; require stop loss when logging (on: blocked without a stop; off: allowed but excluded from R stats); default target R:R; auto-close open trades at a set time (off); rounding for lots (0.01 / 0.1 / 1) and price decimals (auto or fixed).

**Accounts:** multiple accounts (live, demo, prop firm, exchange) with name, currency, starting balance, type, color tag, archive; deposits and withdrawals log (adjusts balance and equity without counting as P&L); prop firm mode per account (profit target, max daily loss, max total drawdown, progress readout); default account switcher and "combined view" toggle; reorder, archive, delete (asks what to do with trades).

**Instruments:** editable list (symbol, type, contract size, pip size, decimals, quote currency), favorites, search, custom instruments, reset to presets, per-instrument default commission and swap.

**Strategies and tags:** manage strategies, mistake tags, setup tags, emotion labels (add, rename, merge, reorder, archive, color); starter set provided; optional pre-trade checklist builder (up to 8 yes/no items) with a "followed checklist" score stored per trade.

**Risk rules:** max daily loss (R or %), max weekly loss, max trades per day, max risk per trade, max open trades; behavior on breach: Warn only (default) or Warn and require a confirmation tap; never lock the user out; cool-down pause screen after N consecutive losses (dismissible); per-account rules; trading-hours window with a reminder when logging outside it.

**Sessions and time:** time zone (auto or manual), broker server UTC offset, first day of week, trading-day rollover (default 00:00; option for 17:00 New York), editable session windows (Asia, London, New York), 12/24-hour clock, date format.

**Appearance:** theme (System, Dark, Light) with "Pure black (OLED)" toggle; accent color from 5 muted options; color-blind friendly palette; text size; list density (Comfortable/Compact); result display as R, currency, percent of account or both; currency symbol or code, separators; default Home period and whether the sparkline and risk meter show; navigation labels or icons only; app icon variants (default black, light).

**Animations and haptics:** Full / Reduced / Off; launch intro on/off; number roll on/off; haptics on/off with intensity Light or Standard; sounds off by default with optional subtle sounds for save and rule breach.

**Notifications:** master switch with an explanation before the system permission request; daily "log your trades" reminder (time, days); daily review reminder; risk rule alerts; subscription and sync notices; quiet hours. Off by default except subscription and security notices. Ask about the daily reminder only after the 3rd logged trade, never on first launch.

**Language and region:** app language (localization-ready, English first; structure ready for Spanish, Portuguese, French, Arabic with right-to-left, Hindi, Indonesian, Turkish), number format region.

**Security:** app lock (biometric and/or PIN; lock timing immediately/1 min/5 min; hide content in the recents screen); hide balances (all currency amounts show as dots, only R shows; also toggled by long-press on the Home hero); screenshot blocking (Android FLAG_SECURE, off by default); two-factor authentication for cloud accounts if the auth provider supports it; change PIN; reset app lock via account sign-in.

**Data and privacy:** analytics toggle and crash-report toggle in plain words with a policy link; export all data (JSON and CSV); delete cloud data; delete account and all data (confirm by typing "DELETE"); consent history (documents, versions, dates); clear caches; storage usage by category; statement "This app contains no ads and sells no data."

**Backup and sync (cloud is Pro):** sync on/off, Wi-Fi only, sync screenshots on/off, last sync time, "Sync now"; encrypted local backup file with optional password, saved via the system file picker, and restore; weekly automatic local backup (keep last 3); plain-language note on last-write-wins; 3-step "move to a new phone" guide.

**Import and export:** open importer, saved broker profiles (rename, delete), default import timezone, duplicate handling (skip or ask); export trades CSV, monthly PDF, full JSON with date range and account filters; report branding (trader name, optional note, include/exclude screenshots, include/exclude balances).

**Subscription:** current plan, renewal date, manage in Google Play (deep link), restore purchases, redeem promo code, what Pro includes, free-tier usage ("17 of 30 trades this month").

**Help and feedback:** short searchable FAQ; contact support (email prefilled with app version, device model, OS, with a note that no trade data is attached); report a bug (optional logs, shown to the user before sending); request a feature; rate the app (only after a positive moment, never a popup loop); changelog; glossary link.

**About and legal:** name, version, build; Terms; Privacy Policy; Risk Disclosure; Subscription terms; Open-source licenses; Third-party notices; Trademark notice; "Not financial advice" statement; company name and contact; social links.

**Developer (hidden; tap version 7 times; dev builds and internal testers only):** frame-time overlay, log viewer, force sync, load sample data, clear local DB, toggle paywall state, feature flags.

Unit-test the settings repository and every setting that changes calculations (rounding, R display, hidden balances, rollover time, color-blind palette).

## 14. RETENTION (quiet)

Daily reminder at a user-chosen time ("Log today's trades"), off by default. A quiet daily-review streak on the dashboard is NOT shown on Home; show it only inside the Journal. No confetti, no streak pressure.

## 15. SECURITY

Optional biometric/PIN lock. Screenshots and notes stay on device unless Pro sync is on. Supabase row-level security so users only access their own rows. Encryption in transit and at rest. In-app account and data deletion. Export all data as JSON.

## 16. LEGAL DOCUMENTS (build as in-app screens and as hosted static HTML pages under /legal)

Plain English, each with a "Last updated" date and version. Use placeholders {COMPANY_NAME}, {COMPANY_ADDRESS}, {SUPPORT_EMAIL}, {GOVERNING_LAW_JURISDICTION}, {REVIEWER_NAME}. List every placeholder in the final output. Note in the final output that a qualified lawyer must review these drafts before launch.

1. **Terms of Service:** eligibility (18+ or age of majority); license to use; account responsibilities; acceptable use; subscriptions, trials, auto-renewal and cancellation via Google Play / Apple (refunds follow the store's policy); intellectual property; user content (user owns their data, we get only the license needed to operate the service); no warranties ("as is"); limitation of liability to the extent the law allows; indemnification; termination; changes with notice; governing law and dispute resolution; contact.
2. **Risk Disclosure and No-Advice Notice:** the app is a record-keeping, calculation and education tool; not a broker, exchange, investment adviser or signal provider; does not execute trades, hold funds, or give financial, investment, tax or legal advice; leveraged products (forex, CFDs, crypto) carry a high risk of loss; past performance does not predict future results; calculator outputs are estimates the user must verify against their broker's contract specifications; statistics can be wrong if entered or imported data is wrong. Shown once on first launch as a scrollable screen with an "I understand" button; re-readable in Settings.
3. **Privacy Policy:** exactly what is collected (account email, trades and notes the user creates, attached screenshots, device and app diagnostics, purchase status via RevenueCat); what is NOT collected (broker passwords, API keys, bank or card details; payments are handled by Google Play / Apple); purposes and legal bases; storage (local by default; cloud only with Pro sync; hosted on Supabase with the region named); processors and third parties each listed with purpose; retention (deleted within 30 days of account deletion, backups within 90 days); no sale of personal data and no sharing for advertising; security measures; user rights (access, correction, export, deletion, objection, withdrawal of consent) and how to use them; international transfers; children (not for under 18s); breach notification commitment; policy changes; contact and data protection contact. Written to cover GDPR (EU/UK), CCPA/CPRA (California), POPIA (South Africa) and Zimbabwe's Cyber and Data Protection Act.
4. **Subscription and Refund Terms (short):** prices, billing periods, trial rules, how to cancel in Google Play / App Store, restore purchases, what happens to data when a subscription ends.
5. **Data Deletion page (web) and in-app "Delete account and data" flow** (Google Play requires both). Offers a final JSON export first.
6. **Open-source licenses page** (Flutter showLicensePage) and **Third-party notices:** Geist and Geist Mono (SIL Open Font License), Phosphor icons (MIT), plus every package license.
7. **Trademark notice:** names such as MetaTrader, Binance and TradingView belong to their owners; the app is not affiliated with or endorsed by them; they are mentioned only to describe importable file formats, never in the logo, screenshots or marketing as if partnered.

## 17. CONSENT FLOW AND DATA CONTROLS

- At sign-up: unchecked checkboxes "I am 18 or older" and "I agree to the Terms and Privacy Policy" (both linked), then the Risk Disclosure screen. Store each acceptance (consents table: user_id, document, version, accepted_at).
- When a legal document version changes, show a short "Updated terms" screen and require re-acceptance.
- Analytics and crash reporting are optional toggles, OFF by default for users in the EU/UK, with a clear first-run choice for everyone. Never send trade contents, notes, screenshots or balances to analytics.
- Local-only mode (no account) must remain possible and must not require consent for cloud processing.

## 18. ANALYTICS (events only, no personal trade data)

onboarding_completed, demo_loaded, trade_added, trade_closed, import_started, import_succeeded, import_failed, paywall_viewed (with trigger), trial_started, subscription_started, subscription_cancelled, report_exported, stats_card_shared, lesson_opened, lesson_completed, quiz_completed.

## 19. STORE AND POLICY COMPLIANCE

- Complete the Play Console Data Safety answers accurately from the privacy policy, declare financial features only as a record-keeping tool, and target audience 18+. List the answers in the final output.
- Never use "guaranteed", "make money", "profit faster", "beat the market" in-app or in store copy. Do not show example results as typical. Label demo data as demo.
- Subscription screens follow store rules: price, period, trial length and renewal terms before the purchase button; Terms and Privacy links on the paywall.

## 20. DATA MODEL

accounts(id, name, type, currency, starting_balance, color, archived)
cash_movements(id, account_id, type [deposit|withdrawal], amount, time)
trades(id, account_id, instrument, side, stop, target, strategy_id, emotion, confidence, followed_plan, checklist_score, notes, r_multiple, pnl, fees, opened_at, closed_at, updated_at, deleted_at)
trade_legs(id, trade_id, type [entry|exit], price, size, time)
instruments(id, symbol, type, contract_size, decimals, pip_size, default_commission, default_swap)
strategies(id, name), mistake_tags(id, name), setup_tags(id, name), trade_mistakes(trade_id, tag_id)
checklist_items(id, text, position), screenshots(id, trade_id, path)
daily_reviews(id, date, followed_plan, biggest_mistake, tomorrow_note, prompt_id)
risk_rules(account_id, max_daily_loss, max_weekly_loss, max_trades_per_day, max_risk_per_trade, max_open_trades, breach_mode)
settings(key, value, updated_at)
consents(user_id, document, version, accepted_at)
lesson_progress(lesson_id, status, quiz_score, bookmarked, updated_at)
Sync: last-write-wins by updated_at, soft deletes, offline queue with retry, conflict-safe, Supabase row-level security.

## 21. PHASES (build in this order; report after each)

**Phase 1 (core, usable app):** project setup, theme, Geist fonts, Phosphor icons, navigation, CI, logo SVG and icons; calculator with unit tests; local DB; trade log with partial closes; basic stats with tests; first launch screen, onboarding, sample data; Home (static reveal first); contextual explainers and glossary; Settings pass 1 (Account, Trading defaults, Appearance, Security, Data and privacy, About and legal); all legal pages and the consent flow.
**Phase 2 (money and depth):** charts and Stats; Insights; daily review and reflection prompts; paywall and RevenueCat; CSV import and reports; Settings pass 2 (Accounts with prop firm mode, Risk rules, Instruments, Strategies and tags, Sessions, Notifications, Import and export).
**Phase 3 (accounts and cloud):** auth, sync, backup files, Subscription and Backup settings, Help and feedback, language scaffolding.
**Phase 4 (polish and learning):** the full animation pass (signature logo draw, Home reveal, chart draws, analysis reveal, import progress, micro-interactions), lesson library, teaching tools, quizzes, store assets and release build.
Build plain, working transitions first in Phases 1-3; add the signature animations in Phase 4 so bugs are never hidden behind motion.

## 22. TESTING

- Unit tests: calculator (all listed instruments), R-multiple, partial-close P&L, every stat formula, settings behaviors, emoji-free check.
- Import tests: MT5 CSV, Binance CSV, comma-decimal CSV, file with bad rows, file with duplicates.
- Widget tests: add trade, paywall, consent flow, Home empty state.
- Manual script: airplane mode, timezone change, app killed during sync, largest system font, 360dp and 412dp widths with 0, 1 and 200 trades.
- Record a short screen capture of cold start, Home reveal, Stats reveal, import and trade close, and check nothing delays real content and nothing exceeds its stated duration.

## 23. ACCEPTANCE CHECKS

- Works fully offline; usable with one hand
- Add trade in 20 seconds or less; calculator result in under 3 taps from launch
- Calculator matches manual calculations for EURUSD, USDJPY, XAUUSD, BTCUSDT
- Cold start under 2 seconds on a low-end Android phone; 60fps animations
- 1,000 trades render the list and stats without lag
- Importing a bad CSV never crashes; changing phone timezone does not change stored times
- All numbers align in columns with tabular figures; no screen has more than one primary button
- Zero emojis, zero lorem ipsum, zero placeholder text outside the legal placeholders
- flutter analyze has zero warnings; all tests pass

## 24. FINAL OUTPUT

Give me: run and build commands, GitHub secrets for signed builds, every {PLACEHOLDER}, the web pages to publish (terms, privacy, data deletion), the Play Data Safety answers, the list of lesson facts and numbers needing human verification, a pre-launch compliance checklist, and anything you were unsure about or left out.
