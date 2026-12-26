package com.example.app

import android.content.Context
import com.example.automation.DeviceActionExecutor
import com.example.data.ai.JarvisAiBrain
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisPreferences
import com.example.data.local.JarvisRepository
import com.example.data.weather.WeatherService

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: JarvisDatabase = JarvisDatabase.getInstance(appContext)
    val preferences: JarvisPreferences = JarvisPreferences(appContext)
    val repository: JarvisRepository = JarvisRepository(database.jarvisDao(), preferences)
    val weatherService: WeatherService = WeatherService(appContext)
    val actionExecutor: DeviceActionExecutor = DeviceActionExecutor(appContext, repository, weatherService)
    val aiBrain: JarvisAiBrain = JarvisAiBrain()
}
