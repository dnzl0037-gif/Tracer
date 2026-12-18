package com.example.domain.legal

import com.example.core.AppConfig

data class LegalDoc(
    val id: String,
    val title: String,
    val version: String,
    val lastUpdated: String,
    val body: String,
)

object LegalDocuments {
    private val app = AppConfig.APP_NAME
    private val co = AppConfig.COMPANY_NAME
    private val addr = AppConfig.COMPANY_ADDRESS
    private val email = AppConfig.SUPPORT_EMAIL
    private val law = AppConfig.GOVERNING_LAW_JURISDICTION

    val termsOfService = LegalDoc(
        id = "terms",
        title = "Terms of Service",
        version = AppConfig.LEGAL_VERSION,
        lastUpdated = AppConfig.LEGAL_LAST_UPDATED,
        body = """
$app Terms of Service
Version ${AppConfig.LEGAL_VERSION} | Last updated: ${AppConfig.LEGAL_LAST_UPDATED}

1. Eligibility
You must be at least 18 years old (or the age of majority in your jurisdiction) to use $app or create a cloud sync account.

2. Nature of the Service
$app is operated by $co ($addr). $app is strictly a personal trade record-keeping, position-size calculation, and educational tool. $app is NOT a broker, exchange, custodian, or financial adviser, does not execute trades, and never holds funds.

3. Accounts & Responsibilities
You may use $app locally without an account or sign in with Google to enable optional Pro cloud backup and sync. You are responsible for maintaining access to your device and Google account and for verifying all numbers you enter or import.

4. Acceptable Use
You agree not to reverse-engineer, abuse, overload, or attempt unauthorized access to cloud endpoints, or use $app for unlawful activity.

5. Subscriptions, Trials & Cancellation
Optional Pro plans ($1.00 USD/month or $12.00 USD/year, both with a 7-day free trial for eligible new subscribers) are billed in USD or localized store tiers through Google Play. Subscriptions auto-renew unless cancelled at least 24 hours before the end of the current period in your Google Play account settings. You may also use Free mode at no charge with monthly and account limits. Refunds follow Google Play policy.

6. User Content & Ownership
You retain full ownership of your trade logs, notes, and screenshots. You grant $co only the limited technical license required to store, back up, and sync your data when you enable cloud sync.

7. Disclaimers & Limitation of Liability
$app is provided "AS IS" and "AS AVAILABLE" without warranties of any kind. To the fullest extent permitted by law, $co is not liable for trading losses, missed executions, calculation misinterpretations, or indirect damages.

8. Termination & Governing Law
You may delete your account and data at any time inside Settings. These Terms are governed by the laws of $law. Contact: $email.
        """.trimIndent(),
    )

    val riskDisclosure = LegalDoc(
        id = "risk_disclosure",
        title = "Risk Disclosure & No-Advice Notice",
        version = AppConfig.LEGAL_VERSION,
        lastUpdated = AppConfig.LEGAL_LAST_UPDATED,
        body = """
$app Risk Disclosure and No-Advice Notice
Version ${AppConfig.LEGAL_VERSION} | Last updated: ${AppConfig.LEGAL_LAST_UPDATED}

1. Record-Keeping & Education Only
$app is a trade journal, position size calculator, and educational library. It is NOT a broker, exchange, investment adviser, portfolio manager, or trade signal service.

2. No Financial, Tax, or Legal Advice
Nothing inside $app—including statistics, insights, lessons, glossary entries, or example calculations—constitutes investment, financial, trading, tax, or legal advice. $app never recommends any trade, direction, symbol, broker, exchange, or prop firm.

3. High Risk of Loss
Trading leveraged products such as spot forex, CFDs, futures, crypto derivatives, and equities carries a high risk of loss and is not suitable for every person. You can lose more than your initial deposit depending on broker margin rules and market gaps. Past performance—whether yours or hypothetical examples—does not predict future results.

4. Verify Every Calculation
Position size, pip value, margin, and risk-of-ruin calculations are mathematical estimates based on contract specifications and inputs you supply. Always verify contract multipliers, tick values, conversion rates, commissions, and margin rules directly with your broker before placing any live order.

5. Accuracy of Imported Data
Statistics and R-multiples depend entirely on accurate entry, exit, stop, fee, and timezone records. Missing stops or incorrect broker offsets will distort computed metrics.
        """.trimIndent(),
    )

