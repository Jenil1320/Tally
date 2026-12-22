package com.tally.domain.notify

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Money
import org.junit.jupiter.api.Test

class NotificationParserTest {
    private val gpay = "com.google.android.apps.walletnfcrel"

    private fun notif(
        title: String? = "Google Pay",
        text: String? = null,
        bigText: String? = null,
        postedAtMillis: Long = 1_700_000_000_000L,
    ) = RawNotification(gpay, title, text, bigText, postedAtMillis)

    @Test fun `real Google Wallet UK purchase — merchant in title, card line in body`() {
        // Verbatim from the owner's Pixel 7 (2026-07-07).
        val sainsburys = parsePayment(notif(title = "SAINSBURYS", text = "£1.70 with Yonder ••0767"))
        assertThat(sainsburys).isNotNull()
        assertThat(sainsburys!!.amount.minorUnits).isEqualTo(170L)
        assertThat(sainsburys.merchant).isEqualTo("SAINSBURYS")

        val tesco = parsePayment(notif(title = "TESCO STORES 6530", text = "£12.50 with Yonder ••0767"))
        assertThat(tesco!!.amount.minorUnits).isEqualTo(1250L)
        assertThat(tesco.merchant).isEqualTo("TESCO STORES 6530")
    }

    @Test fun `Wallet card line is a purchase signal even without a bullet mask`() {
        val result = parsePayment(notif(title = "COSTA COFFEE", text = "£3.30 with Visa"))
        assertThat(result!!.amount.minorUnits).isEqualTo(330L)
        assertThat(result.merchant).isEqualTo("COSTA COFFEE")
    }

    @Test fun `cashback in the card name is not mistaken for a credit`() {
        // Verbatim from the owner's Pixel 7 — the card is a "Platinum Cashback" card.
        val result = parsePayment(notif(title = "AMAZON CO UK RETAIL", text = "£36.99 with Platinum Cashback Everyday Credit Card ••1001"))
        assertThat(result).isNotNull()
        assertThat(result!!.amount.minorUnits).isEqualTo(3699L)
        assertThat(result.merchant).isEqualTo("AMAZON CO UK RETAIL")
    }

    @Test fun `a genuine cashback credit is still ignored`() {
        assertThat(parsePayment(notif(title = "Google Pay", text = "You earned £5.00 cashback"))).isNull()
    }

    @Test fun `card purchase with 'at' merchant`() {
        val result = parsePayment(notif(title = "Google Wallet", text = "You spent £4.20 at Pret A Manger"))
        assertThat(result).isNotNull()
        assertThat(result!!.amount.minorUnits).isEqualTo(420L)
        assertThat(result.merchant).isEqualTo("Pret A Manger")
    }

    @Test fun `p2p payment with 'to' merchant`() {
        val result = parsePayment(notif(text = "You paid £12.00 to Tesco"))
        assertThat(result!!.amount.minorUnits).isEqualTo(1200L)
        assertThat(result.merchant).isEqualTo("Tesco")
    }

    @Test fun `'is successful' clause is trimmed from the merchant`() {
        val result = parsePayment(notif(text = "£5 paid to Tesco is successful"))
        assertThat(result!!.amount.minorUnits).isEqualTo(500L)
        assertThat(result.merchant).isEqualTo("Tesco")
    }

    @Test fun `card suffix is trimmed from the merchant`() {
        val result = parsePayment(notif(text = "You spent £4.20 at Pret A Manger using Visa"))
        assertThat(result!!.merchant).isEqualTo("Pret A Manger")
    }

    @Test fun `thousands grouping parses to pence`() {
        val result = parsePayment(notif(text = "You paid £1,234.56 to Landlord"))
        assertThat(result!!.amount.minorUnits).isEqualTo(123456L)
        assertThat(result.merchant).isEqualTo("Landlord")
    }

    @Test fun `single decimal digit is tens of pence`() {
        val result = parsePayment(notif(text = "You paid £5.5 to Sam"))
        assertThat(result!!.amount.minorUnits).isEqualTo(550L)
    }

    @Test fun `whole pounds with no decimals`() {
        val result = parsePayment(notif(text = "You spent £15 at Boots"))
        assertThat(result!!.amount.minorUnits).isEqualTo(1500L)
        assertThat(result.merchant).isEqualTo("Boots")
    }

    @Test fun `amount read from bigText`() {
        val result = parsePayment(notif(text = null, bigText = "You paid £3.30 to Costa Coffee"))
        assertThat(result!!.amount.minorUnits).isEqualTo(330L)
        assertThat(result.merchant).isEqualTo("Costa Coffee")
    }

    @Test fun `debit with no merchant falls back to a generic label`() {
        val result = parsePayment(notif(title = "Google Pay", text = "You paid £8.00"))
        assertThat(result!!.amount.minorUnits).isEqualTo(800L)
        assertThat(result.merchant).isEqualTo("Card payment")
    }

    @Test fun `occurredAt is the post time`() {
        val result = parsePayment(notif(text = "You paid £1.00 to Sam", postedAtMillis = 1_699_999_999_000L))
        assertThat(result!!.occurredAt.toEpochMilliseconds()).isEqualTo(1_699_999_999_000L)
    }

