package com.joshuaglenlee.toolkit.ui.screens.converter

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

enum class ConversionKind {
    LINEAR,
    TEMPERATURE,
    FUEL_ECONOMY
}

data class MeasurementUnit(
    val id: String,
    val name: String,
    val symbol: String,
    val factorToBase: Double = 1.0
)

data class UnitCategory(
    val id: String,
    val name: String,
    val kind: ConversionKind = ConversionKind.LINEAR,
    val units: List<MeasurementUnit>
)

object UnitConverterCatalog {

    private val scientificFormat = object : ThreadLocal<DecimalFormat>() {
        override fun initialValue(): DecimalFormat =
            DecimalFormat("0.######E0", DecimalFormatSymbols(Locale.US))
    }

    private val standardFormat = object : ThreadLocal<DecimalFormat>() {
        override fun initialValue(): DecimalFormat =
            DecimalFormat("#,##0.######", DecimalFormatSymbols(Locale.US))
    }

    val categories: List<UnitCategory> = listOf(
        UnitCategory(
            id = "length",
            name = "Length",
            units = listOf(
                MeasurementUnit("m", "Meter", "m", 1.0),
                MeasurementUnit("km", "Kilometer", "km", 1000.0),
                MeasurementUnit("cm", "Centimeter", "cm", 0.01),
                MeasurementUnit("mm", "Millimeter", "mm", 0.001),
                MeasurementUnit("um", "Micrometer", "µm", 1e-6),
                MeasurementUnit("nm", "Nanometer", "nm", 1e-9),
                MeasurementUnit("in", "Inch", "in", 0.0254),
                MeasurementUnit("ft", "Foot", "ft", 0.3048),
                MeasurementUnit("yd", "Yard", "yd", 0.9144),
                MeasurementUnit("mi", "Mile", "mi", 1609.344),
                MeasurementUnit("nmi", "Nautical Mile", "nmi", 1852.0),
                MeasurementUnit("mil", "Thou / Mil", "mil", 0.0000254),
                MeasurementUnit("fathom", "Fathom", "ftm", 1.8288),
                MeasurementUnit("furlong", "Furlong", "fur", 201.168),
                MeasurementUnit("au", "Astronomical Unit", "AU", 1.495978707e11),
                MeasurementUnit("ly", "Light Year", "ly", 9.4607304725808e15),
                MeasurementUnit("pc", "Parsec", "pc", 3.085677581491367e16)
            )
        ),
        UnitCategory(
            id = "mass",
            name = "Mass / Weight",
            units = listOf(
                MeasurementUnit("kg", "Kilogram", "kg", 1.0),
                MeasurementUnit("g", "Gram", "g", 0.001),
                MeasurementUnit("mg", "Milligram", "mg", 1e-6),
                MeasurementUnit("ug", "Microgram", "µg", 1e-9),
                MeasurementUnit("t", "Metric Tonne", "t", 1000.0),
                MeasurementUnit("lb", "Pound", "lb", 0.45359237),
                MeasurementUnit("oz", "Ounce", "oz", 0.028349523125),
                MeasurementUnit("st", "Stone", "st", 6.35029318),
                MeasurementUnit("ton_us", "Short Ton (US)", "ton", 907.18474),
                MeasurementUnit("ton_uk", "Long Ton (UK)", "long tn", 1016.0469088),
                MeasurementUnit("ct", "Carat", "ct", 0.0002),
                MeasurementUnit("gr", "Grain", "gr", 0.00006479891),
                MeasurementUnit("slug", "Slug", "slug", 14.5939029)
            )
        ),
        UnitCategory(
            id = "temperature",
            name = "Temperature",
            kind = ConversionKind.TEMPERATURE,
            units = listOf(
                MeasurementUnit("c", "Celsius", "°C"),
                MeasurementUnit("f", "Fahrenheit", "°F"),
                MeasurementUnit("k", "Kelvin", "K"),
                MeasurementUnit("r", "Rankine", "°R"),
                MeasurementUnit("de", "Delisle", "°De"),
                MeasurementUnit("n", "Newton", "°N")
            )
        ),
        UnitCategory(
            id = "area",
            name = "Area",
            units = listOf(
                MeasurementUnit("m2", "Square Meter", "m²", 1.0),
                MeasurementUnit("mm2", "Square Millimeter", "mm²", 1e-6),
                MeasurementUnit("cm2", "Square Centimeter", "cm²", 1e-4),
                MeasurementUnit("km2", "Square Kilometer", "km²", 1e6),
                MeasurementUnit("ha", "Hectare", "ha", 1e4),
                MeasurementUnit("a", "Are", "a", 100.0),
                MeasurementUnit("in2", "Square Inch", "in²", 0.00064516),
                MeasurementUnit("ft2", "Square Foot", "ft²", 0.09290304),
                MeasurementUnit("yd2", "Square Yard", "yd²", 0.83612736),
                MeasurementUnit("ac", "Acre", "ac", 4046.8564224),
                MeasurementUnit("mi2", "Square Mile", "mi²", 2589988.110336)
            )
        ),
        UnitCategory(
            id = "volume",
            name = "Volume",
            units = listOf(
                MeasurementUnit("l", "Liter", "L", 1.0),
                MeasurementUnit("ml", "Milliliter", "mL", 0.001),
                MeasurementUnit("cl", "Centiliter", "cL", 0.01),
                MeasurementUnit("dl", "Deciliter", "dL", 0.1),
                MeasurementUnit("m3", "Cubic Meter", "m³", 1000.0),
                MeasurementUnit("cm3", "Cubic Centimeter", "cm³", 0.001),
                MeasurementUnit("in3", "Cubic Inch", "in³", 0.016387064),
                MeasurementUnit("ft3", "Cubic Foot", "ft³", 28.316846592),
                MeasurementUnit("tsp", "Teaspoon (US)", "tsp", 0.00492892159375),
                MeasurementUnit("tbsp", "Tablespoon (US)", "tbsp", 0.01478676478125),
                MeasurementUnit("floz_us", "Fluid Ounce (US)", "fl oz", 0.0295735295625),
                MeasurementUnit("cup_us", "Cup (US)", "cup", 0.2365882365),
                MeasurementUnit("pt_us", "Pint (US)", "pt", 0.473176473),
                MeasurementUnit("qt_us", "Quart (US)", "qt", 0.946352946),
                MeasurementUnit("gal_us", "Gallon (US)", "gal", 3.785411784),
                MeasurementUnit("floz_uk", "Fluid Ounce (UK)", "fl oz (UK)", 0.0284130625),
                MeasurementUnit("pt_uk", "Pint (UK)", "pt (UK)", 0.56826125),
                MeasurementUnit("gal_uk", "Gallon (UK)", "gal (UK)", 4.54609),
                MeasurementUnit("bbl", "Oil Barrel", "bbl", 158.987294928)
            )
        ),
        UnitCategory(
            id = "time",
            name = "Time",
            units = listOf(
                MeasurementUnit("s", "Second", "s", 1.0),
                MeasurementUnit("ms", "Millisecond", "ms", 1e-3),
                MeasurementUnit("us", "Microsecond", "µs", 1e-6),
                MeasurementUnit("ns", "Nanosecond", "ns", 1e-9),
                MeasurementUnit("min", "Minute", "min", 60.0),
                MeasurementUnit("h", "Hour", "h", 3600.0),
                MeasurementUnit("d", "Day", "d", 86400.0),
                MeasurementUnit("wk", "Week", "wk", 604800.0),
                MeasurementUnit("mo", "Month (Avg)", "mo", 2629800.0),
                MeasurementUnit("yr", "Year (Julian)", "yr", 31557600.0),
                MeasurementUnit("dec", "Decade", "dec", 315576000.0),
                MeasurementUnit("cen", "Century", "cen", 3155760000.0)
            )
        ),
        UnitCategory(
            id = "speed",
            name = "Speed",
            units = listOf(
                MeasurementUnit("ms", "Meters / Second", "m/s", 1.0),
                MeasurementUnit("kmh", "Kilometers / Hour", "km/h", 1.0 / 3.6),
                MeasurementUnit("mph", "Miles / Hour", "mph", 0.44704),
                MeasurementUnit("fts", "Feet / Second", "ft/s", 0.3048),
                MeasurementUnit("kn", "Knot", "kn", 1852.0 / 3600.0),
                MeasurementUnit("mach", "Mach (Sea Level)", "Ma", 340.29),
                MeasurementUnit("c", "Speed of Light", "c", 299792458.0)
            )
        ),
        UnitCategory(
            id = "pressure",
            name = "Pressure",
            units = listOf(
                MeasurementUnit("pa", "Pascal", "Pa", 1.0),
                MeasurementUnit("hpa", "Hectopascal", "hPa", 100.0),
                MeasurementUnit("kpa", "Kilopascal", "kPa", 1000.0),
                MeasurementUnit("mpa", "Megapascal", "MPa", 1e6),
                MeasurementUnit("bar", "Bar", "bar", 1e5),
                MeasurementUnit("mbar", "Millibar", "mbar", 100.0),
                MeasurementUnit("atm", "Standard Atmosphere", "atm", 101325.0),
                MeasurementUnit("psi", "Pounds / Sq Inch", "psi", 6894.757293168),
                MeasurementUnit("mmhg", "mmHg (Torr)", "mmHg", 133.322387415),
                MeasurementUnit("inhg", "Inches of Mercury", "inHg", 3386.389)
            )
        ),
        UnitCategory(
            id = "energy",
            name = "Energy",
            units = listOf(
                MeasurementUnit("j", "Joule", "J", 1.0),
                MeasurementUnit("kj", "Kilojoule", "kJ", 1000.0),
                MeasurementUnit("mj", "Megajoule", "MJ", 1e6),
                MeasurementUnit("cal", "Calorie (th)", "cal", 4.184),
                MeasurementUnit("kcal", "Kilocalorie", "kcal", 4184.0),
                MeasurementUnit("wh", "Watt-hour", "Wh", 3600.0),
                MeasurementUnit("kwh", "Kilowatt-hour", "kWh", 3.6e6),
                MeasurementUnit("btu", "British Thermal Unit", "BTU", 1055.05585262),
                MeasurementUnit("ev", "Electronvolt", "eV", 1.602176634e-19),
                MeasurementUnit("ftlbf", "Foot-Pound", "ft·lbf", 1.35581794833)
            )
        ),
        UnitCategory(
            id = "power",
            name = "Power",
            units = listOf(
                MeasurementUnit("w", "Watt", "W", 1.0),
                MeasurementUnit("mw", "Milliwatt", "mW", 0.001),
                MeasurementUnit("kw", "Kilowatt", "kW", 1000.0),
                MeasurementUnit("megaw", "Megawatt", "MW", 1e6),
                MeasurementUnit("hp", "Horsepower (Mech)", "hp", 745.699871582),
                MeasurementUnit("ps", "Horsepower (Metric)", "PS", 735.49875),
                MeasurementUnit("btuh", "BTU / Hour", "BTU/h", 0.29307107017)
            )
        ),
        UnitCategory(
            id = "data",
            name = "Data Storage",
            units = listOf(
                MeasurementUnit("b", "Byte", "B", 1.0),
                MeasurementUnit("bit", "Bit", "bit", 0.125),
                MeasurementUnit("kb", "Kilobyte (SI)", "KB", 1e3),
                MeasurementUnit("mb", "Megabyte (SI)", "MB", 1e6),
                MeasurementUnit("gb", "Gigabyte (SI)", "GB", 1e9),
                MeasurementUnit("tb", "Terabyte (SI)", "TB", 1e12),
                MeasurementUnit("pb", "Petabyte (SI)", "PB", 1e15),
                MeasurementUnit("kib", "Kibibyte", "KiB", 1024.0),
                MeasurementUnit("mib", "Mebibyte", "MiB", 1048576.0),
                MeasurementUnit("gib", "Gibibyte", "GiB", 1073741824.0),
                MeasurementUnit("tib", "Tebibyte", "TiB", 1099511627776.0)
            )
        ),
        UnitCategory(
            id = "data_rate",
            name = "Data Transfer",
            units = listOf(
                MeasurementUnit("bps", "Bits / Sec", "bps", 1.0),
                MeasurementUnit("kbps", "Kilobits / Sec", "kbps", 1e3),
                MeasurementUnit("mbps", "Megabits / Sec", "Mbps", 1e6),
                MeasurementUnit("gbps", "Gigabits / Sec", "Gbps", 1e9),
                MeasurementUnit("Bps", "Bytes / Sec", "B/s", 8.0),
                MeasurementUnit("KBps", "Kilobytes / Sec", "KB/s", 8e3),
                MeasurementUnit("MBps", "Megabytes / Sec", "MB/s", 8e6),
                MeasurementUnit("GBps", "Gigabytes / Sec", "GB/s", 8e9)
            )
        ),
        UnitCategory(
            id = "angle",
            name = "Angle",
            units = listOf(
                MeasurementUnit("deg", "Degree", "°", 1.0),
                MeasurementUnit("rad", "Radian", "rad", 180.0 / Math.PI),
                MeasurementUnit("grad", "Gradian", "gon", 0.9),
                MeasurementUnit("arcmin", "Arcminute", "′", 1.0 / 60.0),
                MeasurementUnit("arcsec", "Arcsecond", "″", 1.0 / 3600.0),
                MeasurementUnit("turn", "Revolution / Turn", "rev", 360.0),
                MeasurementUnit("mil_nato", "NATO Mil", "mil", 360.0 / 6400.0)
            )
        ),
        UnitCategory(
            id = "force",
            name = "Force",
            units = listOf(
                MeasurementUnit("n", "Newton", "N", 1.0),
                MeasurementUnit("mn", "Millinewton", "mN", 0.001),
                MeasurementUnit("kn", "Kilonewton", "kN", 1000.0),
                MeasurementUnit("dyn", "Dyne", "dyn", 1e-5),
                MeasurementUnit("lbf", "Pound-force", "lbf", 4.4482216152605),
                MeasurementUnit("kgf", "Kilogram-force", "kgf", 9.80665),
                MeasurementUnit("pdl", "Poundal", "pdl", 0.138254954376)
            )
        ),
        UnitCategory(
            id = "frequency",
            name = "Frequency",
            units = listOf(
                MeasurementUnit("hz", "Hertz", "Hz", 1.0),
                MeasurementUnit("khz", "Kilohertz", "kHz", 1e3),
                MeasurementUnit("mhz", "Megahertz", "MHz", 1e6),
                MeasurementUnit("ghz", "Gigahertz", "GHz", 1e9),
                MeasurementUnit("rpm", "Revolutions / Min", "rpm", 1.0 / 60.0),
                MeasurementUnit("rads", "Radians / Sec", "rad/s", 1.0 / (2.0 * Math.PI))
            )
        ),
        UnitCategory(
            id = "fuel",
            name = "Fuel Economy",
            kind = ConversionKind.FUEL_ECONOMY,
            units = listOf(
                MeasurementUnit("kml", "Kilometers / Liter", "km/L"),
                MeasurementUnit("l100", "Liters / 100 km", "L/100km"),
                MeasurementUnit("mpg_us", "Miles / Gallon (US)", "mpg (US)"),
                MeasurementUnit("mpg_uk", "Miles / Gallon (UK)", "mpg (UK)")
            )
        ),
        UnitCategory(
            id = "density",
            name = "Density",
            units = listOf(
                MeasurementUnit("kgm3", "kg / Cubic Meter", "kg/m³", 1.0),
                MeasurementUnit("gcm3", "g / Cubic Centimeter", "g/cm³", 1000.0),
                MeasurementUnit("gl", "g / Liter", "g/L", 1.0),
                MeasurementUnit("lbft3", "lb / Cubic Foot", "lb/ft³", 16.01846337),
                MeasurementUnit("lbin3", "lb / Cubic Inch", "lb/in³", 27679.90471)
            )
        ),
        UnitCategory(
            id = "torque",
            name = "Torque",
            units = listOf(
                MeasurementUnit("nm", "Newton-Meter", "N·m", 1.0),
                MeasurementUnit("ncm", "Newton-Centimeter", "N·cm", 0.01),
                MeasurementUnit("knm", "Kilonewton-Meter", "kN·m", 1000.0),
                MeasurementUnit("lbfft", "Pound-Foot", "lbf·ft", 1.35581794833),
                MeasurementUnit("lbfin", "Pound-Inch", "lbf·in", 0.112984829),
                MeasurementUnit("kgfm", "Kilogram-Meter", "kgf·m", 9.80665)
            )
        ),
        UnitCategory(
            id = "flow",
            name = "Volumetric Flow",
            units = listOf(
                MeasurementUnit("ls", "Liters / Second", "L/s", 1.0),
                MeasurementUnit("lmin", "Liters / Minute", "L/min", 1.0 / 60.0),
                MeasurementUnit("lh", "Liters / Hour", "L/h", 1.0 / 3600.0),
                MeasurementUnit("m3s", "Cubic Meters / Sec", "m³/s", 1000.0),
                MeasurementUnit("m3h", "Cubic Meters / Hr", "m³/h", 1000.0 / 3600.0),
                MeasurementUnit("gpm", "Gallons / Min (US)", "gpm", 3.785411784 / 60.0),
                MeasurementUnit("cfm", "Cubic Feet / Min", "cfm", 28.316846592 / 60.0)
            )
        ),
        UnitCategory(
            id = "current",
            name = "Electric Current",
            units = listOf(
                MeasurementUnit("a", "Ampere", "A", 1.0),
                MeasurementUnit("ma", "Milliampere", "mA", 1e-3),
                MeasurementUnit("ua", "Microampere", "µA", 1e-6),
                MeasurementUnit("ka", "Kiloampere", "kA", 1e3)
            )
        ),
        UnitCategory(
            id = "voltage",
            name = "Voltage",
            units = listOf(
                MeasurementUnit("v", "Volt", "V", 1.0),
                MeasurementUnit("mv", "Millivolt", "mV", 1e-3),
                MeasurementUnit("uv", "Microvolt", "µV", 1e-6),
                MeasurementUnit("kv", "Kilovolt", "kV", 1e3),
                MeasurementUnit("megav", "Megavolt", "MV", 1e6)
            )
        ),
        UnitCategory(
            id = "resistance",
            name = "Resistance",
            units = listOf(
                MeasurementUnit("ohm", "Ohm", "Ω", 1.0),
                MeasurementUnit("mohm", "Milliohm", "mΩ", 1e-3),
                MeasurementUnit("kohm", "Kiloohm", "kΩ", 1e3),
                MeasurementUnit("megohm", "Megaohm", "MΩ", 1e6),
                MeasurementUnit("gohm", "Gigaohm", "GΩ", 1e9)
            )
        ),
        UnitCategory(
            id = "illuminance",
            name = "Illuminance",
            units = listOf(
                MeasurementUnit("lx", "Lux", "lx", 1.0),
                MeasurementUnit("klx", "Kilolux", "klx", 1000.0),
                MeasurementUnit("fc", "Foot-candle", "fc", 10.7639104167),
                MeasurementUnit("phot", "Phot", "ph", 10000.0),
                MeasurementUnit("nox", "Nox", "nx", 0.001)
            )
        ),
        UnitCategory(
            id = "radioactivity",
            name = "Radioactivity",
            units = listOf(
                MeasurementUnit("bq", "Becquerel", "Bq", 1.0),
                MeasurementUnit("kbq", "Kilobecquerel", "kBq", 1e3),
                MeasurementUnit("mbq", "Megabecquerel", "MBq", 1e6),
                MeasurementUnit("ci", "Curie", "Ci", 3.7e10),
                MeasurementUnit("mci", "Millicurie", "mCi", 3.7e7),
                MeasurementUnit("uci", "Microcurie", "µCi", 3.7e4)
            )
        )
    )

