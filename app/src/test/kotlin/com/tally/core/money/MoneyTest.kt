package com.tally.core.money

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class MoneyTest {
    @Test fun `format uses the code and the currency's own decimals`() {
        assertThat(Money(123450, "EUR").format()).isEqualTo("EUR 1,234.50")
        assertThat(Money(1200, "JPY").format()).isEqualTo("JPY 1,200")
        assertThat(Money(1250, "KWD").format()).isEqualTo("KWD 1.250")
        assertThat(Money(5, "USD").format()).isEqualTo("USD 0.05")
    }

    @Test fun `toPence rounds to the nearest penny, half up`() {
        assertThat(Money(1250, "EUR").toPence(BigDecimal("0.83483"))).isEqualTo(Pence(1044)) // 1043.5375
        assertThat(Money(1200, "JPY").toPence(BigDecimal("0.0048343"))).isEqualTo(Pence(580)) // 580.116
        assertThat(Money(100, "USD").toPence(BigDecimal("0.745"))).isEqualTo(Pence(75)) // 74.5
        assertThat(Money(1000, "KWD").toPence(BigDecimal("2.5"))).isEqualTo(Pence(250))
    }
}
