package com.tally.domain.model

/** A bank account or card that the user typed in. The app holds its name only: no number and no sign-in. */
data class Account(
    val id: String,
    val name: String,
)
