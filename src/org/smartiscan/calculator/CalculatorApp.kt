package org.smartiscan.calculator

import android.app.Application
import org.smartiscan.calculator.logic.CalcConfig

class CalculatorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CalcConfig.maxPort = MAX_NUMBER_PORT
        CalcConfig.maxLand = MAX_NUMBER_LAND
    }

    companion object {
        /** Digits that fit the result row (A11 integers max_number_port / max_number_land on 360dp+ screens). */
        const val MAX_NUMBER_PORT = 10
        const val MAX_NUMBER_LAND = 28
    }
}
