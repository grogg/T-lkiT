package com.joshuaglenlee.toolkit

import com.joshuaglenlee.toolkit.ui.screens.converter.UnitConverterCatalog
import com.joshuaglenlee.toolkit.ui.screens.tracker.TrackerViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitConverterTest {

    @Test
    fun linearLengthConversion_isAccurate() {
        val lengthCat = UnitConverterCatalog.categories.first { it.id == "length" }
        val km = lengthCat.units.first { it.id == "km" }
        val m = lengthCat.units.first { it.id == "m" }
        val mi = lengthCat.units.first { it.id == "mi" }

        assertEquals(1000.0, UnitConverterCatalog.convert(1.0, km, m, lengthCat), 1e-6)
        assertEquals(1609.344, UnitConverterCatalog.convert(1.0, mi, m, lengthCat), 1e-6)
    }

    @Test
    fun temperatureConversion_isAccurate() {
        val tempCat = UnitConverterCatalog.categories.first { it.id == "temperature" }
        val c = tempCat.units.first { it.id == "c" }
        val f = tempCat.units.first { it.id == "f" }
        val k = tempCat.units.first { it.id == "k" }

        assertEquals(212.0, UnitConverterCatalog.convert(100.0, c, f, tempCat), 1e-6)
        assertEquals(0.0, UnitConverterCatalog.convert(273.15, k, c, tempCat), 1e-6)
        assertEquals(32.0, UnitConverterCatalog.convert(0.0, c, f, tempCat), 1e-6)
    }

    @Test
    fun fuelEconomyInverseConversion_isAccurate() {
        val fuelCat = UnitConverterCatalog.categories.first { it.id == "fuel" }
        val kml = fuelCat.units.first { it.id == "kml" }
        val l100 = fuelCat.units.first { it.id == "l100" }

        assertEquals(5.0, UnitConverterCatalog.convert(20.0, kml, l100, fuelCat), 1e-6)
        assertEquals(20.0, UnitConverterCatalog.convert(5.0, l100, kml, fuelCat), 1e-6)
    }

    @Test
    fun trackerPointSerializationParsing_isAccurate() {
        val parsed = TrackerViewModel.parsePoints("37.7749,-122.4194,15.5,1700000000000;37.7750,-122.4195,16.0,1700000002000")
        assertEquals(2, parsed.size)
        assertEquals(37.7749, parsed[0].lat, 1e-6)
        assertEquals(-122.4195, parsed[1].lon, 1e-6)
    }
}
