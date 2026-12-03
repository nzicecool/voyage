package com.example

import com.example.util.CurrencyConverter
import com.example.util.TravelDateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Local unit tests for Voyage core utilities.
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun currencyConverter_normalizesSymbolsAndConverts() {
    assertEquals("USD", CurrencyConverter.normalizeCurrencyCode("$"))
    assertEquals("EUR", CurrencyConverter.normalizeCurrencyCode("€"))
    assertEquals("LKR", CurrencyConverter.normalizeCurrencyCode("SLRs"))
    assertTrue(CurrencyConverter.canConvert("JPY", "USD"))
    assertTrue(CurrencyConverter.canConvert("LKR", "USD"))
    val usdFromJpy = CurrencyConverter.convert(15400.0, "JPY", "USD")
    assertEquals(100.0, usdFromJpy, 0.01)
    val lkrFromUsd = CurrencyConverter.convert(10.0, "USD", "LKR")
    assertEquals(2930.0, lkrFromUsd, 0.01)
  }

  @Test
  fun travelDateUtils_parsesAndFormatsScheduleDates() {
    val isoEpoch = TravelDateUtils.parseDateTimeToEpochMillis("2026-06-28T11:30:00")
    assertNotNull(isoEpoch)
    assertEquals("Jun 28, 2026, 11:30 AM", TravelDateUtils.formatReadableDateTime("2026-06-28T11:30:00"))

    val hotelEpoch = TravelDateUtils.parseDateTimeToEpochMillis("Check-in: Jun 29, 2026, 3:00 PM")
    assertNotNull(hotelEpoch)
    assertTrue(hotelEpoch!! > isoEpoch!!)

    val rangeEpoch = TravelDateUtils.parseDateTimeToEpochMillis("Jun 29, 2026 -> Jul 05, 2026")
    assertNotNull(rangeEpoch)
    assertEquals("Jun 29, 2026", TravelDateUtils.formatReadableDateTime("2026-06-29"))

    assertNull(TravelDateUtils.parseDateTimeToEpochMillis("Upcoming"))
    assertNull(TravelDateUtils.parseDateTimeToEpochMillis(""))
  }
}
