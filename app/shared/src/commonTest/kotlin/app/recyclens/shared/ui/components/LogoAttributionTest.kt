package app.recyclens.shared.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class LogoAttributionTest {
    @Test
    fun attributionUrlMatchesFlaticonCreditLink() {
        assertEquals("https://www.flaticon.com/free-icons/lens", LENS_ICON_ATTRIBUTION_URL)
    }
}
