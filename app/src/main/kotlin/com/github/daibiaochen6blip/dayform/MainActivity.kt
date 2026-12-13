package com.github.daibiaochen6blip.dayform

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.github.daibiaochen6blip.dayform.core.kernel.DayformApp
import com.github.daibiaochen6blip.dayform.core.kernel.DayformEngine

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val engine: DayformEngine = (application as DayformApplication).engine
        setContent {
            DayformApp(engine)
        }
    }
}
