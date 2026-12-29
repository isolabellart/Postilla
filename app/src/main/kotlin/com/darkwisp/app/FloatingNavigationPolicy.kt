package com.darkwisp.app

/** Content and input areas take precedence over floating navigation. */
internal fun shouldShowFloatingNavigation(allowed: Boolean, home: Boolean, feedChromeVisible: Boolean, imeVisible: Boolean): Boolean =
    allowed && !imeVisible && (!home || feedChromeVisible)
