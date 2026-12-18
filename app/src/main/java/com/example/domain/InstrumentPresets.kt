package com.example.domain

import com.example.data.local.InstrumentEntity
import com.example.data.local.TagEntity
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

object InstrumentPresets {
    val defaultInstruments: List<InstrumentEntity> = listOf(
        InstrumentEntity("inst_eurusd", "EURUSD", "FOREX", contractSize = 100_000.0, decimals = 5, pipSize = 0.0001, quoteCurrency = "USD", defaultCommission = 7.0, favorite = true),
        InstrumentEntity("inst_gbpusd", "GBPUSD", "FOREX", contractSize = 100_000.0, decimals = 5, pipSize = 0.0001, quoteCurrency = "USD", defaultCommission = 7.0, favorite = true),
        InstrumentEntity("inst_usdjpy", "USDJPY", "FOREX", contractSize = 100_000.0, decimals = 3, pipSize = 0.01, quoteCurrency = "JPY", defaultCommission = 7.0, favorite = true),
        InstrumentEntity("inst_gbpjpy", "GBPJPY", "FOREX", contractSize = 100_000.0, decimals = 3, pipSize = 0.01, quoteCurrency = "JPY", defaultCommission = 7.0),
        InstrumentEntity("inst_eurjpy", "EURJPY", "FOREX", contractSize = 100_000.0, decimals = 3, pipSize = 0.01, quoteCurrency = "JPY", defaultCommission = 7.0),
        InstrumentEntity("inst_audusd", "AUDUSD", "FOREX", contractSize = 100_000.0, decimals = 5, pipSize = 0.0001, quoteCurrency = "USD", defaultCommission = 7.0),
        InstrumentEntity("inst_usdcad", "USDCAD", "FOREX", contractSize = 100_000.0, decimals = 5, pipSize = 0.0001, quoteCurrency = "CAD", defaultCommission = 7.0),
        InstrumentEntity("inst_usdchf", "USDCHF", "FOREX", contractSize = 100_000.0, decimals = 5, pipSize = 0.0001, quoteCurrency = "CHF", defaultCommission = 7.0),
        InstrumentEntity("inst_xauusd", "XAUUSD", "COMMODITY", contractSize = 100.0, decimals = 2, pipSize = 0.01, quoteCurrency = "USD", defaultCommission = 6.0, favorite = true),
        InstrumentEntity("inst_xagusd", "XAGUSD", "COMMODITY", contractSize = 5_000.0, decimals = 3, pipSize = 0.001, quoteCurrency = "USD", defaultCommission = 6.0),
        InstrumentEntity("inst_us30", "US30", "INDEX", contractSize = 1.0, decimals = 2, pipSize = 1.0, quoteCurrency = "USD", defaultCommission = 0.0, favorite = true),
        InstrumentEntity("inst_nas100", "NAS100", "INDEX", contractSize = 1.0, decimals = 2, pipSize = 1.0, quoteCurrency = "USD", defaultCommission = 0.0),
        InstrumentEntity("inst_spx500", "SPX500", "INDEX", contractSize = 1.0, decimals = 2, pipSize = 1.0, quoteCurrency = "USD", defaultCommission = 0.0),
        InstrumentEntity("inst_btcusdt", "BTCUSDT", "CRYPTO_FUTURES", contractSize = 1.0, decimals = 2, pipSize = 1.0, quoteCurrency = "USDT", defaultCommission = 0.0, favorite = true),
        InstrumentEntity("inst_ethusdt", "ETHUSDT", "CRYPTO_FUTURES", contractSize = 1.0, decimals = 2, pipSize = 0.1, quoteCurrency = "USDT", defaultCommission = 0.0),
        InstrumentEntity("inst_solusdt", "SOLUSDT", "CRYPTO_SPOT", contractSize = 1.0, decimals = 2, pipSize = 0.01, quoteCurrency = "USDT", defaultCommission = 0.0),
        InstrumentEntity("inst_aapl", "AAPL", "STOCK", contractSize = 1.0, decimals = 2, pipSize = 0.01, quoteCurrency = "USD", defaultCommission = 0.0, favorite = true),
        InstrumentEntity("inst_msft", "MSFT", "STOCK", contractSize = 1.0, decimals = 2, pipSize = 0.01, quoteCurrency = "USD", defaultCommission = 0.0),
        InstrumentEntity("inst_nvda", "NVDA", "STOCK", contractSize = 1.0, decimals = 2, pipSize = 0.01, quoteCurrency = "USD", defaultCommission = 0.0),
        InstrumentEntity("inst_tsla", "TSLA", "STOCK", contractSize = 1.0, decimals = 2, pipSize = 0.01, quoteCurrency = "USD", defaultCommission = 0.0),
    )

    val defaultTags: List<TagEntity> = listOf(
        TagEntity("strat_breakout", "STRATEGY", "London Breakout", "#7DA8FF", sortOrder = 0),
        TagEntity("strat_pullback", "STRATEGY", "Trend Pullback", "#6BC4A6", sortOrder = 1),
        TagEntity("strat_range", "STRATEGY", "Range Fade", "#D6A85A", sortOrder = 2),
        TagEntity("strat_orb", "STRATEGY", "Opening Range", "#A799FF", sortOrder = 3),
        TagEntity("mist_moved_stop", "MISTAKE", "Moved Stop", "#F0616D", sortOrder = 0),
        TagEntity("mist_revenge", "MISTAKE", "Revenge Trade", "#F0616D", sortOrder = 1),
        TagEntity("mist_fomo", "MISTAKE", "FOMO Entry", "#E0A93B", sortOrder = 2),
        TagEntity("mist_oversize", "MISTAKE", "Oversized", "#F0616D", sortOrder = 3),
        TagEntity("mist_early_exit", "MISTAKE", "Early Exit", "#E0A93B", sortOrder = 4),
        TagEntity("mist_no_plan", "MISTAKE", "Off Plan", "#E0A93B", sortOrder = 5),
        TagEntity("setup_retest", "SETUP", "Break & Retest", "#7DA8FF", sortOrder = 0),
        TagEntity("setup_sweep", "SETUP", "Liquidity Sweep", "#6BC4A6", sortOrder = 1),
        TagEntity("setup_vwap", "SETUP", "VWAP Bounce", "#7EC8E3", sortOrder = 2),
    )

    fun findBySymbol(symbol: String, instruments: List<InstrumentEntity> = defaultInstruments): InstrumentEntity {
        val clean = symbol.trim().uppercase(Locale.US)
        return instruments.firstOrNull { it.symbol.equals(clean, ignoreCase = true) }
            ?: defaultInstruments.firstOrNull { it.symbol.equals(clean, ignoreCase = true) }
            ?: InstrumentEntity(
                id = "custom_$clean",
                symbol = clean,
                type = if (clean.endsWith("JPY")) "FOREX" else "STOCK",
                contractSize = if (clean.length == 6 && clean.all { it.isLetter() }) 100_000.0 else 1.0,
                decimals = if (clean.endsWith("JPY")) 3 else if (clean.length == 6) 5 else 2,
                pipSize = if (clean.endsWith("JPY")) 0.01 else if (clean.length == 6) 0.0001 else 0.01,
                quoteCurrency = if (clean.endsWith("JPY")) "JPY" else "USD",
            )
    }

    fun formatPrice(value: Double, decimals: Int): String {
        val factor = 10.0.pow(decimals.coerceIn(0, 8))
        val rounded = (value * factor).roundToLong() / factor
        return String.format(Locale.US, "%.${decimals.coerceIn(0, 8)}f", rounded)
    }
}
