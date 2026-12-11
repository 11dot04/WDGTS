package com.wdgts.core

import android.content.Context
import java.util.Locale

/**
 * The places the Panchang can be worked out for: every city of 15,000 people or more (GeoNames, CC BY 4.0), biggest first,
 * in assets/cities.tsv as name, country code, latitude, longitude.
 */
object Cities {
    class City(val name: String, val cc: String, val lat: Double, val lon: Double) {
        internal val key = name.lowercase(Locale.ROOT)
        val country: String get() = Locale("", cc).getDisplayCountry(Locale.getDefault()).ifBlank { cc }
        val label: String get() = "$name, $country"
    }

    @Volatile private var cache: List<City>? = null

    fun all(c: Context): List<City> = cache ?: synchronized(this) {
        cache ?: c.applicationContext.assets.open("cities.tsv").bufferedReader().useLines { lines ->
            lines.mapNotNull { l ->
                val p = l.split('\t')
                if (p.size >= 4) City(p[0], p[1], p[2].toDoubleOrNull() ?: return@mapNotNull null, p[3].toDoubleOrNull() ?: return@mapNotNull null) else null
            }.toList()
        }.also { cache = it }
    }

    /** Up to [n] cities for what has been typed: names that start with it first, then names that contain it; biggest first within each. */
    fun search(list: List<City>, query: String, n: Int = 8): List<City> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return list.take(n)
        val starts = ArrayList<City>()
        val has = ArrayList<City>()
        for (city in list) {
            when {
                city.key.startsWith(q) -> { starts.add(city); if (starts.size >= n) return starts }
                has.size < n && city.key.contains(q) -> has.add(city)
            }
        }
        return (starts + has).take(n)
    }

    /** The biggest city within about 5 km of a point, if there is one. */
    fun near(list: List<City>, lat: Double, lon: Double): City? =
        list.firstOrNull { kotlin.math.abs(it.lat - lat) < 0.05 && kotlin.math.abs(it.lon - lon) < 0.05 }
}
