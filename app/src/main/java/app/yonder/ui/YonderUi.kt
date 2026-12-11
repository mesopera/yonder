package app.yonder.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.yonder.core.CompassVisual
import app.yonder.ui.compass.CompassScreen
import app.yonder.ui.compass.LabelState
import app.yonder.ui.sheet.SheetState
import app.yonder.ui.sheet.TargetSheet
import app.yonder.ui.theme.SheetTokens
import app.yonder.ui.theme.drawGround

/**
 * The whole app surface, with no ViewModel: ground, main screen, and the chevron that grows into the sheet.
 * Screenshot tests drive this directly with fixed states.
 */
@Composable
fun YonderUi(
    label: LabelState,
    description: String,
    visual: () -> CompassVisual,
    sheetProgress: () -> Float,
    sheetOpen: Boolean,
    sheet: SheetState,
    query: TextFieldState,
    onOpen: () -> Unit = {},
    onClose: () -> Unit = {},
    onPickPole: () -> Unit = {},
    onPick: (String) -> Unit = {},
    onSubmit: () -> Unit = {},
    /** Debug builds only: long-press the instrument for a fake target 15 m ahead. */
    onDebugLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().drawBehind { drawGround() }) {
        CompassScreen(
            label = label,
            description = description,
            visual = visual,
            onLongPress = onDebugLongPress,
            modifier = Modifier
                .graphicsLayer {
                    val p = sheetProgress().coerceIn(0f, 1f)
                    val s = 1f - SheetTokens.MAIN_SCALE * p
                    scaleX = s
                    scaleY = s
                    alpha = 1f - SheetTokens.MAIN_FADE * p
                    transformOrigin = TransformOrigin(0.5f, 0.44f)
                }
                .then(if (sheetOpen) Modifier.clearAndSetSemantics { } else Modifier),
        )
        TargetSheet(
            progress = sheetProgress,
            open = sheetOpen,
            state = sheet,
            query = query,
            onOpen = onOpen,
            onClose = onClose,
            onPickPole = onPickPole,
            onPick = onPick,
            onSubmit = onSubmit,
        )
    }
}
