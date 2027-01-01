package com.bangiapps.aicleaner.ui.theme

import androidx.compose.ui.graphics.Color

// ---------------------------------------------------------------------------
// Ice, cobalt, turquoise. Ice pages (about 60 %), cobalt actions (25 %),
// turquoise for the robot and protected files (10 %), mint for success (5 %).
// No red, orange, purple or neon green. Every text/background pair below is
// checked for WCAG AA by ContrastTest.
// ---------------------------------------------------------------------------

/** Page ground (Home, Tools, Trash, Settings, result). */
val PageBg = Color(0xFFEFF5FC)

/** Main brand colour: buttons, links and figures on white cards. */
val Accent = Color(0xFF2855E7)

/** Text and icons on [Accent]. */
val OnAccent = Color(0xFFFFFFFF)

/** The robot, its work and what it protects. Text on it is [Ink]. */
val Turquoise = Color(0xFF00C9B1)

/** Finished, freed space. Text on it is [Ink]. */
val Mint = Color(0xFF72EAD5)

/** Main text and icons on the page. */
val Ink = Color(0xFF102345)

/** Secondary text on the page. */
val InkSoft = Color(0xFF44587C)

/** Cards, bottom menu and bottom sheets. */
val CardBg = Color(0xFFFFFFFF)

/** Dividers on cards. */
val CardRule = Color(0xFFD6E1FC)

/** Icon ground and the selected-tab pill on cards. */
val CardChip = Color(0xFFE3EBFD)

/** Main text on cards. */
val OnCard = Color(0xFF102345)

/** Secondary text on cards. */
val OnCardSoft = Color(0xFF44587C)

/** Only for deletes that cannot be undone: the darkest surface of the app, never red. */
val Danger = Color(0xFF102345)

/** Text on [Danger]. */
val OnDanger = Color(0xFFFFFFFF)

/** A calm notice ("check this") on a card. */
val Notice = Color(0xFF34508A)

// Chart colours (Storage analysis only) are defined next to their chart in
// StorageAnalyzerScreen.kt; no other screen uses colours outside this file.

/** Raised card. */
val CardRaised = Color(0xFFFFFFFF)

/** Lines and borders on cards. */
val CardLine = Color(0xFFB9CBF9)
