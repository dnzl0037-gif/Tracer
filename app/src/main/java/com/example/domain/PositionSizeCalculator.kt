package com.example.domain

import com.example.data.local.InstrumentEntity
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.round

data class PositionSizeInput(
    val balance: Double,
    val accountCurrency: String = "USD",
    val riskPercent: Double = 1.0,
    val fixedRiskAmount: Double? = null,
    val entryPrice: Double,
    val stopLossPrice: Double,
    val takeProfitPrice: Double? = null,
    val instrument: InstrumentEntity,
    val quoteToAccountRate: Double = 1.0,
    val lotRoundingStep: Double = 0.01,
)

data class PositionSizeResult(
    val isValid: Boolean,
    val validationMessage: String? = null,
    val positionSize: Double = 0.0,
    val unitsCount: Double = 0.0,
    val riskAmount: Double = 0.0,
    val stopDistancePrice: Double = 0.0,
    val stopDistancePips: Double = 0.0,
    val pipValuePerUnit: Double = 0.0,
    val positionPipValue: Double = 0.0,
    val rewardAmount: Double? = null,
    val riskRewardRatio: Double? = null,
    val notionalValue: Double = 0.0,
    val needsConversionRate: Boolean = false,
)

object PositionSizeCalculator {

    fun defaultConversionRate(
        accountCurrency: String,
        quoteCurrency: String,
        entryPrice: Double,
    ): Double {
        val acc = accountCurrency.uppercase()
        val quote = quoteCurrency.uppercase()
        if (acc == quote || (acc == "USD" && quote == "USDT")) return 1.0
        // For USDJPY / USDCHF / USDCAD when account is USD, quote currency is JPY/CHF/CAD
        // 1 unit of quote currency in USD is ~ 1 / entryPrice when base is USD
        if (acc == "USD" && quote == "JPY" && entryPrice > 10.0) return 1.0 / entryPrice
        return 1.0
    }

    fun calculate(input: PositionSizeInput): PositionSizeResult {
        val needsRate = !input.accountCurrency.equals(input.instrument.quoteCurrency, ignoreCase = true) &&
            !(input.accountCurrency.equals("USD", ignoreCase = true) && input.instrument.quoteCurrency.equals("USDT", ignoreCase = true))

        if (input.balance <= 0.0) {
            return PositionSizeResult(false, "Account balance must be greater than zero.", needsConversionRate = needsRate)
        }
        val riskAmount = input.fixedRiskAmount ?: (input.balance * (input.riskPercent / 100.0))
        if (riskAmount <= 0.0) {
            return PositionSizeResult(false, "Risk amount must be greater than zero.", needsConversionRate = needsRate)
        }
        if (input.entryPrice <= 0.0 || input.stopLossPrice <= 0.0) {
            return PositionSizeResult(false, "Entry and stop loss prices must be positive.", needsConversionRate = needsRate)
        }
        val stopDistance = abs(input.entryPrice - input.stopLossPrice)
        if (stopDistance <= 1e-12) {
            return PositionSizeResult(false, "Stop loss cannot equal entry price.", needsConversionRate = needsRate)
        }
        val rate = input.quoteToAccountRate
        if (rate <= 0.0) {
            return PositionSizeResult(false, "Conversion rate must be positive.", needsConversionRate = needsRate)
        }

        val valuePerLotPerPriceUnit = input.instrument.contractSize * rate
        val rawSize = riskAmount / (stopDistance * valuePerLotPerPriceUnit)

        val step = when {
            input.instrument.type == "STOCK" -> 1.0.coerceAtLeast(input.lotRoundingStep)
            input.instrument.type.startsWith("CRYPTO") -> input.lotRoundingStep.coerceAtMost(0.001).takeIf { it > 0 } ?: 0.001
            else -> input.lotRoundingStep.takeIf { it > 0 } ?: 0.01
        }
        val roundedSize = if (input.instrument.type.startsWith("CRYPTO")) {
            val scale = 10_000.0
            floor(rawSize * scale) / scale
        } else {
            floor(rawSize / step + 1e-9) * step
        }

        val effectiveRisk = roundedSize * stopDistance * valuePerLotPerPriceUnit
        val pipSize = input.instrument.pipSize.takeIf { it > 0 } ?: 0.0001
        val stopPips = stopDistance / pipSize
        val pipValueForOneUnit = pipSize * input.instrument.contractSize * rate
        val positionPipValue = pipValueForOneUnit * roundedSize
        val unitsCount = roundedSize * input.instrument.contractSize
        val notionalValue = unitsCount * input.entryPrice * rate

        val tp = input.takeProfitPrice
        val rr: Double?
        val rewardAmount: Double?
        if (tp != null && tp > 0.0) {
            val isLong = input.entryPrice > input.stopLossPrice
            val targetValid = if (isLong) tp > input.entryPrice else tp < input.entryPrice
            if (targetValid) {
                val rewardDistance = abs(tp - input.entryPrice)
                rr = rewardDistance / stopDistance
                rewardAmount = roundedSize * rewardDistance * valuePerLotPerPriceUnit
            } else {
                rr = null
                rewardAmount = null
            }
        } else {
            rr = null
            rewardAmount = null
        }

        return PositionSizeResult(
            isValid = true,
            positionSize = roundedSize,
            unitsCount = unitsCount,
            riskAmount = effectiveRisk,
            stopDistancePrice = stopDistance,
            stopDistancePips = stopPips,
            pipValuePerUnit = pipValueForOneUnit,
            positionPipValue = positionPipValue,
            rewardAmount = rewardAmount,
            riskRewardRatio = rr,
            notionalValue = notionalValue,
            needsConversionRate = needsRate,
        )
    }