    val privacyPolicy = LegalDoc(
        id = "privacy",
        title = "Privacy Policy",
        version = AppConfig.LEGAL_VERSION,
        lastUpdated = AppConfig.LEGAL_LAST_UPDATED,
        body = """
$app Privacy Policy
Version ${AppConfig.LEGAL_VERSION} | Last updated: ${AppConfig.LEGAL_LAST_UPDATED}

1. Who We Are
$app is provided by $co ($addr). Privacy inquiries: $email.

2. Data We Collect
- Account & Profile (only if you sign in): Google Sign-In user ID, display name, and email address.
- User-Created Records: Trading accounts, trades, notes, daily reviews, settings, and legal consent timestamps. Screenshots stay on your device unless Pro cloud sync is enabled.
- Subscription Status: Plan entitlements managed via Google Play / RevenueCat (we never collect bank or card numbers).
- Diagnostics & Events (Optional, OFF by default in EU/UK): Anonymized crash logs and event names (e.g., lesson_completed) with ZERO trade contents, balances, notes, or screenshots attached.

3. Data We Never Collect
We NEVER collect broker passwords, exchange API keys, bank details, or payment card numbers.

4. Local-Only Mode & Cloud Storage
By default, all data lives locally on your device in SQLite. If you sign in and enable Pro cloud sync, your records are encrypted in transit (TLS) and at rest on Google Cloud / Firebase Firestore (and/or configured regional infrastructure) strictly scoped to your authenticated user ID.

5. Third-Party Processors
- Google Play / RevenueCat: subscription billing & entitlement verification.
- Google Firebase Authentication & Cloud Firestore (when signed in): authentication and cloud sync.
We sell NO personal data and include ZERO ad networks or third-party trackers.

6. Retention & Deletion
Account deletion in Settings > Data & Privacy deletes cloud records within 30 days (backup snapshots purged within 90 days) and wipes local data immediately after offering a JSON export.

7. Your Rights (GDPR, UK GDPR, CCPA/CPRA, POPIA, Zimbabwe CDPA)
You have the right to access, correct, export (JSON/CSV), delete, object to processing, or withdraw consent at any time via in-app controls or by emailing $email. Users under 18 are not permitted.
        """.trimIndent(),
    )

    val subscriptionTerms = LegalDoc(
        id = "subscription",
        title = "Subscription & Refund Terms",
        version = AppConfig.LEGAL_VERSION,
        lastUpdated = AppConfig.LEGAL_LAST_UPDATED,
        body = """
$app Subscription & Refund Terms
Version ${AppConfig.LEGAL_VERSION} | Last updated: ${AppConfig.LEGAL_LAST_UPDATED}

- Free Mode: Position size & risk calculators, up to 30 logged trades per calendar month (1 screenshot per trade), 1 trading account, basic statistics, daily review, local JSON backup, glossary, and risk/foundations education.
- Pro Monthly: $1.00 USD/month (or equivalent localized Google Play price) with a 7-day free trial for eligible new subscribers.
- Pro Yearly: $12.00 USD/year ($1.00/month equivalent, or localized Google Play price) with a 7-day free trial for eligible new subscribers.
- Pro Unlocks: Unlimited trades, up to 10 screenshots per trade, unlimited live/demo/prop-firm accounts, full analytics breakdowns, CSV import/export, monthly PDF reports, and optional Google cloud backup & sync.
- Cancellation: Manage or cancel anytime in Google Play Subscriptions. Cancelling stops the next renewal; access continues through the paid period.
- Data Continuity: When a Pro subscription ends, your trades, reviews, and exports remain readable on your device—nothing is deleted. Pro-only analytics, unlimited monthly logging, multi-account creation, CSV/PDF tools, and cloud sync revert to Free mode until renewed.
        """.trimIndent(),
    )

    val thirdPartyAndTrademarks = LegalDoc(
        id = "notices",
        title = "Third-Party & Trademark Notices",
        version = AppConfig.LEGAL_VERSION,
        lastUpdated = AppConfig.LEGAL_LAST_UPDATED,
        body = """
Third-Party Licenses & Trademark Notice
Version ${AppConfig.LEGAL_VERSION} | Last updated: ${AppConfig.LEGAL_LAST_UPDATED}

Open-Source Fonts & Libraries:
- Geist & Geist Mono: SIL Open Font License 1.1
- Android Jetpack (Compose, Room, Navigation, Credential Manager, DataStore): Apache License 2.0
- Kotlin & Kotlin Coroutines: Apache License 2.0
- Coil Image Loading: Apache License 2.0
- Firebase Android SDK: Apache License 2.0

Trademark Notice:
Names such as MetaTrader, MT4, MT5, Binance, and TradingView are trademarks of their respective owners. $app is completely independent and is NOT affiliated with, sponsored by, or endorsed by any broker, exchange, or charting platform. Platform names appear solely to identify compatible CSV/HTML import formats.
        """.trimIndent(),
    )

    val allDocs: List<LegalDoc> = listOf(
        termsOfService,
        privacyPolicy,
        riskDisclosure,
        subscriptionTerms,
        thirdPartyAndTrademarks,
    )
}
