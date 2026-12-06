package io.github.emilshain.pank.domain

import kotlin.random.Random

/**
 * The IDs an expense is written under.
 *
 * Minted here, before saving, because the ID decides which participant is offered the leftover
 * minor unit of a split: the form previews the shares the expense will be stored with, so it has
 * to know the ID first. A bill paid by several people is several expenses, and each part needs an
 * ID of its own.
 */
object ExpenseIds {

    private const val ALPHABET =
        "useandom-26T198340PX75pxJACKVERYMINDBUSHWOLF_GQZbfghjklqvwyzrict"

    fun mint(): String = (0 until 21)
        .map { ALPHABET[Random.nextInt(ALPHABET.length)] }
        .joinToString("")
}
