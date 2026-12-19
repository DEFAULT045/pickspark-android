package com.pickspark.app

import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText

fun ComposeTestRule.onAllNodesWithTextSafe(text: String): SemanticsNodeInteractionCollection =
    onAllNodesWithText(text, substring = true)
