package com.jigsawworld.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end check of one classic level on a device: open the level, place all
 * 12 pieces with the tap-to-place alternative, and confirm the completion
 * screen and the saved progress.
 */
private fun descriptionsOf(config: SemanticsConfiguration): List<String> =
    config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty()

@RunWith(AndroidJUnit4::class)
class GameplayFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun clearSavedProgress() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.filesDir, "progress").deleteRecursively()
    }

    @Test
    fun dragFromTrayPlacesPieceOnItsCell() {
        composeRule.onNodeWithText("Collections").performClick()
        composeRule.onNodeWithText("Nature & Landscapes").performClick()
        composeRule.onNodeWithContentDescription("Level 1,", substring = true).performClick()

        composeRule.waitUntil(timeoutMillis = 20_000) {
            composeRule.onAllNodesWithContentDescription("Puzzle board", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        val boardNode = composeRule.onNodeWithContentDescription("Puzzle board", substring = true)
        val boardBounds = boardNode.fetchSemanticsNode().boundsInRoot
        val boardDescription = descriptionsOf(boardNode.fetchSemanticsNode().config)
            .firstOrNull { it.startsWith("Puzzle board") }
            .orEmpty()
        val boardMatch = Regex("(\\d+) rows, (\\d+) columns").find(boardDescription)
            ?: error("board description is missing the grid: $boardDescription")
        val rows = boardMatch.groupValues[1].toInt()
        val columns = boardMatch.groupValues[2].toInt()

        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithContentDescription("Piece at row", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        val pieceNode = composeRule
            .onAllNodesWithContentDescription("Piece at row", substring = true)[0]
        val pieceBounds = pieceNode.fetchSemanticsNode().boundsInRoot
        val pieceDescription = descriptionsOf(pieceNode.fetchSemanticsNode().config)
            .firstOrNull { it.startsWith("Piece at row") }
            .orEmpty()
        val pieceMatch = Regex("row (\\d+), column (\\d+)").find(pieceDescription)
            ?: error("piece description is missing the target: $pieceDescription")
        val targetRow = pieceMatch.groupValues[1].toInt() - 1
        val targetColumn = pieceMatch.groupValues[2].toInt() - 1

        val dropX = boardBounds.left + boardBounds.width * (targetColumn + 0.5f) / columns
        val dropY = boardBounds.top + boardBounds.height * (targetRow + 0.5f) / rows
        pieceNode.performTouchInput {
            swipe(
                start = center,
                end = Offset(dropX - pieceBounds.left, dropY - pieceBounds.top),
                durationMillis = 600,
            )
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("1 of ${rows * columns} pieces placed")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("1 of ${rows * columns} pieces placed").assertIsDisplayed()
    }

    @Test
    fun completeFirstLevelWithTapToPlace() {
        composeRule.onNodeWithText("Collections").performClick()
        composeRule.onNodeWithText("Nature & Landscapes").performClick()
        composeRule.onNodeWithContentDescription("Level 1,", substring = true).performClick()

        composeRule.waitUntil(timeoutMillis = 20_000) {
            composeRule.onAllNodesWithContentDescription("Puzzle board", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        val boardNode = composeRule.onNodeWithContentDescription("Puzzle board", substring = true)
        val boardDescription = descriptionsOf(boardNode.fetchSemanticsNode().config)
            .firstOrNull { it.startsWith("Puzzle board") }
            .orEmpty()
        val boardMatch = Regex("(\\d+) rows, (\\d+) columns").find(boardDescription)
            ?: error("board description is missing the grid: $boardDescription")
        val rows = boardMatch.groupValues[1].toInt()
        val columns = boardMatch.groupValues[2].toInt()
        composeRule.waitForIdle()

        repeat(rows * columns) { index ->
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithContentDescription("Piece at row", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            val pieceNode = composeRule
                .onAllNodesWithContentDescription("Piece at row", substring = true)[0]
            val pieceDescription = descriptionsOf(pieceNode.fetchSemanticsNode().config)
                .firstOrNull { it.startsWith("Piece at row") }
                .orEmpty()
            val pieceMatch = Regex("row (\\d+), column (\\d+)").find(pieceDescription)
                ?: error("piece description is missing the target: $pieceDescription")
            val targetRow = pieceMatch.groupValues[1].toInt() - 1
            val targetColumn = pieceMatch.groupValues[2].toInt() - 1

            pieceNode.performClick()
            composeRule.onNodeWithContentDescription("Puzzle board", substring = true)
                .performTouchInput {
                    click(
                        Offset(
                            x = width.toFloat() * (targetColumn + 0.5f) / columns,
                            y = height.toFloat() * (targetRow + 0.5f) / rows,
                        ),
                    )
                }
            composeRule.waitForIdle()
            check(
                composeRule.onAllNodesWithContentDescription("Piece at row", substring = true)
                    .fetchSemanticsNodes().size <= rows * columns - index - 1,
            ) { "placement ${index + 1} did not remove the piece from the tray" }
        }

        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Puzzle complete!").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Puzzle complete!").assertIsDisplayed()

        composeRule.onNodeWithText("Home").performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("1 of 100 levels complete").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("1 of 100 levels complete").assertIsDisplayed()
    }
}
