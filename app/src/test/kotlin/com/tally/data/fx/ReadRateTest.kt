package com.tally.data.fx

import com.google.common.truth.Truth.assertThat
import com.tally.domain.fx.RateResult
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class ReadRateTest {
    @Test fun `reads the exact rate from a real reply`() {
        val body = """{"date":"2026-12-20","base":"JPY","quote":"GBP","rate":0.0048343}"""
        assertThat(readRate(200, body)).isEqualTo(RateResult.Found(BigDecimal("0.0048343")))
    }

    @Test fun `a missing or rejected currency is not published`() {
        assertThat(readRate(404, "")).isEqualTo(RateResult.NotPublished)
        assertThat(readRate(422, "")).isEqualTo(RateResult.NotPublished)
    }

    @Test fun `a fault, a sign-in page or a bad rate means try later`() {
        assertThat(readRate(503, "")).isEqualTo(RateResult.TryLater)
        listOf("<html>Sign in</html>", "", "[]", "{}", """{"rate":null}""", """{"rate":0}""", """{"rate":[1]}""").forEach {
            assertThat(readRate(200, it)).isEqualTo(RateResult.TryLater)
        }
    }
}
