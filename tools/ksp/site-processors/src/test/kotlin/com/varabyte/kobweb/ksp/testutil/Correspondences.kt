package com.varabyte.kobweb.ksp.testutil

import com.varabyte.truthish.Correspondence
import com.varabyte.truthish.PairingCorrespondence

val Correspondence.Companion.containsAllSubstrings: PairingCorrespondence<CharSequence, List<CharSequence>>
    get() =
        PairingCorrespondence(
            Correspondence("contains all of") { text, substrings -> substrings.all { it in text } },
            pairer = { text, substrings -> substrings.any { it in text } },
            explainer = { text, substrings -> "missing ${substrings.filterNot { it in text }}" },
        )
