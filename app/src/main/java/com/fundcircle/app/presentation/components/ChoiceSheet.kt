package com.fundcircle.app.presentation.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

/**
 * A sheet listing choices, such as Appearance or who can take over as admin. Choosing one calls
 * [onChoose] and then [onDismiss]. The sheet's own Back would hide it without asking first, so it is
 * off; Back in the content closes the sheet instead (the pattern New entry settled on).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ChoiceSheet(
    title: String,
    choices: List<T>,
    label: @Composable (T) -> String,
    selected: T?,
    onChoose: (T) -> Unit,
    onDismiss: () -> Unit,
    detail: ((T) -> String?)? = null,
    emptyText: String? = null,
    asActions: Boolean = false
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = DesignTokens.SheetShape,
        containerColor = MaterialTheme.colorScheme.background,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)
    ) {
        ChoiceSheetContent(title, choices, label, selected, onChoose, onDismiss, detail, emptyText, asActions)
    }
}

/** The sheet's content without the sheet, for tests and screenshots. */
@Composable
internal fun <T> ChoiceSheetContent(
    title: String,
    choices: List<T>,
    label: @Composable (T) -> String,
    selected: T?,
    onChoose: (T) -> Unit,
    onDismiss: () -> Unit,
    detail: ((T) -> String?)? = null,
    emptyText: String? = null,
    asActions: Boolean = false
) {
    BackHandler(onBack = onDismiss)
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        SheetBar(title = title)
        Panel {
            if (choices.isEmpty() && emptyText != null) {
                Text(
                    text = emptyText,
                    style = FundCircleType.rowDetail,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = 14.dp)
                )
            }
            // A list of actions (such as who to hand the admin role to) is not one choice of several.
            Column(if (asActions) Modifier else Modifier.selectableGroup()) {
                choices.forEachIndexed { index, choice ->
                    CheckRow(
                        text = label(choice),
                        detail = detail?.invoke(choice),
                        selected = !asActions && choice == selected,
                        role = if (asActions) Role.Button else Role.RadioButton,
                        showDivider = index > 0,
                        onClick = {
                            onChoose(choice)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}
