package com.vknxworks.binctrl.data.addresses

import com.vknxworks.binctrl.data.model.Names
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.security.SecureRandom

const val MAX_ADDRESSES = 12

/**
 * An address as Recycle! knows it: postcode, street and house number, with your own name for it ("Home"). The
 * same fields as BinCtrl for Linux's addresses.json, so backups go both ways.
 */
@Serializable
data class Address(
    val id: String = "",
    /** The API's postcode id ("9000-44021"), the postcode and the municipality. */
    @SerialName("zipcode_id") val zipcodeId: String = "",
    val zipcode: String = "",
    val city: Names = Names(),
    @SerialName("street_id") val streetId: String = "",
    val street: Names = Names(),
    @SerialName("house_number") val houseNumber: String = "",
    /** Your own name for it ("Home"). */
    val nickname: String? = null,
    /** Reminders for this address. */
    val remind: Boolean = false,
) {
    /** "Veldstraat 1". */
    val streetLine: String get() = "${street.get()} $houseNumber".trim()
    /** "9000 Gent". */
    val cityLine: String get() = "$zipcode ${city.get()}".trim()
    private val named: Boolean get() = !nickname.isNullOrBlank()
    val title: String get() = if (named) nickname!! else streetLine
    /** The full address, or the street and town under your name for it. */
    val subtitle: String get() = if (named) "$streetLine, $cityLine" else cityLine

    fun samePlace(o: Address): Boolean =
        zipcodeId == o.zipcodeId && streetId == o.streetId && houseNumber.trim().equals(o.houseNumber.trim(), ignoreCase = true)
}

/** Your addresses in your order, and the one the tabs show. */
@Serializable
data class Addresses(val list: List<Address> = emptyList(), val selected: String = "") {
    /** The address the tabs show. */
    val current: Address? get() = list.firstOrNull { it.id == selected } ?: list.firstOrNull()

    fun find(id: String): Address? = list.firstOrNull { it.id == id }

    /** At most [MAX_ADDRESSES], and a selection that exists. */
    fun normalized(): Addresses {
        val l = list.take(MAX_ADDRESSES)
        val sel = if (l.any { it.id == selected }) selected else l.firstOrNull()?.id.orEmpty()
        return Addresses(l, sel)
    }

    /** [a] added (or the one already there for the same place) and selected; and its id. */
    fun add(a: Address, newId: () -> String = ::newId): Pair<Addresses, String> {
        list.firstOrNull { it.samePlace(a) }?.let { return copy(selected = it.id).normalized() to it.id }
        val withId = if (a.id.isEmpty()) a.copy(id = newId()) else a
        return Addresses(list + withId, withId.id).normalized() to withId.id
    }

    fun remove(id: String) = copy(list = list.filter { it.id != id }).normalized()

    /** Moves an address up (-1) or down (+1). */
    fun shift(id: String, by: Int): Addresses {
        val i = list.indexOfFirst { it.id == id }
        val j = i + by
        if (i < 0 || j < 0 || j >= list.size) return this
        val m = list.toMutableList()
        m[i] = list[j]
        m[j] = list[i]
        return copy(list = m)
    }

    fun select(id: String) = copy(selected = id).normalized()

    fun change(id: String, f: (Address) -> Address) = copy(list = list.map { if (it.id == id) f(it) else it })

    companion object {
        private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
        private val random = SecureRandom()

        /** A new id: 12 random letters and digits. */
        fun newId(): String = (1..12).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")
    }
}