    fun convert(
        value: Double,
        from: MeasurementUnit,
        to: MeasurementUnit,
        category: UnitCategory
    ): Double {
        if (value.isNaN() || value.isInfinite()) return Double.NaN
        if (from.id == to.id) return value
        return when (category.kind) {
            ConversionKind.LINEAR -> (value * from.factorToBase) / to.factorToBase
            ConversionKind.TEMPERATURE -> convertTemperature(value, from.id, to.id)
            ConversionKind.FUEL_ECONOMY -> convertFuelEconomy(value, from.id, to.id)
        }
    }

    private fun convertTemperature(value: Double, fromId: String, toId: String): Double {
        val celsius = when (fromId) {
            "c" -> value
            "f" -> (value - 32.0) * 5.0 / 9.0
            "k" -> value - 273.15
            "r" -> (value - 491.67) * 5.0 / 9.0
            "de" -> 100.0 - value * 2.0 / 3.0
            "n" -> value * 100.0 / 33.0
            else -> value
        }
        return when (toId) {
            "c" -> celsius
            "f" -> celsius * 9.0 / 5.0 + 32.0
            "k" -> celsius + 273.15
            "r" -> (celsius + 273.15) * 9.0 / 5.0
            "de" -> (100.0 - celsius) * 3.0 / 2.0
            "n" -> celsius * 33.0 / 100.0
            else -> celsius
        }
    }

    private fun convertFuelEconomy(value: Double, fromId: String, toId: String): Double {
        if (value <= 0.0) return 0.0
        val kmPerLiter = when (fromId) {
            "kml" -> value
            "l100" -> 100.0 / value
            "mpg_us" -> value * 0.425143707
            "mpg_uk" -> value * 0.35400619
            else -> value
        }
        return when (toId) {
            "kml" -> kmPerLiter
            "l100" -> 100.0 / kmPerLiter
            "mpg_us" -> kmPerLiter / 0.425143707
            "mpg_uk" -> kmPerLiter / 0.35400619
            else -> kmPerLiter
        }
    }

    fun formatResult(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "—"
        if (value == 0.0) return "0"
        val absVal = abs(value)
        val formatter = if (absVal >= 1e9 || absVal < 1e-5) {
            scientificFormat.get()
        } else {
            standardFormat.get()
        }
        return formatter?.format(value) ?: value.toString()
    }
}
