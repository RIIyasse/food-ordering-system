package com.ilyasse.foodordering.common.domain.valueobject

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Currency

/**
 * An amount of money in one currency. Immutable: every operation returns a new [Money].
 *
 * The currency defaults to [DEFAULT_CURRENCY] (EUR): `Money("12.50")` is 12.50 EUR,
 * `Money("12.50", Currency.getInstance("USD"))` or `Money.of("12.50", "USD")` is 12.50 USD.
 *
 * The amount is always kept at [SCALE] decimals, rounded with [ROUNDING] (banker's rounding),
 * so `Money("10.0", EUR) == Money("10.00", EUR)` and results never carry fractions of a cent.
 *
 * Operations that combine two amounts ([add], [subtract], [isGreaterThan], [compareTo]) require
 * both to be in the same currency and throw [IllegalArgumentException] otherwise.
 */
class Money(amount: BigDecimal, val currency: Currency = DEFAULT_CURRENCY) : Comparable<Money> {

    companion object {
        const val SCALE = 2
        val ROUNDING = RoundingMode.HALF_EVEN
        val DEFAULT_CURRENCY: Currency = Currency.getInstance("EUR")

        fun zero(currency: Currency = DEFAULT_CURRENCY): Money = Money(BigDecimal.ZERO, currency)

        /** [currencyCode] is an ISO 4217 code such as `USD`; an unknown code throws [IllegalArgumentException]. */
        fun of(amount: String, currencyCode: String = DEFAULT_CURRENCY.currencyCode): Money =
            Money(amount, Currency.getInstance(currencyCode))
    }

    val amount: BigDecimal = amount.setScale(SCALE, ROUNDING)

    constructor(amount: String, currency: Currency = DEFAULT_CURRENCY) : this(BigDecimal(amount), currency)

    fun isZero(): Boolean = amount.signum() == 0

    fun isGreaterThanZero(): Boolean = amount.signum() > 0

    fun isGreaterThan(other: Money): Boolean = this > other

    fun add(other: Money): Money = Money(amount + sameCurrency(other).amount, currency)

    fun subtract(other: Money): Money = Money(amount - sameCurrency(other).amount, currency)

    /** Multiplies by a quantity, e.g. a unit price times the number of items ordered. */
    fun multiply(quantity: Int): Money = Money(amount * quantity.toBigDecimal(), currency)

    /** Multiplies by a factor such as a tax or discount rate (`0.2` for 20%); the result is rounded to [SCALE]. */
    fun multiply(factor: BigDecimal): Money = Money(amount * factor, currency)

    operator fun plus(other: Money): Money = add(other)
    operator fun minus(other: Money): Money = subtract(other)
    operator fun times(quantity: Int): Money = multiply(quantity)
    operator fun times(factor: BigDecimal): Money = multiply(factor)

    override fun compareTo(other: Money): Int = amount.compareTo(sameCurrency(other).amount)

    private fun sameCurrency(other: Money): Money {
        require(currency == other.currency) {
            "Cannot combine $this with $other: currencies differ"
        }
        return other
    }

    override fun equals(other: Any?): Boolean =
        other is Money && amount == other.amount && currency == other.currency

    override fun hashCode(): Int = 31 * amount.hashCode() + currency.hashCode()

    /** For example `12.50 EUR`. */
    override fun toString(): String = "${amount.toPlainString()} ${currency.currencyCode}"

}

/** Sums a list of amounts, e.g. the order items' subtotals. Returns zero in [currency] for an empty list. */
fun Iterable<Money>.sum(currency: Currency = Money.DEFAULT_CURRENCY): Money =
    fold(Money.zero(currency)) { total, money -> total + money }
