package com.ilyasse.foodordering.common.domain.valueobject

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalArgumentException
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.util.Currency

class MoneyTest {
    private val eur = Currency.getInstance("EUR")
    private val usd = Currency.getInstance("USD")
    private fun eur(amount: String) = Money(amount, eur)

    @Test
    fun `amount is kept at scale 2 with half-even rounding`() {
        assertThat(eur("10").amount).isEqualTo(BigDecimal("10.00"))
        assertThat(eur("2.345").amount).isEqualTo(BigDecimal("2.34")) // 4 is even: rounds down
        assertThat(eur("2.355").amount).isEqualTo(BigDecimal("2.36")) // 5 is odd: rounds up
    }

    @Test
    fun `equal amounts with different scales are equal`() {
        assertThat(eur("10.0")).isEqualTo(eur("10.00"))
        assertThat(eur("10.0")).hasSameHashCodeAs(eur("10.00"))
    }

    @Test
    fun comparisons() {
        assertThat(eur("0.01").isGreaterThanZero()).isTrue()
        assertThat(eur("0").isGreaterThanZero()).isFalse()
        assertThat(eur("-1").isGreaterThanZero()).isFalse()
        assertThat(eur("0").isZero()).isTrue()
        assertThat(eur("5").isGreaterThan(eur("4.99"))).isTrue()
        assertThat(eur("5").isGreaterThan(eur("5.00"))).isFalse()
        // Money is Comparable, so AssertJ's comparison assertions work on it directly.
        assertThat(eur("5")).isGreaterThan(eur("4.99")).isEqualByComparingTo(eur("5.00"))
    }

    @Test
    fun arithmetic() {
        assertThat(eur("10.50").add(eur("5.25"))).isEqualTo(eur("15.75"))
        assertThat(eur("10.50").subtract(eur("5.25"))).isEqualTo(eur("5.25"))
        assertThat(eur("10.50").multiply(3)).isEqualTo(eur("31.50"))
        assertThat(eur("10.50").multiply(BigDecimal("0.2"))).isEqualTo(eur("2.10"))
        assertThat(eur("10.50") + eur("5.25")).isEqualTo(eur("15.75"))
        assertThat(eur("10.50") * 2).isEqualTo(eur("21.00"))
    }

    @Test
    fun `sum of a list`() {
        assertThat(listOf(eur("1"), eur("2"), eur("3")).sum(eur)).isEqualTo(eur("6.00"))
        assertThat(emptyList<Money>().sum(eur)).isEqualTo(Money.zero(eur))
    }

    @Test
    fun `currency defaults to EUR`() {
        assertThat(Money("12.50").currency).isEqualTo(eur)
        assertThat(Money(BigDecimal.TEN).currency).isEqualTo(eur)
        assertThat(Money.of("12.50").currency).isEqualTo(eur)
        assertThat(Money.zero().currency).isEqualTo(eur)
        assertThat(emptyList<Money>().sum()).isEqualTo(Money.zero())
        assertThat(Money("12.5")).hasToString("12.50 EUR")
    }

    @Test
    fun `currency can be chosen`() {
        assertThat(Money("12.50", usd).currency).isEqualTo(usd)
        assertThat(Money.of("12.50", "USD").currency).isEqualTo(usd)
        assertThat(Money.of("12.5", "USD")).hasToString("12.50 USD")
        assertThatIllegalArgumentException().isThrownBy { Money.of("1", "XYZ") }
    }

    @Test
    fun `different currencies cannot be combined`() {
        val oneDollar = Money.of("1", "USD")
        assertThatIllegalArgumentException().isThrownBy { eur("1").add(oneDollar) }
            .withMessageContaining("currencies differ")
        assertThatIllegalArgumentException().isThrownBy { eur("1").subtract(oneDollar) }
        assertThatIllegalArgumentException().isThrownBy { eur("1").isGreaterThan(oneDollar) }
    }

    @Test
    fun `toString shows amount and currency code`() {
        assertThat(eur("12.5")).hasToString("12.50 EUR")
    }
}