    @Test fun `money received is not a spend`() {
        assertThat(parsePayment(notif(text = "Received £50 from John"))).isNull()
    }

    @Test fun `refund is not a spend`() {
        assertThat(parsePayment(notif(text = "You were refunded £9.99 by ASOS"))).isNull()
    }

    @Test fun `money request is not a spend`() {
        assertThat(parsePayment(notif(text = "Sarah is requesting £10"))).isNull()
    }

    @Test fun `promotional reward is not a spend`() {
        assertThat(parsePayment(notif(text = "You have a new £5 reward waiting"))).isNull()
    }

    @Test fun `notification with no amount is ignored`() {
        assertThat(parsePayment(notif(text = "Payment successful"))).isNull()
    }

    @Test fun `bare amount with no verb or merchant is too ambiguous`() {
        assertThat(parsePayment(notif(title = "Google Pay", text = "£8.00"))).isNull()
    }

    @Test fun `blank notification is ignored`() {
        assertThat(parsePayment(notif(title = null, text = null, bigText = null))).isNull()
    }

    private fun amountOf(
        text: String,
        countryIso: String? = null,
    ): Money? = parsePayment(notif(title = "Shop", text = text).copy(countryIso = countryIso))?.amount

    @Test fun `a foreign card line keeps its own currency and the merchant`() {
        val result = parsePayment(notif(title = "BOULANGERIE PAUL", text = "€12.50 with Yonder ••0767"))
        assertThat(result!!.amount).isEqualTo(Money(1250, "EUR"))
        assertThat(result.merchant).isEqualTo("BOULANGERIE PAUL")
    }

    @Test fun `a pound payment is still read as GBP`() {
        assertThat(amountOf("£1.70 with Yonder ••0767")).isEqualTo(Money(170, "GBP"))
    }

    @Test fun `symbols and ISO codes on either side of the number`() {
        val cases =
            mapOf(
                "US$4.20 with Visa" to Money(420, "USD"),
                "A$9 with Visa" to Money(900, "AUD"),
                "JP¥1,200 with Visa" to Money(1200, "JPY"),
                "₹1,23,456.00 with Visa" to Money(12345600, "INR"),
                "CHF\u00a012.50 with Visa" to Money(1250, "CHF"),
                "AED 45.00 with Visa" to Money(4500, "AED"),
                "12,50\u00a0€ with Visa" to Money(1250, "EUR"),
                "1.234,56 € with Visa" to Money(123456, "EUR"),
                "1\u202f234,50\u00a0zł with Visa" to Money(123450, "PLN"),
                "CHF 1’234.50 with Visa" to Money(123450, "CHF"),
                "120.00 SEK with Visa" to Money(12000, "SEK"),
                "₫50.000 with Visa" to Money(50000, "VND"),
            )
        cases.forEach { (text, expected) -> assertThat(amountOf(text)).isEqualTo(expected) }
    }

    @Test fun `decimals follow the currency`() {
        assertThat(amountOf("KWD 1.250 with Visa")).isEqualTo(Money(1250, "KWD"))
        assertThat(amountOf("¥1200 with Visa")).isEqualTo(Money(1200, "JPY"))
        assertThat(amountOf("€1.200 with Visa")).isEqualTo(Money(120000, "EUR"))
    }

    @Test fun `a shared symbol follows the country the phone is in`() {
        assertThat(amountOf("$5.00 with Visa")).isEqualTo(Money(500, "USD"))
        assertThat(amountOf("$5.00 with Visa", countryIso = "ca")).isEqualTo(Money(500, "CAD"))
        assertThat(amountOf("$5.00 with Visa", countryIso = "gb")).isEqualTo(Money(500, "USD"))
        assertThat(amountOf("50 kr with Visa", countryIso = "no")).isEqualTo(Money(5000, "NOK"))
        assertThat(amountOf("US$5.00 with Visa", countryIso = "ca")).isEqualTo(Money(500, "USD"))
    }

    @Test fun `a merchant name that looks like an amount is not read as one`() {
        val result = parsePayment(notif(title = "TOP 50 CAFE", text = "£3.00 with Yonder ••0767"))
        assertThat(result!!.amount).isEqualTo(Money(300, "GBP"))
        assertThat(result.merchant).isEqualTo("TOP 50 CAFE")
    }

    @Test fun `foreign p2p payment with 'to' merchant`() {
        val result = parsePayment(notif(text = "Paid €8.00 to Marie"))
        assertThat(result!!.amount).isEqualTo(Money(800, "EUR"))
        assertThat(result.merchant).isEqualTo("Marie")
    }

    @Test fun `a foreign refund is not a spend`() {
        assertThat(parsePayment(notif(text = "You were refunded €9.99 by ASOS"))).isNull()
    }

    @Test fun `an amount with no currency is ignored`() {
        assertThat(amountOf("12.50 with Visa")).isNull()
    }

    @Test fun `an absurdly long number is ignored`() {
        assertThat(amountOf("€99999999999999999999999 with Visa")).isNull()
    }
}
