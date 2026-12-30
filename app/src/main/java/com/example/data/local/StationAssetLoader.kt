package com.example.data.local

import android.content.Context
import com.example.data.model.Station
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

class StationAssetLoader(private val moshi: Moshi = Moshi.Builder().build()) {

    fun loadFromAssets(context: Context, fileName: String = "stations.json"): List<Station> {
        val json = context.assets.open(fileName).bufferedReader().use { it.readText() }
        return parseJson(json)
    }

    fun parseJson(json: String): List<Station> {
        val type = Types.newParameterizedType(List::class.java, Station::class.java)
        val adapter = moshi.adapter<List<Station>>(type)
        return adapter.fromJson(json).orEmpty()
    }
}
