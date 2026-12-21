package com.ivzb.urgat.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewModeTest {

    @Test
    fun `toggle switches between preview and edit`() {
        assertEquals(PreviewMode(), PreviewMode.Enabled.toggle())
        assertEquals(PreviewMode.Enabled, PreviewMode().toggle())
    }
}
