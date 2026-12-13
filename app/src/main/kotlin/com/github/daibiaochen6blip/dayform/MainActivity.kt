package com.github.daibiaochen6blip.dayform

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.github.daibiaochen6blip.dayform.core.kernel.DayformApp
import com.github.daibiaochen6blip.dayform.core.kernel.DayformEngine

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // 内容铺到状态栏与导航栏后面：液态玻璃与滚动边缘模糊都要求边到边
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val engine: DayformEngine = (application as DayformApplication).engine
        setContent {
            DayformApp(engine)
        }
    }
}