    // Teaching Tools (Section 12.3)
    fun drawdownRecoveryPercent(drawdownPercent: Double): Double {
        val dd = drawdownPercent.coerceIn(0.0, 99.9) / 100.0
        if (dd <= 0.0) return 0.0
        return (dd / (1.0 - dd)) * 100.0
    }

    fun breakEvenWinRatePercent(rewardToRisk: Double): Double {
        if (rewardToRisk <= 0.0) return 100.0
        return (1.0 / (1.0 + rewardToRisk)) * 100.0
    }

    fun simulateLosingStreakProbability(
        winRatePercent: Double,
        numTrades: Int,
        streakLength: Int,
    ): Double {
        val lossProb = (1.0 - (winRatePercent.coerceIn(0.0, 100.0) / 100.0))
        if (streakLength <= 0 || numTrades < streakLength) return 0.0
        // Analytical approximation for probability of at least one streak of k losses in N independent trials
        val pStreak = lossProb.pow(streakLength)
        val windows = (numTrades - streakLength + 1).coerceAtLeast(1)
        return (1.0 - (1.0 - pStreak * (1.0 - lossProb + lossProb / streakLength)).coerceIn(0.0, 1.0).pow(windows)) * 100.0
    }

    data class MarginOutput(
        val notionalValue: Double,
        val requiredMargin: Double,
        val freeMargin: Double,
        val marginLevelPercent: Double?,
    )

    fun calculateMargin(
        balance: Double,
        units: Double,
        price: Double,
        leverage: Double,
    ): MarginOutput {
        val notional = units * price
        val lev = leverage.coerceAtLeast(1.0)
        val required = notional / lev
        val free = balance - required
        val level = if (required > 0.0) (balance / required) * 100.0 else null
        return MarginOutput(notional, required, free, level)
    }

    data class GrowthPoint(val tradeIndex: Int, val fixedRiskBalance: Double, val compoundingBalance: Double)

    fun simulateCompoundingVsFixed(
        startingBalance: Double,
        riskPercent: Double,
        winRatePercent: Double,
        rewardToRisk: Double,
        tradesCount: Int,
    ): List<GrowthPoint> {
        val points = mutableListOf(GrowthPoint(0, startingBalance, startingBalance))
        val fixedRiskAmt = startingBalance * (riskPercent / 100.0)
        var fixedBal = startingBalance
        var compBal = startingBalance
        // Deterministic sequence respecting win rate for consistent educational illustration
        val winRatio = (winRatePercent / 100.0).coerceIn(0.0, 1.0)
        var winAccumulator = 0.0
        for (i in 1..tradesCount.coerceIn(1, 200)) {
            winAccumulator += winRatio
            val isWin = if (winAccumulator >= 1.0) {
                winAccumulator -= 1.0
                true
            } else {
                false
            }
            fixedBal += if (isWin) fixedRiskAmt * rewardToRisk else -fixedRiskAmt
            val compRisk = compBal.coerceAtLeast(0.0) * (riskPercent / 100.0)
            compBal += if (isWin) compRisk * rewardToRisk else -compRisk
            points.add(
                GrowthPoint(
                    tradeIndex = i,
                    fixedRiskBalance = (round(fixedBal * 100.0) / 100.0).coerceAtLeast(0.0),
                    compoundingBalance = (round(compBal * 100.0) / 100.0).coerceAtLeast(0.0),
                )
            )
        }
        return points
    }
}
