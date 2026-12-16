package com.oryno.piggy_ledger.ui.wealth

import androidx.annotation.DrawableRes
import com.oryno.piggy_ledger.R

data class SupportedMarketCountry(
    val code: String,
    val nameEn: String,
    val nameAr: String,
    val currency: String,
    val flagEmoji: String,
    @DrawableRes val flagDrawableRes: Int? = null
)

object MarketCountries {
    val Egypt = SupportedMarketCountry(
        code = "eg",
        nameEn = "Egypt",
        nameAr = "مصر",
        currency = "EGP",
        flagEmoji = "🇪🇬",
        flagDrawableRes = R.drawable.ic_flag_eg
    )

    val SaudiArabia = SupportedMarketCountry(
        code = "sa",
        nameEn = "Saudi Arabia",
        nameAr = "المملكة العربية السعودية",
        currency = "SAR",
        flagEmoji = "🇸🇦",
        flagDrawableRes = R.drawable.ic_flag_sa
    )

    val UAE = SupportedMarketCountry(
        code = "ae",
        nameEn = "United Arab Emirates",
        nameAr = "الإمارات العربية المتحدة",
        currency = "AED",
        flagEmoji = "🇦🇪"
    )

    val Kuwait = SupportedMarketCountry(
        code = "kw",
        nameEn = "Kuwait",
        nameAr = "الكويت",
        currency = "KWD",
        flagEmoji = "🇰🇼"
    )

    val Qatar = SupportedMarketCountry(
        code = "qa",
        nameEn = "Qatar",
        nameAr = "قطر",
        currency = "QAR",
        flagEmoji = "🇶🇦"
    )

    val Bahrain = SupportedMarketCountry(
        code = "bh",
        nameEn = "Bahrain",
        nameAr = "البحرين",
        currency = "BHD",
        flagEmoji = "🇧🇭"
    )

    val Oman = SupportedMarketCountry(
        code = "om",
        nameEn = "Oman",
        nameAr = "سلطنة عُمان",
        currency = "OMR",
        flagEmoji = "🇴🇲"
    )

    val Jordan = SupportedMarketCountry(
        code = "jo",
        nameEn = "Jordan",
        nameAr = "الأردن",
        currency = "JOD",
        flagEmoji = "🇯🇴"
    )

    val Iraq = SupportedMarketCountry(
        code = "iq",
        nameEn = "Iraq",
        nameAr = "العراق",
        currency = "IQD",
        flagEmoji = "🇮🇶"
    )

    val Syria = SupportedMarketCountry(
        code = "sy",
        nameEn = "Syria",
        nameAr = "سوريا",
        currency = "SYP",
        flagEmoji = "🇸🇾"
    )

    val Lebanon = SupportedMarketCountry(
        code = "lb",
        nameEn = "Lebanon",
        nameAr = "لبنان",
        currency = "LBP",
        flagEmoji = "🇱🇧"
    )

    val Palestine = SupportedMarketCountry(
        code = "ps",
        nameEn = "Palestine",
        nameAr = "فلسطين",
        currency = "ILS",
        flagEmoji = "🇵🇸"
    )

    val Yemen = SupportedMarketCountry(
        code = "ye",
        nameEn = "Yemen",
        nameAr = "اليمن",
        currency = "YER",
        flagEmoji = "🇾🇪"
    )

    val Libya = SupportedMarketCountry(
        code = "ly",
        nameEn = "Libya",
        nameAr = "ليبيا",
        currency = "LYD",
        flagEmoji = "🇱🇾"
    )

    val Sudan = SupportedMarketCountry(
        code = "sd",
        nameEn = "Sudan",
        nameAr = "السودان",
        currency = "SDG",
        flagEmoji = "🇸🇩"
    )

    val Algeria = SupportedMarketCountry(
        code = "dz",
        nameEn = "Algeria",
        nameAr = "الجزائر",
        currency = "DZD",
        flagEmoji = "🇩🇿"
    )

    val Tunisia = SupportedMarketCountry(
        code = "tn",
        nameEn = "Tunisia",
        nameAr = "تونس",
        currency = "TND",
        flagEmoji = "🇹🇳"
    )

    val Morocco = SupportedMarketCountry(
        code = "ma",
        nameEn = "Morocco",
        nameAr = "المغرب",
        currency = "MAD",
        flagEmoji = "🇲🇦"
    )

    val USA = SupportedMarketCountry(
        code = "us",
        nameEn = "United States",
        nameAr = "الولايات المتحدة",
        currency = "USD",
        flagEmoji = "🇺🇸",
        flagDrawableRes = R.drawable.ic_flag_us
    )

    val UK = SupportedMarketCountry(
        code = "gb",
        nameEn = "United Kingdom",
        nameAr = "المملكة المتحدة",
        currency = "GBP",
        flagEmoji = "🇬🇧"
    )

    val DefaultCountry = Egypt

    val SUPPORTED_COUNTRIES: List<SupportedMarketCountry> = listOf(
        Egypt,
        SaudiArabia,
        UAE,
        Kuwait,
        Qatar,
        Bahrain,
        Oman,
        Jordan,
        Iraq,
        Syria,
        Lebanon,
        Palestine,
        Yemen,
        Libya,
        Sudan,
        Algeria,
        Tunisia,
        Morocco,
        USA,
        UK
    )

    fun findByCode(code: String): SupportedMarketCountry {
        val normalized = code.lowercase().trim()
        return SUPPORTED_COUNTRIES.find { it.code == normalized } ?: DefaultCountry
    }
}
